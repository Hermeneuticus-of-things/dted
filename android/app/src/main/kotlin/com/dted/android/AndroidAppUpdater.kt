package com.dted.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Actualizator integrat D&Ted Android: verifică cel mai nou release `android-v*` de pe GitHub
 * (`Hermeneuticus-of-things/dted`), descarcă APK-ul în cache și pornește instalarea nativă Android.
 */
object AndroidAppUpdater {

    private const val RELEASES_API =
        "https://api.github.com/repos/Hermeneuticus-of-things/dted/releases?per_page=15"

    data class UpdateInfo(
        val version: String,
        val tag: String,
        val apkName: String,
        val downloadUrl: String,
        val sizeBytes: Long,
        val sha256SumsUrl: String? = null,
    )

    fun parseSha256ForFile(sumsText: String, fileName: String): String? {
        for (rawLine in sumsText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"), limit = 2)
            if (parts.size == 2) {
                val hash = parts[0].trim().lowercase()
                val name = parts[1].trim().removePrefix("*").substringAfterLast('/')
                if (name.equals(fileName, ignoreCase = true) && hash.length == 64 && hash.all { it in "0123456789abcdef" }) {
                    return hash
                }
            }
        }
        return null
    }

    fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun extractVersionFromTag(tag: String): String =
        tag.trim().removePrefix("android-v").removePrefix("v").trim()

    fun parseVersionParts(version: String): List<Int> =
        extractVersionFromTag(version)
            .split('.')
            .map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val r = parseVersionParts(remoteVersion)
        val c = parseVersionParts(currentVersion)
        val len = maxOf(r.size, c.size)
        for (i in 0 until len) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    fun currentInstalledVersion(context: Context): String {
        return try {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            pi.versionName ?: "0.0.0"
        } catch (_: Exception) {
            "0.0.0"
        }
    }

    /** Interoghează GitHub Releases și returnează cel mai nou APK `android-v*` disponibil. */
    fun fetchLatestAndroidRelease(): UpdateInfo? {
        val conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "DTED-Android-Updater")
        }
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("GitHub HTTP ${conn.responseCode}")
        }
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val releases = JSONArray(body)
        var best: UpdateInfo? = null
        for (i in 0 until releases.length()) {
            val rel = releases.getJSONObject(i)
            if (rel.optBoolean("draft", false)) continue
            val tag = rel.optString("tag_name", "")
            if (!tag.startsWith("android-v")) continue
            val assets = rel.optJSONArray("assets") ?: continue
            var sumsUrl: String? = null
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                if (a.optString("name", "").equals("SHA256SUMS.txt", ignoreCase = true)) {
                    sumsUrl = a.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                }
            }
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                val name = a.optString("name", "")
                val url = a.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && !name.contains("-foss", ignoreCase = true) && url.isNotBlank()) {
                    val ver = extractVersionFromTag(tag)
                    val candidate = UpdateInfo(
                        version = ver,
                        tag = tag,
                        apkName = name,
                        downloadUrl = url,
                        sizeBytes = a.optLong("size", 0L),
                        sha256SumsUrl = sumsUrl,
                    )
                    if (best == null || isNewerVersion(candidate.version, best.version)) {
                        best = candidate
                    }
                    break
                }
            }
        }
        return best
    }

    /** Descarcă APK-ul în `cacheDir/updates/` și returnează fișierul validat. */
    fun downloadApk(
        context: Context,
        info: UpdateInfo,
        onProgress: (percent: Int) -> Unit,
    ): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val tmp = File(dir, "${info.apkName}.tmp")
        val target = File(dir, info.apkName)
        try {
            val conn = (URL(info.downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "DTED-Android-Updater")
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Descărcare APK HTTP ${conn.responseCode}")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: info.sizeBytes.coerceAtLeast(1L)
            var downloaded = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        downloaded += n
                        val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                        if (pct != lastPct) {
                            lastPct = pct
                            onProgress(pct)
                        }
                    }
                }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            if (target.length() < 100_000L) {
                target.delete()
                throw IllegalStateException("Fișier APK incomplet (${target.length()} B).")
            }
            if (!info.sha256SumsUrl.isNullOrBlank()) {
                val sumConn = (URL(info.sha256SumsUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", "DTED-Android-Updater")
                }
                if (sumConn.responseCode in 200..299) {
                    val sumsBody = sumConn.inputStream.bufferedReader().use { it.readText() }
                    val expected = parseSha256ForFile(sumsBody, info.apkName)
                    if (expected != null) {
                        val actual = computeSha256(target)
                        if (!actual.equals(expected, ignoreCase = true)) {
                            target.delete()
                            throw IllegalStateException("Verificare SHA-256 eșuată pentru ${info.apkName}.")
                        }
                    }
                }
            }
            return target
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /** Pornește instalatorul nativ Android pentru APK-ul descărcat. Returnează false dacă lipsește permisiunea de surse necunoscute. */
    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
        return true
    }
}
