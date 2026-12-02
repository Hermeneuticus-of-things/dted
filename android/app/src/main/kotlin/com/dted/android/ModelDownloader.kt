package com.dted.android

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarcă o singură dată modelul Whisper ONNX oficial (k2-fsa/sherpa-onnx)
 * direct pe telefon și extrage doar fișierele int8 necesare (encoder, decoder, tokens).
 * După descărcare, D&Ted funcționează 100% offline, fără internet și fără Google.
 */
object ModelDownloader {

    fun downloadAndExtract(
        baseDir: File,
        spec: OfflineModelManager.ModelSpec,
        onProgress: (percent: Int, message: String) -> Unit,
    ): OfflineModelManager.ResolvedModel {
        val targetDir = OfflineModelManager.modelDirectory(baseDir, spec)
        targetDir.mkdirs()
        val tmpArchive = File(baseDir, "${spec.id}.tar.bz2.tmp")

        try {
            onProgress(0, "Conectare la GitHub pentru ${spec.label}…")
            val conn = (URL(spec.archiveUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 60_000
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Eroare descărcare HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmpArchive).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        downloaded += n
                        if (total > 0) {
                            val pct = ((downloaded * 80) / total).toInt().coerceIn(0, 80)
                            if (pct != lastPct) {
                                lastPct = pct
                                val mb = downloaded / (1024 * 1024)
                                onProgress(pct, "Descarc ${spec.label}: $mb / ${spec.sizeMb} MB…")
                            }
                        }
                    }
                }
            }

            onProgress(85, "Dezarhivez modelul local pe telefon…")
            tmpArchive.inputStream().use { fis ->
                BufferedInputStream(fis).use { bis ->
                    BZip2CompressorInputStream(bis).use { bz2 ->
                        TarArchiveInputStream(bz2).use { tar ->
                            while (true) {
                                val entry = tar.nextEntry ?: break
                                if (entry.isDirectory) continue
                                val fileName = File(entry.name).name
                                // Păstrăm doar fișierele int8 ONNX (encoder/decoder/joiner) și tokens.txt
                                val wanted = fileName.endsWith(".int8.onnx") || fileName.endsWith("tokens.txt")
                                if (!wanted) continue
                                val outFile = File(targetDir, fileName)
                                FileOutputStream(outFile).use { out ->
                                    tar.copyTo(out, bufferSize = 64 * 1024)
                                }
                            }
                        }
                    }
                }
            }

            val resolved = OfflineModelManager.resolveModel(baseDir, spec)
                ?: throw IllegalStateException("Modelul extras nu conține fișierele ONNX așteptate.")
            onProgress(100, "Modelul ${spec.label} este gata (100% offline).")
            return resolved
        } finally {
            tmpArchive.delete()
        }
    }
}
