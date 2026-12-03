package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AndroidAppUpdaterTest {

    @Test
    fun parseSha256MatchesExactFilename() {
        val hash = "a".repeat(64)
        val sums = """
            $hash  DTED-Android-0.7.0.apk
            ${"b".repeat(64)} *DTED-Android-0.7.0-foss.apk
        """.trimIndent()
        assertEquals(hash, AndroidAppUpdater.parseSha256ForFile(sums, "DTED-Android-0.7.0.apk"))
        assertEquals("b".repeat(64), AndroidAppUpdater.parseSha256ForFile(sums, "DTED-Android-0.7.0-foss.apk"))
        assertNull(AndroidAppUpdater.parseSha256ForFile(sums, "missing.apk"))
    }

    @Test
    fun computeSha256ReturnsKnownDigest() {
        val tmp = File.createTempFile("dted_sha_test", ".bin")
        try {
            tmp.writeBytes("abc".toByteArray(Charsets.US_ASCII))
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                AndroidAppUpdater.computeSha256(tmp),
            )
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun versionComparisonHandlesMajorMinorPatch() {
        assertTrue(AndroidAppUpdater.isNewerVersion("0.7.0", "0.6.62"))
        assertTrue(AndroidAppUpdater.isNewerVersion("1.0.0", "0.9.9"))
        assertFalse(AndroidAppUpdater.isNewerVersion("0.7.0", "0.7.0"))
        assertFalse(AndroidAppUpdater.isNewerVersion("0.6.62", "0.7.0"))
    }
}
