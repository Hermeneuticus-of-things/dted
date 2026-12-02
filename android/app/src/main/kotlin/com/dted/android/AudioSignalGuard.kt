package com.dted.android

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Filtru audio anti-halucinație și normalizare de vârf la 16 kHz mono
 * (paritate directă cu ``motor.py`` din D&TED Desktop), pregătit pentru
 * motorul local independent ONNX / Whisper pe Android.
 */
object AudioSignalGuard {
    const val SAMPLE_RATE = 16_000
    const val SILENCE_PEAK_FLOOR = 0.002f
    const val CLEAR_SPEECH_PEAK = 0.03f
    const val MIN_SPEECH_TO_NOISE = 3.0f
    const val NORMALIZE_TARGET = 0.85f
    const val MAX_GAIN = 25.0f

    fun isSilenceOrFlatNoise(samples: FloatArray): Boolean {
        if (samples.isEmpty()) return true
        var peak = 0f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        if (peak < SILENCE_PEAK_FLOOR) return true
        if (peak >= CLEAR_SPEECH_PEAK) return false

        val frameSize = 320 // 20 ms la 16 kHz
        val frames = samples.size / frameSize
        if (frames < 5) return false

        val rmsList = FloatArray(frames)
        for (f in 0 until frames) {
            var sumSq = 0.0
            val base = f * frameSize
            for (i in 0 until frameSize) {
                val v = samples[base + i].toDouble()
                sumSq += v * v
            }
            rmsList[f] = sqrt(sumSq / frameSize).toFloat()
        }
        rmsList.sort()
        val noise = rmsList[(frames * 0.20).toInt().coerceIn(0, frames - 1)]
        val speech = rmsList[(frames * 0.95).toInt().coerceIn(0, frames - 1)]
        if (noise <= 1e-7f) {
            return speech < SILENCE_PEAK_FLOOR * 0.5f
        }
        return (speech / noise) < MIN_SPEECH_TO_NOISE
    }

    fun normalizeForWhisper(samples: FloatArray): Pair<FloatArray, Boolean> {
        if (isSilenceOrFlatNoise(samples)) return samples to false
        var peak = 0f
        for (s in samples) {
            val a = abs(s)
            if (a > peak) peak = a
        }
        if (peak in SILENCE_PEAK_FLOOR..0.5f) {
            val factor = minOf(NORMALIZE_TARGET / peak, MAX_GAIN)
            val out = FloatArray(samples.size) { i ->
                (samples[i] * factor).coerceIn(-1f, 1f)
            }
            return out to true
        }
        return samples to true
    }
}
