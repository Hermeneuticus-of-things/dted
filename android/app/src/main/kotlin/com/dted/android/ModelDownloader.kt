package com.dted.android

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarcă modelul vocal offline direct pe telefon, cu reluare automată (HTTP Range Resume)
 * dacă conexiunea se întrerupe. După descărcare, D&Ted funcționează 100% offline.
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
        var completedFilesBytes = 0L

        for ((fileName, urlStr) in spec.directFiles) {
            val partFile = File(targetDir, "$fileName.part")
            val finalFile = File(targetDir, fileName)
            if (finalFile.exists() && finalFile.length() > 1_000_000L) {
                completedFilesBytes += finalFile.length()
                continue
            }

            val existingBytes = if (partFile.exists()) partFile.length() else 0L
            onProgress(
                ((completedFilesBytes + existingBytes) * 98 / estTotalBytes).toInt().coerceIn(0, 98),
                if (existingBytes > 0L) "Reiau descărcarea ${spec.shortName}…" else "Conectare pentru ${spec.shortName}…",
            )

            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 60_000
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }

            val code = conn.responseCode
            val append = code == HttpURLConnection.HTTP_PARTIAL && existingBytes > 0L
            if (code !in 200..299 && code != 416) {
                throw IllegalStateException("Eroare descărcare HTTP $code")
            }

            var currentFileBytes = if (append) existingBytes else 0L
            if (code != 416) {
                val serverRemaining = conn.contentLengthLong
                val fileTotal = if (serverRemaining > 0L) currentFileBytes + serverRemaining else estTotalBytes
                val totalForPct = maxOf(estTotalBytes, completedFilesBytes + fileTotal)

                conn.inputStream.use { input ->
                    FileOutputStream(partFile, append).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            currentFileBytes += n
                            val totalSoFar = completedFilesBytes + currentFileBytes
                            val pct = ((totalSoFar * 98) / totalForPct).toInt().coerceIn(0, 98)
                            if (pct != lastPct) {
                                lastPct = pct
                                val mb = totalSoFar / (1024 * 1024)
                                onProgress(pct, "Descarc ${spec.shortName}: $mb / ${spec.sizeMb} MB…")
                            }
                        }
                    }
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            completedFilesBytes += finalFile.length()
        }

        val resolved = OfflineModelManager.resolveModel(baseDir, spec)
            ?: throw IllegalStateException("Modelul descărcat este incomplet.")
        OfflineModelManager.cleanupLegacyModels(baseDir)
        onProgress(100, "${spec.shortName} este gata (100% offline).")
        return resolved
    }
}
