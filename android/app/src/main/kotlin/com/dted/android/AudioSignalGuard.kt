package com.dted.android

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Filtru audio anti-halucinație, detecție reală de voce (respinge click-uri scurte de ecran/deget),
 * tăiere automată a liniștii de la capete și normalizare la 16 kHz mono.
 */
object AudioSignalGuard {
    const val SAMPLE_RATE = 16_000
    const val FRAME_SIZE = 320 // 20 ms la 16 kHz
    const val SILENCE_PEAK_FLOOR = 0.002f
    const val MIN_VOICED_FRAMES = 9 // >= 180 ms de voce reală (respinge click-uri de 20-60 ms!)
    const val MIN_SPEECH_TO_NOISE = 2.8f
    const val MIN_SPEECH_BAND_RATIO = 0.11f // respinge huruitul de vânt / 50-100Hz (<200Hz are raport diff/rms < 0.08)
    const val NORMALIZE_TARGET = 0.85f
    const val MAX_GAIN = 8.0f // maxim +18 dB (nu mai amplifică 25× zgomotul de fond!)

    fun isSilenceOrFlatNoise(samples: FloatArray): Boolean {
        if (samples.size < FRAME_SIZE * MIN_VOICED_FRAMES) return true
        val frames = samples.size / FRAME_SIZE
        val rmsList = FloatArray(frames)
        val bandRatioList = FloatArray(frames)
        var peak = 0f
        for (f in 0 until frames) {
            var sumSq = 0.0
            var diffSq = 0.0
            val base = f * FRAME_SIZE
            var prev = samples[base]
            for (i in 0 until FRAME_SIZE) {
                val s = samples[base + i]
                val a = abs(s)
                if (a > peak) peak = a
                sumSq += s.toDouble() * s.toDouble()
                val d = (s - prev).toDouble()
                diffSq += d * d
                prev = s
            }
            val rms = sqrt(sumSq / FRAME_SIZE).toFloat()
            rmsList[f] = rms
            bandRatioList[f] = if (rms > 1e-6f) (sqrt(diffSq / FRAME_SIZE).toFloat() / rms) else 0f
        }
        if (peak < SILENCE_PEAK_FLOOR) return true

        val sorted = rmsList.sortedArray()
        val noise = sorted[(frames * 0.25).toInt().coerceIn(0, frames - 1)]
        val voiceThreshold = max(0.006f, noise * MIN_SPEECH_TO_NOISE)

        var voicedFrames = 0
        for (f in 0 until frames) {
            if (rmsList[f] >= voiceThreshold && bandRatioList[f] >= MIN_SPEECH_BAND_RATIO) {
                voicedFrames++
            }
        }
        // Un click de deget are 1-3 cadre, vântul are raport spectral < 0.11; vocea reală are >= 180 ms în banda vocală
        return voicedFrames < MIN_VOICED_FRAMES
    }

    /**
     * Taie liniștea de la început și sfârșit (păstrând ~200 ms padding), astfel încât Whisper
     * să nu primească niciodată secunde goale pe care să halucineze „Mulțumesc pentru vizionare”.
     */
    fun trimSilence(samples: FloatArray, paddingFrames: Int = 10): FloatArray {
        val frames = samples.size / FRAME_SIZE
        if (frames <= paddingFrames * 2) return samples
        val rmsList = FloatArray(frames)
        for (f in 0 until frames) {
            var sumSq = 0.0
            val base = f * FRAME_SIZE
            for (i in 0 until FRAME_SIZE) {
                val v = samples[base + i].toDouble()
                sumSq += v * v
            }
            rmsList[f] = sqrt(sumSq / FRAME_SIZE).toFloat()
        }
        val sorted = rmsList.sortedArray()
        val noise = sorted[(frames * 0.25).toInt().coerceIn(0, frames - 1)]
        val threshold = max(0.006f, noise * MIN_SPEECH_TO_NOISE)

        var first = -1
        var last = -1
        for (f in 0 until frames) {
            if (rmsList[f] >= threshold) {
                if (first < 0) first = f
                last = f
            }
        }
        if (first < 0 || last < first) return samples
        val startSample = ((first - paddingFrames).coerceAtLeast(0)) * FRAME_SIZE
        val endSample = (((last + 1 + paddingFrames).coerceAtMost(frames)) * FRAME_SIZE).coerceAtMost(samples.size)
        return samples.copyOfRange(startSample, endSample)
    }

    fun normalizeForWhisper(samples: FloatArray): Pair<FloatArray, Boolean> {
        if (isSilenceOrFlatNoise(samples)) return samples to false
        val trimmed = trimSilence(samples)
        var peak = 0f
        for (s in trimmed) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        if (peak in SILENCE_PEAK_FLOOR..0.5f) {
            val factor = minOf(NORMALIZE_TARGET / peak, MAX_GAIN)
            val out = FloatArray(trimmed.size) { i ->
                (trimmed[i] * factor).coerceIn(-1f, 1f)
            }
            return out to true
        }
        return trimmed to true
    }
}
