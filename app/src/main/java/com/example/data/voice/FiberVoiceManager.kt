package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.EmojiSanitizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

sealed interface VoiceRuntimeState {
    data object Idle : VoiceRuntimeState
    data class Listening(val partialText: String = "", val rmsDb: Float = 0f) : VoiceRuntimeState
    data object Speaking : VoiceRuntimeState
    data class Error(val message: String) : VoiceRuntimeState
}

class FiberVoiceManager(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _state = MutableStateFlow<VoiceRuntimeState>(VoiceRuntimeState.Idle)
    val state: StateFlow<VoiceRuntimeState> = _state.asStateFlow()

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechFinished: (() -> Unit)? = null
    private var speechRate = 1.0f
    private var speechPitch = 1.0f

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.language = Locale.getDefault()
                tts?.setSpeechRate(speechRate)
                tts?.setPitch(speechPitch)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        mainHandler.post { _state.value = VoiceRuntimeState.Speaking }
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            if (_state.value is VoiceRuntimeState.Speaking) {
                                _state.value = VoiceRuntimeState.Idle
                            }
                            onSpeechFinished?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            if (_state.value is VoiceRuntimeState.Speaking) {
                                _state.value = VoiceRuntimeState.Idle
                            }
                        }
                    }
                })
            } else {
                Log.w("FiberVoiceManager", "TextToSpeech init failed with status=$status")
            }
        }
    }

    fun updateVoiceParams(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.6f, 1.6f)
        speechPitch = pitch.coerceIn(0.7f, 1.3f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    fun startListening(onResult: (String) -> Unit) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _state.value = VoiceRuntimeState.Error("Speech recognition is not available on this device.")
                return@post
            }
            stopSpeaking()
            onFinalTranscript = onResult

            if (recognizer == null) {
                recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                    setRecognitionListener(createListener())
                }
            } else {
                runCatching { recognizer?.cancel() }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            }
            _state.value = VoiceRuntimeState.Listening()
            runCatching {
                recognizer?.startListening(intent)
            }.onFailure { err ->
                _state.value = VoiceRuntimeState.Error(err.localizedMessage ?: "Unable to start microphone.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            if (_state.value is VoiceRuntimeState.Listening) {
                _state.value = VoiceRuntimeState.Idle
            }
        }
    }

    fun speak(rawText: String, onDone: (() -> Unit)? = null) {
        val spokenText = EmojiSanitizer.cleanForSpeech(rawText)
        if (spokenText.isBlank()) {
            onDone?.invoke()
            return
        }
        mainHandler.post {
            onSpeechFinished = onDone
            if (!ttsReady) {
                _state.value = VoiceRuntimeState.Error("Voice playback engine is still initializing.")
                return@post
            }
            tts?.setSpeechRate(speechRate)
            tts?.setPitch(speechPitch)
            val utteranceId = UUID.randomUUID().toString()
            _state.value = VoiceRuntimeState.Speaking
            val result = tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (result != TextToSpeech.SUCCESS) {
                _state.value = VoiceRuntimeState.Error("Could not start spoken playback.")
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            onSpeechFinished = null
            runCatching { tts?.stop() }
            if (_state.value is VoiceRuntimeState.Speaking) {
                _state.value = VoiceRuntimeState.Idle
            }
        }
    }

    fun clearError() {
        if (_state.value is VoiceRuntimeState.Error) {
            _state.value = VoiceRuntimeState.Idle
        }
    }

    private fun createListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = VoiceRuntimeState.Listening()
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val current = _state.value
            if (current is VoiceRuntimeState.Listening) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _state.value = current.copy(rmsDb = normalized)
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {}

        override fun onError(error: Int) {
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the mic to try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap to speak again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment."
                else -> "Could not recognize speech. Please try again."
            }
            _state.value = VoiceRuntimeState.Error(message)
        }

        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _state.value = VoiceRuntimeState.Idle
            if (text.isNotBlank()) {
                onFinalTranscript?.invoke(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            val current = _state.value
            if (current is VoiceRuntimeState.Listening && partial.isNotBlank()) {
                _state.value = current.copy(partialText = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun release() {
        mainHandler.post {
            onSpeechFinished = null
            onFinalTranscript = null
            runCatching { recognizer?.destroy() }
            recognizer = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
        }
    }
}
