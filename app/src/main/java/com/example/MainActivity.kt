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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.ai.FiberModelCatalog
import com.example.data.preferences.FiberPreferencesRepository
import com.example.data.preferences.FiberSettings
import com.example.data.preferences.ThemeMode
import com.example.data.remote.UserProfileRepository
import com.example.data.voice.VoiceRuntimeState
import com.example.ui.FiberTab
import com.example.ui.FiberViewModel
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutWithCredentialClear
import com.example.ui.components.ComposerActionsSheet
import com.example.ui.components.FiberBottomNavigation
import com.example.ui.components.FiberComposerBar
import com.example.ui.components.FiberDrawerContent
import com.example.ui.components.FiberTopBar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveVoiceOverlay
import com.example.ui.screens.ModelsAndVoiceScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.FiberTheme
import com.example.ui.theme.FiberThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Firebase before App Check or Auth runs
        FirebaseApp.initializeApp(this)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            FiberAppRoot()
        }
    }
}

@Composable
private fun FiberAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { FiberPreferencesRepository(context.applicationContext) }
    val userProfileRepo = remember(context) { UserProfileRepository(context.applicationContext) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val settingsState by preferences.settings.collectAsStateWithLifecycle(initialValue = null)
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInSettled by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { autoSignInSettled = true },
                onUnauthenticated = { autoSignInSettled = true }
            )
        } else {
            autoSignInSettled = true
        }
    }

    val loadedSettings = settingsState
    val darkTheme = when (loadedSettings?.themeMode ?: ThemeMode.LIGHT) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    FiberTheme(darkTheme = darkTheme) {
        val activeUser = currentUser
        when {
            loadedSettings == null || !autoSignInSettled -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FiberThemeTokens.colors.canvasOuter)
            )
            activeUser == null || !loadedSettings.hasCompletedOnboarding || loadedSettings.unlockedUid != activeUser.uid ->
                OnboardingScreen(
                    currentFirebaseUser = activeUser,
                    userProfileRepository = userProfileRepo,
                    onSessionUnlocked = { uid, email, name, age ->
                        scope.launch {
                            preferences.completeAuthenticatedSession(uid, email, name, age)
                        }
                    }
                )
            else -> key(activeUser.uid) {
                val viewModel: FiberViewModel = viewModel(
                    key = activeUser.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            FiberViewModel(
                                application = app,
                                userProfileRepository = userProfileRepo,
                                currentUserId = activeUser.uid
                            )
                        }
                    }
                )
                FiberMainScaffold(
                    viewModel = viewModel,
                    onSignOut = {
                        viewModel.prepareForSignOut()
                        scope.launch {
                            preferences.resetProfile()
                            signOutWithCredentialClear(credentialManager, scope)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun FiberMainScaffold(
    viewModel: FiberViewModel,
    onSignOut: () -> Unit
) {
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
