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
    const val NORMALIZE_TARGET = 0.85f
    const val MAX_GAIN = 25.0f

    fun isSilenceOrFlatNoise(samples: FloatArray): Boolean {
        if (samples.size < FRAME_SIZE * MIN_VOICED_FRAMES) return true
        val frames = samples.size / FRAME_SIZE
        val rmsList = FloatArray(frames)
        var peak = 0f
        for (f in 0 until frames) {
            var sumSq = 0.0
            val base = f * FRAME_SIZE
            for (i in 0 until FRAME_SIZE) {
                val s = samples[base + i]
                val a = abs(s)
                if (a > peak) peak = a
                sumSq += s.toDouble() * s.toDouble()
            }
            rmsList[f] = sqrt(sumSq / FRAME_SIZE).toFloat()
        }
        if (peak < SILENCE_PEAK_FLOOR) return true

        val sorted = rmsList.sortedArray()
        val noise = sorted[(frames * 0.25).toInt().coerceIn(0, frames - 1)]
        val voiceThreshold = max(0.006f, noise * MIN_SPEECH_TO_NOISE)

        var voicedFrames = 0
        for (r in rmsList) {
            if (r >= voiceThreshold) voicedFrames++
        }
        // Un click de deget pe ecran are 1-3 cadre (20-60 ms), niciodată >= 180 ms de voce continuă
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

    /**
     * Filtru high-pass de ordin 1 (~65 Hz la 16 kHz) pentru atenuarea DC, 50 Hz și a huruitului
     * de vânt sub-vocal înainte de normalizare și Whisper, păstrând integral chiar și vocile joase.
     */
    fun applyWindCutFilter(samples: FloatArray, alpha: Float = 0.975f): FloatArray {
        if (samples.size < 2) return samples
        val out = FloatArray(samples.size)
        var prevX = samples[0]
        var prevY = 0f
        for (i in samples.indices) {
            val x = samples[i]
            val y = alpha * (prevY + x - prevX)
            out[i] = y
            prevX = x
            prevY = y
        }
        return out
    }

    fun normalizeForWhisper(samples: FloatArray): Pair<FloatArray, Boolean> {
        if (isSilenceOrFlatNoise(samples)) return samples to false
        val trimmed = applyWindCutFilter(trimSilence(samples))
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
