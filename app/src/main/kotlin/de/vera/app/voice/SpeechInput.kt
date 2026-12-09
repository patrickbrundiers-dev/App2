package de.vera.app.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.provider.OpenableColumns
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Sprachnachrichten: Aufnahme auf dem Gerät, Umwandlung in Text mit Whisper über sherpa-onnx (ADR-032).
 * Das Audio bleibt im Arbeitsspeicher und wird nie gespeichert. Modell per Import: encoder, decoder, tokens.
 */
class SpeechInput(private val context: Context) {
    data class State(
        val modelReady: Boolean = false,
        val modelName: String? = null,
        val recording: Boolean = false,
        val transcribing: Boolean = false,
        val level: Float = 0f,
        val busy: String? = null,
        val error: String? = null,
        val lastTiming: String? = null,
    )

    private val dir = File(context.filesDir, "stt")
    private val dispatcher = Executors.newSingleThreadExecutor { Thread(it, "vera-stt") }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var recognizer: OfflineRecognizer? = null
    private val stopFlag = AtomicBoolean(false)

    init { refresh() }

    private fun refresh() {
        val ready = File(dir, "encoder.onnx").exists() && File(dir, "decoder.onnx").exists() && File(dir, "tokens.txt").exists()
        _state.update { it.copy(modelReady = ready, modelName = if (ready) File(dir, "name.txt").takeIf { f -> f.exists() }?.readText() else null) }
    }

    fun hasPermission(): Boolean = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Erwartet drei Dateien: *encoder*.onnx, *decoder*.onnx, *tokens*.txt (z. B. Whisper „small“ oder „base“ als int8). */
    fun import(uris: List<Uri>) {
        scope.launch {
            _state.update { it.copy(busy = "Spracherkennung wird eingerichtet …", error = null) }
            val r = runCatching {
                val named = uris.map { it to (displayName(it) ?: "").lowercase() }
                val enc = named.firstOrNull { "encoder" in it.second && it.second.endsWith(".onnx") } ?: error("Die encoder-Datei (.onnx) fehlt.")
                val dec = named.firstOrNull { "decoder" in it.second && it.second.endsWith(".onnx") } ?: error("Die decoder-Datei (.onnx) fehlt.")
                val tok = named.firstOrNull { "tokens" in it.second && it.second.endsWith(".txt") } ?: error("Die tokens-Datei (.txt) fehlt.")
                recognizer?.release(); recognizer = null
                dir.mkdirs()
                for ((src, name) in listOf(enc.first to "encoder.onnx", dec.first to "decoder.onnx", tok.first to "tokens.txt")) {
                    val tmp = File(dir, "$name.part")
                    context.contentResolver.openInputStream(src)!!.use { i -> tmp.outputStream().use { i.copyTo(it, 1 shl 20) } }
                    tmp.renameTo(File(dir, name))
                }
                File(dir, "name.txt").writeText(enc.second.substringBefore("-encoder").ifBlank { "Whisper" })
                ensureLoaded()
            }
            refresh()
            _state.update { it.copy(busy = null, error = r.exceptionOrNull()?.let { e -> e.message ?: e.toString() }) }
        }
    }

    fun delete() {
        scope.launch { recognizer?.release(); recognizer = null; dir.deleteRecursively(); refresh() }
    }

    /** Startet die Aufnahme; [stop] beendet sie, danach kommt der Text über [onText]. Höchstens 60 Sekunden. */
    @SuppressLint("MissingPermission")
    fun start(onText: (String) -> Unit) {
        if (!hasPermission()) { _state.update { it.copy(error = "Mikrofon nicht erlaubt.") }; return }
        if (_state.value.recording || _state.value.transcribing) return
        if (!_state.value.modelReady) { _state.update { it.copy(error = "Noch keine Spracherkennung importiert (⚙ → Stimme).") }; return }
        stopFlag.set(false)
        _state.update { it.copy(recording = true, error = null) }
        scope.launch {
            val sr = 16000
            val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, sr))
            val all = FloatArray(sr * 60)
            var n = 0
            try {
                rec.startRecording()
                val buf = ShortArray(sr / 10)
                while (!stopFlag.get() && n < all.size) {
                    val read = rec.read(buf, 0, buf.size)
                    if (read <= 0) continue
                    var peak = 0f
                    for (i in 0 until read) {
                        if (n >= all.size) break
                        val v = buf[i] / 32768f
                        all[n++] = v
                        if (kotlin.math.abs(v) > peak) peak = kotlin.math.abs(v)
                    }
                    _state.update { it.copy(level = peak) }
                }
            } finally {
                runCatching { rec.stop() }
                rec.release()
            }
            _state.update { it.copy(recording = false, transcribing = true, level = 0f) }
            val r = runCatching {
                if (n < sr / 2) return@runCatching ""
                val t0 = System.nanoTime()
                val engine = ensureLoaded()
                val stream = engine.createStream()
                stream.acceptWaveform(all.copyOf(n), sr)
                engine.decode(stream)
                val text = engine.getResult(stream).text.trim()
                stream.release()
                val sec = (System.nanoTime() - t0) / 1e9
                _state.update { it.copy(lastTiming = "Erkennung ${"%.1f".format(sec)} s für ${"%.1f".format(n / sr.toDouble())} s Sprache") }
                text
            }
            java.util.Arrays.fill(all, 0f)
            _state.update { it.copy(transcribing = false, error = r.exceptionOrNull()?.let { e -> "Spracherkennung fehlgeschlagen: ${e.message ?: e}" }) }
            r.getOrNull()?.takeIf { it.isNotBlank() }?.let { text -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onText(text) } }
        }
    }

    fun stop() { stopFlag.set(true) }

    fun clearError() = _state.update { it.copy(error = null) }

    private fun ensureLoaded(): OfflineRecognizer {
        recognizer?.let { return it }
        val cfg = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = File(dir, "encoder.onnx").absolutePath,
                    decoder = File(dir, "decoder.onnx").absolutePath,
                    language = "de",
                    task = "transcribe",
                ),
                tokens = File(dir, "tokens.txt").absolutePath,
                numThreads = 4,
                debug = false,
                provider = "cpu",
                modelType = "whisper",
            ),
        )
        return OfflineRecognizer(null, cfg).also { recognizer = it }
    }

    private fun displayName(uri: Uri): String? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}
