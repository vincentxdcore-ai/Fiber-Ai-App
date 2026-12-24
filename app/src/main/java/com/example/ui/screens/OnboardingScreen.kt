package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.GreetingHelper
import com.example.core.PasswordHasher
import com.example.data.remote.UserProfile
import com.example.data.remote.UserProfileRepository
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutWithCredentialClear
import com.example.ui.components.FiberRobotMood
import com.example.ui.components.FiberStarburstEmblem
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class AuthMode(val label: String) {
    SIGN_UP("Sign up"),
    LOG_IN("Log in")
}

private enum class AuthFlowStep {
    GOOGLE_AUTH,
    VERIFY_PASSWORD,
    AGE_AND_NAME,
    GREETING
}

@Composable
fun OnboardingScreen(
    currentFirebaseUser: FirebaseUser?,
    userProfileRepository: UserProfileRepository,
    onSessionUnlocked: (uid: String, email: String, name: String, age: Int) -> Unit
) {
    val colors = FiberThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(AuthMode.SIGN_UP) }
    var step by remember { mutableStateOf(AuthFlowStep.GOOGLE_AUTH) }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var existingProfile by remember { mutableStateOf<UserProfile?>(null) }
    var verifiedUser by remember { mutableStateOf<FirebaseUser?>(currentFirebaseUser) }
    var printedGreeting by remember { mutableStateOf("") }

    fun checkFirestoreAccountAfterGoogleAuth(user: FirebaseUser, preferredMode: AuthMode) {
        scope.launch {
            isBusy = true
            errorMessage = null
            verifiedUser = user
            val googleEmail = user.email.orEmpty().ifBlank { emailInput.trim() }
            if (googleEmail.isNotBlank()) {
                emailInput = googleEmail
            }
            if (nameInput.isBlank() && !user.displayName.isNullOrBlank()) {
                nameInput = user.displayName!!.trim().take(28)
            }

            val profileResult = userProfileRepository.fetchOwnProfile()
            isBusy = false
            profileResult.onSuccess { profile ->
                if (profile != null) {
                    existingProfile = profile
                    val enteredPwd = passwordInput
                    if (enteredPwd.length >= 6 &&
                        PasswordHasher.verify(enteredPwd, profile.passwordHash, profile.passwordSalt)
                    ) {
                        printedGreeting = GreetingHelper.printGreeting(profile.name)
                        statusBanner = if (preferredMode == AuthMode.SIGN_UP) {
                            "Account already exists for ${profile.email}. Logged you in."
                        } else {
                            "Account verified for ${profile.email}."
                        }
                        step = AuthFlowStep.GREETING
                    } else {
                        statusBanner = if (preferredMode == AuthMode.SIGN_UP) {
                            "An account for ${profile.email} already exists. Enter your email password to log in."
                        } else {
                            "Account found for ${profile.email}. Enter your email password to verify."
                        }
                        if (enteredPwd.isNotEmpty()) {
                            errorMessage = "Incorrect password for ${profile.email}."
                            passwordInput = ""
                        }
                        step = AuthFlowStep.VERIFY_PASSWORD
                    }
                } else {
                    existingProfile = null
                    statusBanner = if (preferredMode == AuthMode.LOG_IN) {
                        "No Fiber account exists for $googleEmail yet. Complete sign up below."
                    } else {
                        "Google account verified. Finish setting up your profile."
                    }
                    step = AuthFlowStep.AGE_AND_NAME
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Could not check account status in Firestore."
            }
        }
    }

    // If Firebase user is already signed in when this screen appears (e.g. cold start before unlock),
    // automatically check whether their Firestore profile exists.
    LaunchedEffect(currentFirebaseUser?.uid) {
        val user = currentFirebaseUser
        if (user != null && step == AuthFlowStep.GOOGLE_AUTH && !isBusy) {
            checkFirestoreAccountAfterGoogleAuth(user, AuthMode.LOG_IN)
        }
    }

    fun launchGoogleAuth() {
        val trimmedEmail = emailInput.trim()
        if (trimmedEmail.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            errorMessage = "Enter a valid email address."
            return
        }
        if (passwordInput.isNotEmpty() && passwordInput.length < 6) {
            errorMessage = "Password must be at least 6 characters."
            return
        }
        errorMessage = null
        statusBanner = null
        isBusy = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { user, _ ->
                checkFirestoreAccountAfterGoogleAuth(user, authMode)
            },
            onAuthError = { msg ->
                isBusy = false
                errorMessage = msg
            },
            onAuthCancelled = {
                isBusy = false
            }
        )
    }

    fun switchGoogleAccount() {
        isBusy = true
        errorMessage = null
        statusBanner = null
        signOutWithCredentialClear(credentialManager, scope) {
            verifiedUser = null
            existingProfile = null
            passwordInput = ""
            isBusy = false
            step = AuthFlowStep.GOOGLE_AUTH
        }
    }

    BackHandler(enabled = step != AuthFlowStep.GOOGLE_AUTH) {
        when (step) {
            AuthFlowStep.VERIFY_PASSWORD, AuthFlowStep.AGE_AND_NAME -> switchGoogleAccount()
            AuthFlowStep.GREETING -> {
                if (existingProfile != null) {
                    step = AuthFlowStep.VERIFY_PASSWORD
                } else {
                    step = AuthFlowStep.AGE_AND_NAME
                }
            }
            AuthFlowStep.GOOGLE_AUTH -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasOuter)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .padding(top = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step != AuthFlowStep.GOOGLE_AUTH) {
                    IconButton(
                        onClick = {
                            if (step == AuthFlowStep.GREETING) {
                                step = if (existingProfile != null) AuthFlowStep.VERIFY_PASSWORD else AuthFlowStep.AGE_AND_NAME
                            } else {
                                switchGoogleAccount()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val activeIdx = when (step) {
                        AuthFlowStep.GOOGLE_AUTH -> 0
                        AuthFlowStep.VERIFY_PASSWORD, AuthFlowStep.AGE_AND_NAME -> 1
                        AuthFlowStep.GREETING -> 2
                    }
                    repeat(3) { idx ->
                        val active = idx == activeIdx
                        Surface(
                            shape = CircleShape,
                            color = if (active) FiberTerracotta else colors.border,
                            modifier = Modifier.size(
                                width = if (active) 22.dp else 7.dp,
                                height = 7.dp
                            )
                        ) {}
                    }
                }

                Spacer(modifier = Modifier.size(48.dp))
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = colors.sheet
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (fadeIn() + slideInHorizontally { it / 6 }) togetherWith
                            (fadeOut() + slideOutHorizontally { -it / 6 })
                    },
                    label = "auth_flow_step"
                ) { currentStep ->
                    when (currentStep) {
                        AuthFlowStep.GOOGLE_AUTH -> GoogleAuthEntryStep(
                            mode = authMode,
                            email = emailInput,
                            password = passwordInput,
                            isBusy = isBusy,
                            errorMessage = errorMessage,
                            onModeChange = {
                                authMode = it
                                errorMessage = null
                            },
                            onEmailChange = {
                                emailInput = it
                                errorMessage = null
                            },
                            onPasswordChange = {
                                passwordInput = it
                                errorMessage = null
                            },
                            onContinueWithGoogle = { launchGoogleAuth() }
                        )

                        AuthFlowStep.VERIFY_PASSWORD -> VerifyPasswordStep(
                            email = existingProfile?.email ?: verifiedUser?.email.orEmpty(),
                            password = passwordInput,
                            isBusy = isBusy,
                            statusBanner = statusBanner,
                            errorMessage = errorMessage,
                            onPasswordChange = {
                                passwordInput = it
                                errorMessage = null
                            },
                            onVerify = {
                                val profile = existingProfile ?: return@VerifyPasswordStep
                                if (passwordInput.isEmpty()) {
                                    errorMessage = "Enter your email password."
                                    return@VerifyPasswordStep
                                }
                                if (PasswordHasher.verify(passwordInput, profile.passwordHash, profile.passwordSalt)) {
                                    errorMessage = null
                                    printedGreeting = GreetingHelper.printGreeting(profile.name)
                                    step = AuthFlowStep.GREETING
                                } else {
                                    errorMessage = "Incorrect password for ${profile.email}."
                                }
                            },
                            onSwitchAccount = { switchGoogleAccount() }
                        )

                        AuthFlowStep.AGE_AND_NAME -> AgeAndNameStep(
                            verifiedEmail = verifiedUser?.email.orEmpty().ifBlank { emailInput.trim() },
                            ageText = ageText,
                            name = nameInput,
                            password = passwordInput,
                            isBusy = isBusy,
                            statusBanner = statusBanner,
                            errorMessage = errorMessage,
                            onAgeChange = { raw ->
                                if (raw.length <= 3 && raw.all { it.isDigit() }) {
                                    ageText = raw
                                    errorMessage = null
                                }
                            },
                            onNameChange = { raw ->
                                nameInput = raw.take(40)
                                errorMessage = null
                            },
                            onPasswordChange = {
                                passwordInput = it
                                errorMessage = null
                            },
                            onCreateAccount = {
                                val user = verifiedUser
                                val parsedAge = ageText.toIntOrNull()
                                val cleanName = nameInput.trim()
                                val finalEmail = user?.email.orEmpty().ifBlank { emailInput.trim() }
                                when {
                                    user == null -> {
                                        errorMessage = "Google sign-in expired. Please sign in again."
                                        step = AuthFlowStep.GOOGLE_AUTH
                                    }
                                    parsedAge == null || parsedAge !in 1..120 -> {
                                        errorMessage = "Please enter a valid age between 1 and 120."
                                    }
                                    cleanName.isEmpty() -> {
                                        errorMessage = "Please enter your name."
                                    }
                                    passwordInput.length < 6 -> {
                                        errorMessage = "Please create an email password (at least 6 characters)."
                                    }
                                    else -> {
                                        errorMessage = null
                                        isBusy = true
                                        scope.launch {
                                            val res = userProfileRepository.createOwnProfile(
                                                email = finalEmail,
                                                name = cleanName,
                                                age = parsedAge,
                                                password = passwordInput
                                            )
                                            isBusy = false
                                            res.onSuccess { created ->
                                                existingProfile = created
                                                printedGreeting = GreetingHelper.printGreeting(created.name)
                                                step = AuthFlowStep.GREETING
                                            }.onFailure { err ->
                                                errorMessage = err.localizedMessage ?: "Failed to save account."
                                            }
                                        }
                                    }
                                }
                            },
                            onSwitchAccount = { switchGoogleAccount() }
                        )

                        AuthFlowStep.GREETING -> {
                            val profile = existingProfile
                            val finalName = profile?.name ?: nameInput.trim()
                            val finalAge = profile?.age?.toInt() ?: (ageText.toIntOrNull() ?: 18)
                            val finalEmail = profile?.email ?: verifiedUser?.email.orEmpty()
                            val finalUid = verifiedUser?.uid.orEmpty()
                            GreetingRevealStep(
                                greeting = printedGreeting.ifBlank { GreetingHelper.greetingForTime(finalName) },
                                userName = finalName,
                                email = finalEmail,
                                age = finalAge,
                                onEnterApp = {
                                    if (finalUid.isNotBlank()) {
                                        onSessionUnlocked(finalUid, finalEmail, finalName, finalAge)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleAuthEntryStep(
    mode: AuthMode,
    email: String,
    password: String,
    isBusy: Boolean,
    errorMessage: String?,
    onModeChange: (AuthMode) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onContinueWithGoogle: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        FiberStarburstEmblem(
            size = 90.dp,
            mood = if (isBusy) FiberRobotMood.THINKING else FiberRobotMood.HAPPY,
            interactive = true
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (mode == AuthMode.SIGN_UP) "Sign up with Google" else "Log in to Fiber",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (mode == AuthMode.SIGN_UP) {
                "Connect your official Google Account, set a Fiber email password, and check if your account exists."
            } else {
                "Sign in with your Google Account and email password to verify your Fiber profile."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Sign Up / Log In Mode Switcher
        Surface(
            shape = CircleShape,
            color = colors.subtleSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AuthMode.entries.forEach { tabMode ->
                    val selected = tabMode == mode
                    Surface(
                        onClick = { onModeChange(tabMode) },
                        shape = CircleShape,
                        color = if (selected) colors.sheet else colors.subtleSurface,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auth_mode_${tabMode.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tabMode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedTextField(
            value = email,
            onValueChange = onEmailChange,
            label = { Text("Google email") },
            placeholder = { Text("you@gmail.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_email_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text(if (mode == AuthMode.SIGN_UP) "Create email password" else "Email password") },
            placeholder = { Text("Minimum 6 characters") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auth_password_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Official Google Sign-In / Sign-Up Button via Jetpack Credential Manager
        Surface(
            onClick = { if (!isBusy) onContinueWithGoogle() },
            enabled = !isBusy,
            shape = CircleShape,
            color = colors.obsidian,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("google_signin_button")
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.onObsidian,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Verifying Google account...",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onObsidian
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = colors.sheet,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = FiberTerracotta
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (mode == AuthMode.SIGN_UP) "Sign up with Google" else "Sign in with Google",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onObsidian
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Google verifies your official Google Account securely via Android Credential Manager.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.inkMuted,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VerifyPasswordStep(
    email: String,
    password: String,
    isBusy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onPasswordChange: (String) -> Unit,
    onVerify: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        FiberStarburstEmblem(
            size = 86.dp,
            mood = if (isBusy) FiberRobotMood.THINKING else FiberRobotMood.HAPPY,
            interactive = true
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Confirm your password",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = CircleShape,
            color = colors.subtleSurface,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Text(
                text = email,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        if (!statusBanner.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.terracottaSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = statusBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Email password") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("verify_password_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(22.dp))
        Surface(
            onClick = { if (!isBusy) onVerify() },
            shape = CircleShape,
            color = colors.obsidian,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("verify_password_submit_button")
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Log in",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onObsidian
                )
                Spacer(modifier = Modifier.size(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = colors.onObsidian,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onSwitchAccount) {
            Text("Use another Google account", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AgeAndNameStep(
    verifiedEmail: String,
    ageText: String,
    name: String,
    password: String,
    isBusy: Boolean,
    statusBanner: String?,
    errorMessage: String?,
    onAgeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCreateAccount: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    var showPassword by remember { mutableStateOf(false) }
    val liveGreeting = remember(name) {
        if (name.trim().isNotEmpty()) GreetingHelper.greetingForTime(name) else ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FiberStarburstEmblem(
            size = 78.dp,
            mood = when {
                isBusy -> FiberRobotMood.THINKING
                name.trim().isNotEmpty() -> FiberRobotMood.EXCITED
                else -> FiberRobotMood.HAPPY
            },
            interactive = true
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Finish creating your account",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (verifiedEmail.isNotBlank()) {
            Surface(
                shape = CircleShape,
                color = colors.subtleSurface,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Text(
                    text = verifiedEmail,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
        if (!statusBanner.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusBanner,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        OutlinedTextField(
            value = ageText,
            onValueChange = onAgeChange,
            label = { Text("Your age") },
            placeholder = { Text("e.g. 21") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_age_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Your name") },
            placeholder = { Text("Enter your name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_input")
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = onPasswordChange,
            label = { Text("Email password") },
            placeholder = { Text("Minimum 6 characters") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FiberTerracotta,
                unfocusedBorderColor = colors.border,
                focusedContainerColor = colors.subtleSurface,
                unfocusedContainerColor = colors.subtleSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_password_input")
        )

        AnimatedVisibility(
            visible = liveGreeting.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.terracottaSoft,
                border = BorderStroke(1.dp, FiberTerracotta.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
            ) {
                Text(
                    text = liveGreeting,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            onClick = { if (!isBusy) onCreateAccount() },
            enabled = !isBusy,
            shape = CircleShape,
            color = colors.obsidian,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_profile_continue_button")
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.onObsidian,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Saving account...",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onObsidian
                    )
                } else {
                    Text(
                        text = "Create account",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onObsidian
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.onObsidian,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        TextButton(onClick = onSwitchAccount) {
            Text("Use another Google account", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GreetingRevealStep(
    greeting: String,
    userName: String,
    email: String,
    age: Int,
    onEnterApp: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FiberStarburstEmblem(
            size = 112.dp,
            mood = FiberRobotMood.EXCITED,
            interactive = true
        )
        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = greeting,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("onboarding_printed_greeting")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (email.isNotBlank()) "$userName (Age $age) • $email" else "$userName (Age $age)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(34.dp))
        Surface(
            onClick = onEnterApp,
            shape = CircleShape,
            color = colors.obsidian,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_enter_app_button")
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open Fiber",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onObsidian
                )
                Spacer(modifier = Modifier.size(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = colors.onObsidian,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
