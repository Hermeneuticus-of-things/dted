package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImeSetupHelperTest {

    @Test
    fun detectsEnabledImeInAllAndroidFormats() {
        assertTrue(
            ImeSetupHelper.isComponentInEnabledList(
                "com.vivo.ai.ime.nex/com.vivo.ai.ime.main.IMEService:com.dted.android/.DtedInputMethodService",
            ),
        )
        assertTrue(
            ImeSetupHelper.isComponentInEnabledList(
                "com.google.android.inputmethod.latin/.LatinIME:com.dted.android/.DtedInputMethodService;1001;1002",
            ),
        )
        assertTrue(
            ImeSetupHelper.isComponentInEnabledList(
                "com.dted.android/com.dted.android.DtedInputMethodService",
            ),
        )
        assertFalse(ImeSetupHelper.isComponentInEnabledList("com.google.android.inputmethod.latin/.LatinIME"))
        assertFalse(ImeSetupHelper.isComponentInEnabledList(""))
        assertFalse(ImeSetupHelper.isComponentInEnabledList(null))
    }

    @Test
    fun detectsDefaultImeInShortAndFullFormats() {
        assertTrue(ImeSetupHelper.isComponentDefault("com.dted.android/.DtedInputMethodService"))
        assertTrue(ImeSetupHelper.isComponentDefault("com.dted.android/com.dted.android.DtedInputMethodService"))
        assertFalse(ImeSetupHelper.isComponentDefault("com.samsung.android.honeyboard/.service.HoneyBoardService"))
        assertFalse(ImeSetupHelper.isComponentDefault(null))
    }

    @Test
    fun mapsSystemSubtypeLocalesToSupportedLanguageCodes() {
        assertEquals("ro", ImeSetupHelper.subtypeLocaleToLangCode("ro_RO"))
        assertEquals("ro", ImeSetupHelper.subtypeLocaleToLangCode("ro-RO"))
        assertEquals("fr", ImeSetupHelper.subtypeLocaleToLangCode("fr_FR"))
        assertEquals("fr", ImeSetupHelper.subtypeLocaleToLangCode("fr-CA"))
        assertEquals("en", ImeSetupHelper.subtypeLocaleToLangCode("en_US"))
        assertEquals("ro", ImeSetupHelper.subtypeLocaleToLangCode(null))
    }

    @Test
    fun computesSetupNextStepInStrictOrder() {
        assertEquals(
            ImeSetupHelper.SetupStep.ENABLE_IME,
            ImeSetupHelper.computeNextStep(imeEnabled = false, imeDefault = false, micGranted = true, modelReady = true),
        )
        assertEquals(
            ImeSetupHelper.SetupStep.PICK_DEFAULT_IME,
            ImeSetupHelper.computeNextStep(imeEnabled = true, imeDefault = false, micGranted = true, modelReady = true),
        )
        assertEquals(
            ImeSetupHelper.SetupStep.GRANT_MIC,
            ImeSetupHelper.computeNextStep(imeEnabled = true, imeDefault = true, micGranted = false, modelReady = true),
        )
        assertEquals(
            ImeSetupHelper.SetupStep.DOWNLOAD_MODEL,
            ImeSetupHelper.computeNextStep(imeEnabled = true, imeDefault = true, micGranted = true, modelReady = false),
        )
        assertEquals(
            ImeSetupHelper.SetupStep.READY,
            ImeSetupHelper.computeNextStep(imeEnabled = true, imeDefault = true, micGranted = true, modelReady = true),
        )
    }

    @Test
    fun detectsMajorAndroidOemProfiles() {
        assertEquals("Samsung", ImeSetupHelper.oemGuidanceFor("samsung").vendorName)
        assertEquals("Xiaomi", ImeSetupHelper.oemGuidanceFor("Xiaomi", "Redmi").vendorName)
        assertEquals("vivo", ImeSetupHelper.oemGuidanceFor("vivo").vendorName)
        assertEquals("OPPO / OnePlus", ImeSetupHelper.oemGuidanceFor("OnePlus").vendorName)
        assertEquals("Google Pixel", ImeSetupHelper.oemGuidanceFor("Google").vendorName)
        assertEquals("Android", ImeSetupHelper.oemGuidanceFor(null).vendorName)
    }
}
