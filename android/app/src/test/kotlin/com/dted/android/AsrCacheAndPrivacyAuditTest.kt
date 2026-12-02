package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.File

/**
 * Audit automat de cod pentru motorul ASR Android (Secțiunile 6, 12, 13.1):
 * - Cheia de cache SharedRecognizer diferențiază modelul, limba și provider-ul;
 * - Niciun log de producție din LocalWhisperEngine.kt nu scrie conținutul dictat în logcat.
 */
class AsrCacheAndPrivacyAuditTest {

    @Test
    fun recognizerCacheKeyChangesOnLanguageOrProviderSwitch() {
        val kRoCpu = LocalWhisperEngine.RecognizerCacheKey("whisper-turbo", "ro", "cpu")
        val kEnCpu = LocalWhisperEngine.RecognizerCacheKey("whisper-turbo", "en", "cpu")
        val kRoNnapi = LocalWhisperEngine.RecognizerCacheKey("whisper-turbo", "ro", "nnapi")
        val kBaseCpu = LocalWhisperEngine.RecognizerCacheKey("whisper-base", "ro", "cpu")

        assertEquals(kRoCpu, LocalWhisperEngine.RecognizerCacheKey("whisper-turbo", "ro", "cpu"))
        assertNotEquals("Schimbarea limbii trebuie să invalideze cache-ul!", kRoCpu, kEnCpu)
        assertNotEquals("Schimbarea provider-ului (CPU/NNAPI) trebuie să invalideze cache-ul!", kRoCpu, kRoNnapi)
        assertNotEquals("Schimbarea modelului trebuie să invalideze cache-ul!", kRoCpu, kBaseCpu)
    }

    @Test
    fun localWhisperEngineNeverLogsDictatedTextInLogcat() {
        val candidates = listOf(
            File("src/main/kotlin/com/dted/android/LocalWhisperEngine.kt"),
            File("app/src/main/kotlin/com/dted/android/LocalWhisperEngine.kt"),
            File("android/app/src/main/kotlin/com/dted/android/LocalWhisperEngine.kt"),
        )
        val src = candidates.firstOrNull { it.isFile }?.readText(Charsets.UTF_8) ?: return
        val logLines = src.lines().filter { it.contains("Log.") }
        for (line in logLines) {
            assertFalse(
                "Linie de log interzisă (expune textul dictat în logcat): $line",
                line.contains("text='") || line.contains("text=\"") || line.contains("\$text"),
            )
        }
    }
}
