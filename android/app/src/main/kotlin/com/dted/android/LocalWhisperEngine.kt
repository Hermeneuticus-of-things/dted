package com.dted.android

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors

/**
 * Motor de dictare 100% LOCAL, ZERO-GOOGLE pentru D&TED Android.
 *
 * Captură directă de la microfon (AudioRecord 16 kHz mono) -> filtru anti-halucinație
 * [AudioSignalGuard] -> decodare locală Whisper ONNX prin ``sherpa-onnx`` (limba română
 * forțată ``ro``). Nu folosește Google Play Services, nu folosește SpeechRecognizer,
 * nu trimite niciun octet pe internet.
 */
class LocalWhisperEngine(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
) : SpeechBackend {

    override val id: String = "dted-whisper-local-onnx"
    override val displayName: String = "D&TED Whisper Local (ONNX, 0% Google)"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    override var isListening: Boolean = false
        private set

    private var recordThread: Thread? = null
    private val pcmBuffer = ByteArrayOutputStream()

    override fun start() {
        if (isListening) return
        val resolved = OfflineModelManager.findAnyInstalled(context.filesDir)
        if (resolved == null) {
            postStatus("Descarcă mai întâi modelul local Whisper din aplicația D&TED.")
            return
        }
        isListening = true
        postState(true)
        postStatus("● Ascult local (Whisper RO, fără Google)…")
        synchronized(pcmBuffer) { pcmBuffer.reset() }

        recordThread = Thread({ captureLoop() }, "dted-mic-16k").apply {
            isDaemon = true
            start()
        }
    }

    override fun stop() {
        if (!isListening) return
        isListening = false
        postState(false)
        try {
            recordThread?.join(600)
        } catch (_: InterruptedException) {
        }
        recordThread = null

        val rawBytes = synchronized(pcmBuffer) {
            val copy = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            copy
        }
        if (rawBytes.size < 3200) { // < 0.1 s
            postStatus("Pregătit (D&TED Whisper local, 100% offline)")
            return
        }

        postStatus("Transcriu local pe telefon…")
        executor.execute {
            try {
                val samples = pcm16ToFloat(rawBytes)
                val (normalized, hasSpeech) = AudioSignalGuard.normalizeForWhisper(samples)
                if (!hasSpeech) {
                    postStatus("Liniște — nimic de transcris.")
                    return@execute
                }
                val recognizer = SharedRecognizer.getOrLoad(context)
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(normalized, AudioSignalGuard.SAMPLE_RATE)
                    recognizer.decode(stream)
                    val text = recognizer.getResult(stream).text.trim()
                    if (text.isNotEmpty()) {
                        mainHandler.post { onFinal(text) }
                    }
                    postStatus("Pregătit (D&TED Whisper local, 100% offline)")
                } finally {
                    stream.release()
                }
            } catch (e: Exception) {
                postStatus("Eroare motor local: ${e.message ?: "necunoscută"}")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun captureLoop() {
        val minBuf = AudioRecord.getMinBufferSize(
            AudioSignalGuard.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                AudioSignalGuard.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        } catch (_: Exception) {
            null
        } ?: AudioRecord(
            MediaRecorder.AudioSource.MIC,
            AudioSignalGuard.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            postStatus("Microfonul nu a putut fi pornit. Verifică permisiunea.")
            isListening = false
            postState(false)
            recorder.release()
            return
        }

        val chunk = ByteArray(2048)
        try {
            recorder.startRecording()
            while (isListening) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read > 0) {
                    synchronized(pcmBuffer) {
                        // Limită de siguranță 60 s pe bucată (~1.9 MB)
                        if (pcmBuffer.size() < AudioSignalGuard.SAMPLE_RATE * 2 * 60) {
                            pcmBuffer.write(chunk, 0, read)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }
    }

    private fun pcm16ToFloat(bytes: ByteArray): FloatArray {
        val count = bytes.size / 2
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(count) { bb.short / 32768.0f }
    }

    private fun postStatus(msg: String) = mainHandler.post { onStatus(msg) }
    private fun postState(active: Boolean) = mainHandler.post { onStateChanged(active) }

    /** Păstrează modelul încărcat în RAM între aplicație și tastatura D&TED (zero reîncărcare). */
    object SharedRecognizer {
        @Volatile
        private var cached: OfflineRecognizer? = null
        private var cachedId: String? = null

        @Synchronized
        fun getOrLoad(context: Context): OfflineRecognizer {
            val resolved = OfflineModelManager.findAnyInstalled(context.filesDir)
                ?: throw IllegalStateException("Modelul Whisper local lipsește.")
            val existing = cached
            if (existing != null && cachedId == resolved.spec.id) {
                return existing
            }
            existing?.release()
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val cfg = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    whisper = OfflineWhisperModelConfig(
                        encoder = resolved.encoderPath,
                        decoder = resolved.decoderPath,
                        language = "ro",
                        task = "transcribe",
                    ),
                    tokens = resolved.tokensPath,
                    numThreads = threads,
                    provider = "cpu",
                ),
            )
            val created = OfflineRecognizer(null, cfg)
            cached = created
            cachedId = resolved.spec.id
            return created
        }

        @Synchronized
        fun release() {
            cached?.release()
            cached = null
            cachedId = null
        }
    }
}
