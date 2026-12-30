package com.example.data.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID

enum class VoiceEngine(val label: String) {
    DEVICE_TTS("Device Voice"),
    FISH_AUDIO("Fish Audio")
}

sealed interface VoiceRuntimeState {
    data object Idle : VoiceRuntimeState
    data class Listening(val partialText: String = "", val rmsDb: Float = 0f) : VoiceRuntimeState
    data object Synthesizing : VoiceRuntimeState
    data object Speaking : VoiceRuntimeState
    data class Error(val message: String) : VoiceRuntimeState
}

class FiberVoiceManager(private val context: Context) {
    companion object {
        private const val TAG = "FiberVoiceManager"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val voiceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val fishAudioClient = FishAudioTtsClient()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val speechAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var audioFocusRequest: AudioFocusRequest? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTtsSpeech: String? = null
    private var mediaPlayer: MediaPlayer? = null
    private var currentFishTempFile: File? = null
    private var activeFishJob: Job? = null

    private val _state = MutableStateFlow<VoiceRuntimeState>(VoiceRuntimeState.Idle)
    val state: StateFlow<VoiceRuntimeState> = _state.asStateFlow()

    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechFinished: (() -> Unit)? = null
    private var speechRate = 1.0f
    private var speechPitch = 1.0f

    private var voiceEngine: VoiceEngine = VoiceEngine.DEVICE_TTS
    private var fishAudioApiKey: String = ""
    private var fishAudioReferenceId: String = ""
    private var fishAudioModel: String = "s1"
    private var fishAudioEndpoint: String = VoiceApiProvider.FISH_AUDIO.defaultEndpoint

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                mainHandler.post {
                    if (status == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        val langResult = tts?.setLanguage(Locale.getDefault())
                        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                            langResult == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            tts?.setLanguage(Locale.US)
                        }
                        tts?.setAudioAttributes(speechAudioAttributes)
                        tts?.setSpeechRate(speechRate)
                        tts?.setPitch(speechPitch)
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.post { _state.value = VoiceRuntimeState.Speaking }
                            }

                            override fun onDone(utteranceId: String?) {
                                mainHandler.post {
                                    abandonAudioFocus()
                                    if (_state.value is VoiceRuntimeState.Speaking) {
                                        _state.value = VoiceRuntimeState.Idle
                                    }
                                    val callback = onSpeechFinished
                                    onSpeechFinished = null
                                    callback?.invoke()
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                handleTtsError("Device voice playback failed.")
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                handleTtsError("Device voice playback error ($errorCode).")
                            }
                        })
                        val queued = pendingTtsSpeech
                        if (!queued.isNullOrBlank()) {
                            pendingTtsSpeech = null
                            speakWithDeviceTts(queued)
                        }
                    } else {
                        Log.w(TAG, "TextToSpeech init failed with status=$status")
                        if (pendingTtsSpeech != null) {
                            pendingTtsSpeech = null
                            onSpeechFinished = null
                            _state.value = VoiceRuntimeState.Error(
                                "Device TTS engine is unavailable. Try Fish Audio in the Voice API tab."
                            )
                        }
                    }
                }
            }
        }.onFailure { err ->
            Log.e(TAG, "TextToSpeech constructor failed", err)
        }
    }

    private fun handleTtsError(message: String) {
        mainHandler.post {
            abandonAudioFocus()
            onSpeechFinished = null
            _state.value = VoiceRuntimeState.Error(message)
        }
    }

    private fun requestAudioFocus() {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(speechAudioAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest = req
                manager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(null)
            }
        }
    }

    fun updateVoiceParams(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.6f, 1.6f)
        speechPitch = pitch.coerceIn(0.7f, 1.3f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    fun updateVoiceEngine(
        engine: VoiceEngine,
        fishApiKey: String,
        fishReferenceId: String,
        fishModel: String,
        fishEndpoint: String = VoiceApiProvider.FISH_AUDIO.defaultEndpoint
    ) {
        voiceEngine = engine
        fishAudioApiKey = fishApiKey
        fishAudioReferenceId = fishReferenceId.trim()
        fishAudioModel = fishModel.trim().ifBlank { "s1" }
        fishAudioEndpoint = fishEndpoint.trim().ifBlank { VoiceApiProvider.FISH_AUDIO.defaultEndpoint }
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
                runCatching {
                    recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                        setRecognitionListener(createListener())
                    }
                }.onFailure { err ->
                    _state.value = VoiceRuntimeState.Error(
                        err.localizedMessage ?: "Unable to initialize speech recognition."
                    )
                    return@post
                }
            } else {
                runCatching { recognizer?.cancel() }
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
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
            stopActivePlaybackOnly()
            onSpeechFinished = onDone

            if (voiceEngine == VoiceEngine.FISH_AUDIO) {
                speakWithFishAudio(spokenText)
            } else {
                speakWithDeviceTts(spokenText)
            }
        }
    }

    private fun speakWithDeviceTts(spokenText: String) {
        if (!ttsReady) {
            pendingTtsSpeech = spokenText
            _state.value = VoiceRuntimeState.Synthesizing
            if (tts == null) initTts()
            return
        }
        requestAudioFocus()
        tts?.setAudioAttributes(speechAudioAttributes)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
        val utteranceId = UUID.randomUUID().toString()
        _state.value = VoiceRuntimeState.Speaking
        val result = tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            abandonAudioFocus()
            onSpeechFinished = null
            _state.value = VoiceRuntimeState.Error(
                "Could not start device voice playback. Try Fish Audio in the Voice API tab."
            )
        }
    }

    private fun speakWithFishAudio(spokenText: String) {
        val apiKey = fishAudioApiKey
        if (apiKey.isBlank()) {
            onSpeechFinished = null
            _state.value = VoiceRuntimeState.Error(
                "Fish Audio key needed. Open the Voice API tab and paste your key."
            )
            return
        }

        val refId = fishAudioReferenceId
        val model = fishAudioModel
        val speed = speechRate
        val endpoint = fishAudioEndpoint
        _state.value = VoiceRuntimeState.Synthesizing

        activeFishJob = voiceScope.launch {
            val result = try {
                fishAudioClient.synthesizeSpeech(
                    context = context.applicationContext,
                    text = spokenText,
                    apiKey = apiKey,
                    referenceId = refId,
                    model = model,
                    speed = speed,
                    endpoint = endpoint
                )
            } catch (e: CancellationException) {
                throw e
            }

            if (!isActive) return@launch

            result.onSuccess { audioFile ->
                currentFishTempFile = audioFile
                startMediaPlayer(audioFile)
            }.onFailure { err ->
                onSpeechFinished = null
                _state.value = VoiceRuntimeState.Error(
                    err.localizedMessage ?: "Fish Audio could not synthesize speech."
                )
            }
        }
    }

    private fun startMediaPlayer(audioFile: File) {
        releaseMediaPlayerOnly()
        requestAudioFocus()
        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(speechAudioAttributes)
                setDataSource(audioFile.absolutePath)
                setOnPreparedListener { mp ->
                    if (mediaPlayer === mp) {
                        _state.value = VoiceRuntimeState.Speaking
                        mp.start()
                    } else {
                        runCatching { mp.release() }
                    }
                }
                setOnCompletionListener {
                    mainHandler.post {
                        abandonAudioFocus()
                        cleanupTempAudioFile()
                        releaseMediaPlayerOnly()
                        if (_state.value is VoiceRuntimeState.Speaking) {
                            _state.value = VoiceRuntimeState.Idle
                        }
                        val callback = onSpeechFinished
                        onSpeechFinished = null
                        callback?.invoke()
                    }
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "MediaPlayer error what=$what extra=$extra")
                    mainHandler.post {
                        abandonAudioFocus()
                        cleanupTempAudioFile()
                        releaseMediaPlayerOnly()
                        onSpeechFinished = null
                        _state.value = VoiceRuntimeState.Error("Could not play Fish Audio clip (code $what).")
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            abandonAudioFocus()
            cleanupTempAudioFile()
            releaseMediaPlayerOnly()
            onSpeechFinished = null
            _state.value = VoiceRuntimeState.Error(
                e.localizedMessage ?: "Unable to play Fish Audio stream."
            )
        }
    }

    private fun stopActivePlaybackOnly() {
        pendingTtsSpeech = null
        activeFishJob?.cancel()
        activeFishJob = null
        releaseMediaPlayerOnly()
        cleanupTempAudioFile()
        runCatching { tts?.stop() }
        abandonAudioFocus()
    }

    private fun releaseMediaPlayerOnly() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun cleanupTempAudioFile() {
        currentFishTempFile?.let { file ->
            runCatching { if (file.exists()) file.delete() }
        }
        currentFishTempFile = null
    }

    fun stopSpeaking() {
        mainHandler.post {
            onSpeechFinished = null
            stopActivePlaybackOnly()
            if (_state.value is VoiceRuntimeState.Speaking || _state.value is VoiceRuntimeState.Synthesizing) {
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
            if (error == SpeechRecognizer.ERROR_CLIENT) {
                runCatching { recognizer?.destroy() }
                recognizer = null
            }
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the mic to try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap to speak again."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment."
                SpeechRecognizer.ERROR_CLIENT -> "Microphone reset. Tap the mic again."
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
            stopActivePlaybackOnly()
            voiceScope.cancel()
            runCatching { recognizer?.destroy() }
            recognizer = null
            runCatching { tts?.shutdown() }
            tts = null
        }
    }
}
