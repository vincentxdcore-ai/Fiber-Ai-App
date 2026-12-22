package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.ai.FiberModelCatalog
import com.example.data.preferences.ThemeMode
import com.example.data.voice.VoiceRuntimeState
import com.example.ui.FiberTab
import com.example.ui.FiberViewModel
import com.example.ui.components.ComposerActionsSheet
import com.example.ui.components.FiberBottomNavigation
import com.example.ui.components.FiberComposerBar
import com.example.ui.components.FiberDrawerContent
import com.example.ui.components.FiberTopBar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveVoiceOverlay
import com.example.ui.screens.ModelsAndVoiceScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.FiberTheme
import com.example.ui.theme.FiberThemeTokens
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FiberAppRoot()
        }
    }
}

@Composable
private fun FiberAppRoot(viewModel: FiberViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    FiberTheme(darkTheme = darkTheme) {
        FiberMainScaffold(viewModel = viewModel)
    }
}

@Composable
private fun FiberMainScaffold(viewModel: FiberViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val artifacts by viewModel.artifacts.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

    val colors = FiberThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var showActionsSheet by remember { mutableStateOf(false) }
    var pendingLiveVoice by remember { mutableStateOf(false) }

    val currentModel = remember(settings.selectedModelId) {
        FiberModelCatalog.findById(settings.selectedModelId)
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingLiveVoice) {
                viewModel.openVoiceOverlay()
            } else {
                viewModel.startInlineDictation()
            }
        } else {
            pendingLiveVoice = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.attachImage(uri.toString())
        }
    }

    fun requestVoiceAccess(liveOverlay: Boolean) {
        pendingLiveVoice = liveOverlay
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (liveOverlay) viewModel.openVoiceOverlay() else viewModel.startInlineDictation()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasOuter)
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                FiberDrawerContent(
                    conversations = conversations,
                    activeConversationId = uiState.activeConversationId,
                    currentModel = currentModel,
                    onNewChat = {
                        scope.launch { drawerState.close() }
                        viewModel.startNewChat()
                    },
                    onSelectConversation = { convo ->
                        scope.launch { drawerState.close() }
                        viewModel.openConversation(convo)
                    },
                    onOpenModels = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(FiberTab.MODELS)
                    },
                    onOpenStudio = {
                        scope.launch { drawerState.close() }
                        viewModel.selectTab(FiberTab.STUDIO)
                    }
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvasOuter)
                    .imePadding()
            ) {
                FiberTopBar(
                    title = if (uiState.activeTab == FiberTab.CHAT && uiState.messages.isNotEmpty()) uiState.activeTitle else "",
                    isIncognito = uiState.isIncognito,
                    isSearchOpen = uiState.isSearchOpen,
                    searchQuery = uiState.searchQuery,
                    showSearchAndIncognito = uiState.activeTab == FiberTab.CHAT || uiState.activeTab == FiberTab.HISTORY,
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onSearchToggle = { open ->
                        viewModel.toggleSearch(open)
                        if (open && uiState.activeTab == FiberTab.CHAT) {
                            viewModel.selectTab(FiberTab.HISTORY)
                        }
                    },
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onIncognitoToggle = {
                        viewModel.selectTab(FiberTab.CHAT)
                        viewModel.toggleIncognito()
                    }
                )

                // Rounded white central sheet matching the reference screenshot
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = colors.sheet
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (uiState.activeTab) {
                            FiberTab.CHAT -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        ChatScreen(
                                            userName = settings.userName,
                                            messages = uiState.messages,
                                            isGenerating = uiState.isGenerating,
                                            streamingMessageId = uiState.streamingMessageId,
                                            isIncognito = uiState.isIncognito,
                                            activeModelShortName = currentModel.shortName,
                                            errorMessage = uiState.errorMessage,
                                            statusNotice = uiState.statusNotice,
                                            onSpeakMessage = viewModel::speakMessage,
                                            onDismissBanner = viewModel::clearError
                                        )
                                    }
                                    FiberComposerBar(
                                        inputText = uiState.inputText,
                                        attachedImageUri = uiState.attachedImageUri,
                                        isGenerating = uiState.isGenerating,
                                        isListening = voiceState is VoiceRuntimeState.Listening && !uiState.isVoiceOverlayOpen,
                                        onInputChange = viewModel::updateInputText,
                                        onRemoveAttachment = { viewModel.attachImage(null) },
                                        onPlusClick = { showActionsSheet = true },
                                        onDictateClick = { requestVoiceAccess(liveOverlay = false) },
                                        onLiveVoiceClick = { requestVoiceAccess(liveOverlay = true) },
                                        onSendClick = { viewModel.sendMessage() },
                                        onStopClick = viewModel::stopGeneration,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                                    )
                                }
                            }

                            FiberTab.HISTORY -> HistoryScreen(
                                conversations = conversations,
                                searchQuery = uiState.searchQuery,
                                onBackToChat = { viewModel.selectTab(FiberTab.CHAT) },
                                onNewChat = viewModel::startNewChat,
                                onOpenConversation = viewModel::openConversation,
                                onTogglePin = viewModel::togglePin,
                                onRename = viewModel::renameConversation,
                                onDelete = viewModel::deleteConversation,
                                onClearAll = viewModel::clearAllHistory
                            )

                            FiberTab.STUDIO -> StudioScreen(
                                nlpInput = uiState.nlpInputText,
                                nlpState = uiState.nlpState,
                                artifacts = artifacts,
                                onBackToChat = { viewModel.selectTab(FiberTab.CHAT) },
                                onNlpInputChange = viewModel::updateNlpInput,
                                onRunAnalysis = viewModel::runNlpAnalysis,
                                onDeleteArtifact = viewModel::deleteArtifact
                            )

                            FiberTab.MODELS -> ModelsAndVoiceScreen(
                                settings = settings,
                                onBackToChat = { viewModel.selectTab(FiberTab.CHAT) },
                                onSelectModel = viewModel::selectModel,
                                onUserNameChange = viewModel::updateUserName,
                                onAutoSpeakChange = viewModel::updateAutoSpeak,
                                onContinuousVoiceChange = viewModel::updateContinuousVoice,
                                onSpeechRateChange = viewModel::updateSpeechRate,
                                onSpeechPitchChange = viewModel::updateSpeechPitch,
                                onStrictNoEmojiChange = viewModel::updateStrictNoEmoji,
                                onThemeModeChange = viewModel::updateThemeMode,
                                onTestVoice = viewModel::testVoiceSample
                            )
                        }
                    }
                }

                FiberBottomNavigation(
                    activeTab = uiState.activeTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier.background(colors.canvasOuter)
                )
            }
        }

        if (showActionsSheet) {
            ComposerActionsSheet(
                currentModelId = settings.selectedModelId,
                onDismiss = { showActionsSheet = false },
                onPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onOpenVoice = { requestVoiceAccess(liveOverlay = true) },
                onApplyQuickAction = { action ->
                    val current = uiState.inputText.trim()
                    viewModel.updateInputText(
                        if (current.isBlank()) action.promptPrefix else action.promptPrefix + current
                    )
                },
                onSelectModel = viewModel::selectModel
            )
        }

        AnimatedVisibility(
            visible = uiState.isVoiceOverlayOpen,
            enter = fadeIn() + slideInVertically { it / 6 },
            exit = fadeOut() + slideOutVertically { it / 6 },
            modifier = Modifier.align(Alignment.Center)
        ) {
            LiveVoiceOverlay(
                modelShortName = currentModel.shortName,
                voiceState = voiceState,
                transcript = uiState.voiceTranscript,
                replyText = uiState.voiceReplyText,
                isThinking = uiState.voiceIsThinking,
                errorMessage = uiState.errorMessage,
                onStartListening = { requestVoiceAccess(liveOverlay = true) },
                onInterrupt = {
                    viewModel.stopGeneration()
                    viewModel.voiceManager.stopListening()
                    viewModel.voiceManager.stopSpeaking()
                },
                onClose = viewModel::closeVoiceOverlay
            )
        }
    }
}
