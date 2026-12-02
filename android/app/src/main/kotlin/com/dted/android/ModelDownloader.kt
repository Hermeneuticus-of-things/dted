package com.dted.android

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarcă modelul GGML (`Whisper Turbo Q5_0`, 547 MB, MIT) direct pe telefon.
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

        val estTotalBytes = spec.sizeMb.toLong().coerceAtLeast(1L) * 1024L * 1024L
        var totalDownloadedBytes = 0L

        for ((fileName, urlStr) in spec.directFiles) {
            val tmpFile = File(targetDir, "$fileName.tmp")
            val finalFile = File(targetDir, fileName)
            try {
                onProgress(0, "Conectare pentru ${spec.shortName}…")
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 60_000
                }
                if (conn.responseCode !in 200..299) {
                    throw IllegalStateException("Eroare descărcare HTTP ${conn.responseCode}")
                }
                val contentLen = conn.contentLengthLong.takeIf { it > 0L } ?: estTotalBytes
                conn.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            totalDownloadedBytes += n
                            val pct = ((totalDownloadedBytes * 98) / contentLen).toInt().coerceIn(0, 98)
                            if (pct != lastPct) {
                                lastPct = pct
                                val mb = totalDownloadedBytes / (1024 * 1024)
                                onProgress(pct, "Descarc ${spec.shortName}: $mb / ${spec.sizeMb} MB…")
                            }
                        }
                    }
                }
                if (finalFile.exists()) finalFile.delete()
                if (!tmpFile.renameTo(finalFile)) {
                    tmpFile.copyTo(finalFile, overwrite = true)
                    tmpFile.delete()
                }
            } finally {
                if (tmpFile.exists()) tmpFile.delete()
            }
        }

        val resolved = OfflineModelManager.resolveModel(baseDir, spec)
            ?: throw IllegalStateException("Modelul descărcat este incomplet.")
        OfflineModelManager.cleanupLegacyModels(baseDir)
        onProgress(100, "${spec.shortName} este gata (100% offline).")
        return resolved
    }
}
