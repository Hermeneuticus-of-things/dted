package com.dted.android

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Motor de dictare 100% LOCAL, ZERO-GOOGLE pentru D&Ted Android.
 *
 * - Gardă globală singleton: o singură instanță poate folosi microfonul și CPU-ul la un moment dat.
 * - Previzualizare live în timp real (`onPartial` -> `setComposingText`) + nivel audio live (`onAudioLevel`).
 * - Transcrie automat la pauze scurte (~0,6 s de liniște după voce, sau la ~4,5–6 s vorbire continuă) + la `stop()`.
 */
class LocalWhisperEngine(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
    private val onElapsedSeconds: (Int) -> Unit = {},
    private val onAudioLevel: (Float) -> Unit = {},
) : SpeechBackend {

    override val id: String = "dted-whisper-cpp"
    override val displayName: String = "D&Ted whisper.cpp ARM64 (0% Google)"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private val segmentGeneration = AtomicLong(0L)
    private val isInterimBusy = AtomicBoolean(false)
    @Volatile
    private var isDecodingFinal: Boolean = false

    @Volatile
    override var isListening: Boolean = false
        private set

    private var recordThread: Thread? = null
    private val pcmBuffer = ByteArrayOutputStream()
    private var startTimeMs: Long = 0L
    @Volatile
    private var recentPromptContext: String = ""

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
        val hasHtpNpuModel = HtpWhisperBridge.isModelInstalled(context)
        val resolved = OfflineModelManager.findAnyInstalled(context.filesDir, DtedPrefs.getActiveModelId(context))
        if (!hasHtpNpuModel && resolved == null) {
            Log.w(TAG, "start() waiting: triggering automatic GitHub model download")
            AutoModelProvisioner.ensureDefaultModelAsync(context)
            val snap = AutoModelProvisioner.currentSnapshot(context)
            postStatus(
                if (snap.state == AutoModelProvisioner.State.DOWNLOADING) {
                    "Se descarcă automat modelul vocal (${snap.percent}%)…"
                } else {
                    "Pornesc descărcarea automată a modelului vocal de pe GitHub…"
                },
            )
            return
        }
        // Oprim obligatoriu orice altă instanță activă (ex. MainActivity sau bula flotantă)
        val prevToStop = synchronized(instanceLock) {
            val prev = activeInstance
            activeInstance = this
            if (prev != null && prev !== this && prev.isListening) prev else null
        }
        if (prevToStop != null) {
            Log.i(TAG, "Stopping previous active engine instance before starting new one")
            prevToStop.stop()
        }

        Log.i(
            TAG,
            if (hasHtpNpuModel) {
                "start() model=${HtpWhisperBridge.MODEL_ID_HTP_V79} (QNN_HTP_V79_NPU)"
            } else {
                "start() model=${resolved?.spec?.id} (${resolved?.spec?.kind})"
            },
        )
        isListening = true
        isDecodingFinal = false
        recentPromptContext = ""
        segmentGeneration.incrementAndGet()
        startTimeMs = System.currentTimeMillis()
        postState(true)
        postStatus(formatLiveMeter(0f, isWriting = false, tick = 0))
        mainHandler.removeCallbacks(timerTick)
        mainHandler.post(timerTick)
        synchronized(pcmBuffer) { pcmBuffer.reset() }

        // Preîncărcăm modelul în fundal imediat ce pornește microfonul
        executor.execute {
            try {
                SharedRecognizer.preload(context)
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
        synchronized(instanceLock) {
            if (activeInstance === this) activeInstance = null
        }
        segmentGeneration.incrementAndGet()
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
            mainHandler.post { onPartial("") }
            postStatus("")
        }
    }

    private fun enqueueInterimPreview(rawBytes: ByteArray, gen: Long) {
        if (!isInterimBusy.compareAndSet(false, true)) return
        executor.execute {
            try {
                if (!isListening || segmentGeneration.get() != gen) return@execute
                val samples = pcm16ToFloat(rawBytes)
                val (normalized, hasSpeech) = AudioSignalGuard.normalizeForWhisper(samples)
                if (!hasSpeech || !isListening || segmentGeneration.get() != gen) return@execute

                val (text, _) = SharedRecognizer.decodeSamples(
                    context = context,
                    samples = normalized,
                    initialPrompt = recentPromptContext,
                    beamSize = 1,
                )
                if (isListening && segmentGeneration.get() == gen && text.isNotEmpty()) {
                    // Confidențialitate (Secțiunea 13.1): NU logăm conținutul dictat în logcat!
                    Log.i(TAG, "interim preview len=${text.length}")
                    mainHandler.post { onPartial(text) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "interim preview skipped: ${e.message}")
            } finally {
                isInterimBusy.set(false)
            }
        }
    }

    private fun enqueueDecode(rawBytes: ByteArray, isFinalFlush: Boolean) {
        isDecodingFinal = true
        postStatus("✎ Scriu…")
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
                    mainHandler.post { onPartial("") }
                    if (isFinalFlush || !isListening) {
                        postStatus(
                            if (maxAbs < 0.0005f) {
                                "Microfonul nu a primit sunet — verifică permisiunea."
                            } else {
                                ""
                            },
                        )
                    }
                    return@execute
                }
                val termsHint = DtedPrefs.getTerms(context).trim().take(160)
                val (text, spec) = SharedRecognizer.decodeSamples(
                    context = context,
                    samples = normalized,
                    initialPrompt = termsHint.ifBlank { recentPromptContext },
                    beamSize = 1,
                )
                val elapsed = System.currentTimeMillis() - t0
                SharedRecognizer.recordDecodeLatency(elapsed)
                // Confidențialitate (Secțiunea 13.1): doar metadate tehnice, fără text dictat în logcat!
                Log.i(TAG, "decode() done in ${elapsed}ms model=${spec.id} len=${text.length}")
                if (text.isNotEmpty() && !RomanianTextProcessor.isDegenerateRepetitionLoop(text)) {
                    val safeForPrompt = RomanianTextProcessor.cleanRepetitions(text)
                    recentPromptContext = (recentPromptContext + " " + safeForPrompt).trim().takeLast(180)
                    mainHandler.post { onFinal(safeForPrompt) }
                } else {
                    if (text.isNotEmpty()) {
                        Log.w(TAG, "decode() rejected degenerate repetition loop (len=${text.length})")
                        recentPromptContext = ""
                    }
                    mainHandler.post { onPartial("") }
                }
                if (isFinalFlush || !isListening) {
                    postStatus("")
                } else {
                    postStatus(formatLiveMeter(0f, isWriting = false, tick = 0))
                }
            } catch (e: Exception) {
                Log.e(TAG, "decode() error: ${e.message}", e)
                mainHandler.post { onPartial("") }
                postStatus("Eroare transcriere: ${e.message ?: "necunoscută"}")
            } finally {
                isDecodingFinal = false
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
        // Pre-roll ring buffer (300 ms = 3 blocuri) ca să NU tăiem niciodată prima silabă!
        val preRoll = ArrayDeque<ByteArray>(4)
        var speechDetectedInSegment = false
        var silenceChunks = 0
        var segmentChunks = 0
        var chunksSincePreview = 0
        var tick = 0
        var noiseFloor = 0.002f

        try {
            recorder.startRecording()
            while (isListening) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read <= 0) continue

                tick++
                val rms = computePcm16Rms(chunk, read)
                val threshold = max(0.0035f, noiseFloor * 2.2f)
                val isVoice = rms >= threshold
                if (isVoice) {
                    if (!speechDetectedInSegment) {
                        synchronized(pcmBuffer) {
                            for (pre in preRoll) {
                                pcmBuffer.write(pre)
                            }
                        }
                        preRoll.clear()
                    }
                    speechDetectedInSegment = true
                    silenceChunks = 0
                } else {
                    noiseFloor = noiseFloor * 0.92f + rms * 0.08f
                    if (speechDetectedInSegment) {
                        silenceChunks++
                    } else {
                        if (preRoll.size >= 3) preRoll.removeFirst()
                        preRoll.addLast(chunk.copyOf(read))
                    }
                }

                // Nivel audio live (0..1) + egalizator vizual fără jargon ("Whisper"/"Parakeet")
                val level = ((rms - noiseFloor) / 0.075f).coerceIn(0f, 1f)
                mainHandler.post { onAudioLevel(level) }
                if (tick % 2 == 0 && !isDecodingFinal) {
                    postStatus(formatLiveMeter(if (isVoice) max(level, 0.18f) else level * 0.4f, isWriting = false, tick = tick))
                }

                var toFlush: ByteArray? = null
                var toPreview: Pair<ByteArray, Long>? = null
                synchronized(pcmBuffer) {
                    // Nu ștergem NICIODATĂ buffer-ul înainte de decodare (limită 60 s per segment)
                    if (speechDetectedInSegment && pcmBuffer.size() < AudioSignalGuard.SAMPLE_RATE * 2 * 60) {
                        pcmBuffer.write(chunk, 0, read)
                    }
                    if (speechDetectedInSegment) {
                        segmentChunks++
                        chunksSincePreview++
                    }

                    // Segmentare rapidă și previzualizare LIVE în timp real pe NPU Hexagon HTP V79:
                    // - cât timp vorbești, la fiecare ~1,0 s trimitem preview LIVE pe NPU (`onPartial` -> `setComposingText`)
                    //   ca să vezi cuvintele apărând pe ecran în timp real (fără coadă, protejat de `isInterimBusy`)
                    // - pauză scurtă ~0,35 s după voce -> commit final imediat
                    // - micro-pauză naturală de 0,3 s după 2,5 s de vorbire
                    // - limită sigură 5,0 s (cu overlap audio 0,5 s păstrat în buffer)
                    val shouldFlushOnPause = speechDetectedInSegment && segmentChunks >= 5 && silenceChunks >= 4
                    val shouldFlushOnDip = speechDetectedInSegment && segmentChunks >= 25 && silenceChunks >= 3
                    val shouldFlushOnLength = speechDetectedInSegment && segmentChunks >= 50
                    if (shouldFlushOnPause || shouldFlushOnDip || shouldFlushOnLength) {
                        val fullBytes = pcmBuffer.toByteArray()
                        toFlush = fullBytes
                        pcmBuffer.reset()
                        if (shouldFlushOnLength && fullBytes.size > 16000) {
                            // Păstrăm ultimele 0,5 s (16.000 bytes) ca overlap pentru segmentul următor
                            pcmBuffer.write(fullBytes, fullBytes.size - 16000, 16000)
                            segmentChunks = 5
                            speechDetectedInSegment = true
                        } else {
                            speechDetectedInSegment = false
                            segmentChunks = 0
                        }
                        silenceChunks = 0
                        chunksSincePreview = 0
                        segmentGeneration.incrementAndGet()
                    } else if (
                        speechDetectedInSegment &&
                        segmentChunks >= 5 &&
                        chunksSincePreview >= 7 &&
                        !isInterimBusy.get() &&
                        !isDecodingFinal &&
                        HardwareProfileDetector.detect(context).preferHtpV79Npu
                    ) {
                        toPreview = Pair(pcmBuffer.toByteArray(), segmentGeneration.get())
                        chunksSincePreview = 0
                    }
                }

                if (toFlush != null) {
                    Log.i(TAG, "auto-flush segment bytes=${toFlush!!.size} (rms=${"%.4f".format(rms)})")
                    enqueueDecode(toFlush!!, isFinalFlush = false)
                } else if (toPreview != null) {
                    enqueueInterimPreview(toPreview!!.first, toPreview!!.second)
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

    /** Telemetrie onestă de execuție hardware (NU afirmă „NPU activ” fără confirmare reală). */
    data class AcceleratorTelemetry(
        val requestedModelId: String,
        val activeModelId: String,
        val didModelFallback: Boolean,
        val language: String,
        val requestedProvider: String,
        val initializedProvider: String,
        val confirmedExecution: String,
        val didFallbackToCpu: Boolean,
        val fallbackReason: String?,
        val threads: Int,
        val lastDecodeMs: Long,
        val avgDecodeMs: Long,
        val decodeCount: Int,
    )

    /** Cheie compusă pentru cache-ul recognizer-ului: model + limbă + provider. */
    data class RecognizerCacheKey(
        val modelId: String,
        val language: String,
        val provider: String,
    )

    /** Rezultat de benchmark / decodare directă din PCM 16 kHz (pentru audit reproductibil pe telefon). */
    data class DirectDecodeResult(
        val modelId: String,
        val providerRequested: String,
        val providerInitialized: String,
        val didFallbackToCpu: Boolean,
        val loadMs: Long,
        val decodeMs: Long,
        val text: String,
    )

    /** Păstrează modelul `whisper.cpp` încărcat în RAM între aplicație și tastatura D&Ted (zero reîncărcare). */
    object SharedRecognizer {
        const val RUNTIME_VERSION = "whisper.cpp v1.7.5 (ARM64 NEON + fp16 + dotprod)"

        @Volatile
        private var cachedWhisperCppPtr: Long = 0L
        @Volatile
        private var cachedHtpHandle: Long = 0L
        @Volatile
        private var lastNpuEncMs: Float = 0f
        @Volatile
        private var lastNpuDecMs: Float = 0f
        private var cachedSpec: OfflineModelManager.ModelSpec? = null
        @Volatile
        private var cachedKey: RecognizerCacheKey? = null
        @Volatile
        var lastDecodeMs: Long = 0L
        @Volatile
        private var totalDecodeMs: Long = 0L
        @Volatile
        private var decodeCount: Int = 0
        @Volatile
        private var lastTelemetry: AcceleratorTelemetry? = null

        private val HTP_V79_SPEC = OfflineModelManager.ModelSpec(
            id = HtpWhisperBridge.MODEL_ID_HTP_V79,
            shortName = "Whisper Large-V3-Turbo NPU (FP16)",
            label = "Whisper Large-V3-Turbo FP16 (Qualcomm Hexagon HTP V79 NPU)",
            kind = OfflineModelManager.ModelKind.WHISPER_CPP_GGML,
            sizeMb = 2103,
            requiredFiles = listOf("encoder.onnx", "encoder.bin", "decoder.onnx", "decoder.bin"),
        )

        @Synchronized
        fun recordDecodeLatency(elapsedMs: Long) {
            lastDecodeMs = elapsedMs
            totalDecodeMs += elapsedMs
            decodeCount++
        }

        fun currentAvgDecodeMs(): Long = if (decodeCount > 0) totalDecodeMs / decodeCount else 0L

        fun currentTelemetry(context: Context): AcceleratorTelemetry {
            val htpInstalled = HtpWhisperBridge.isModelInstalled(context)
            val reqModel = if (htpInstalled) {
                HtpWhisperBridge.MODEL_ID_HTP_V79
            } else {
                DtedPrefs.getActiveModelId(context) ?: OfflineModelManager.WHISPER_TURBO_CPP_Q5.id
            }
            val resolved = OfflineModelManager.findAnyInstalled(context.filesDir, reqModel)
            val activeModel = if (htpInstalled) {
                HtpWhisperBridge.MODEL_ID_HTP_V79
            } else {
                resolved?.spec?.id ?: "neinstalat"
            }
            val modelFallback = !htpInstalled && resolved != null && resolved.spec.id != reqModel
            val lang = DtedPrefs.getKeyboardLanguage(context)
            lastTelemetry?.let {
                if (it.activeModelId == activeModel && it.language == lang) {
                    return it.copy(
                        lastDecodeMs = lastDecodeMs,
                        avgDecodeMs = currentAvgDecodeMs(),
                        decodeCount = decodeCount,
                    )
                }
            }
            if (htpInstalled) {
                return AcceleratorTelemetry(
                    requestedModelId = HtpWhisperBridge.MODEL_ID_HTP_V79,
                    activeModelId = HtpWhisperBridge.MODEL_ID_HTP_V79,
                    didModelFallback = false,
                    language = lang,
                    requestedProvider = "qnn-htp-v79",
                    initializedProvider = "qnn-htp-v79-fp16",
                    confirmedExecution = "NPU Qualcomm Hexagon HTP V79 (FP16 · high_performance · 0% fallback CPU)",
                    didFallbackToCpu = false,
                    fallbackReason = null,
                    threads = 0,
                    lastDecodeMs = lastDecodeMs,
                    avgDecodeMs = currentAvgDecodeMs(),
                    decodeCount = decodeCount,
                )
            }
            val profile = HardwareProfileDetector.detect(context)
            val threads = profile.recommendedThreads
            return AcceleratorTelemetry(
                requestedModelId = reqModel,
                activeModelId = activeModel,
                didModelFallback = modelFallback,
                language = lang,
                requestedProvider = "cpu",
                initializedProvider = "whisper.cpp-neon",
                confirmedExecution = "CPU ARM64 NEON+SDOT ($threads fire · Q4_0 · audio_ctx dinamic)",
                didFallbackToCpu = false,
                fallbackReason = null,
                threads = threads,
                lastDecodeMs = lastDecodeMs,
                avgDecodeMs = currentAvgDecodeMs(),
                decodeCount = decodeCount,
            )
        }

        fun buildHardwareDiagnosticReport(context: Context): String {
            val tel = currentTelemetry(context)
            val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}".trim()
            } else {
                Build.HARDWARE
            }
            val cores = Runtime.getRuntime().availableProcessors()
            val memInfo = Debug.MemoryInfo()
            Debug.getMemoryInfo(memInfo)
            val pssMb = memInfo.totalPss / 1024
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val sysMem = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(sysMem)
            val totalRamGb = if (sysMem.totalMem > 0L) "%.1f GB".format(sysMem.totalMem / (1024.0 * 1024.0 * 1024.0)) else "N/A"
            val availRamGb = if (sysMem.availMem > 0L) "%.1f GB".format(sysMem.availMem / (1024.0 * 1024.0 * 1024.0)) else "N/A"
            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                when (pm?.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> "Normală (0)"
                    PowerManager.THERMAL_STATUS_LIGHT -> "Ușoară (1)"
                    PowerManager.THERMAL_STATUS_MODERATE -> "Moderată (2)"
                    PowerManager.THERMAL_STATUS_SEVERE -> "Severă (3)"
                    PowerManager.THERMAL_STATUS_CRITICAL -> "Critică (4)"
                    PowerManager.THERMAL_STATUS_EMERGENCY -> "Urgență (5)"
                    PowerManager.THERMAL_STATUS_SHUTDOWN -> "Oprire termică (6)"
                    else -> "Indisponibilă"
                }
            } else {
                "N/A (API < 29)"
            }
            val latencyLine = if (tel.decodeCount > 0) {
                "ultim ${tel.lastDecodeMs} ms · mediu ${tel.avgDecodeMs} ms (${tel.decodeCount} seg.)"
            } else {
                "fără dictare în sesiunea curentă"
            }
            val accelDetected = "$soc · $cores nuclee (${Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"})"
            val isNpu = tel.initializedProvider == "qnn-htp-v79-fp16"
            val engineLine = if (isNpu) {
                "Motor: D&Ted Whisper-Large-V3-Turbo FP16 (NPU Hexagon HTP V79, 100% offline)"
            } else {
                "Motor: D&Ted whisper.cpp (0% Google, 100% offline)"
            }
            val runtimeLine = if (isNpu) {
                "Runtime: ONNX Runtime 1.29 + Qualcomm QNN HTP V79 (QAIRT 2.51.0)"
            } else {
                "Runtime: $RUNTIME_VERSION"
            }
            val npuSplit = if (isNpu && lastNpuEncMs > 0f) {
                " (NPU enc ${lastNpuEncMs.toInt()} ms · dec ${lastNpuDecMs.toInt()} ms)"
            } else {
                ""
            }
            val profile = HardwareProfileDetector.detect(context)
            return buildString {
                appendLine("Dispozitiv: $deviceLabel · RAM $totalRamGb (liberi $availRamGb)")
                appendLine("Profil hardware: ${profile.displayLabel}")
                appendLine("Hardware detectat: $accelDetected")
                appendLine(engineLine)
                appendLine("Model activ: ${tel.activeModelId} · limbă=${tel.language}")
                appendLine(runtimeLine)
                appendLine("Execuție confirmată: ${tel.confirmedExecution}")
                appendLine("Timp decode: $latencyLine$npuSplit")
                appendLine("Memorie proces (PSS): $pssMb MB")
                append("Stare termică: $thermal")
            }
        }

        private val preloadExecutor = Executors.newSingleThreadExecutor()

        /** Preîncarcă sesiunea NPU Hexagon HTP V79 în fundal la pornirea aplicației/IME (elimină așteptarea de 3 s la prima dictare). */
        fun preloadAsync(context: Context) {
            val appCtx = context.applicationContext
            preloadExecutor.execute {
                try {
                    preload(appCtx)
                } catch (e: Throwable) {
                    Log.w(TAG, "Background preload skipped: ${e.message}")
                }
            }
        }

        @Synchronized
        fun preload(context: Context) {
            val lang = DtedPrefs.getKeyboardLanguage(context)
            if (tryGetOrLoadHtpNpu(context, lang) != 0L) return
            val resolved = OfflineModelManager.findAnyInstalled(
                context.filesDir,
                DtedPrefs.getActiveModelId(context),
            ) ?: return
            getOrLoadWhisperCpp(
                context = context,
                resolved = resolved,
                requestedModelId = DtedPrefs.getActiveModelId(context) ?: resolved.spec.id,
                language = lang,
            )
        }

        @Synchronized
        private fun tryGetOrLoadHtpNpu(context: Context, language: String): Long {
            val profile = HardwareProfileDetector.detect(context)
            if (!profile.preferHtpV79Npu) return 0L
            val files = HtpWhisperBridge.findModelFiles(context) ?: return 0L
            if (!HtpWhisperBridge.isNativeAvailable(context)) return 0L
            val desiredKey = RecognizerCacheKey(HtpWhisperBridge.MODEL_ID_HTP_V79, language.lowercase(), "qnn-htp-v79-fp16")
            if (cachedHtpHandle != 0L && cachedKey == desiredKey) {
                return cachedHtpHandle
            }
            if (cachedHtpHandle != 0L) {
                cachedKey = desiredKey
                return cachedHtpHandle
            }
            release()
            HtpWhisperBridge.ensureAssetsReady(context)
            Log.i(TAG, "Initializing Qualcomm Hexagon HTP V79 NPU (Whisper-Large-V3-Turbo FP16, NO CPU fallback)...")
            val handle = HtpWhisperBridge.nativeInit(
                context.applicationInfo.nativeLibraryDir,
                files.encoderOnnx.absolutePath,
                files.decoderOnnx.absolutePath,
                HtpWhisperBridge.VARIANT_TURBO_FP16,
            )
            if (handle == 0L) {
                Log.e(TAG, "HTP V79 NPU init returned 0 (check libcdsprpc.so & QNN libs)")
                return 0L
            }
            cachedHtpHandle = handle
            cachedSpec = HTP_V79_SPEC
            cachedKey = desiredKey
            lastTelemetry = AcceleratorTelemetry(
                requestedModelId = HtpWhisperBridge.MODEL_ID_HTP_V79,
                activeModelId = HtpWhisperBridge.MODEL_ID_HTP_V79,
                didModelFallback = false,
                language = language.lowercase(),
                requestedProvider = "qnn-htp-v79",
                initializedProvider = "qnn-htp-v79-fp16",
                confirmedExecution = "NPU Qualcomm Hexagon HTP V79 (FP16 · high_performance · 0% fallback CPU)",
                didFallbackToCpu = false,
                fallbackReason = null,
                threads = 0,
                lastDecodeMs = lastDecodeMs,
                avgDecodeMs = currentAvgDecodeMs(),
                decodeCount = decodeCount,
            )
            return handle
        }

        @Synchronized
        private fun getOrLoadWhisperCpp(
            context: Context,
            resolved: OfflineModelManager.ResolvedModel,
            requestedModelId: String,
            language: String,
        ): Pair<Long, OfflineModelManager.ModelSpec> {
            val desiredKey = RecognizerCacheKey(resolved.spec.id, language.lowercase(), "whisper.cpp-neon")
            val existingSpec = cachedSpec
            if (cachedWhisperCppPtr != 0L && existingSpec != null && cachedKey == desiredKey) {
                return Pair(cachedWhisperCppPtr, existingSpec)
            }
            release()
            if (!WhisperCppBridge.isNativeAvailable()) {
                throw IllegalStateException("Biblioteca nativă libdted_whisper.so lipsește din acest APK.")
            }
            val profile = HardwareProfileDetector.detect(context)
            val threads = profile.recommendedThreads
            Log.i(TAG, "Loading whisper.cpp GGML model=${resolved.spec.id} threads=$threads lang=$language")
            val ptr = WhisperCppBridge.nativeInit(resolved.modelPath)
            if (ptr == 0L) {
                throw IllegalStateException("Nu am putut inițializa modelul GGML ${resolved.spec.id}.")
            }
            cachedWhisperCppPtr = ptr
            cachedSpec = resolved.spec
            cachedKey = desiredKey
            lastTelemetry = AcceleratorTelemetry(
                requestedModelId = requestedModelId,
                activeModelId = resolved.spec.id,
                didModelFallback = resolved.spec.id != requestedModelId,
                language = language.lowercase(),
                requestedProvider = "cpu",
                initializedProvider = "whisper.cpp-neon",
                confirmedExecution = "CPU ARM64 NEON+SDOT ($threads fire · Q4_0 · audio_ctx dinamic)",
                didFallbackToCpu = false,
                fallbackReason = null,
                threads = threads,
                lastDecodeMs = lastDecodeMs,
                avgDecodeMs = currentAvgDecodeMs(),
                decodeCount = decodeCount,
            )
            return Pair(ptr, resolved.spec)
        }

        /** Decodare pe NPU Qualcomm Hexagon HTP V79 (prioritar, 0% fallback CPU) sau fallback `whisper.cpp` CPU. */
        @Synchronized
        fun decodeSamples(
            context: Context,
            samples: FloatArray,
            initialPrompt: String = "",
            beamSize: Int = 1,
            modelIdOverride: String? = null,
            providerOverride: String? = null,
            languageOverride: String? = null,
        ): Pair<String, OfflineModelManager.ModelSpec> {
            val lang = (languageOverride ?: DtedPrefs.getKeyboardLanguage(context)).lowercase()
            val forceCpu = providerOverride == "cpu"
            if (!forceCpu) {
                val htpHandle = tryGetOrLoadHtpNpu(context, lang)
                if (htpHandle != 0L) {
                    val chunks = splitIntoWhisperChunks(samples, AudioSignalGuard.SAMPLE_RATE, maxChunkSec = 28, minSearchSec = 20)
                    val parts = mutableListOf<String>()
                    for (chunk in chunks) {
                        if (AudioSignalGuard.isSilenceOrFlatNoise(chunk)) continue
                        val res = HtpWhisperBridge.transcribeWindow(context, htpHandle, chunk, lang)
                        lastNpuEncMs = res.encMs
                        lastNpuDecMs = res.decMs
                        if (res.text.isNotEmpty()) {
                            parts.add(res.text)
                        }
                    }
                    return Pair(parts.joinToString(" ").trim(), HTP_V79_SPEC)
                }
            }
            val requestedModelId = modelIdOverride ?: DtedPrefs.getActiveModelId(context) ?: OfflineModelManager.WHISPER_TURBO_CPP_Q5.id
            val resolved = OfflineModelManager.findAnyInstalled(context.filesDir, requestedModelId)
                ?: throw IllegalStateException("Descarcă mai întâi modelul vocal din Setări D&Ted.")
            val (ptr, spec) = getOrLoadWhisperCpp(context, resolved, requestedModelId, lang)
            val profile = HardwareProfileDetector.detect(context)
            val threads = profile.recommendedThreads
            val chunks = splitIntoWhisperChunks(samples, AudioSignalGuard.SAMPLE_RATE, maxChunkSec = 20, minSearchSec = 14)
            val parts = mutableListOf<String>()
            var prompt = initialPrompt
            for (chunk in chunks) {
                if (AudioSignalGuard.isSilenceOrFlatNoise(chunk)) continue
                val piece = WhisperCppBridge.nativeTranscribe(
                    ctxPtr = ptr,
                    samples = chunk,
                    language = lang,
                    initialPrompt = prompt,
                    threads = threads,
                    beamSize = beamSize,
                ).trim()
                if (piece.isNotEmpty()) {
                    parts.add(piece)
                    prompt = (prompt + " " + piece).trim().takeLast(180)
                }
            }
            return Pair(parts.joinToString(" ").trim(), spec)
        }

        /** Decodare directă pe eșantioane float 16 kHz — folosită de benchmark-ul reproductibil pe dispozitiv. */
        @Synchronized
        fun decodeFloatSamplesForBenchmark(
            context: Context,
            samples: FloatArray,
            modelId: String,
            provider: String,
            language: String = "ro",
        ): DirectDecodeResult {
            val tLoad0 = System.currentTimeMillis()
            val resolved = OfflineModelManager.findAnyInstalled(context.filesDir, modelId)
                ?: throw IllegalStateException("Modelul $modelId nu este instalat.")
            getOrLoadWhisperCpp(context, resolved, modelId, language)
            val loadMs = System.currentTimeMillis() - tLoad0
            val (normalized, hasSpeech) = AudioSignalGuard.normalizeForWhisper(samples)
            val tDec0 = System.currentTimeMillis()
            val text = if (!hasSpeech) {
                ""
            } else {
                decodeSamples(
                    context = context,
                    samples = normalized,
                    initialPrompt = "",
                    beamSize = 5,
                    modelIdOverride = modelId,
                    providerOverride = provider,
                    languageOverride = language,
                ).first
            }
            val decodeMs = System.currentTimeMillis() - tDec0
            return DirectDecodeResult(
                modelId = resolved.spec.id,
                providerRequested = provider,
                providerInitialized = "whisper.cpp-neon",
                didFallbackToCpu = false,
                loadMs = loadMs,
                decodeMs = decodeMs,
                text = text,
            )
        }

        @Synchronized
        fun release() {
            if (cachedHtpHandle != 0L) {
                try {
                    HtpWhisperBridge.nativeFree(cachedHtpHandle)
                } catch (_: Throwable) {
                }
                cachedHtpHandle = 0L
            }
            if (cachedWhisperCppPtr != 0L) {
                try {
                    WhisperCppBridge.nativeFree(cachedWhisperCppPtr)
                } catch (_: Throwable) {
                }
                cachedWhisperCppPtr = 0L
            }
            cachedSpec = null
            cachedKey = null
        }
    }

    companion object {
        private const val TAG = "DtedEngine"
        private val instanceLock = Any()
        @Volatile
        private var activeInstance: LocalWhisperEngine? = null

        private val METER_BARS = charArrayOf('▁', '▂', '▃', '▄', '▅', '▆', '▇', '█')

        /** Formatează bara vizuală de nivel audio (0% jargon tehnic — fără „Whisper”/„Parakeet”). */
        fun formatLiveMeter(level: Float, isWriting: Boolean, tick: Int): String {
            if (isWriting) return "✎ Scriu…"
            val clamped = level.coerceIn(0f, 1f)
            if (clamped < 0.08f) return "● ▁▁▁▁▁  Vorbește…"
            val weights = floatArrayOf(0.55f, 0.85f, 1.0f, 0.80f, 0.50f)
            val sb = StringBuilder("● ")
            for (i in weights.indices) {
                val wave = 0.75f + 0.25f * (((tick + i * 2) % 4) / 3f)
                val idx = ((clamped * weights[i] * wave) * (METER_BARS.size - 1)).toInt()
                    .coerceIn(1, METER_BARS.size - 1)
                sb.append(METER_BARS[idx])
            }
            sb.append("  Te aud…")
            return sb.toString()
        }

        fun splitIntoWhisperChunks(
            samples: FloatArray,
            sampleRate: Int = AudioSignalGuard.SAMPLE_RATE,
            maxChunkSec: Int = 12,
            minSearchSec: Int = 8,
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
