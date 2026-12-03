package com.dted.android

import android.content.Context
import android.system.Os
import android.util.Log
import java.io.File

/**
 * Bridge JNI pentru rularea Whisper-Large-V3-Turbo (FP16) EXCLUSIV pe NPU-ul Qualcomm Hexagon HTP V79
 * prin ONNX Runtime QNN Execution Provider (`session.disable_cpu_ep_fallback = 1`, `high_performance`).
 */
object HtpWhisperBridge {
    private const val TAG = "DtedHtpBridge"

    const val VARIANT_SMALL_W8A16 = 0
    const val VARIANT_TURBO_FP16 = 1

    const val MODEL_ID_HTP_V79 = "whisper-turbo-htp-v79"
    const val QAIHUB_TURBO_V79_ZIP_URL =
        "https://qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/whisper_large_v3_turbo/releases/v0.68.0/whisper_large_v3_turbo-precompiled_qnn_onnx-float-qualcomm_snapdragon_8_elite_for_galaxy.zip"

    private val STOCK_SILENCE_HALLUCINATIONS = listOf(
        "să vă mulțumim pentru vizionare",
        "vă mulțumesc pentru vizionare",
        "mulțumesc pentru vizionare",
        "mulțumim pentru vizionare",
        "subtitrări realizate",
        "thank you for watching",
        "thanks for watching",
    )

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var loadAttempted: Boolean = false

    @Volatile
    private var melInitialized: Boolean = false

    @Volatile
    private var cachedVocab: HtpWhisperVocab? = null

    data class HtpModelFiles(
        val encoderOnnx: File,
        val decoderOnnx: File,
    )

    data class HtpDecodeResult(
        val text: String,
        val avgProb: Float,
        val noSpeechProb: Float,
        val encMs: Float,
        val decMs: Float,
    )

    @Synchronized
    fun isNativeAvailable(context: Context): Boolean {
        if (loadAttempted) return loaded
        loadAttempted = true
        loaded = try {
            val nativeDir = context.applicationInfo.nativeLibraryDir
            Os.setenv(
                "ADSP_LIBRARY_PATH",
                "$nativeDir;/odm/lib/rfsa/adsp;/vendor/lib/rfsa/adsp;/vendor/dsp/cdsp;/dsp",
                true,
            )
            System.loadLibrary("dted_htp_whisper")
            Log.i(TAG, "libdted_htp_whisper.so loaded (ADSP_LIBRARY_PATH=$nativeDir)")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "libdted_htp_whisper.so unavailable: ${t.message}")
            false
        }
        return loaded
    }

    /**
     * Caută modelul precompilat QNN HTP V79 în directorul intern (`filesDir/models/whisper-turbo-htp-v79`)
     * sau în directorul extern propriu al aplicației (`getExternalFilesDir(null)/models/whisper-turbo-htp-v79`).
     */
    fun findModelFiles(context: Context): HtpModelFiles? {
        val candidates = listOfNotNull(
            File(File(context.filesDir, "models"), MODEL_ID_HTP_V79),
            context.getExternalFilesDir(null)?.let { File(File(it, "models"), MODEL_ID_HTP_V79) },
            context.getExternalFilesDir(null)?.let { File(it, MODEL_ID_HTP_V79) },
        )
        for (root in candidates) {
            if (!root.isDirectory) continue
            val enc = root.walkTopDown().firstOrNull {
                it.isFile && it.name == "encoder.onnx" && File(it.parentFile, "encoder.bin").let { b -> b.isFile && b.length() > 100_000_000L }
            }
            val dec = root.walkTopDown().firstOrNull {
                it.isFile && it.name == "decoder.onnx" && File(it.parentFile, "decoder.bin").let { b -> b.isFile && b.length() > 50_000_000L }
            }
            if (enc != null && dec != null) {
                return HtpModelFiles(encoderOnnx = enc, decoderOnnx = dec)
            }
        }
        return null
    }

    fun isModelInstalled(context: Context): Boolean = findModelFiles(context) != null

    @Synchronized
    fun ensureAssetsReady(context: Context): HtpWhisperVocab {
        val dir = File(context.filesDir, "htp_assets").apply { mkdirs() }
        val melFile = File(dir, "mel_filters_128.bin")
        val vocabFile = File(dir, "whisper_vocab_v3.json")
        if (!melFile.isFile || melFile.length() < 100_000L) {
            context.assets.open("mel_filters_128.bin").use { input ->
                melFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        if (!vocabFile.isFile || vocabFile.length() < 100_000L) {
            context.assets.open("whisper_vocab_v3.json").use { input ->
                vocabFile.outputStream().use { output -> input.copyTo(output) }
            }
        }
        if (!melInitialized) {
            check(nativeMelInit(melFile.absolutePath, 128)) { "Nu am putut inițializa mel_filters_128.bin" }
            melInitialized = true
        }
        return cachedVocab ?: HtpWhisperVocab(vocabFile).also { cachedVocab = it }
    }

    fun promptForLanguage(language: String): IntArray {
        val langToken = when (language.lowercase()) {
            "en" -> 50259
            "fr" -> 50265
            else -> 50284 // <|ro|>
        }
        // Whisper v3 vocab: <|startoftranscript|>, <|lang|>, <|transcribe|>, <|notimestamps|>
        return intArrayOf(50258, langToken, 50360, 50364)
    }

    fun isStockSilenceHallucination(text: String): Boolean {
        val norm = text.trim().lowercase().trimEnd('.', '!', '?', ',', ' ')
        if (norm.isEmpty()) return true
        return STOCK_SILENCE_HALLUCINATIONS.any { norm == it || norm.startsWith(it) }
    }

    fun transcribeWindow(
        context: Context,
        handle: Long,
        pcm16k: FloatArray,
        language: String,
    ): HtpDecodeResult {
        val vocab = ensureAssetsReady(context)
        val mel = nativeMel(pcm16k, true)
            ?: throw IllegalStateException("Calculul Mel spectrogram a eșuat.")
        val metrics = FloatArray(5)
        val tokens = nativeTranscribe(handle, mel, promptForLanguage(language), metrics)
            ?: throw IllegalStateException("Inferența NPU Hexagon HTP V79 a eșuat.")
        val avgProb = metrics[0]
        val noSpeechProb = metrics[1]
        val encMs = metrics[2]
        val decMs = metrics[3]
        val roProb = metrics[4]
        if (noSpeechProb >= 0.65f) {
            return HtpDecodeResult("", avgProb, noSpeechProb, encMs, decMs)
        }
        // Respinge click-urile/zgomotele ambientale scurte fără voce românească reală
        if (language.equals("ro", ignoreCase = true) && roProb < 0.03f && avgProb < 0.58f) {
            return HtpDecodeResult("", avgProb, noSpeechProb, encMs, decMs)
        }
        val raw = vocab.decode(tokens).trim()
        val clean = if (isStockSilenceHallucination(raw)) "" else raw
        return HtpDecodeResult(clean, avgProb, noSpeechProb, encMs, decMs)
    }

    external fun nativeMelInit(filtersPath: String, nMel: Int): Boolean
    external fun nativeMel(pcm: FloatArray, fp16Out: Boolean): ShortArray?
    external fun nativeInit(libDir: String, encPath: String, decPath: String, variant: Int): Long
    external fun nativeTranscribe(handle: Long, mel: ShortArray, prompt: IntArray, metrics: FloatArray): IntArray?
    external fun nativeFree(handle: Long)
}
