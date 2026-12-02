package com.dted.android

/**
 * Interfață comună pentru motoarele de recunoaștere vocală D&Ted Android:
 * - [DictationEngine] (Android SpeechRecognizer, ro-RO offline-first, 0 MB extra)
 * - Motor local independent ONNX/Whisper (faza 2, fără dependență Google Speech Services)
 */
interface SpeechBackend {
    val id: String
    val displayName: String
    val isListening: Boolean
    fun start()
    fun stop()
}
