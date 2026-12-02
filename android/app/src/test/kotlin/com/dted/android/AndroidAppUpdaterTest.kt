package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAppUpdaterTest {

    @Test
    fun comparesAndroidVersionsAccurately() {
        assertEquals("0.6.45", AndroidAppUpdater.extractVersionFromTag("android-v0.6.45"))
        assertTrue(AndroidAppUpdater.isNewerVersion("0.6.46", "0.6.45"))
        assertTrue(AndroidAppUpdater.isNewerVersion("android-v0.7.0", "0.6.45"))
        assertFalse(AndroidAppUpdater.isNewerVersion("0.6.45", "0.6.45"))
        assertFalse(AndroidAppUpdater.isNewerVersion("0.6.44", "0.6.45"))
    }
}
