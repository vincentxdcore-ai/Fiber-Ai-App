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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiProvider
import com.example.data.ai.FiberModelCatalog
import com.example.data.ai.openAiKeyConfigured
import com.example.data.preferences.FiberSettings
import com.example.data.preferences.ThemeMode
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ModelsAndVoiceScreen(
    settings: FiberSettings,
    onBackToChat: () -> Unit,
    onSelectModel: (String) -> Unit,
    onSaveOpenAiApiKey: (String) -> Unit,
    onClearOpenAiApiKey: () -> Unit,
    onSaveProfile: (String, Int) -> Unit,
    onSignOut: () -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onContinuousVoiceChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onStrictNoEmojiChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onTestVoice: () -> Unit
) {
    BackHandler(onBack = onBackToChat)

    val colors = FiberThemeTokens.colors
    val openAiReady = remember(settings.openAiApiKey) { openAiKeyConfigured(settings.openAiApiKey) }
    var apiKeyDraft by remember(settings.openAiApiKey) { mutableStateOf(settings.openAiApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var nameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    var ageDraft by remember(settings.userAge) { mutableStateOf(settings.userAge?.toString().orEmpty()) }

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
                    text = "Configure built-in real-time AI, OpenAI access, and spoken interaction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // OpenAI Access Status Banner
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (openAiReady) colors.sageSoft else colors.terracottaSoft,
                    border = BorderStroke(
                        1.dp,
                        if (openAiReady) colors.sage.copy(alpha = 0.25f) else FiberTerracotta.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "OpenAI Access",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    settings.openAiApiKey.isNotBlank() -> "Saved on device"
                                    openAiReady -> "Connected"
                                    else -> "Key needed"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = if (openAiReady) colors.sage else FiberTerracotta
                            )
                        }
                        Text(
                            text = if (openAiReady) {
                                "Direct streaming to GPT-4o, GPT-4o mini, and o3-mini is ready. You can update or replace your API key below."
                            } else {
                                "Enter your OpenAI API key below to unlock direct OpenAI streaming. Fiber Core works immediately with no key required."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = apiKeyDraft,
                            onValueChange = { apiKeyDraft = it },
                            singleLine = true,
                            label = { Text("OpenAI API key") },
                            placeholder = { Text("sk-...") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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

                        val trimmedKey = apiKeyDraft.trim()
                        val canSaveKey = trimmedKey.isNotEmpty() &&
                            !trimmedKey.any { it.isWhitespace() } &&
                            trimmedKey != settings.openAiApiKey

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { if (canSaveKey) onSaveOpenAiApiKey(trimmedKey) },
                                enabled = canSaveKey,
                                shape = CircleShape,
                                color = if (canSaveKey) colors.obsidian else colors.border,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_openai_api_key_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (trimmedKey == settings.openAiApiKey && trimmedKey.isNotEmpty()) {
                                            "Key saved"
                                        } else {
                                            "Save API key"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (canSaveKey) colors.onObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (settings.openAiApiKey.isNotBlank()) {
                                Surface(
                                    onClick = {
                                        apiKeyDraft = ""
                                        onClearOpenAiApiKey()
                                    },
                                    shape = CircleShape,
                                    color = colors.sheet,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("clear_openai_api_key_button")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    ) {
                                        Text(
                                            text = "Clear",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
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
                                        Text(
                                            text = if (option.provider == AiProvider.OPENAI) "OpenAI" else "Built-in",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = if (option.provider == AiProvider.OPENAI) FiberTerracotta else colors.inkMuted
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
                                    text = "Preview Fiber voice",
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
