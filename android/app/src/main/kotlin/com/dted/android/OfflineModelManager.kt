package com.dted.android

import java.io.File
import java.security.MessageDigest

/**
 * Manager local de modele ASR ONNX pentru D&Ted Android (100% offline, ZERO Google).
 * Suportă atât NVIDIA Parakeet TDT v3 (nemo_transducer — ultra-rapid, 25 limbi europene incl. RO),
 * cât și modelele Whisper ONNX (Turbo / Base).
 */
object OfflineModelManager {

    enum class ModelKind {
        WHISPER_CPP_GGML,
        NEMO_CTC,
        NEMO_TRANSDUCER,
        WHISPER,
    }

    data class ModelSpec(
        val id: String,
        val shortName: String,
        val label: String,
        val kind: ModelKind,
        val archiveUrl: String,
        val sizeMb: Int,
        val requiredFiles: List<String>,
        val directFiles: Map<String, String> = emptyMap(),
    )

    val EEK_WHISPER_TURBO_RO_Q5 = ModelSpec(
        id = "eek-whisper-turbo-ro-q5",
        shortName = "eek Whisper Turbo RO (Desktop)",
        label = "eek Whisper Turbo RO Q5_0 (Clasa Desktop · 5,4% WER, beam=5 · 570 MB)",
        kind = ModelKind.WHISPER_CPP_GGML,
        archiveUrl = "",
        sizeMb = 570,
        requiredFiles = listOf("ggml-eek-whisper-turbo-ro-q5_0.bin"),
        directFiles = mapOf(
            "ggml-eek-whisper-turbo-ro-q5_0.bin" to
                "https://github.com/Hermeneuticus-of-things/dted/releases/download/models-ro-ggml-v1/ggml-eek-whisper-turbo-ro-q5_0.bin",
        ),
    )

    val SPED_PARAKEET_RO = ModelSpec(
        id = "sped-parakeet-ro",
        shortName = "SpeD Parakeet RO (UPB)",
        label = "SpeD Parakeet RO 110M (UPB 2.600h română, FP32 · 453 MB)",
        kind = ModelKind.NEMO_CTC,
        archiveUrl = "",
        sizeMb = 453,
        requiredFiles = listOf("model.onnx", "model.onnx.data", "tokens.txt"),
        directFiles = mapOf(
            "model.onnx" to "https://huggingface.co/AlinClaudiu/SpeD-ParakeetRo-110M-onnx/resolve/main/model.onnx",
            "model.onnx.data" to "https://huggingface.co/AlinClaudiu/SpeD-ParakeetRo-110M-onnx/resolve/main/model.onnx.data",
            "tokens.txt" to "https://huggingface.co/AlinClaudiu/SpeD-ParakeetRo-110M-onnx/resolve/main/vocab.txt",
        ),
    )

    val WHISPER_TURBO = ModelSpec(
        id = "whisper-turbo",
        shortName = "Whisper Turbo RO",
        label = "Whisper Turbo RO (recomandat · română strictă, 563 MB)",
        kind = ModelKind.WHISPER,
        archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-turbo.tar.bz2",
        sizeMb = 563,
        requiredFiles = listOf("turbo-encoder.int8.onnx", "turbo-decoder.int8.onnx", "turbo-tokens.txt"),
    )

    val PARAKEET_TDT_V3 = ModelSpec(
        id = "parakeet-tdt-v3",
        shortName = "Parakeet v3 Multi",
        label = "Parakeet TDT v3 (multi-limbă auto-detect, 465 MB)",
        kind = ModelKind.NEMO_TRANSDUCER,
        archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
        sizeMb = 465,
        requiredFiles = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt"),
    )

    val WHISPER_BASE = ModelSpec(
        id = "whisper-base",
        shortName = "Whisper Base RO",
        label = "Whisper Base RO (română strictă, ușor, 207 MB)",
        kind = ModelKind.WHISPER,
        archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-base.tar.bz2",
        sizeMb = 207,
        requiredFiles = listOf("base-encoder.int8.onnx", "base-decoder.int8.onnx", "base-tokens.txt"),
    )

    // Alias compatibil cu testele anterioare
    val WHISPER_RO_ONNX = WHISPER_TURBO

    val ALL_MODELS: List<ModelSpec> = listOf(EEK_WHISPER_TURBO_RO_Q5, SPED_PARAKEET_RO, WHISPER_TURBO, PARAKEET_TDT_V3, WHISPER_BASE)

    data class ResolvedModel(
        val spec: ModelSpec,
        val encoderPath: String,
        val decoderPath: String,
        val joinerPath: String?,
        val tokensPath: String,
    )

    fun modelDirectory(baseDir: File, spec: ModelSpec = WHISPER_TURBO): File =
        File(File(baseDir, "models"), spec.id)

    fun isModelReady(baseDir: File, spec: ModelSpec = WHISPER_TURBO): Boolean =
        resolveModel(baseDir, spec) != null

    fun deleteModel(baseDir: File, spec: ModelSpec): Boolean =
        modelDirectory(baseDir, spec).deleteRecursively()

    /** Caută modelul preferat (dacă e instalat) sau primul model local disponibil (preferând Parakeet → Turbo → Base). */
    fun findAnyInstalled(baseDir: File, preferredId: String? = null): ResolvedModel? {
        if (!preferredId.isNullOrBlank()) {
            val prefSpec = ALL_MODELS.firstOrNull { it.id == preferredId }
            if (prefSpec != null) {
                resolveModel(baseDir, prefSpec)?.let { return it }
            }
        }
        for (spec in ALL_MODELS) {
            resolveModel(baseDir, spec)?.let { return it }
        }
        return null
    }

    fun resolveModel(baseDir: File, spec: ModelSpec): ResolvedModel? {
        val dir = modelDirectory(baseDir, spec)
        if (!dir.isDirectory) return null
        val files = dir.walkTopDown().filter { it.isFile && it.length() > 0L }.toList()
        if (spec.kind == ModelKind.WHISPER_CPP_GGML) {
            val bin = files.firstOrNull { it.name.endsWith(".bin") } ?: return null
            return ResolvedModel(
                spec = spec,
                encoderPath = bin.absolutePath,
                decoderPath = "",
                joinerPath = null,
                tokensPath = "",
            )
        }
        if (spec.kind == ModelKind.NEMO_CTC) {
            val model = files.firstOrNull { it.name.endsWith(".onnx") } ?: return null
            val tokens = files.firstOrNull { it.name.endsWith("tokens.txt") || it.name.endsWith("vocab.txt") } ?: return null
            // Dacă modelul folosește external data (model.onnx.data), verificăm să existe și el
            if ("model.onnx.data" in spec.requiredFiles && files.none { it.name == "model.onnx.data" }) {
                return null
            }
            return ResolvedModel(
                spec = spec,
                encoderPath = model.absolutePath,
                decoderPath = "",
                joinerPath = null,
                tokensPath = tokens.absolutePath,
            )
        }
        val encoder = files.firstOrNull { it.name.contains("encoder") && it.name.endsWith(".int8.onnx") }
            ?: files.firstOrNull { it.name.contains("encoder") && it.name.endsWith(".onnx") }
            ?: return null
        val decoder = files.firstOrNull { it.name.contains("decoder") && it.name.endsWith(".int8.onnx") }
            ?: files.firstOrNull { it.name.contains("decoder") && it.name.endsWith(".onnx") }
            ?: return null
        val tokens = files.firstOrNull { it.name.endsWith("tokens.txt") } ?: return null
        val joiner = if (spec.kind == ModelKind.NEMO_TRANSDUCER) {
            files.firstOrNull { it.name.contains("joiner") && it.name.endsWith(".int8.onnx") }
                ?: files.firstOrNull { it.name.contains("joiner") && it.name.endsWith(".onnx") }
                ?: return null
        } else {
            null
        }
        return ResolvedModel(
            spec = spec,
            encoderPath = encoder.absolutePath,
            decoderPath = decoder.absolutePath,
            joinerPath = joiner?.absolutePath,
            tokensPath = tokens.absolutePath,
        )
    }

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifySha256(file: File, expectedHex: String): Boolean {
        if (!file.isFile) return false
        return sha256Hex(file).equals(expectedHex.trim(), ignoreCase = true)
    }
}
