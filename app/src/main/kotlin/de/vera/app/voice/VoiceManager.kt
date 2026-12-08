package de.vera.app.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.net.Uri
import android.provider.OpenableColumns
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import de.vera.ai.voice.MoodDetector
import de.vera.ai.voice.PiperVoice
import de.vera.ai.voice.SpeechText
import de.vera.ai.voice.VoiceMood
import de.vera.ai.voice.VoiceStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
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
 * Sprachausgabe mit Piper-Stimmen über sherpa-onnx (ADR-032). Alles auf dem Gerät, kein Netz.
 * Stimmen werden per Dateiauswahl importiert (.onnx + .onnx.json) und dabei für sherpa-onnx vorbereitet.
 * Die Stimmung (Tempo, Tonhöhe, Lautstärke, Pausen) kommt aus [MoodDetector].
 */
class VoiceManager(private val context: Context) {
    data class Voice(val id: String, val name: String, val quality: String?, val sampleRate: Int)

    data class State(
        val voices: List<Voice> = emptyList(),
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
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var tts: OfflineTts? = null
    private var loadedId: String? = null
    private var track: AudioTrack? = null
    private var job: Job? = null

    init {
        _state.value = State(voices = readVoices(), selectedId = prefs.getString("selected", null), autoRead = prefs.getBoolean("auto_read", false))
        if (_state.value.selectedId == null) _state.value.voices.firstOrNull()?.let { select(it.id) }
    }

    fun setAutoRead(on: Boolean) { prefs.edit().putBoolean("auto_read", on).apply(); _state.update { it.copy(autoRead = on) } }

    fun select(id: String) { prefs.edit().putString("selected", id).apply(); _state.update { it.copy(selectedId = id) } }

    fun hasVoice(): Boolean = _state.value.voices.any { it.id == _state.value.selectedId }

    /** Import von genau einer .onnx und der zugehörigen .onnx.json (beide in einem Auswahlvorgang). */
    fun import(uris: List<Uri>) {
        scope.launch {
            _state.update { it.copy(busy = "Stimme wird eingerichtet …", error = null) }
            val result = runCatching { importBlocking(uris) }
            _state.update {
                it.copy(busy = null, voices = readVoices(), error = result.exceptionOrNull()?.let { e -> e.message ?: e.toString() })
            }
            result.getOrNull()?.let { select(it) }
        }
    }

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
        if (loadedId == id) { tts?.release(); tts = null; loadedId = null }
        // Probe: Laden und einen kurzen Satz erzeugen, damit Fehler sofort beim Import auffallen.
        val probe = ensureLoaded(id).generate("Hallo.", 0, 1.0f)
        if (probe.samples.isEmpty()) throw PiperVoice.InvalidVoice("Die Stimme ließ sich laden, hat aber keinen Ton erzeugt.")
        return id
    }

    fun delete(id: String) {
        scope.launch {
            if (loadedId == id) { tts?.release(); tts = null; loadedId = null }
            File(voicesDir, id).deleteRecursively()
            val voices = readVoices()
            _state.update { it.copy(voices = voices, selectedId = if (it.selectedId == id) voices.firstOrNull()?.id else it.selectedId) }
            prefs.edit().putString("selected", _state.value.selectedId).apply()
        }
    }

    /** Liest eine Antwort vor. Ein neuer Aufruf oder [stop] beendet die laufende Ausgabe sofort. */
    fun speak(messageId: String, text: String, intimacyMode: String = "NORMAL") {
        val id = _state.value.selectedId ?: run { _state.update { it.copy(error = "Noch keine Stimme importiert (⚙ → Stimme).") }; return }
        stop()
        val sentences = SpeechText.sentences(text)
        if (sentences.isEmpty()) return
        val mood = MoodDetector.detect(text, intimacyMode)
        val style = VoiceStyle.of(mood)
        _state.update { it.copy(speakingMessageId = messageId, lastMood = mood, error = null) }
        job = scope.launch {
            val started = System.nanoTime()
            var firstSoundMs = -1L
            var audioSec = 0.0
            var computeSec = 0.0
            try {
                val engine = ensureLoaded(id)
                val sr = engine.sampleRate()
                val t = openTrack(sr, style)
                val pause = FloatArray(sr * style.sentencePauseMs / 1000)
                for ((i, sentence) in sentences.withIndex()) {
                    coroutineContext.ensureActive()
                    val c0 = System.nanoTime()
                    val audio = engine.generate(sentence, 0, style.speed)
                    computeSec += (System.nanoTime() - c0) / 1e9
                    coroutineContext.ensureActive()
                    val samples = audio.samples
                    if (style.volume != 1f) for (k in samples.indices) samples[k] *= style.volume
                    if (i == 0) { t.play(); firstSoundMs = (System.nanoTime() - started) / 1_000_000 }
                    audioSec += samples.size.toDouble() / sr
                    t.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                    if (i < sentences.lastIndex) t.write(pause, 0, pause.size, AudioTrack.WRITE_BLOCKING)
                }
                // Restpuffer ausspielen lassen.
                kotlinx.coroutines.delay(250)
                val rtf = if (audioSec > 0) computeSec / audioSec else 0.0
                _state.update { it.copy(lastTiming = "erster Ton nach $firstSoundMs ms, Rechenzeit ${"%.2f".format(rtf)}× Sprechdauer, Stimmung ${mood.label}") }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(error = "Vorlesen fehlgeschlagen: ${e.message ?: e}") }
            } finally {
                closeTrack()
                _state.update { if (it.speakingMessageId == messageId) it.copy(speakingMessageId = null) else it }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        runCatching { track?.pause(); track?.flush() }
        _state.update { it.copy(speakingMessageId = null) }
    }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun openTrack(sampleRate: Int, style: VoiceStyle): AudioTrack {
        closeTrack()
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(minBuf, sampleRate * 4 / 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        if (style.pitch != 1f) runCatching { t.playbackParams = PlaybackParams().setPitch(style.pitch).setSpeed(1f) }
        track = t
        return t
    }

    private fun closeTrack() {
        track?.let { runCatching { it.stop() }; it.release() }
        track = null
    }

    private fun ensureLoaded(id: String): OfflineTts {
        tts?.let { if (loadedId == id) return it }
        tts?.release(); tts = null
        ensureEspeak()
        val dir = File(voicesDir, id)
        val cfg = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(dir, "model.onnx").absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath,
                    dataDir = espeakDir.absolutePath,
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
        )
        return OfflineTts(null, cfg).also { tts = it; loadedId = id }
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

    private fun readVoices(): List<Voice> = voicesDir.listFiles().orEmpty().filter { File(it, "model.onnx").exists() }.mapNotNull { dir ->
        runCatching {
            val o = JSONObject(File(dir, "voice.json").readText())
            Voice(dir.name, o.optString("name", dir.name), o.optString("quality").ifBlank { null }, o.optInt("sampleRate"))
        }.getOrNull()
    }.sortedBy { it.name }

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

    fun close() { stop(); scope.launch { tts?.release(); tts = null; loadedId = null } }
}
