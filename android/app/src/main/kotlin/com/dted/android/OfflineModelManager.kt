package com.dted.android

import java.io.File
import java.security.MessageDigest

/**
 * Manager local de modele Whisper ONNX pentru D&TED Android (100% offline, ZERO Google).
 */
object OfflineModelManager {

    data class ModelSpec(
        val id: String,
        val label: String,
        val archiveUrl: String,
        val sizeMb: Int,
        val requiredFiles: List<String>,
    )

    val WHISPER_TURBO = ModelSpec(
        id = "whisper-turbo",
        label = "Whisper Turbo RO (recomandat, 563 MB)",
        archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-turbo.tar.bz2",
        sizeMb = 563,
        requiredFiles = listOf("turbo-encoder.int8.onnx", "turbo-decoder.int8.onnx", "turbo-tokens.txt"),
    )

    val WHISPER_BASE = ModelSpec(
        id = "whisper-base",
        label = "Whisper Base RO (ușor și rapid, 207 MB)",
        archiveUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-base.tar.bz2",
        sizeMb = 207,
        requiredFiles = listOf("base-encoder.int8.onnx", "base-decoder.int8.onnx", "base-tokens.txt"),
    )

    // Alias compatibil cu testele anterioare
    val WHISPER_RO_ONNX = WHISPER_TURBO

    val ALL_MODELS: List<ModelSpec> = listOf(WHISPER_TURBO, WHISPER_BASE)

    data class ResolvedModel(
        val spec: ModelSpec,
        val encoderPath: String,
        val decoderPath: String,
        val tokensPath: String,
    )

    fun modelDirectory(baseDir: File, spec: ModelSpec = WHISPER_TURBO): File =
        File(File(baseDir, "models"), spec.id)

    fun isModelReady(baseDir: File, spec: ModelSpec = WHISPER_TURBO): Boolean =
        resolveModel(baseDir, spec) != null

    /** Caută modelul cerut (sau orice model local instalat, preferând Turbo). */
    fun findAnyInstalled(baseDir: File): ResolvedModel? {
        for (spec in ALL_MODELS) {
            resolveModel(baseDir, spec)?.let { return it }
        }
        return null
    }

    fun resolveModel(baseDir: File, spec: ModelSpec): ResolvedModel? {
        val dir = modelDirectory(baseDir, spec)
        if (!dir.isDirectory) return null
        val files = dir.walkTopDown().filter { it.isFile && it.length() > 0L }.toList()
        val encoder = files.firstOrNull { it.name.contains("encoder") && it.name.endsWith(".int8.onnx") }
            ?: files.firstOrNull { it.name.contains("encoder") && it.name.endsWith(".onnx") }
            ?: return null
        val decoder = files.firstOrNull { it.name.contains("decoder") && it.name.endsWith(".int8.onnx") }
            ?: files.firstOrNull { it.name.contains("decoder") && it.name.endsWith(".onnx") }
            ?: return null
        val tokens = files.firstOrNull { it.name.endsWith("tokens.txt") } ?: return null
        return ResolvedModel(
            spec = spec,
            encoderPath = encoder.absolutePath,
            decoderPath = decoder.absolutePath,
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
