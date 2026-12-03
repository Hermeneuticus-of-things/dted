package com.dted.android

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.io.File

/**
 * Detector universal de hardware și selector automat al motorului vocal optim pentru orice telefon Android ARM64.
 *
 * - Pe Qualcomm Snapdragon 8 Elite (`SM8750` / `sun` / `niobe`, Hexagon HTP V79) cu `libcdsprpc.so` disponibil
 *   și modelul V79 prezent -> alege **NPU Qualcomm Hexagon HTP V79 (FP16)**.
 * - Pe orice alt telefon (Snapdragon 8 Gen 2/3, MediaTek Dimensity, Google Tensor, Samsung Exynos,
 *   Huawei Kirin sau telefoane mid-range/low-RAM) sau dacă NPU-ul V79 lipsește/eșuează ->
 *   comută automat pe **`whisper.cpp` CPU ARM64 NEON+SDOT (`ggml-whisper-turbo-ro-q4_0.bin`)**,
 *   cu numărul de fire adaptat automat la numărul de nuclee și RAM.
 */
object HardwareProfileDetector {

    enum class EngineTier {
        QUALCOMM_HTP_V79_NPU,
        FLAGSHIP_CPU_NEON,
        BALANCED_CPU_NEON,
    }

    enum class SocVendor {
        QUALCOMM,
        MEDIATEK,
        GOOGLE_TENSOR,
        SAMSUNG_EXYNOS,
        OTHER_ARM64,
    }

    data class DeviceSnapshot(
        val socManufacturer: String,
        val socModel: String,
        val boardPlatform: String,
        val hardware: String,
        val cpuCores: Int,
        val totalRamMb: Long,
        val hasFastRpcVendorLib: Boolean,
        val hasHtpV79ModelInstalled: Boolean,
    )

    data class HardwareProfile(
        val vendor: SocVendor,
        val tier: EngineTier,
        val displayLabel: String,
        val recommendedThreads: Int,
        val preferHtpV79Npu: Boolean,
        val fallbackNote: String? = null,
    )

    private val HTP_V79_SOC_TOKENS = listOf("sm8750", "niobe")
    private val HTP_V79_BOARD_TOKENS = listOf("sun", "niobe")

    fun captureSnapshot(context: Context): DeviceSnapshot {
        val socMan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MANUFACTURER.orEmpty() else ""
        val socMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Build.SOC_MODEL.orEmpty() else ""
        val board = Build.BOARD.orEmpty()
        val hw = Build.HARDWARE.orEmpty()
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        val ramMb = if (mi.totalMem > 0L) mi.totalMem / (1024L * 1024L) else 4096L
        val hasFastRpc = File("/vendor/lib64/libcdsprpc.so").exists() || File("/system/vendor/lib64/libcdsprpc.so").exists()
        val hasHtpModel = HtpWhisperBridge.isModelInstalled(context)
        return DeviceSnapshot(
            socManufacturer = socMan,
            socModel = socMod,
            boardPlatform = board,
            hardware = hw,
            cpuCores = cores,
            totalRamMb = ramMb,
            hasFastRpcVendorLib = hasFastRpc,
            hasHtpV79ModelInstalled = hasHtpModel,
        )
    }

    fun detect(context: Context): HardwareProfile = evaluate(captureSnapshot(context))

    fun evaluate(snap: DeviceSnapshot): HardwareProfile {
        val combined = "${snap.socManufacturer} ${snap.socModel} ${snap.boardPlatform} ${snap.hardware}".lowercase()
        val socLower = snap.socModel.lowercase()
        val boardLower = snap.boardPlatform.lowercase()

        val vendor = when {
            "qti" in combined || "qualcomm" in combined || "sm8" in socLower || "sm7" in socLower || "sm6" in socLower || "sdm" in socLower || "qcom" in combined ->
                SocVendor.QUALCOMM
            "mediatek" in combined || "mt6" in combined || "dimensity" in combined ->
                SocVendor.MEDIATEK
            "google" in combined || "tensor" in combined || "gs1" in combined || "gs2" in combined || "zuma" in combined ->
                SocVendor.GOOGLE_TENSOR
            "samsung" in combined || "exynos" in combined || "s5e" in combined ->
                SocVendor.SAMSUNG_EXYNOS
            else -> SocVendor.OTHER_ARM64
        }

        val isHtpV79Chip = HTP_V79_SOC_TOKENS.any { it in socLower } ||
            HTP_V79_BOARD_TOKENS.any { boardLower == it }

        // 1. Snapdragon 8 Elite (Hexagon HTP V79) cu FastRPC + model V79 gata instalat
        if (vendor == SocVendor.QUALCOMM && isHtpV79Chip && snap.hasFastRpcVendorLib && snap.totalRamMb >= 7000L) {
            if (snap.hasHtpV79ModelInstalled) {
                return HardwareProfile(
                    vendor = vendor,
                    tier = EngineTier.QUALCOMM_HTP_V79_NPU,
                    displayLabel = "Qualcomm ${snap.socModel.ifBlank { "SM8750" }} (NPU Hexagon HTP V79)",
                    recommendedThreads = 6,
                    preferHtpV79Npu = true,
                    fallbackNote = null,
                )
            }
            return HardwareProfile(
                vendor = vendor,
                tier = EngineTier.FLAGSHIP_CPU_NEON,
                displayLabel = "Qualcomm ${snap.socModel.ifBlank { "SM8750" }} (CPU ARM64 NEON · NPU V79 pregătit)",
                recommendedThreads = if (snap.cpuCores >= 8) 6 else snap.cpuCores.coerceIn(2, 4),
                preferHtpV79Npu = false,
                fallbackNote = "Modelul NPU HTP V79 nu este instalat — rulează automat pe CPU ARM64 NEON.",
            )
        }

        // 2. Orice alt telefon performant (>= 6 GB RAM și >= 6 nuclee) -> CPU ARM64 NEON+SDOT (6 fire)
        val vendorName = when (vendor) {
            SocVendor.QUALCOMM -> "Qualcomm ${snap.socModel.ifBlank { "Snapdragon" }}"
            SocVendor.MEDIATEK -> "MediaTek ${snap.socModel.ifBlank { "Dimensity" }}"
            SocVendor.GOOGLE_TENSOR -> "Google ${snap.socModel.ifBlank { "Tensor" }}"
            SocVendor.SAMSUNG_EXYNOS -> "Samsung ${snap.socModel.ifBlank { "Exynos" }}"
            SocVendor.OTHER_ARM64 -> snap.socModel.ifBlank { snap.hardware.ifBlank { "ARM64" } }
        }.trim()

        if (snap.totalRamMb >= 5500L && snap.cpuCores >= 6) {
            val threads = if (snap.cpuCores >= 8) 6 else 4
            return HardwareProfile(
                vendor = vendor,
                tier = EngineTier.FLAGSHIP_CPU_NEON,
                displayLabel = "$vendorName (CPU ARM64 NEON+SDOT · $threads fire)",
                recommendedThreads = threads,
                preferHtpV79Npu = false,
                fallbackNote = "Dispozitiv fără NPU HTP V79 — selectat automat motorul universal CPU ARM64 NEON.",
            )
        }

        // 3. Telefoane mid-range / RAM redus (< 6 GB RAM sau <= 4 nuclee) -> CPU echilibrat (2–4 fire)
        val safeThreads = snap.cpuCores.coerceIn(2, 4)
        return HardwareProfile(
            vendor = vendor,
            tier = EngineTier.BALANCED_CPU_NEON,
            displayLabel = "$vendorName (CPU ARM64 echilibrat · $safeThreads fire)",
            recommendedThreads = safeThreads,
            preferHtpV79Npu = false,
            fallbackNote = "Mod echilibrat CPU ($safeThreads fire) pentru stabilitate și consum redus.",
        )
    }
}
