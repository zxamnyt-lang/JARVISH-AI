package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min

class VoiceInputManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onErrorEvent: (String) -> Unit,
) {
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _isAvailable = MutableStateFlow(
        SpeechRecognizer.isRecognitionAvailable(context.applicationContext)
    )
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    fun startListening(localeTag: String) {
        val appContext = context.applicationContext
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        _isAvailable.value = available
        if (!available) {
            onErrorEvent(
                if (localeTag.startsWith("hi")) {
                    "इस डिवाइस पर वॉयस रिकग्निशन उपलब्ध नहीं है।"
                } else {
                    "Speech recognition is not available on this device."
                }
            )
            return
        }

        stopAndReleaseRecognizer()
        _partialTranscript.value = ""
        _rmsLevel.value = 0f

        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Normalize SpeechRecognizer RMS dB (~ -2..10) into 0f..1f for HUD rings
                val normalized = ((rmsdB + 2f) / 12f)
                _rmsLevel.value = max(0f, min(1f, normalized))
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsLevel.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsLevel.value = 0f
                _partialTranscript.value = ""
                val isHindi = localeTag.startsWith("hi")
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        if (isHindi) "आवाज़ साफ़ नहीं सुनी गई। कृपया फिर बोलें।" else "I didn't catch that. Please try speaking again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        if (isHindi) "कोई आवाज़ नहीं मिली। माइक दबाकर फिर कोशिश करें।" else "No speech detected. Tap the mic to try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        if (isHindi) "माइक्रोफ़ोन की अनुमति आवश्यक है।" else "Microphone permission is required for voice input."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        if (isHindi) "नेटवर्क त्रुटि। कनेक्शन जाँचें।" else "Network error during voice recognition."
                    SpeechRecognizer.ERROR_AUDIO ->
                        if (isHindi) "ऑडियो रिकॉर्डिंग में समस्या आई।" else "Audio recording error. Please retry."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        if (isHindi) "वॉयस इंजन अभी व्यस्त है।" else "Voice recognizer is busy. Please wait a moment."
                    else ->
                        if (isHindi) "वॉयस इनपुट शुरू नहीं हो सका।" else "Voice input could not complete."
                }
                onErrorEvent(message)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _rmsLevel.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull()?.trim().orEmpty()
                _partialTranscript.value = ""
                if (transcript.isNotEmpty()) {
                    onFinalTranscript(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotEmpty()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        try {
            recognizer.startListening(intent)
            _isListening.value = true
        } catch (_: Exception) {
            _isListening.value = false
            onErrorEvent(
                if (localeTag.startsWith("hi")) {
                    "माइक्रोफ़ोन शुरू नहीं हो पाया।"
                } else {
                    "Unable to start voice recognition."
                }
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            // Safe ignore if recognizer is already stopped
        }
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    private fun stopAndReleaseRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Safe cleanup
        }
        speechRecognizer = null
        _isListening.value = false
        _rmsLevel.value = 0f
    }

    fun destroy() {
        stopAndReleaseRecognizer()
    }
}
