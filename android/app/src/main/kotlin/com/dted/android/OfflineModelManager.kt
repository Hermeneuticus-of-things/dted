package com.dted.android

import java.io.File
import java.security.MessageDigest

/**
 * Manager local de modele ONNX / Whisper pentru D&TED Android (Faza 2).
 * Verifică integritatea SHA-256 a fișierelor de model descărcate pe telefon
 * înainte de a le încărca în motorul local independent.
 */
object OfflineModelManager {

    data class ModelSpec(
        val id: String,
        val label: String,
        val requiredFiles: List<String>,
    )

    val WHISPER_RO_ONNX = ModelSpec(
        id = "whisper-turbo-ro-onnx",
        label = "Whisper RO local (ONNX, 100% independent)",
        requiredFiles = listOf("encoder.onnx", "decoder.onnx", "tokens.txt"),
    )

    fun modelDirectory(baseDir: File, spec: ModelSpec = WHISPER_RO_ONNX): File =
        File(File(baseDir, "models"), spec.id)

    fun isModelReady(baseDir: File, spec: ModelSpec = WHISPER_RO_ONNX): Boolean {
        val dir = modelDirectory(baseDir, spec)
        if (!dir.isDirectory) return false
        return spec.requiredFiles.all { name ->
            val f = File(dir, name)
            f.isFile && f.length() > 0L
        }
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
