package com.dted.android

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Motor local de dictare în limba română (ro-RO) pe Android.
 * Folosește SpeechRecognizer cu preferință offline și rezultate parțiale live,
 * cu reluare automată continuă până când utilizatorul apasă „Oprește”.
 */
class DictationEngine(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onStatus: (String) -> Unit,
    private val onStateChanged: (Boolean) -> Unit,
) : SpeechBackend {
    override val id: String = "android-speech-offline"
    override val displayName: String = "Android Offline (ro-RO)"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile
    override var isListening: Boolean = false
        private set

    override fun start() {
        if (isListening) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onStatus("Recunoașterea vocală nu este disponibilă pe acest telefon.")
            return
        }
        isListening = true
        onStateChanged(true)
        onStatus("Ascult… vorbește liber în română")
        startSession()
    }

    override fun stop() {
        isListening = false
        mainHandler.removeCallbacksAndMessages(null)
        recognizer?.run {
            try {
                stopListening()
                cancel()
                destroy()
            } catch (_: Exception) {
            }
        }
        recognizer = null
        onStateChanged(false)
        onStatus("Pregătit (limba română, local)")
    }

    private fun startSession() {
        if (!isListening) return
        recognizer?.destroy()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty().trim()
                if (text.isNotEmpty()) {
                    onPartial(RomanianTextProcessor.normalizeDiacritics(text))
                }
            }

            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty().trim()
                onPartial("")
                if (text.isNotEmpty()) {
                    onFinal(text)
                }
                scheduleRestart()
            }

            override fun onError(error: Int) {
                onPartial("")
                if (!isListening) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_CLIENT -> scheduleRestart(250L)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        onStatus("Acordă permisiunea de microfon pentru D&TED.")
                        stop()
                    }
                    else -> {
                        onStatus("Reîncerc ascultarea… (cod $error)")
                        scheduleRestart(600L)
                    }
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ro-RO")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ro-RO")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        sr.startListening(intent)
    }

    private fun scheduleRestart(delayMs: Long = 150L) {
        if (!isListening) return
        mainHandler.postDelayed({ startSession() }, delayMs)
    }
}
