package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CreatorIdentity
import com.example.core.EmojiSanitizer
import com.example.data.FiberRepository
import com.example.data.ai.ApiCheckState
import com.example.data.ai.ApiDetector
import com.example.data.ai.ApiHealthChecker
import com.example.data.ai.ChatTurn
import com.example.data.ai.DetectedApiProvider
import com.example.data.ai.FiberAiEngine
import com.example.data.ai.FiberModelCatalog
import com.example.data.ai.FiberModelOption
import com.example.data.ai.NlpAnalysisResult
import com.example.data.local.ArtifactEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.FiberDatabase
import com.example.data.local.MessageEntity
import com.example.data.preferences.FiberPreferencesRepository
import com.example.data.preferences.FiberSettings
import com.example.data.preferences.ThemeMode
import com.example.data.remote.UserProfileRepository
import com.example.data.voice.FiberVoiceManager
import com.example.data.voice.VoiceApiScanner
import com.example.data.voice.VoiceEngine
import com.example.data.voice.VoiceRuntimeState
import com.example.data.voice.VoiceScanState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class FiberTab {
    CHAT,
    HISTORY,
    STUDIO,
    MODELS
}

sealed interface NlpStudioUiState {
    data object Idle : NlpStudioUiState
    data object Analyzing : NlpStudioUiState
    data class Success(val result: NlpAnalysisResult) : NlpStudioUiState
    data class Error(val message: String) : NlpStudioUiState
}

data class FiberUiState(
    val activeTab: FiberTab = FiberTab.CHAT,
    val activeConversationId: String? = null,
    val activeTitle: String = "",
    val messages: List<MessageEntity> = emptyList(),
    val inputText: String = "",
    val attachedImageUri: String? = null,
    val isIncognito: Boolean = false,
    val isGenerating: Boolean = false,
    val streamingMessageId: String? = null,
    val errorMessage: String? = null,
    val statusNotice: String? = null,
    val searchQuery: String = "",
    val isSearchOpen: Boolean = false,
    val isVoiceOverlayOpen: Boolean = false,
    val voiceTranscript: String = "",
    val voiceReplyText: String = "",
    val voiceIsThinking: Boolean = false,
    val nlpInputText: String = "",
    val nlpState: NlpStudioUiState = NlpStudioUiState.Idle,
    val selectedArtifactId: String? = null,
    val apiCheckState: ApiCheckState = ApiCheckState.Idle,
    val voiceScanState: VoiceScanState = VoiceScanState.Idle,
    val speakingMessageId: String? = null
)

class FiberViewModel(
    application: Application,
    private val userProfileRepository: UserProfileRepository,
    private val currentUserId: String
) : AndroidViewModel(application) {
    companion object {
        private const val TAG = "FiberViewModel"
    }

    private val database = FiberDatabase.getInstance(application)
    private val repository = FiberRepository(application, database.fiberDao())
    private val preferences = FiberPreferencesRepository(application)
    private val aiEngine = FiberAiEngine()
    val voiceManager = FiberVoiceManager(application)

    private val _uiState = MutableStateFlow(FiberUiState())
    val uiState: StateFlow<FiberUiState> = _uiState.asStateFlow()

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    val settings: StateFlow<FiberSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FiberSettings()
    )

    val conversations: StateFlow<List<ConversationEntity>> = repository.observeConversations().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val artifacts: StateFlow<List<ArtifactEntity>> = repository.observeArtifacts().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val voiceState: StateFlow<VoiceRuntimeState> = voiceManager.state

    private var generationJob: Job? = null
    private var conversationObserverJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.settings.collectLatest { pref ->
                _isSettingsLoaded.value = true
                voiceManager.updateVoiceParams(pref.speechRate, pref.speechPitch)
                voiceManager.updateVoiceEngine(
                    engine = pref.voiceEngine,
                    fishApiKey = pref.keyForProvider(DetectedApiProvider.FISH_AUDIO),
                    fishReferenceId = pref.fishAudioReferenceId,
                    fishModel = pref.fishAudioModel
                )
            }
        }
        viewModelScope.launch {
            voiceManager.state.collectLatest { runtime ->
                if (runtime is VoiceRuntimeState.Idle || runtime is VoiceRuntimeState.Error) {
                    _uiState.update { current ->
                        if (current.speakingMessageId != null) current.copy(speakingMessageId = null) else current
                    }
                }
            }
        }
    }

    fun currentModel(): FiberModelOption = FiberModelCatalog.findById(settings.value.selectedModelId)

    fun selectTab(tab: FiberTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
    }

    fun updateInputText(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun attachImage(uriString: String?) {
        _uiState.update { it.copy(attachedImageUri = uriString) }
    }

    fun toggleSearch(open: Boolean) {
        _uiState.update {
            it.copy(isSearchOpen = open, searchQuery = if (!open) "" else it.searchQuery)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, statusNotice = null) }
        voiceManager.clearError()
    }

    fun toggleIncognito() {
        stopGeneration()
        conversationObserverJob?.cancel()
        val next = !_uiState.value.isIncognito
        _uiState.update {
            it.copy(
                isIncognito = next,
                activeConversationId = null,
                activeTitle = "",
                messages = emptyList(),
                errorMessage = null,
                statusNotice = if (next) "Private session active. Messages are not saved on this device." else "Private session ended."
            )
        }
    }

    fun startNewChat() {
        stopGeneration()
        voiceManager.stopSpeaking()
        conversationObserverJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = FiberTab.CHAT,
                activeConversationId = null,
                activeTitle = "",
                messages = emptyList(),
                inputText = "",
                attachedImageUri = null,
                errorMessage = null,
                isSearchOpen = false
            )
        }
    }

    fun openConversation(conversation: ConversationEntity) {
        stopGeneration()
        voiceManager.stopSpeaking()
        conversationObserverJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = FiberTab.CHAT,
                activeConversationId = conversation.id,
                activeTitle = conversation.title,
                isIncognito = false,
                isSearchOpen = false,
                errorMessage = null
            )
        }
        conversationObserverJob = viewModelScope.launch {
            repository.observeMessages(conversation.id).collectLatest { list ->
                if (!_uiState.value.isGenerating) {
                    _uiState.update { it.copy(messages = list) }
                }
            }
        }
    }

    fun togglePin(conversation: ConversationEntity) {
        viewModelScope.launch {
            repository.setPinned(conversation.id, !conversation.isPinned)
        }
    }

    fun renameConversation(id: String, title: String) {
        viewModelScope.launch {
            repository.renameConversation(id, title)
            if (_uiState.value.activeConversationId == id) {
                _uiState.update { it.copy(activeTitle = title.trim()) }
            }
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_uiState.value.activeConversationId == id) {
                startNewChat()
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllConversations()
            startNewChat()
            _uiState.update { it.copy(statusNotice = "All saved conversations cleared.") }
        }
    }

    fun deleteArtifact(id: String) {
        viewModelScope.launch {
            repository.deleteArtifact(id)
        }
    }

    fun selectArtifact(id: String?) {
        _uiState.update { it.copy(selectedArtifactId = id) }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            preferences.updateSelectedModel(modelId)
            val option = FiberModelCatalog.findById(modelId)
            val notice = if (!option.isAvailable(settings.value)) {
                val needed = option.requiredApiProvider?.shortBadge ?: "API"
                "${option.displayName} selected. Enter a $needed key in Voice and Engines to connect."
            } else {
                "Switched to ${option.displayName}."
            }
            _uiState.update { it.copy(statusNotice = notice, errorMessage = null) }
        }
    }

    fun saveOpenAiApiKey(rawKey: String) {
        saveCustomApiConfig(
            rawKey = rawKey,
            customEndpoint = "",
            customModelName = "",
            preferredProvider = null,
            activateCustomModel = false
        )
    }

    fun checkApiOnline(
        rawInput: String,
        customEndpoint: String,
        preferredProvider: DetectedApiProvider? = null
    ) {
        val cleanKey = ApiDetector.extractCleanKey(rawInput)
        if (cleanKey.isEmpty()) {
            _uiState.update {
                it.copy(
                    apiCheckState = ApiCheckState.OfflineOrError(
                        provider = DetectedApiProvider.UNKNOWN,
                        message = "The API box is blank. Paste or type an API key first."
                    )
                )
            }
            return
        }
        val detected = ApiDetector.detectProvider(cleanKey, customEndpoint, preferredProvider)
        _uiState.update {
            it.copy(apiCheckState = ApiCheckState.Checking(detected.provider.displayName))
        }
        viewModelScope.launch {
            val result = ApiHealthChecker.checkOnline(cleanKey, customEndpoint, preferredProvider)
            _uiState.update { it.copy(apiCheckState = result) }
        }
    }

    fun resetApiCheckState() {
        if (_uiState.value.apiCheckState !is ApiCheckState.Idle) {
            _uiState.update { it.copy(apiCheckState = ApiCheckState.Idle) }
        }
    }

    fun saveCustomApiConfig(
        rawKey: String,
        customEndpoint: String,
        customModelName: String,
        preferredProvider: DetectedApiProvider? = null,
        activateCustomModel: Boolean = true
    ) {
        val cleanKey = ApiDetector.extractCleanKey(rawKey)
        if (cleanKey.isEmpty() || cleanKey.any { it.isWhitespace() }) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid API key in the blank box.")
            }
            return
        }
        val rawEndpoint = customEndpoint.trim()
        if (rawEndpoint.isNotEmpty() && !rawEndpoint.startsWith("https://", ignoreCase = true)) {
            _uiState.update {
                it.copy(errorMessage = "Custom endpoint must use https:// to protect your API key.")
            }
            return
        }
        val detection = ApiDetector.detectProvider(cleanKey, rawEndpoint, preferredProvider)
        if (detection.provider == DetectedApiProvider.UNKNOWN) {
            _uiState.update {
                it.copy(errorMessage = "Could not auto-detect provider. Tap a provider chip or enter an https:// URL.")
            }
            return
        }
        val trimmedModel = customModelName.trim()
        val resolvedModel = trimmedModel.ifBlank { detection.provider.defaultModelId }
        viewModelScope.launch {
            preferences.saveProviderApiConfig(
                provider = detection.provider,
                apiKey = cleanKey,
                customEndpoint = rawEndpoint,
                customModelName = resolvedModel
            )
            if (activateCustomModel && !detection.provider.isVoiceProvider) {
                val useUniversalCustom = rawEndpoint.isNotBlank() ||
                    (trimmedModel.isNotBlank() && trimmedModel != detection.provider.defaultModelId) ||
                    FiberModelCatalog.all.none { it.requiredApiProvider == detection.provider }
                val targetModelId = if (useUniversalCustom) {
                    "custom-api"
                } else {
                    FiberModelCatalog.preferredModelFor(detection.provider).id
                }
                preferences.updateSelectedModel(targetModelId)
            }
            val notice = if (detection.provider == DetectedApiProvider.FISH_AUDIO) {
                "Protected Fish Audio Live Voice key saved & activated."
            } else {
                "Protected ${detection.provider.displayName} key saved on device."
            }
            _uiState.update {
                it.copy(
                    statusNotice = notice,
                    errorMessage = null
                )
            }
        }
    }

    fun removeProviderApiKey(provider: DetectedApiProvider) {
        viewModelScope.launch {
            preferences.saveProviderApiConfig(provider, "", "", "")
            _uiState.update {
                it.copy(
                    apiCheckState = ApiCheckState.Idle,
                    statusNotice = "${provider.displayName} key removed from device.",
                    errorMessage = null
                )
            }
        }
    }

    fun clearOpenAiApiKey() {
        viewModelScope.launch {
            preferences.clearAllApiKeys()
            _uiState.update {
                it.copy(
                    apiCheckState = ApiCheckState.Idle,
                    statusNotice = "All saved API keys cleared from device.",
                    errorMessage = null
                )
            }
        }
    }

    fun prepareForSignOut() {
        stopGeneration()
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        conversationObserverJob?.cancel()
        _uiState.update {
            FiberUiState()
        }
    }

    fun saveProfileChanges(name: String, age: Int) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty() || age !in 1..120) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid name and age between 1 and 120.")
            }
            return
        }
        viewModelScope.launch {
            val result = userProfileRepository.updateOwnProfile(cleanName, age)
            result.onSuccess {
                preferences.updateUserName(cleanName)
                preferences.updateUserAge(age)
                _uiState.update {
                    it.copy(statusNotice = "Profile updated for $cleanName.", errorMessage = null)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        errorMessage = err.localizedMessage ?: "Failed to update profile in Firestore."
                    )
                }
            }
        }
    }

    fun updateAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferences.updateAutoSpeak(enabled) }
    }

    fun updateContinuousVoice(enabled: Boolean) {
        viewModelScope.launch { preferences.updateContinuousVoice(enabled) }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch { preferences.updateSpeechRate(rate) }
    }

    fun updateSpeechPitch(pitch: Float) {
        viewModelScope.launch { preferences.updateSpeechPitch(pitch) }
    }

    fun updateStrictNoEmoji(enabled: Boolean) {
        viewModelScope.launch { preferences.updateStrictNoEmoji(enabled) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.updateThemeMode(mode) }
    }

    fun updateVoiceEngine(engine: VoiceEngine) {
        val current = settings.value
        val fishKey = current.keyForProvider(DetectedApiProvider.FISH_AUDIO)
        voiceManager.updateVoiceEngine(
            engine = engine,
            fishApiKey = fishKey,
            fishReferenceId = current.fishAudioReferenceId,
            fishModel = current.fishAudioModel
        )
        viewModelScope.launch {
            preferences.updateVoiceEngine(engine)
            if (engine == VoiceEngine.FISH_AUDIO && fishKey.isBlank()) {
                _uiState.update {
                    it.copy(
                        statusNotice = "Fish Audio selected. Paste your API key in the Voice API tab."
                    )
                }
            }
        }
    }

    fun updateFishAudioReferenceId(referenceId: String) {
        val clean = referenceId.trim()
        val current = settings.value
        voiceManager.updateVoiceEngine(
            engine = current.voiceEngine,
            fishApiKey = current.keyForProvider(DetectedApiProvider.FISH_AUDIO),
            fishReferenceId = clean,
            fishModel = current.fishAudioModel
        )
        viewModelScope.launch { preferences.updateFishAudioReferenceId(clean) }
    }

    fun updateFishAudioModel(model: String) {
        val clean = model.trim().ifBlank { "s1" }
        val current = settings.value
        voiceManager.updateVoiceEngine(
            engine = current.voiceEngine,
            fishApiKey = current.keyForProvider(DetectedApiProvider.FISH_AUDIO),
            fishReferenceId = current.fishAudioReferenceId,
            fishModel = clean
        )
        viewModelScope.launch { preferences.updateFishAudioModel(clean) }
    }

    fun resetVoiceScanState() {
        if (_uiState.value.voiceScanState !is VoiceScanState.Idle) {
            _uiState.update { it.copy(voiceScanState = VoiceScanState.Idle) }
        }
    }

    fun scanVoiceApiAndModel(
        rawApiKey: String,
        modelName: String,
        voiceId: String
    ) {
        val keyToScan = rawApiKey.ifBlank {
            settings.value.keyForProvider(DetectedApiProvider.FISH_AUDIO)
        }
        _uiState.update { it.copy(voiceScanState = VoiceScanState.Scanning) }
        viewModelScope.launch {
            val result = VoiceApiScanner.scanFishAudio(
                rawApiKey = keyToScan,
                modelName = modelName,
                voiceId = voiceId
            )
            _uiState.update { it.copy(voiceScanState = result) }
        }
    }

    fun saveVoiceApiConfig(
        rawApiKey: String,
        modelName: String,
        voiceId: String
    ) {
        val cleanModel = modelName.trim().ifBlank { "s1" }
        val cleanVoiceId = voiceId.trim()
        val candidateKey = ApiDetector.extractCleanKey(rawApiKey)
            .ifBlank { settings.value.keyForProvider(DetectedApiProvider.FISH_AUDIO) }

        if (candidateKey.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Paste a Fish Audio API key in the Voice API box first.")
            }
            return
        }

        // Update immediately so Test Voice works right away without waiting for DataStore disk flush.
        voiceManager.updateVoiceEngine(
            engine = VoiceEngine.FISH_AUDIO,
            fishApiKey = candidateKey,
            fishReferenceId = cleanVoiceId,
            fishModel = cleanModel
        )

        viewModelScope.launch {
            preferences.saveProviderApiConfig(
                provider = DetectedApiProvider.FISH_AUDIO,
                apiKey = candidateKey,
                customEndpoint = "",
                customModelName = cleanModel
            )
            preferences.updateFishAudioModel(cleanModel)
            preferences.updateFishAudioReferenceId(cleanVoiceId)
            preferences.updateVoiceEngine(VoiceEngine.FISH_AUDIO)
            _uiState.update {
                it.copy(
                    statusNotice = "Voice API saved & active ($cleanModel).",
                    errorMessage = null
                )
            }
        }
    }

    fun sendMessage(
        overrideText: String? = null,
        fromVoice: Boolean = false,
        autoContinueVoice: Boolean = false
    ) {
        val state = _uiState.value
        val prompt = (overrideText ?: state.inputText).trim()
        val imageUri = if (overrideText == null) state.attachedImageUri else null
        if (prompt.isEmpty() && imageUri == null) return
        if (state.isGenerating) return

        val pref = settings.value
        val model = FiberModelCatalog.findById(pref.selectedModelId)
        val conversationId = state.activeConversationId ?: UUID.randomUUID().toString()
        val threadTitle = state.activeTitle.ifBlank {
            prompt.take(44).ifBlank { "Image question" }
        }
        val priorHistory = state.messages.map { ChatTurn(it.role, it.content) }

        val userMsg = MessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = "user",
            content = prompt.ifBlank { "Describe this image." },
            imageUri = imageUri,
            isVoiceInput = fromVoice,
            timestamp = System.currentTimeMillis()
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderMsg = MessageEntity(
            id = assistantMsgId,
            conversationId = conversationId,
            role = "assistant",
            content = "",
            modelLabel = model.shortName,
            timestamp = System.currentTimeMillis() + 1
        )

        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                activeTitle = threadTitle,
                messages = it.messages + userMsg + placeholderMsg,
                inputText = if (overrideText == null) "" else it.inputText,
                attachedImageUri = if (overrideText == null) null else it.attachedImageUri,
                isGenerating = true,
                streamingMessageId = assistantMsgId,
                errorMessage = null,
                voiceTranscript = if (fromVoice) prompt else it.voiceTranscript,
                voiceReplyText = if (fromVoice) "" else it.voiceReplyText,
                voiceIsThinking = fromVoice
            )
        }

        val startTime = System.currentTimeMillis()
        generationJob = viewModelScope.launch {
            // Save the user turn concurrently so the AI stream starts immediately on frame 0.
            if (!state.isIncognito) {
                launch(Dispatchers.IO) {
                    repository.saveConversationAndMessage(
                        conversationId = conversationId,
                        title = threadTitle,
                        modelId = model.id,
                        message = userMsg
                    )
                }
            }

            val accumulated = StringBuilder()
            try {
                val bitmap = if (imageUri != null) repository.loadScaledBitmap(imageUri) else null
                val (resolvedKey, resolvedOverride, resolvedEndpoint, resolvedModelName) = resolveEngineCredentials(pref, model)
                var lastUiPushMs = 0L
                var emittedFirst = false
                aiEngine.streamReply(
                    modelOption = model,
                    userName = pref.userName,
                    history = priorHistory,
                    userMessage = userMsg.content,
                    imageBitmap = bitmap,
                    voiceMode = fromVoice,
                    strictNoEmoji = pref.strictNoEmoji,
                    openAiApiKey = resolvedKey,
                    customApiEndpoint = resolvedEndpoint,
                    customModelName = resolvedModelName,
                    customProviderOverride = resolvedOverride
                ).collect { delta ->
                    accumulated.append(delta)
                    val nowMs = System.currentTimeMillis()
                    if (!emittedFirst || nowMs - lastUiPushMs >= 24L) {
                        emittedFirst = true
                        lastUiPushMs = nowMs
                        val display = CreatorIdentity.sanitizeCreatorAttribution(
                            EmojiSanitizer.sanitize(accumulated.toString(), pref.strictNoEmoji)
                        )
                        _uiState.update { current ->
                            val updated = current.messages.map { msg ->
                                if (msg.id == assistantMsgId) msg.copy(content = display) else msg
                            }
                            current.copy(
                                messages = updated,
                                voiceReplyText = if (fromVoice) display else current.voiceReplyText,
                                voiceIsThinking = false
                            )
                        }
                    }
                }

                val latency = System.currentTimeMillis() - startTime
                val finalText = CreatorIdentity.sanitizeCreatorAttribution(
                    EmojiSanitizer.sanitize(accumulated.toString(), pref.strictNoEmoji).trim()
                )
                val completedMsg = placeholderMsg.copy(
                    content = finalText,
                    latencyMs = latency,
                    modelLabel = model.shortName
                )

                _uiState.update { current ->
                    current.copy(
                        messages = current.messages.map { if (it.id == assistantMsgId) completedMsg else it },
                        isGenerating = false,
                        streamingMessageId = null,
                        voiceIsThinking = false
                    )
                }

                if (!state.isIncognito && finalText.isNotEmpty()) {
                    repository.saveConversationAndMessage(
                        conversationId = conversationId,
                        title = threadTitle,
                        modelId = model.id,
                        message = completedMsg
                    )
                }

                if ((fromVoice && _uiState.value.isVoiceOverlayOpen) || pref.autoSpeakReplies) {
                    voiceManager.speak(finalText) {
                        if (autoContinueVoice && pref.continuousVoice && _uiState.value.isVoiceOverlayOpen) {
                            listenForVoiceTurn()
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Stream timed out", e)
                handleGenerationFailure(assistantMsgId, "Response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Generation failed", e)
                val friendly = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Fiber could not complete that request."
                handleGenerationFailure(assistantMsgId, friendly)
            }
        }
    }

    private fun handleGenerationFailure(placeholderId: String, message: String) {
        _uiState.update { current ->
            current.copy(
                messages = current.messages.filterNot { it.id == placeholderId && it.content.isBlank() },
                isGenerating = false,
                streamingMessageId = null,
                voiceIsThinking = false,
                errorMessage = message
            )
        }
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        val streamingId = _uiState.value.streamingMessageId
        _uiState.update { current ->
            current.copy(
                messages = if (streamingId != null) {
                    current.messages.filterNot { it.id == streamingId && it.content.isBlank() }
                } else {
                    current.messages
                },
                isGenerating = false,
                streamingMessageId = null,
                voiceIsThinking = false
            )
        }
    }

    fun startInlineDictation() {
        voiceManager.startListening { transcript ->
            val current = _uiState.value.inputText
            val merged = if (current.isBlank()) transcript else "$current $transcript"
            _uiState.update { it.copy(inputText = merged) }
        }
    }

    fun openVoiceOverlay() {
        _uiState.update {
            it.copy(
                isVoiceOverlayOpen = true,
                voiceTranscript = "",
                voiceReplyText = "",
                voiceIsThinking = false,
                errorMessage = null
            )
        }
        listenForVoiceTurn()
    }

    fun closeVoiceOverlay() {
        voiceManager.stopListening()
        voiceManager.stopSpeaking()
        _uiState.update {
            it.copy(
                isVoiceOverlayOpen = false,
                voiceIsThinking = false
            )
        }
    }

    fun listenForVoiceTurn() {
        voiceManager.startListening { transcript ->
            _uiState.update { it.copy(voiceTranscript = transcript) }
            sendMessage(
                overrideText = transcript,
                fromVoice = true,
                autoContinueVoice = true
            )
        }
    }

    fun speakMessage(text: String) {
        _uiState.update { it.copy(speakingMessageId = null) }
        voiceManager.speak(text)
    }

    fun toggleSpeakMessage(messageId: String, text: String) {
        val currentSpeaking = _uiState.value.speakingMessageId
        val activePlayback = voiceState.value is VoiceRuntimeState.Speaking ||
            voiceState.value is VoiceRuntimeState.Synthesizing
        if (currentSpeaking == messageId && activePlayback) {
            voiceManager.stopSpeaking()
            _uiState.update { it.copy(speakingMessageId = null) }
        } else {
            _uiState.update { it.copy(speakingMessageId = messageId) }
            voiceManager.speak(text) {
                _uiState.update { current ->
                    if (current.speakingMessageId == messageId) current.copy(speakingMessageId = null) else current
                }
            }
        }
    }

    fun updateNlpInput(value: String) {
        _uiState.update { it.copy(nlpInputText = value) }
    }

    fun runNlpAnalysis() {
        val text = _uiState.value.nlpInputText.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(nlpState = NlpStudioUiState.Analyzing) }

        viewModelScope.launch {
            try {
                val pref = settings.value
                val model = currentModel()
                val (resolvedKey, resolvedOverride, resolvedEndpoint, resolvedModelName) = resolveEngineCredentials(pref, model)
                val rawResult = aiEngine.analyzeText(
                    inputText = text,
                    modelOption = model,
                    openAiApiKey = resolvedKey,
                    customApiEndpoint = resolvedEndpoint,
                    customModelName = resolvedModelName,
                    customProviderOverride = resolvedOverride
                )
                val cleanResult = if (settings.value.strictNoEmoji) {
                    rawResult.copy(
                        summary = EmojiSanitizer.sanitize(rawResult.summary, true),
                        polishedRewrite = EmojiSanitizer.sanitize(rawResult.polishedRewrite, true),
                        keyEntities = rawResult.keyEntities.map { EmojiSanitizer.sanitize(it, true) },
                        actionItems = rawResult.actionItems.map { EmojiSanitizer.sanitize(it, true) }
                    )
                } else {
                    rawResult
                }
                _uiState.update { it.copy(nlpState = NlpStudioUiState.Success(cleanResult)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NLP analysis failed", e)
                _uiState.update {
                    it.copy(
                        nlpState = NlpStudioUiState.Error(
                            e.localizedMessage ?: "Analysis could not be completed."
                        )
                    )
                }
            }
        }
    }

    fun testVoiceSample() {
        val name = settings.value.userName.ifBlank { "there" }
        voiceManager.speak("Hello $name. Fiber is ready to listen and respond naturally.")
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }

    private data class EngineCredentials(
        val apiKey: String,
        val providerOverride: DetectedApiProvider?,
        val customEndpoint: String,
        val customModelName: String
    )

    private fun resolveEngineCredentials(
        pref: FiberSettings,
        model: FiberModelOption
    ): EngineCredentials {
        val required = model.requiredApiProvider
        if (required != null) {
            val key = pref.keyForProvider(required)
            val matchesActive = pref.activeCustomProvider() == required
            return EngineCredentials(
                apiKey = key,
                providerOverride = required,
                customEndpoint = if (matchesActive) pref.customApiEndpoint else "",
                customModelName = ""
            )
        }
        if (pref.openAiApiKey.isNotBlank()) {
            return EngineCredentials(
                apiKey = pref.openAiApiKey,
                providerOverride = pref.activeCustomProvider(),
                customEndpoint = pref.customApiEndpoint,
                customModelName = pref.customModelName
            )
        }
        val fallbackEntry = pref.providerApiKeys.entries.firstOrNull()
        val fallbackProvider = fallbackEntry?.key?.let { keyName ->
            runCatching { DetectedApiProvider.valueOf(keyName) }.getOrNull()
        }
        return EngineCredentials(
            apiKey = fallbackEntry?.value.orEmpty(),
            providerOverride = fallbackProvider,
            customEndpoint = pref.customApiEndpoint,
            customModelName = pref.customModelName
        )
    }
}
