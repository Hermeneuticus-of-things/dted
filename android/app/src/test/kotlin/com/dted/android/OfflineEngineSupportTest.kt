package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.math.sin

class OfflineEngineSupportTest {

    @Test
    fun silenceAndFlatNoiseRejectedQuietVoiceNormalized() {
        val silence = FloatArray(16_000) { 0f }
        assertTrue(AudioSignalGuard.isSilenceOrFlatNoise(silence))
        assertFalse(AudioSignalGuard.normalizeForWhisper(silence).second)

        val quietVoice = FloatArray(16_000) { 0.0004f }
        for (i in 4000 until 8000) {
            quietVoice[i] = (0.015 * sin(i * 0.05)).toFloat()
        }
        assertFalse(AudioSignalGuard.isSilenceOrFlatNoise(quietVoice))
        val (norm, hasSpeech) = AudioSignalGuard.normalizeForWhisper(quietVoice)
        assertTrue(hasSpeech)
        assertTrue(norm.maxOf { kotlin.math.abs(it) } > 0.3f)
        // trimSilence taie liniștea de la capete (4000..8000 + padding < 16000)
        assertTrue(norm.size < quietVoice.size)

        // Click scurt de deget pe ecran (peak=0.6 timp de 40 ms într-un segment de 5 s) -> RESPINS!
        val screenTapClick = FloatArray(5 * 16_000) { 0.0005f }
        for (i in 20_000 until 20_640) {
            screenTapClick[i] = 0.6f
        }
        assertTrue(AudioSignalGuard.isSilenceOrFlatNoise(screenTapClick))
        assertFalse(AudioSignalGuard.normalizeForWhisper(screenTapClick).second)

        // Huruit de vânt modulat la frecvență joasă (<200 Hz, exact proba noise_05_wind_rumble!) -> RESPINS!
        val windRumble = FloatArray(4 * 16_000)
        var v = 0.0
        val rng = java.util.Random(42)
        for (i in windRumble.indices) {
            v = 0.96 * v + 0.04 * (rng.nextDouble() * 0.5 - 0.25)
            windRumble[i] = (v * (0.5 + 0.5 * sin(2.0 * Math.PI * 0.4 * i / 16_000.0))).toFloat()
        }
        assertTrue(AudioSignalGuard.isSilenceOrFlatNoise(windRumble))
        assertFalse(AudioSignalGuard.normalizeForWhisper(windRumble).second)
    }

    @Test
    fun offlineModelManagerChecksFilesAndSha256() {
        val dir = createTempDirectory("dted-model-test").toFile()
        try {
            assertFalse(OfflineModelManager.isModelReady(dir))
            val modelDir = OfflineModelManager.modelDirectory(dir)
            modelDir.mkdirs()
            for (name in OfflineModelManager.WHISPER_RO_ONNX.requiredFiles) {
                File(modelDir, name).writeText("dummy-$name")
            }
            assertTrue(OfflineModelManager.isModelReady(dir))

            val f = File(modelDir, OfflineModelManager.WHISPER_RO_ONNX.requiredFiles.last())
            val hash = OfflineModelManager.sha256Hex(f)
            assertTrue(OfflineModelManager.verifySha256(f, hash))
            assertFalse(OfflineModelManager.verifySha256(f, "0".repeat(64)))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun singleGgmlModelDetectedAndLegacyModelsCleanedUp() {
        val dir = createTempDirectory("dted-ggml-test").toFile()
        try {
            assertEquals(1, OfflineModelManager.ALL_MODELS.size)
            val modelDir = OfflineModelManager.modelDirectory(dir, OfflineModelManager.WHISPER_TURBO_CPP_Q5)
            modelDir.mkdirs()
            val bin = File(modelDir, "ggml-large-v3-turbo-q5_0.bin")
            bin.writeText("ggml-data")
            assertTrue(OfflineModelManager.isModelReady(dir, OfflineModelManager.WHISPER_TURBO_CPP_Q5))
            val resolved = OfflineModelManager.findAnyInstalled(dir, OfflineModelManager.WHISPER_TURBO_CPP_Q5.id)
            assertTrue(resolved != null && resolved.modelPath.endsWith(".bin"))

            // Curățare automată a directoarelor vechi (ONNX / Parakeet / Whisper Base)
            val legacyDir = File(File(dir, "models"), "whisper-base")
            legacyDir.mkdirs()
            File(legacyDir, "old.onnx").writeText("old")
            OfflineModelManager.cleanupLegacyModels(dir)
            assertFalse(legacyDir.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun longAudioSplitsBelowWhisper30sLimit() {
        val sr = AudioSignalGuard.SAMPLE_RATE
        // 55 secunde de audio (cu o pauză clară la secunda 22)
        val audio = FloatArray(55 * sr) { 0.1f }
        for (i in (22 * sr) until (22 * sr + sr / 2)) {
            audio[i] = 0f
        }
        val chunks = LocalWhisperEngine.splitIntoWhisperChunks(audio, sr)
        assertTrue("Expected >= 4 chunks for 55s with 12s maxChunkSec, got ${chunks.size}", chunks.size >= 4)
        assertTrue(chunks.all { it.size <= 12 * sr })
        assertTrue(chunks.sumOf { it.size } == audio.size)
    }

    @Test
    fun liveMeterHasNoModelJargonAndReflectsVoiceState() {
        val quiet = LocalWhisperEngine.formatLiveMeter(0.01f, isWriting = false, tick = 1)
        val loud = LocalWhisperEngine.formatLiveMeter(0.75f, isWriting = false, tick = 3)
        val writing = LocalWhisperEngine.formatLiveMeter(0.0f, isWriting = true, tick = 5)

        for (s in listOf(quiet, loud, writing)) {
            assertFalse("Nu trebuie să apară 'Whisper' în UI: $s", s.contains("whisper", ignoreCase = true))
            assertFalse("Nu trebuie să apară 'Parakeet' în UI: $s", s.contains("parakeet", ignoreCase = true))
        }
        assertTrue(quiet.contains("Vorbește"))
        assertTrue(loud.contains("Te aud"))
        assertTrue(writing.contains("Scriu"))
    }
}
