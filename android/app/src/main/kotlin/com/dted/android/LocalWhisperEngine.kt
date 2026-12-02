package com.dted.android

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Motor de dictare 100% LOCAL, ZERO-GOOGLE pentru D&Ted Android.
 *
 * - Folosește `AudioSource.MIC` (nivel real pe telefoane Qualcomm/vivo, fără atenuarea agresivă
 *   din `VOICE_RECOGNITION`) cu fallback automat.
 * - Nu aruncă NICIODATĂ audio-ul din buffer înainte de transcriere.
 * - Transcrie automat la pauze (~1,1 s de liniște după voce, sau la 12 s continuu) + la `stop()`,
 *   astfel încât textul apare DIRECT în SMS / WhatsApp / Telegram / Note pe măsură ce vorbești.
 */
class LocalWhisperEngine(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
    private val onElapsedSeconds: (Int) -> Unit = {},
) : SpeechBackend {

    override val id: String = "dted-local-onnx"
    override val displayName: String = "D&Ted Local ONNX (0% Google)"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    override var isListening: Boolean = false
        private set

    private var recordThread: Thread? = null
    private val pcmBuffer = ByteArrayOutputStream()
    private var startTimeMs: Long = 0L

    private val timerTick = object : Runnable {
        override fun run() {
            if (!isListening) return
            val sec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(0)
            onElapsedSeconds(sec)
            mainHandler.postDelayed(this, 500L)
        }
    }

    override fun start() {
        if (isListening) return
        val resolved = OfflineModelManager.findAnyInstalled(context.filesDir, DtedPrefs.getActiveModelId(context))
        if (resolved == null) {
            Log.w(TAG, "start() aborted: no local model installed")
            postStatus("Descarcă mai întâi un model local din Setări D&Ted.")
            return
        }
        Log.i(TAG, "start() model=${resolved.spec.id} (${resolved.spec.kind})")
        isListening = true
        startTimeMs = System.currentTimeMillis()
        postState(true)
        postStatus("● Ascult (${resolved.spec.shortName})…")
        mainHandler.removeCallbacks(timerTick)
        mainHandler.post(timerTick)
        synchronized(pcmBuffer) { pcmBuffer.reset() }

        // Preîncărcăm modelul în fundal imediat ce pornește microfonul
        executor.execute {
            try {
                SharedRecognizer.getOrLoad(context)
            } catch (e: Exception) {
                Log.e(TAG, "Preload failed: ${e.message}", e)
            }
        }

        recordThread = Thread({ captureLoop() }, "dted-mic-16k").apply {
            isDaemon = true
            start()
        }
    }

    override fun stop() {
        if (!isListening) return
        isListening = false
        mainHandler.removeCallbacks(timerTick)
        postState(false)
        try {
            recordThread?.join(700)
        } catch (_: InterruptedException) {
        }
        recordThread = null

        val rawBytes = synchronized(pcmBuffer) {
            val copy = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            copy
        }
        Log.i(TAG, "stop() flushing remaining rawBytes=${rawBytes.size}")
        if (rawBytes.size >= 3200) { // >= 0.1 s
            enqueueDecode(rawBytes, isFinalFlush = true)
        } else {
            postStatus("Pregătit (100% offline)")
        }
    }

    private fun enqueueDecode(rawBytes: ByteArray, isFinalFlush: Boolean) {
        postStatus("Transcriu local…")
        executor.execute {
            val t0 = System.currentTimeMillis()
            try {
                val samples = pcm16ToFloat(rawBytes)
                var maxAbs = 0f
                for (s in samples) {
                    val a = kotlin.math.abs(s)
                    if (a > maxAbs) maxAbs = a
                }
                val (normalized, hasSpeech) = AudioSignalGuard.normalizeForWhisper(samples)
                Log.i(
                    TAG,
                    "decode() samples=${samples.size} (${samples.size / 16000.0f}s) maxAbs=${"%.4f".format(maxAbs)} hasSpeech=$hasSpeech",
                )
                if (!hasSpeech) {
                    if (isFinalFlush || !isListening) {
                        postStatus(
                            if (maxAbs < 0.0005f) {
                                "Microfonul a primit liniște totală (0.000) — verifică permisiunea."
                            } else {
                                "Liniște — vorbește mai aproape de microfon."
                            },
                        )
                    }
                    return@execute
                }
                val (recognizer, spec) = SharedRecognizer.getOrLoad(context)
                val chunks = if (spec.kind == OfflineModelManager.ModelKind.WHISPER) {
                    splitIntoWhisperChunks(normalized, AudioSignalGuard.SAMPLE_RATE)
                } else {
                    splitIntoWhisperChunks(normalized, AudioSignalGuard.SAMPLE_RATE, maxChunkSec = 45, minSearchSec = 38)
                }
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
                val elapsed = System.currentTimeMillis() - t0
                Log.i(TAG, "decode() done in ${elapsed}ms model=${spec.id} text='$text'")
                if (text.isNotEmpty()) {
                    mainHandler.post { onFinal(text) }
                }
                if (isFinalFlush || !isListening) {
                    postStatus("Pregătit (${spec.shortName}, 100% offline)")
                } else {
                    postStatus("● Ascult (${spec.shortName})…")
                }
            } catch (e: Exception) {
                Log.e(TAG, "decode() error: ${e.message}", e)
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

        // MIC (inputSource=1) are nivel natural pe Qualcomm/vivo; fallback la VOICE_RECOGNITION (6)
        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                AudioSignalGuard.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
        } catch (_: Exception) {
            null
        } ?: AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            AudioSignalGuard.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2,
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            postStatus("Microfonul nu a putut fi pornit. Verifică permisiunea.")
            isListening = false
            mainHandler.removeCallbacks(timerTick)
            postState(false)
            recorder.release()
            return
        }

        // Bloc de 3200 bytes = 1600 eșantioane = 100 ms la 16 kHz mono 16-bit
        val chunk = ByteArray(3200)
        var speechDetectedInSegment = false
        var silenceChunks = 0
        var segmentChunks = 0
        var noiseFloor = 0.002f

        try {
            recorder.startRecording()
            while (isListening) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read <= 0) continue

                val rms = computePcm16Rms(chunk, read)
                val threshold = max(0.0035f, noiseFloor * 2.2f)
                val isVoice = rms >= threshold
                if (isVoice) {
                    speechDetectedInSegment = true
                    silenceChunks = 0
                } else {
                    noiseFloor = noiseFloor * 0.92f + rms * 0.08f
                    if (speechDetectedInSegment) {
                        silenceChunks++
                    }
                }

                var toFlush: ByteArray? = null
                synchronized(pcmBuffer) {
                    // Nu ștergem NICIODATĂ buffer-ul înainte de decodare (limită 60 s per segment)
                    if (pcmBuffer.size() < AudioSignalGuard.SAMPLE_RATE * 2 * 60) {
                        pcmBuffer.write(chunk, 0, read)
                    }
                    if (speechDetectedInSegment) segmentChunks++

                    // Auto-flush frază la ~1.1 s de pauză după voce (sau la 12 s de vorbire continuă)
                    val shouldFlushOnPause = speechDetectedInSegment && segmentChunks >= 5 && silenceChunks >= 11
                    val shouldFlushOnLength = speechDetectedInSegment && segmentChunks >= 120
                    if (shouldFlushOnPause || shouldFlushOnLength) {
                        toFlush = pcmBuffer.toByteArray()
                        pcmBuffer.reset()
                        speechDetectedInSegment = false
                        silenceChunks = 0
                        segmentChunks = 0
                    }
                }

                toFlush?.let { segment ->
                    Log.i(TAG, "auto-flush segment bytes=${segment.size} (rms=${"%.4f".format(rms)})")
                    enqueueDecode(segment, isFinalFlush = false)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "captureLoop error: ${e.message}", e)
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
        }
    }

    private fun computePcm16Rms(bytes: ByteArray, length: Int): Float {
        val count = length / 2
        if (count <= 0) return 0f
        val bb = ByteBuffer.wrap(bytes, 0, count * 2).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = bb.short / 32768.0
            sumSq += v * v
        }
        return sqrt(sumSq / count).toFloat()
    }

    private fun pcm16ToFloat(bytes: ByteArray): FloatArray {
        val count = bytes.size / 2
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(count) { bb.short / 32768.0f }
    }

    private fun postStatus(msg: String) = mainHandler.post { onStatus(msg) }
    private fun postState(active: Boolean) = mainHandler.post { onStateChanged(active) }

    /** Păstrează modelul încărcat în RAM între aplicație și tastatura D&Ted (zero reîncărcare). */
    object SharedRecognizer {
        @Volatile
        private var cached: OfflineRecognizer? = null
        private var cachedSpec: OfflineModelManager.ModelSpec? = null

        @Synchronized
        fun getOrLoad(context: Context): Pair<OfflineRecognizer, OfflineModelManager.ModelSpec> {
            val resolved = OfflineModelManager.findAnyInstalled(
                context.filesDir,
                DtedPrefs.getActiveModelId(context),
            ) ?: throw IllegalStateException("Niciun model local instalat.")

            val existing = cached
            val existingSpec = cachedSpec
            if (existing != null && existingSpec?.id == resolved.spec.id) {
                return Pair(existing, existingSpec)
            }
            existing?.release()

            val cpus = Runtime.getRuntime().availableProcessors()
            val threads = if (cpus >= 8) 6 else cpus.coerceIn(2, 4)
            val preferredProvider = DtedPrefs.getInferenceProvider(context)
            Log.i(TAG, "Loading recognizer model=${resolved.spec.id} kind=${resolved.spec.kind} threads=$threads provider=$preferredProvider")

            fun buildRecognizer(provider: String): OfflineRecognizer {
                val modelConfig = when (resolved.spec.kind) {
                    OfflineModelManager.ModelKind.NEMO_TRANSDUCER -> OfflineModelConfig(
                        transducer = OfflineTransducerModelConfig(
                            encoder = resolved.encoderPath,
                            decoder = resolved.decoderPath,
                            joiner = resolved.joinerPath.orEmpty(),
                        ),
                        tokens = resolved.tokensPath,
                        modelType = "nemo_transducer",
                        numThreads = threads,
                        provider = provider,
                    )
                    OfflineModelManager.ModelKind.WHISPER -> OfflineModelConfig(
                        whisper = OfflineWhisperModelConfig(
                            encoder = resolved.encoderPath,
                            decoder = resolved.decoderPath,
                            language = DtedPrefs.getKeyboardLanguage(context),
                            task = "transcribe",
                        ),
                        tokens = resolved.tokensPath,
                        numThreads = threads,
                        provider = provider,
                    )
                }
                return OfflineRecognizer(null, OfflineRecognizerConfig(modelConfig = modelConfig))
            }

            val created = try {
                buildRecognizer(preferredProvider)
            } catch (e: Exception) {
                if (preferredProvider != "cpu") {
                    Log.w(TAG, "Provider $preferredProvider failed (${e.message}), falling back to CPU")
                    buildRecognizer("cpu")
                } else {
                    throw e
                }
            }
            cached = created
            cachedSpec = resolved.spec
            return Pair(created, resolved.spec)
        }

        @Synchronized
        fun release() {
            cached?.release()
            cached = null
            cachedSpec = null
        }
    }

    companion object {
        private const val TAG = "DtedEngine"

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
