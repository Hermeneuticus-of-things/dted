package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HardwareProfileDetectorTest {

    @Test
    fun vivoX200UltraWithV79ModelSelectsHexagonNpu() {
        val snap = HardwareProfileDetector.DeviceSnapshot(
            socManufacturer = "QTI",
            socModel = "SM8750",
            boardPlatform = "sun",
            hardware = "qcom",
            cpuCores = 8,
            totalRamMb = 15200L,
            hasFastRpcVendorLib = true,
            hasHtpV79ModelInstalled = true,
        )
        val profile = HardwareProfileDetector.evaluate(snap)
        assertEquals(HardwareProfileDetector.SocVendor.QUALCOMM, profile.vendor)
        assertEquals(HardwareProfileDetector.EngineTier.QUALCOMM_HTP_V79_NPU, profile.tier)
        assertTrue(profile.preferHtpV79Npu)
    }

    @Test
    fun snapdragon8EliteWithoutV79ModelFallsBackCleanlyToCpu() {
        val snap = HardwareProfileDetector.DeviceSnapshot(
            socManufacturer = "QTI",
            socModel = "SM8750",
            boardPlatform = "sun",
            hardware = "qcom",
            cpuCores = 8,
            totalRamMb = 12000L,
            hasFastRpcVendorLib = true,
            hasHtpV79ModelInstalled = false,
        )
        val profile = HardwareProfileDetector.evaluate(snap)
        assertEquals(HardwareProfileDetector.EngineTier.FLAGSHIP_CPU_NEON, profile.tier)
        assertFalse(profile.preferHtpV79Npu)
        assertNotNull(profile.fallbackNote)
    }

    @Test
    fun snapdragon8Gen3SelectsFlagshipCpu() {
        val snap = HardwareProfileDetector.DeviceSnapshot(
            socManufacturer = "QTI",
            socModel = "SM8650",
            boardPlatform = "pineapple",
            hardware = "qcom",
            cpuCores = 8,
            totalRamMb = 12000L,
            hasFastRpcVendorLib = true,
            hasHtpV79ModelInstalled = true,
        )
        val profile = HardwareProfileDetector.evaluate(snap)
        assertEquals(HardwareProfileDetector.SocVendor.QUALCOMM, profile.vendor)
        assertEquals(HardwareProfileDetector.EngineTier.FLAGSHIP_CPU_NEON, profile.tier)
        assertFalse(profile.preferHtpV79Npu)
        assertEquals(6, profile.recommendedThreads)
    }

    @Test
    fun googleTensorPixelSelectsFlagshipCpu() {
        val snap = HardwareProfileDetector.DeviceSnapshot(
            socManufacturer = "Google",
            socModel = "Tensor G4",
            boardPlatform = "zumapro",
            hardware = "caiman",
            cpuCores = 8,
            totalRamMb = 12000L,
            hasFastRpcVendorLib = false,
            hasHtpV79ModelInstalled = false,
        )
        val profile = HardwareProfileDetector.evaluate(snap)
        assertEquals(HardwareProfileDetector.SocVendor.GOOGLE_TENSOR, profile.vendor)
        assertEquals(HardwareProfileDetector.EngineTier.FLAGSHIP_CPU_NEON, profile.tier)
        assertFalse(profile.preferHtpV79Npu)
    }

    @Test
    fun samsungExynosAndMediaTekDimensitySelectCpu() {
        val exynos = HardwareProfileDetector.evaluate(
            HardwareProfileDetector.DeviceSnapshot("Samsung", "Exynos 2400", "s5e9945", "exynos", 10, 8192L, false, false),
        )
        assertEquals(HardwareProfileDetector.SocVendor.SAMSUNG_EXYNOS, exynos.vendor)
        assertEquals(HardwareProfileDetector.EngineTier.FLAGSHIP_CPU_NEON, exynos.tier)
        assertFalse(exynos.preferHtpV79Npu)

        val dimensity = HardwareProfileDetector.evaluate(
            HardwareProfileDetector.DeviceSnapshot("MediaTek", "MT6991", "mt6991", "mt6991", 8, 12288L, false, false),
        )
        assertEquals(HardwareProfileDetector.SocVendor.MEDIATEK, dimensity.vendor)
        assertEquals(HardwareProfileDetector.EngineTier.FLAGSHIP_CPU_NEON, dimensity.tier)
        assertFalse(dimensity.preferHtpV79Npu)
    }

    @Test
    fun lowRamBudgetPhoneSelectsBalancedCpu() {
        val budget = HardwareProfileDetector.evaluate(
            HardwareProfileDetector.DeviceSnapshot("ARM", "Generic", "mt6765", "mt6765", 4, 4096L, false, false),
        )
        assertEquals(HardwareProfileDetector.EngineTier.BALANCED_CPU_NEON, budget.tier)
        assertEquals(4, budget.recommendedThreads)
        assertFalse(budget.preferHtpV79Npu)
    }
}
