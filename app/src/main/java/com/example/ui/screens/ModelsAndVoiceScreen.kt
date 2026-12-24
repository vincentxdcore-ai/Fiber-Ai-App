package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiProvider
import com.example.data.ai.ApiCheckState
import com.example.data.ai.ApiDetector
import com.example.data.ai.DetectedApiProvider
import com.example.data.ai.FiberModelCatalog
import com.example.data.preferences.FiberSettings
import com.example.data.preferences.ThemeMode
import com.example.data.voice.VoiceEngine
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsAndVoiceScreen(
    settings: FiberSettings,
    apiCheckState: ApiCheckState,
    onBackToChat: () -> Unit,
    onSelectModel: (String) -> Unit,
    onCheckApiOnline: (String, String, DetectedApiProvider?) -> Unit,
    onResetApiCheck: () -> Unit,
    onSaveCustomApiConfig: (String, String, String, DetectedApiProvider?) -> Unit,
    onRemoveProviderApiKey: (DetectedApiProvider) -> Unit,
    onClearCustomApiKey: () -> Unit,
    onSaveProfile: (String, Int) -> Unit,
    onSignOut: () -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onContinuousVoiceChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onStrictNoEmojiChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onVoiceEngineChange: (VoiceEngine) -> Unit,
    onFishAudioReferenceIdChange: (String) -> Unit,
    onFishAudioModelChange: (String) -> Unit,
    onTestVoice: () -> Unit
) {
    BackHandler(onBack = onBackToChat)

    val colors = FiberThemeTokens.colors
    val clipboard = LocalClipboardManager.current

    // Blank box by default — never pre-filled with any existing or bundled key.
    var apiKeyDraft by remember { mutableStateOf("") }
    var selectedProviderOverride by remember { mutableStateOf<DetectedApiProvider?>(null) }
    var endpointDraft by remember(settings.customApiEndpoint) { mutableStateOf(settings.customApiEndpoint) }
    var modelDraft by remember(settings.customModelName) { mutableStateOf(settings.customModelName) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAdvancedFields by remember { mutableStateOf(false) }

    var nameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    var ageDraft by remember(settings.userAge) { mutableStateOf(settings.userAge?.toString().orEmpty()) }

    val draftDetection = remember(apiKeyDraft, endpointDraft, selectedProviderOverride) {
        ApiDetector.detectProvider(apiKeyDraft, endpointDraft, selectedProviderOverride)
    }
    val savedProviders = remember(
        settings.providerApiKeys,
        settings.openAiApiKey,
        settings.customApiEndpoint,
        settings.customProviderName
    ) {
        DetectedApiProvider.selectableProviders.mapNotNull { provider ->
            val storedKey = settings.keyForProvider(provider)
            if (storedKey.isNotBlank()) provider to storedKey else null
        }
    }

    LaunchedEffect(apiCheckState) {
        if (apiCheckState is ApiCheckState.OnlineValid &&
            !apiCheckState.provider.isVoiceProvider &&
            modelDraft.isBlank()
        ) {
            modelDraft = apiCheckState.discoveredModels.firstOrNull()
                ?: apiCheckState.provider.defaultModelId
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Voice and Engines",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Connect your own API key via the protected blank box, check if it is online, or use Fiber Core.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Protected Blank API Box, Reader, Auto-Detector & Live Online Checker
            item {
                val hasProtectedKey = savedProviders.isNotEmpty()
                val cardHighlightSuccess = apiCheckState is ApiCheckState.OnlineValid || hasProtectedKey
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (cardHighlightSuccess) colors.sageSoft else colors.subtleSurface,
                    border = BorderStroke(
                        1.dp,
                        if (cardHighlightSuccess) colors.sage.copy(alpha = 0.30f) else colors.border
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "API Reader & Online Checker",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val statusChipText = when (apiCheckState) {
                                is ApiCheckState.Checking -> "Checking..."
                                is ApiCheckState.OnlineValid -> "Online • ${apiCheckState.latencyMs}ms"
                                is ApiCheckState.OnlineInvalidKey -> "Rejected"
                                is ApiCheckState.OnlineRateLimited -> "Rate-limited"
                                is ApiCheckState.OfflineOrError -> "Offline"
                                ApiCheckState.Idle -> when {
                                    hasProtectedKey -> "${savedProviders.size} protected"
                                    draftDetection.provider != DetectedApiProvider.UNKNOWN -> draftDetection.provider.shortBadge
                                    else -> "Blank box"
                                }
                            }
                            val statusChipColor = when (apiCheckState) {
                                is ApiCheckState.OnlineValid -> colors.sage
                                is ApiCheckState.OnlineInvalidKey,
                                is ApiCheckState.OfflineOrError -> MaterialTheme.colorScheme.error
                                is ApiCheckState.OnlineRateLimited,
                                is ApiCheckState.Checking -> FiberTerracotta
                                ApiCheckState.Idle -> if (hasProtectedKey) colors.sage else FiberTerracotta
                            }
                            Text(
                                text = statusChipText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = statusChipColor,
                                modifier = Modifier.testTag("api_status_badge")
                            )
                        }

                        Text(
                            text = "Paste an API key below (Claude, Gemini, ChatGPT, Grok, Meta AI, DeepSeek, Groq, Mistral, Perplexity, etc.) to auto-detect and test online. Keys stay encrypted on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                val autoSelected = selectedProviderOverride == null
                                Surface(
                                    onClick = {
                                        selectedProviderOverride = null
                                        onResetApiCheck()
                                    },
                                    shape = CircleShape,
                                    color = if (autoSelected) colors.obsidian else colors.sheet,
                                    border = BorderStroke(1.dp, if (autoSelected) colors.obsidian else colors.border),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("provider_chip_AUTO")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = "Auto-detect",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (autoSelected) colors.onObsidian else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            items(DetectedApiProvider.selectableProviders, key = { it.name }) { provider ->
                                val isPicked = selectedProviderOverride == provider
                                val hasKeySaved = savedProviders.any { it.first == provider }
                                Surface(
                                    onClick = {
                                        selectedProviderOverride = if (isPicked) null else provider
                                        onResetApiCheck()
                                    },
                                    shape = CircleShape,
                                    color = when {
                                        isPicked -> colors.terracottaSoft
                                        hasKeySaved -> colors.sageSoft
                                        else -> colors.sheet
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isPicked -> FiberTerracotta
                                            hasKeySaved -> colors.sage.copy(alpha = 0.5f)
                                            else -> colors.border
                                        }
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("provider_chip_${provider.name}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = if (hasKeySaved) "${provider.shortBadge} *" else provider.shortBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (savedProviders.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                savedProviders.forEach { (provider, storedKey) ->
                                    val isCurrentCustom = settings.activeCustomProvider() == provider
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.sheet,
                                        border = BorderStroke(1.dp, colors.sage.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${provider.displayName} (${ApiDetector.maskKey(storedKey)})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                val subText = if (isCurrentCustom && settings.customModelName.isNotBlank()) {
                                                    "Model: ${settings.customModelName}"
                                                } else {
                                                    "Default: ${provider.defaultModelId}"
                                                }
                                                Text(
                                                    text = subText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    val checkEndpoint = if (isCurrentCustom) settings.customApiEndpoint else ""
                                                    onCheckApiOnline(storedKey, checkEndpoint, provider)
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Check", color = colors.sage)
                                            }
                                            TextButton(
                                                onClick = {
                                                    apiKeyDraft = ""
                                                    onRemoveProviderApiKey(provider)
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("clear_provider_${provider.name}")
                                            ) {
                                                Text("Remove", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                                if (savedProviders.size > 1) {
                                    TextButton(
                                        onClick = {
                                            apiKeyDraft = ""
                                            onClearCustomApiKey()
                                        },
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .height(48.dp)
                                            .testTag("clear_openai_api_key_button")
                                    ) {
                                        Text("Clear all saved keys", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = {
                                apiKeyDraft = it
                                onResetApiCheck()
                            },
                            singleLine = true,
                            label = { Text("API key box (blank)") },
                            placeholder = {
                                val hint = selectedProviderOverride?.keyPrefixHint?.takeIf { it.isNotBlank() }
                                Text(
                                    if (hint != null) "Paste $hint"
                                    else "Paste Claude, Gemini, ChatGPT, Grok, Meta AI, or any key"
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val clip = clipboard.getText()?.text.orEmpty()
                                            if (clip.isNotBlank()) {
                                                apiKeyDraft = clip
                                                onResetApiCheck()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentPaste,
                                            contentDescription = "Paste API key",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(
                                            imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FiberTerracotta,
                                unfocusedBorderColor = colors.border,
                                focusedContainerColor = colors.sheet,
                                unfocusedContainerColor = colors.sheet
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("openai_api_key_input")
                        )

                        if (apiKeyDraft.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.sheet,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = draftDetection.confidenceLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (draftDetection.provider != DetectedApiProvider.UNKNOWN) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        FiberTerracotta
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                        .testTag("api_auto_detect_label")
                                )
                            }
                        }

                        // Live Online Check Status Card
                        when (apiCheckState) {
                            is ApiCheckState.OnlineValid -> {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.sheet,
                                    border = BorderStroke(1.dp, colors.sage.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = apiCheckState.summary,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.sage,
                                            modifier = Modifier.testTag("api_online_result_text")
                                        )
                                        if (apiCheckState.discoveredModels.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                apiCheckState.discoveredModels.take(6).forEach { modelId ->
                                                    val isFishVoice = apiCheckState.provider == DetectedApiProvider.FISH_AUDIO
                                                    val isPicked = if (isFishVoice) {
                                                        settings.fishAudioReferenceId == modelId
                                                    } else {
                                                        modelDraft == modelId
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            if (isFishVoice) {
                                                                onFishAudioReferenceIdChange(modelId)
                                                            } else {
                                                                modelDraft = modelId
                                                            }
                                                        },
                                                        shape = CircleShape,
                                                        color = if (isPicked) colors.terracottaSoft else colors.subtleSurface,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isPicked) FiberTerracotta else colors.border
                                                        ),
                                                        modifier = Modifier.height(48.dp)
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.padding(horizontal = 12.dp)
                                                        ) {
                                                            Text(
                                                                text = modelId,
                                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is ApiCheckState.OnlineInvalidKey -> {
                                Text(
                                    text = apiCheckState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("api_online_result_text")
                                )
                            }
                            is ApiCheckState.OnlineRateLimited -> {
                                Text(
                                    text = apiCheckState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FiberTerracotta,
                                    modifier = Modifier.testTag("api_online_result_text")
                                )
                            }
                            is ApiCheckState.OfflineOrError -> {
                                Text(
                                    text = apiCheckState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("api_online_result_text")
                                )
                            }
                            is ApiCheckState.Checking, ApiCheckState.Idle -> Unit
                        }

                        TextButton(
                            onClick = { showAdvancedFields = !showAdvancedFields },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text(
                                text = if (showAdvancedFields) "Hide endpoint & model ID" else "Endpoint & model ID (optional)",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showAdvancedFields) {
                            OutlinedTextField(
                                value = modelDraft,
                                onValueChange = { modelDraft = it },
                                singleLine = true,
                                label = { Text("Model ID (auto-detected if blank)") },
                                placeholder = {
                                    Text(
                                        draftDetection.provider.defaultModelId
                                            .ifBlank { "e.g. gpt-4o-mini, claude-3-5-sonnet-latest" }
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FiberTerracotta,
                                    unfocusedBorderColor = colors.border,
                                    focusedContainerColor = colors.sheet,
                                    unfocusedContainerColor = colors.sheet
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = endpointDraft,
                                onValueChange = {
                                    endpointDraft = it
                                    onResetApiCheck()
                                },
                                singleLine = true,
                                label = { Text("Custom HTTPS base URL (optional)") },
                                placeholder = { Text("https://api.openai.com/v1") },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FiberTerracotta,
                                    unfocusedBorderColor = colors.border,
                                    focusedContainerColor = colors.sheet,
                                    unfocusedContainerColor = colors.sheet
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        val fallbackSaved = savedProviders.firstOrNull()
                        val keyForCheck = when {
                            apiKeyDraft.isNotBlank() -> apiKeyDraft
                            settings.openAiApiKey.isNotBlank() -> settings.openAiApiKey
                            else -> fallbackSaved?.second.orEmpty()
                        }
                        val providerForCheck = when {
                            apiKeyDraft.isNotBlank() -> selectedProviderOverride
                            settings.openAiApiKey.isNotBlank() -> selectedProviderOverride ?: settings.activeCustomProvider()
                            else -> fallbackSaved?.first
                        }
                        val isChecking = apiCheckState is ApiCheckState.Checking
                        val canCheck = !isChecking && ApiDetector.extractCleanKey(keyForCheck).isNotEmpty()
                        val canSave = ApiDetector.extractCleanKey(apiKeyDraft).isNotEmpty() &&
                            draftDetection.provider != DetectedApiProvider.UNKNOWN

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    if (canCheck) onCheckApiOnline(keyForCheck, endpointDraft, providerForCheck)
                                },
                                enabled = canCheck,
                                shape = CircleShape,
                                color = colors.sheet,
                                border = BorderStroke(1.dp, if (canCheck) FiberTerracotta else colors.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("check_api_online_button")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isChecking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = FiberTerracotta
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = if (isChecking) "Checking..." else "Check online",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (canCheck) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (canSave) {
                                        onSaveCustomApiConfig(apiKeyDraft, endpointDraft, modelDraft, selectedProviderOverride)
                                        apiKeyDraft = ""
                                    }
                                },
                                enabled = canSave,
                                shape = CircleShape,
                                color = if (canSave) colors.obsidian else colors.border,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_openai_api_key_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Save & use model",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (canSave) colors.onObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Model Catalog
            item {
                Text(
                    text = "Model selection",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FiberModelCatalog.all.forEach { option ->
                        val selected = settings.selectedModelId == option.id
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) colors.terracottaSoft else colors.subtleSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) FiberTerracotta.copy(alpha = 0.5f) else colors.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectModel(option.id) }
                                .testTag("model_option_${option.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val available = option.isAvailable(settings)
                                        val badgeText = when {
                                            option.provider == AiProvider.GEMINI_BUILTIN -> "Built-in"
                                            option.provider == AiProvider.CUSTOM_API ->
                                                settings.activeCustomProvider()?.shortBadge
                                                    ?: if (savedProviders.isNotEmpty()) "Ready" else "Blank box"
                                            available -> "Ready"
                                            else -> "Needs ${option.requiredApiProvider?.shortBadge ?: "API"}"
                                        }
                                        val badgeColor = when {
                                            option.provider == AiProvider.GEMINI_BUILTIN -> colors.inkMuted
                                            available -> colors.sage
                                            else -> FiberTerracotta
                                        }
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = badgeColor
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Active model",
                                        tint = FiberTerracotta,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Conversational style & Emoji-free policy
            item {
                Text(
                    text = "Conversation style",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ToggleRow(
                            title = "Strict no-emoji mode",
                            subtitle = "Keeps Fiber direct, articulate, and free of bot-like emojis.",
                            checked = settings.strictNoEmoji,
                            onCheckedChange = onStrictNoEmojiChange,
                            testTag = "toggle_no_emoji"
                        )

                        if (settings.userEmail.isNotBlank()) {
                            Text(
                                text = "Google account: ${settings.userEmail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it.take(40) },
                            singleLine = true,
                            label = { Text("Name") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FiberTerracotta,
                                unfocusedBorderColor = colors.border,
                                focusedContainerColor = colors.sheet,
                                unfocusedContainerColor = colors.sheet
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_name_input")
                        )

                        OutlinedTextField(
                            value = ageDraft,
                            onValueChange = { raw ->
                                if (raw.length <= 3 && raw.all { it.isDigit() }) {
                                    ageDraft = raw
                                }
                            },
                            singleLine = true,
                            label = { Text("Age") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FiberTerracotta,
                                unfocusedBorderColor = colors.border,
                                focusedContainerColor = colors.sheet,
                                unfocusedContainerColor = colors.sheet
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_age_input")
                        )

                        val validAge = ageDraft.toIntOrNull()?.takeIf { it in 1..120 }
                        val profileValid = nameDraft.trim().isNotEmpty() && validAge != null
                        val profileChanged = nameDraft.trim() != settings.userName || validAge != settings.userAge

                        if (profileChanged) {
                            Surface(
                                onClick = {
                                    validAge?.let { onSaveProfile(nameDraft.trim(), it) }
                                },
                                enabled = profileValid,
                                shape = CircleShape,
                                color = if (profileValid) colors.obsidian else colors.border,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_profile_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (profileValid) "Save profile" else "Enter valid name and age (1-120)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (profileValid) colors.onObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = onSignOut,
                            shape = CircleShape,
                            color = colors.sheet,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("switch_user_signup_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Sign out / Switch Google account",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Voice Interaction Controls
            item {
                Text(
                    text = "Voice interaction",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.subtleSurface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val fishKey = settings.keyForProvider(DetectedApiProvider.FISH_AUDIO)
                        Text(
                            text = "Live voice output",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoiceEngine.entries.forEach { engine ->
                                val active = settings.voiceEngine == engine
                                Surface(
                                    onClick = { onVoiceEngineChange(engine) },
                                    shape = CircleShape,
                                    color = if (active) colors.obsidian else colors.sheet,
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) colors.obsidian else colors.border
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("voice_engine_${engine.name}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = engine.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) colors.onObsidian else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (settings.voiceEngine == VoiceEngine.FISH_AUDIO || fishKey.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.sheet,
                                border = BorderStroke(
                                    1.dp,
                                    if (fishKey.isNotBlank()) colors.sage.copy(alpha = 0.4f) else FiberTerracotta.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (fishKey.isNotBlank()) {
                                            "Fish Audio Live Voice ready (${ApiDetector.maskKey(fishKey)})"
                                        } else {
                                            "Paste your Fish Audio API key in the blank box above and tap Fish Audio."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (fishKey.isNotBlank()) colors.sage else FiberTerracotta
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("s1", "speech-1.6", "speech-1.5").forEach { fishModelId ->
                                            val picked = settings.fishAudioModel == fishModelId
                                            Surface(
                                                onClick = { onFishAudioModelChange(fishModelId) },
                                                shape = CircleShape,
                                                color = if (picked) colors.terracottaSoft else colors.subtleSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (picked) FiberTerracotta else colors.border
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = fishModelId,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    var fishRefDraft by remember {
                                        mutableStateOf(settings.fishAudioReferenceId)
                                    }
                                    LaunchedEffect(settings.fishAudioReferenceId) {
                                        if (settings.fishAudioReferenceId != fishRefDraft) {
                                            fishRefDraft = settings.fishAudioReferenceId
                                        }
                                    }
                                    OutlinedTextField(
                                        value = fishRefDraft,
                                        onValueChange = {
                                            fishRefDraft = it
                                            onFishAudioReferenceIdChange(it)
                                        },
                                        singleLine = true,
                                        label = { Text("Fish Audio Voice ID") },
                                        placeholder = { Text("Paste reference_id or leave blank") },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = FiberTerracotta,
                                            unfocusedBorderColor = colors.border,
                                            focusedContainerColor = colors.subtleSurface,
                                            unfocusedContainerColor = colors.subtleSurface
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("fish_audio_ref_input")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val isDefaultVoice =
                                            settings.fishAudioReferenceId == FiberSettings.DEFAULT_FISH_AUDIO_REFERENCE_ID
                                        Surface(
                                            onClick = {
                                                onFishAudioReferenceIdChange(
                                                    FiberSettings.DEFAULT_FISH_AUDIO_REFERENCE_ID
                                                )
                                            },
                                            shape = CircleShape,
                                            color = if (isDefaultVoice) colors.terracottaSoft else colors.subtleSurface,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isDefaultVoice) FiberTerracotta else colors.border
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "Voice 8ccfe371",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        if (settings.fishAudioReferenceId.isNotBlank()) {
                                            TextButton(
                                                onClick = { onFishAudioReferenceIdChange("") },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Clear ID", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        ToggleRow(
                            title = "Speak chat replies aloud",
                            subtitle = "Automatically read answers after text generation finishes.",
                            checked = settings.autoSpeakReplies,
                            onCheckedChange = onAutoSpeakChange,
                            testTag = "toggle_auto_speak"
                        )
                        ToggleRow(
                            title = "Hands-free live loop",
                            subtitle = "Listen again automatically after Fiber finishes speaking.",
                            checked = settings.continuousVoice,
                            onCheckedChange = onContinuousVoiceChange,
                            testTag = "toggle_continuous_voice"
                        )

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Speech rate", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    String.format("%.1fx", settings.speechRate),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = settings.speechRate,
                                onValueChange = onSpeechRateChange,
                                valueRange = 0.7f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = FiberTerracotta,
                                    activeTrackColor = FiberTerracotta
                                )
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Voice pitch", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    String.format("%.2f", settings.speechPitch),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Slider(
                                value = settings.speechPitch,
                                onValueChange = onSpeechPitchChange,
                                valueRange = 0.8f..1.25f,
                                colors = SliderDefaults.colors(
                                    thumbColor = FiberTerracotta,
                                    activeTrackColor = FiberTerracotta
                                )
                            )
                        }

                        Surface(
                            onClick = onTestVoice,
                            shape = CircleShape,
                            color = colors.obsidian,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("test_voice_button")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    tint = colors.onObsidian,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (settings.voiceEngine == VoiceEngine.FISH_AUDIO) {
                                        "Preview Fish Audio live voice"
                                    } else {
                                        "Preview Fiber voice"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onObsidian
                                )
                            }
                        }
                    }
                }
            }

            // Appearance Selector
            item {
                Text(
                    text = "Appearance",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = settings.themeMode == mode
                        Surface(
                            onClick = { onThemeModeChange(mode) },
                            shape = CircleShape,
                            color = if (active) colors.obsidian else colors.subtleSurface,
                            border = BorderStroke(1.dp, if (active) colors.obsidian else colors.border),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) colors.onObsidian else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = FiberTerracotta,
                checkedThumbColor = FiberThemeTokens.colors.sheet
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
