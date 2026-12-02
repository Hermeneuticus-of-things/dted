package com.dted.android

import android.util.Log

/**
 * Bridge JNI nativ pentru `whisper.cpp` (ARM64 NEON + beam_size=5 + initial_prompt).
 * Permite rularea modelelor GGML fine-tuned pe română (ex. `eek/whisper-turbo-ro-en` Q5_0/Q8_0, MIT)
 * la calitate de Desktop (~5,4% WER), 100% offline și 0% Google.
 */
object WhisperCppBridge {
    private const val TAG = "DtedWhisperCpp"

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var loadAttempted: Boolean = false

    @Synchronized
    fun isNativeAvailable(): Boolean {
        if (loadAttempted) return loaded
        loadAttempted = true
        loaded = try {
            System.loadLibrary("dted_whisper")
            Log.i(TAG, "libdted_whisper.so loaded successfully (whisper.cpp ARM64 NEON)")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "libdted_whisper.so not bundled/available: ${t.message}")
            false
        }
        return loaded
    }

    external fun nativeInit(modelPath: String): Long

    external fun nativeTranscribe(
        ctxPtr: Long,
        samples: FloatArray,
        language: String,
        initialPrompt: String,
        threads: Int,
        beamSize: Int,
    ): String

    external fun nativeFree(ctxPtr: Long)
}
