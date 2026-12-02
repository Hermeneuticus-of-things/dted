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
                // Whisper ONNX decodifică max 30 s per apel: segmentăm automat în bucăți de ~25 s
                // la punctul cel mai liniștit, astfel încât dictările lungi (1–3 min) nu pierd cuvinte.
                val chunks = splitIntoWhisperChunks(normalized, AudioSignalGuard.SAMPLE_RATE)
                val parts = mutableListOf<String>()
                for (chunk in chunks) {
                    if (AudioSignalGuard.isSilenceOrFlatNoise(chunk)) continue
                    val stream = recognizer.createStream()
                    try {
                        stream.acceptWaveform(chunk, AudioSignalGuard.SAMPLE_RATE)
                        recognizer.decode(stream)
                        val piece = recognizer.getResult(stream).text.trim()
                        if (piece.isNotEmpty()) parts.add(piece)
                    } finally {
                        stream.release()
                    }
                }
                val text = parts.joinToString(" ").trim()
                if (text.isNotEmpty()) {
                    mainHandler.post { onFinal(text) }
                }
                postStatus("Pregătit (D&TED Whisper local, 100% offline)")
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
                        // Limită de siguranță 180 s (3 minute, ~5.7 MB) — segmentat automat în bucăți de <=25 s
                        if (pcmBuffer.size() < AudioSignalGuard.SAMPLE_RATE * 2 * 180) {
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
            val cpus = Runtime.getRuntime().availableProcessors()
            val threads = if (cpus >= 8) 6 else cpus.coerceIn(2, 4)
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

    companion object {
        /**
         * Împarte un semnal lung (> 25 s) în segmente de cel mult 25 s, căutând punctul cu cea
         * mai mică energie (pauză între cuvinte) în fereastra [20 s, 25 s] ca să nu taie cuvinte.
         */
        fun splitIntoWhisperChunks(
            samples: FloatArray,
            sampleRate: Int = AudioSignalGuard.SAMPLE_RATE,
            maxChunkSec: Int = 25,
            minSearchSec: Int = 20,
        ): List<FloatArray> {
            val maxSamples = maxChunkSec * sampleRate
            if (samples.size <= maxSamples) return listOf(samples)

            val result = mutableListOf<FloatArray>()
            val windowSize = (sampleRate / 10).coerceAtLeast(160) // 100 ms
            var start = 0
            while (start < samples.size) {
                val remaining = samples.size - start
                if (remaining <= maxSamples) {
                    result.add(samples.copyOfRange(start, samples.size))
                    break
                }
                val searchFrom = start + minSearchSec * sampleRate
                val searchTo = (start + maxSamples).coerceAtMost(samples.size - windowSize)
                var bestSplit = start + maxSamples
                var bestEnergy = Float.MAX_VALUE
                var pos = searchFrom
                while (pos < searchTo) {
                    var energy = 0f
                    for (i in pos until (pos + windowSize)) {
                        val v = samples[i]
                        energy += v * v
                    }
                    if (energy < bestEnergy) {
                        bestEnergy = energy
                        bestSplit = pos + windowSize / 2
                    }
                    pos += windowSize
                }
                result.add(samples.copyOfRange(start, bestSplit))
                start = bestSplit
            }
            return result
        }
    }
}
