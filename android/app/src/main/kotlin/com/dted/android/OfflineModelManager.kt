package com.dted.android

import java.io.File
import java.security.MessageDigest

/**
 * Manager local pentru motorul unic D&Ted Android: `whisper.cpp` (ARM64 NEON + fp16 + dotprod,
 * `beam_size=5`, context continuu `initial_prompt`), 100% offline și 0% Google.
 */
object OfflineModelManager {

    enum class ModelKind {
        WHISPER_CPP_GGML,
    }

    data class ModelSpec(
        val id: String,
        val shortName: String,
        val label: String,
        val kind: ModelKind,
        val sizeMb: Int,
        val requiredFiles: List<String>,
        val directFiles: Map<String, String> = emptyMap(),
    )

    val WHISPER_TURBO_CPP_Q5 = ModelSpec(
        id = "whisper-turbo-ro-q4",
        shortName = "Whisper Turbo RO Q4 (rapid)",
        label = "Whisper Turbo RO Q4_0 (fine-tuned RO · ARM64 SDOT · 474 MB)",
        kind = ModelKind.WHISPER_CPP_GGML,
        sizeMb = 474,
        requiredFiles = listOf("ggml-whisper-turbo-ro-q4_0.bin"),
        directFiles = mapOf(
            "ggml-whisper-turbo-ro-q4_0.bin" to
                "https://github.com/Hermeneuticus-of-things/dted/releases/download/models-ro-ggml-v2/ggml-whisper-turbo-ro-q4_0.bin",
        ),
    )

    // Aliasuri compatibile cu testele și preferințele existente
    val WHISPER_TURBO = WHISPER_TURBO_CPP_Q5
    val WHISPER_RO_ONNX = WHISPER_TURBO_CPP_Q5

    val ALL_MODELS: List<ModelSpec> = listOf(WHISPER_TURBO_CPP_Q5)

    private val LEGACY_MODEL_DIRS = listOf(
        "whisper-turbo", "whisper-turbo-cpp-q5", "whisper-turbo-ro-q5",
        "parakeet-tdt-v3", "whisper-base", "sped-parakeet-ro", "buzzasr-romanian-q5",
    )

    data class ResolvedModel(
        val spec: ModelSpec,
        val modelPath: String,
    )

    fun modelDirectory(baseDir: File, spec: ModelSpec = WHISPER_TURBO_CPP_Q5): File =
        File(File(baseDir, "models"), spec.id)

    fun isModelReady(baseDir: File, spec: ModelSpec = WHISPER_TURBO_CPP_Q5): Boolean =
        resolveModel(baseDir, spec) != null

    fun deleteModel(baseDir: File, spec: ModelSpec): Boolean =
        modelDirectory(baseDir, spec).deleteRecursively()

    /** Curăță automat modelele vechi eliminate (ONNX / Parakeet / Whisper Base) ca să elibereze spațiul pe telefon. */
    fun cleanupLegacyModels(baseDir: File) {
        val modelsRoot = File(baseDir, "models")
        if (!modelsRoot.isDirectory) return
        for (legacy in LEGACY_MODEL_DIRS) {
            val dir = File(modelsRoot, legacy)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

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
        val bin = dir.walkTopDown()
            .filter { it.isFile && it.length() > 0L && it.name.endsWith(".bin", ignoreCase = true) }
            .firstOrNull() ?: return null
        return ResolvedModel(spec = spec, modelPath = bin.absolutePath)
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
