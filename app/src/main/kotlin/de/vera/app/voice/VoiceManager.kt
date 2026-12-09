package de.vera.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.provider.OpenableColumns
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import de.vera.ai.voice.MoodDetector
import de.vera.ai.voice.PiperVoice
import de.vera.ai.voice.SpeechText
import de.vera.ai.voice.SupertonicVoice
import de.vera.ai.voice.VoiceMood
import de.vera.ai.voice.VoiceStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext

/**
 * Sprachausgabe über sherpa-onnx, alles auf dem Gerät, kein Netz.
 * - Piper-Stimmen (ADR-032): .onnx + .onnx.json, werden beim Import für sherpa-onnx vorbereitet.
 * - Supertonic 3 (ADR-035): ein Paket mit fünf Frauenstimmen, natürlicher, kein espeak nötig.
 * Die Stimmung (Tempo, Lautstärke, Pausen) kommt aus [MoodDetector]. Die Tonhöhe wird nicht mehr verschoben.
 * Erzeugen und Abspielen laufen getrennt: während ein Satz läuft, wird der nächste schon berechnet.
 */
class VoiceManager(private val context: Context) {
    enum class Engine { PIPER, SUPERTONIC }

    /** [id] ist bei Piper der Ordnername, bei Supertonic „supertonic-3#<Sprecherin>“; [dir] ist der Ordner unter files/voices. */
    data class Voice(val id: String, val name: String, val quality: String?, val sampleRate: Int, val engine: Engine = Engine.PIPER, val dir: String = id, val speaker: Int = 0)

    /**
     * Stimme je Figur (Charakter-Zentrale 3.0, Bereich „Stimme“). [voiceId] null = wie alle Figuren; [speed] wird mit dem
     * Tempo der Stimmung multipliziert; [autoRead] null = wie alle Figuren. Liegt nur auf dem Gerät, geht nicht in den Export.
     */
    data class FigureVoice(val voiceId: String? = null, val speed: Float = 1f, val autoRead: Boolean? = null) {
        val isDefault: Boolean get() = voiceId == null && speed == 1f && autoRead == null
        companion object { const val MIN_SPEED = 0.8f; const val MAX_SPEED = 1.25f }
    }

    data class State(
        val voices: List<Voice> = emptyList(),
        val figures: Map<String, FigureVoice> = emptyMap(),
        val selectedId: String? = null,
        val autoRead: Boolean = false,
        val speakingMessageId: String? = null,
        val lastMood: VoiceMood? = null,
        val busy: String? = null,
        val error: String? = null,
        /** Messwerte der letzten Ausgabe für den Gerätetest: Zeit bis zum ersten Ton, Echtzeitfaktor. */
        val lastTiming: String? = null,
    )

    private val prefs = context.getSharedPreferences("vera_stimme", Context.MODE_PRIVATE)
    private val voicesDir = File(context.filesDir, "voices")
    private val espeakDir = File(context.filesDir, "espeak-ng-data")
    private val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "vera-tts") }.asCoroutineDispatcher()
    private val audioDispatcher = Executors.newSingleThreadExecutor { Thread(it, "vera-audio") }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var tts: OfflineTts? = null
    private var loadedDir: String? = null
    @Volatile private var track: AudioTrack? = null
    private var job: Job? = null

    init {
        _state.value = State(
            voices = readVoices(), selectedId = prefs.getString("selected", null), autoRead = prefs.getBoolean("auto_read", false), figures = readFigures(),
        )
        if (_state.value.selectedId == null) _state.value.voices.firstOrNull()?.let { select(it.id) }
    }

    fun setAutoRead(on: Boolean) { prefs.edit().putBoolean("auto_read", on).apply(); _state.update { it.copy(autoRead = on) } }

    fun select(id: String) { prefs.edit().putString("selected", id).apply(); _state.update { it.copy(selectedId = id) } }

    fun hasVoice(): Boolean = _state.value.voices.any { it.id == _state.value.selectedId }

    fun figureVoice(characterId: String?): FigureVoice = characterId?.let { _state.value.figures[it] } ?: FigureVoice()

    fun setFigureVoice(characterId: String, v: FigureVoice) {
        val clean = v.copy(speed = v.speed.coerceIn(FigureVoice.MIN_SPEED, FigureVoice.MAX_SPEED))
        prefs.edit().apply {
            if (clean.isDefault) remove(FIG + characterId) else putString(FIG + characterId, "${clean.voiceId.orEmpty()}|${clean.speed}|${clean.autoRead?.toString().orEmpty()}")
        }.apply()
        _state.update { it.copy(figures = if (clean.isDefault) it.figures - characterId else it.figures + (characterId to clean)) }
    }

    /** Ob Antworten dieser Figur automatisch vorgelesen werden: eigene Einstellung, sonst die für alle. */
    fun autoReadFor(characterId: String?): Boolean = figureVoice(characterId).autoRead ?: _state.value.autoRead

    /** Ob für diese Figur eine Stimme da ist (eigene oder die für alle). */
    fun hasVoiceFor(characterId: String?): Boolean = voiceFor(characterId) != null

    private fun voiceFor(characterId: String?): Voice? {
        val st = _state.value
        val own = figureVoice(characterId).voiceId?.let { id -> st.voices.firstOrNull { it.id == id } }
        return own ?: st.voices.firstOrNull { it.id == st.selectedId }
    }

    private fun readFigures(): Map<String, FigureVoice> = prefs.all.keys.filter { it.startsWith(FIG) }.mapNotNull { key ->
        val parts = prefs.getString(key, null)?.split('|') ?: return@mapNotNull null
        if (parts.size != 3) return@mapNotNull null
        key.removePrefix(FIG) to FigureVoice(
            voiceId = parts[0].ifBlank { null },
            speed = parts[1].toFloatOrNull()?.coerceIn(FigureVoice.MIN_SPEED, FigureVoice.MAX_SPEED) ?: 1f,
            autoRead = parts[2].toBooleanStrictOrNull(),
        )
    }.toMap()

    /** Import von genau einer .onnx und der zugehörigen .onnx.json (beide in einem Auswahlvorgang). */
    fun import(uris: List<Uri>) {
        scope.launch {
            _state.update { it.copy(busy = "Stimme wird eingerichtet …", error = null) }
            val result = runCatching {
                val names = uris.map { displayName(it) ?: "" }
                when {
                    names.any { SupertonicVoice.isArchive(it) } || names.any { n -> SupertonicVoice.targetName(n).let { it != null && it != "LICENSE" } } ->
                        importSupertonic(uris.zip(names))
                    else -> importBlocking(uris)
                }
            }
            _state.update {
                it.copy(busy = null, voices = readVoices(), error = result.exceptionOrNull()?.let { e -> e.message ?: e.toString() })
            }
            result.getOrNull()?.let { select(it) }
        }
    }

    /** Supertonic: entweder das ganze .tar.bz2 (empfohlen) oder die entpackten Dateien zusammen auswählen. */
    private fun importSupertonic(files: List<Pair<Uri, String>>): String {
        val resolver = context.contentResolver
        val dir = File(voicesDir, SupertonicVoice.ID)
        if (loadedDir == SupertonicVoice.ID) { tts?.release(); tts = null; loadedDir = null }
        val tmp = File(voicesDir, SupertonicVoice.ID + ".neu").apply { deleteRecursively(); mkdirs() }
        try {
            val archive = files.firstOrNull { SupertonicVoice.isArchive(it.second) }
            if (archive != null) {
                _state.update { it.copy(busy = "Stimmpaket wird entpackt … (das kann eine Minute dauern)") }
                resolver.openInputStream(archive.first)!!.use { SupertonicVoice.extractArchive(it, tmp) }
            } else {
                for ((uri, name) in files) {
                    val target = SupertonicVoice.targetName(name) ?: continue
                    resolver.openInputStream(uri)!!.use { SupertonicVoice.copyFile(it, tmp, target) }
                }
            }
            SupertonicVoice.validate(tmp)
            File(tmp, "voice.json").writeText(JSONObject().put("engine", "supertonic").put("name", "Supertonic 3").toString())
            dir.deleteRecursively()
            if (!tmp.renameTo(dir)) throw SupertonicVoice.InvalidPackage("Stimmpaket konnte nicht gespeichert werden.")
        } catch (e: SupertonicVoice.InvalidPackage) {
            tmp.deleteRecursively(); throw PiperVoice.InvalidVoice(e.message ?: "Supertonic-Paket ungültig.")
        } catch (e: Throwable) {
            tmp.deleteRecursively(); throw e
        }
        _state.update { it.copy(busy = "Stimme wird geprüft …") }
        val first = SupertonicVoice.FEMALE_SPEAKERS.first().first
        val probe = ensureLoaded(SupertonicVoice.ID, Engine.SUPERTONIC).generateWithConfig("Hallo.", supertonicConfig(first, 1f))
        if (probe.samples.isEmpty()) throw PiperVoice.InvalidVoice("Supertonic ließ sich laden, hat aber keinen Ton erzeugt.")
        return "${SupertonicVoice.ID}#$first"
    }

    private fun supertonicConfig(speaker: Int, speed: Float) =
        GenerationConfig(speed = speed, sid = speaker, numSteps = SUPERTONIC_STEPS, extra = mapOf("lang" to SupertonicVoice.LANGUAGE))

    private fun importBlocking(uris: List<Uri>): String {
        val resolver = context.contentResolver
        val named = uris.map { it to (displayName(it) ?: "") }
        val model = named.firstOrNull { it.second.endsWith(".onnx", ignoreCase = true) }
            ?: throw PiperVoice.InvalidVoice("Bitte die .onnx-Datei und die .onnx.json zusammen auswählen (lange drücken für Mehrfachauswahl).")
        val config = named.firstOrNull { it.second.endsWith(".json", ignoreCase = true) }
            ?: throw PiperVoice.InvalidVoice("Die passende .onnx.json fehlt. Bitte beide Dateien zusammen auswählen.")
        val baseName = model.second.removeSuffix(".onnx")
        val cfgText = resolver.openInputStream(config.first)!!.use { it.readBytes().decodeToString() }
        val info = PiperVoice.parseConfig(cfgText, baseName)
        val id = baseName.lowercase().replace(Regex("[^a-z0-9_-]+"), "_")
        val dir = File(voicesDir, id).apply { mkdirs() }
        val tmp = File(dir, "model.onnx.part")
        resolver.openInputStream(model.first)!!.use { input -> tmp.outputStream().use { out -> input.copyTo(out, 1 shl 20); out.write(PiperVoice.metadataTail(info.metadata)) } }
        if (tmp.length() < 1_000_000) { tmp.delete(); throw PiperVoice.InvalidVoice("Die .onnx-Datei ist zu klein. Wurde sie vollständig heruntergeladen?") }
        tmp.renameTo(File(dir, "model.onnx"))
        File(dir, "tokens.txt").writeText(info.tokens)
        File(dir, "voice.json").writeText(JSONObject().put("name", displayLabel(baseName)).put("quality", info.quality).put("sampleRate", info.sampleRate).toString())
        if (loadedDir == id) { tts?.release(); tts = null; loadedDir = null }
        // Probe: Laden und einen kurzen Satz erzeugen, damit Fehler sofort beim Import auffallen.
        val probe = ensureLoaded(id, Engine.PIPER).generate("Hallo.", 0, 1.0f)
        if (probe.samples.isEmpty()) throw PiperVoice.InvalidVoice("Die Stimme ließ sich laden, hat aber keinen Ton erzeugt.")
        return id
    }

    fun delete(id: String) {
        scope.launch {
            val dir = id.substringBefore('#')
            if (loadedDir == dir) { tts?.release(); tts = null; loadedDir = null }
            File(voicesDir, dir).deleteRecursively()
            val voices = readVoices()
            _state.update { st -> st.copy(voices = voices, selectedId = if (voices.none { it.id == st.selectedId }) voices.firstOrNull()?.id else st.selectedId) }
            prefs.edit().putString("selected", _state.value.selectedId).apply()
        }
    }

    /** Liest eine Antwort vor. Ein neuer Aufruf oder [stop] beendet die laufende Ausgabe sofort. */
    fun speak(messageId: String, text: String, intimacyMode: String = "NORMAL", characterId: String? = null) {
        val voice = voiceFor(characterId)
            ?: run { _state.update { it.copy(error = "Noch keine Stimme importiert (⚙ → Stimme).") }; return }
        stop()
        val sentences = SpeechText.sentences(text)
        if (sentences.isEmpty()) return
        val mood = MoodDetector.detect(text, intimacyMode)
        val base = VoiceStyle.of(mood)
        val style = base.copy(speed = base.speed * figureVoice(characterId).speed)
        _state.update { it.copy(speakingMessageId = messageId, lastMood = mood, error = null) }
        job = scope.launch {
            val started = System.nanoTime()
            var firstSoundMs = -1L
            var audioSec = 0.0
            var computeSec = 0.0
            try {
                val engine = ensureLoaded(voice.dir, voice.engine)
                val sr = engine.sampleRate()
                val pause = FloatArray(sr * style.sentencePauseMs / 1000)
                // Abspielen auf eigenem Faden: der nächste Satz wird berechnet, während der vorige noch läuft.
                val chunks = Channel<FloatArray>(capacity = 2)
                val player = launch(audioDispatcher) {
                    val t = openTrack(sr)
                    try {
                        var written = 0L
                        for (c in chunks) {
                            if (written == 0L) t.play()
                            t.write(c, 0, c.size, AudioTrack.WRITE_BLOCKING)
                            written += c.size
                        }
                        // Restpuffer ausspielen lassen, höchstens 3 s warten.
                        val until = System.nanoTime() + 3_000_000_000L
                        while (isActive && (t.playbackHeadPosition.toLong() and 0xffffffffL) < written && System.nanoTime() < until) delay(20)
                    } finally {
                        closeTrack(t)
                    }
                }
                for ((i, sentence) in sentences.withIndex()) {
                    coroutineContext.ensureActive()
                    val c0 = System.nanoTime()
                    val audio = when (voice.engine) {
                        Engine.SUPERTONIC -> engine.generateWithConfig(sentence, supertonicConfig(voice.speaker, style.speed))
                        Engine.PIPER -> engine.generate(sentence, 0, style.speed)
                    }
                    computeSec += (System.nanoTime() - c0) / 1e9
                    coroutineContext.ensureActive()
                    val samples = audio.samples
                    if (style.volume != 1f) for (k in samples.indices) samples[k] *= style.volume
                    fadeEdges(samples, sr)
                    audioSec += samples.size.toDouble() / sr
                    chunks.send(samples)
                    if (i == 0) firstSoundMs = (System.nanoTime() - started) / 1_000_000
                    if (i < sentences.lastIndex) chunks.send(pause)
                }
                chunks.close()
                player.join()
                val rtf = if (audioSec > 0) computeSec / audioSec else 0.0
                _state.update { it.copy(lastTiming = "${voice.name}: erster Ton nach $firstSoundMs ms, Rechenzeit ${"%.2f".format(rtf)}× Sprechdauer, Stimmung ${mood.label}") }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(error = "Vorlesen fehlgeschlagen: ${e.message ?: e}") }
            } finally {
                _state.update { if (it.speakingMessageId == messageId) it.copy(speakingMessageId = null) else it }
            }
        }
    }

    /** 5 ms Ein- und Ausblenden je Satz, damit an den Satzgrenzen kein Knacken entsteht. */
    private fun fadeEdges(samples: FloatArray, sr: Int) {
        val n = minOf(sr / 200, samples.size / 2)
        for (k in 0 until n) {
            val g = k.toFloat() / n
            samples[k] *= g
            samples[samples.size - 1 - k] *= g
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        runCatching { track?.pause(); track?.flush() }
        _state.update { it.copy(speakingMessageId = null) }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun openTrack(sampleRate: Int): AudioTrack {
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(minBuf, sampleRate * 4 / 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        return t
    }

    private fun closeTrack(t: AudioTrack) {
        runCatching { t.stop() }
        t.release()
        if (track === t) track = null
    }

    private fun ensureLoaded(dirName: String, engine: Engine): OfflineTts {
        tts?.let { if (loadedDir == dirName) return it }
        tts?.release(); tts = null; loadedDir = null
        val dir = File(voicesDir, dirName)
        val model = when (engine) {
            Engine.PIPER -> {
                ensureEspeak()
                OfflineTtsModelConfig(
                    vits = OfflineTtsVitsModelConfig(
                        model = File(dir, "model.onnx").absolutePath,
                        tokens = File(dir, "tokens.txt").absolutePath,
                        dataDir = espeakDir.absolutePath,
                    ),
                    numThreads = 2,
                    debug = false,
                    provider = "cpu",
                )
            }
            Engine.SUPERTONIC -> OfflineTtsModelConfig(
                supertonic = OfflineTtsSupertonicModelConfig(
                    durationPredictor = File(dir, "duration_predictor.onnx").absolutePath,
                    textEncoder = File(dir, "text_encoder.onnx").absolutePath,
                    vectorEstimator = File(dir, "vector_estimator.onnx").absolutePath,
                    vocoder = File(dir, "vocoder.onnx").absolutePath,
                    ttsJson = File(dir, "tts.json").absolutePath,
                    unicodeIndexer = File(dir, "unicode_indexer.bin").absolutePath,
                    voiceStyle = File(dir, "voice.bin").absolutePath,
                ),
                numThreads = 4,
                debug = false,
                provider = "cpu",
            )
        }
        return OfflineTts(null, OfflineTtsConfig(model = model)).also { tts = it; loadedDir = dirName }
    }

    /** sherpa-onnx braucht die Aussprachedaten als echte Dateien; einmalig aus den Assets kopieren. */
    private fun ensureEspeak() {
        val marker = File(espeakDir, ".version")
        val version = "de-1"
        if (marker.exists() && marker.readText() == version) return
        espeakDir.deleteRecursively()
        copyAssetDir("espeak-ng-data", espeakDir)
        marker.writeText(version)
    }

    private fun copyAssetDir(path: String, target: File) {
        val am = context.assets
        val children = am.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            am.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            target.mkdirs()
            for (c in children) copyAssetDir("$path/$c", File(target, c))
        }
    }

    private fun readVoices(): List<Voice> = voicesDir.listFiles().orEmpty().filter { it.isDirectory && File(it, "voice.json").exists() }.flatMap { dir ->
        runCatching {
            val o = JSONObject(File(dir, "voice.json").readText())
            if (o.optString("engine") == "supertonic") {
                SupertonicVoice.FEMALE_SPEAKERS.map { (sid, label) ->
                    Voice("${dir.name}#$sid", label, null, 44100, Engine.SUPERTONIC, dir.name, sid)
                }
            } else if (File(dir, "model.onnx").exists()) {
                listOf(Voice(dir.name, o.optString("name", dir.name), o.optString("quality").ifBlank { null }, o.optInt("sampleRate")))
            } else emptyList()
        }.getOrDefault(emptyList())
    }.sortedWith(compareBy({ it.engine != Engine.SUPERTONIC }, { it.dir }, { SupertonicVoice.FEMALE_SPEAKERS.indexOfFirst { p -> p.first == it.speaker } }, { it.name }))

    private fun displayName(uri: Uri): String? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }

    private fun displayLabel(base: String): String {
        // de_DE-lila_hokuspokus-high → "Lila Hokuspokus (high)"
        val parts = base.split('-')
        val name = (parts.getOrNull(1) ?: base).split('_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        val q = parts.getOrNull(2)
        return if (q != null) "$name ($q)" else name
    }

    fun close() { stop(); scope.launch { tts?.release(); tts = null; loadedDir = null } }

    private companion object {
        /** Rechenschritte je Satz bei Supertonic: mehr = sauberer, aber langsamer (Cloud-CPU: 5 → 0,28×, 8 → 0,40× Sprechdauer). */
        const val SUPERTONIC_STEPS = 8
    }
}

private const val FIG = "fig_"
