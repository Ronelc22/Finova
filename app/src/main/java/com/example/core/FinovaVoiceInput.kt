package com.example.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceUiState(
    val isAvailable: Boolean = false,
    val isListening: Boolean = false,
    val partialText: String = "",
    val error: String? = null
)

class FinovaVoiceController(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var onFinalResult: ((String) -> Unit)? = null

    private val _state = MutableStateFlow(
        VoiceUiState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    fun startListening(language: String = "es", onResult: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = VoiceUiState(
                isAvailable = false,
                isListening = false,
                error = if (language == "en") "Voice recognition unavailable on this device."
                else "El reconocimiento de voz no está disponible en este dispositivo."
            )
            return
        }
        onFinalResult = onResult
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(isListening = true, partialText = "", error = null)
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(isListening = false)
                    }
                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                if (language == "en") "Didn't catch that. Try again." else "No se entendió el audio. Intenta de nuevo."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                if (language == "en") "Microphone permission denied." else "Permiso de micrófono requerido."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                if (language == "en") "No speech detected." else "No se detectó voz."
                            else ->
                                if (language == "en") "Voice input error." else "Error al capturar voz."
                        }
                        _state.value = _state.value.copy(isListening = false, error = msg)
                    }
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty().trim()
                        _state.value = _state.value.copy(isListening = false, partialText = text, error = null)
                        if (text.isNotBlank()) onFinalResult?.invoke(text)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) {
                            _state.value = _state.value.copy(partialText = text)
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
        val localeTag = if (language == "en") "en-US" else "es-DO"
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            recognizer?.startListening(intent)
        }.onFailure {
            _state.value = _state.value.copy(
                isListening = false,
                error = if (language == "en") "Could not start microphone." else "No se pudo iniciar el micrófono."
            )
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        _state.value = _state.value.copy(isListening = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun destroy() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }
}
