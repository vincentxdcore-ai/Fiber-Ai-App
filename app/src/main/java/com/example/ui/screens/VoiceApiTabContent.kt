package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.ApiDetector
import com.example.data.ai.DetectedApiProvider
import com.example.data.preferences.FiberSettings
import com.example.data.voice.VoiceApiProvider
import com.example.data.voice.VoiceEngine
import com.example.data.voice.VoiceRuntimeState
import com.example.data.voice.VoiceScanState
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceApiTabContent(
    settings: FiberSettings,
    voiceState: VoiceRuntimeState,
    voiceScanState: VoiceScanState,
    onVoiceEngineChange: (VoiceEngine) -> Unit,
    onScanVoiceApi: (String, String, String) -> Unit,
    onResetVoiceScan: () -> Unit,
    onSaveVoiceApiConfig: (String, String, String) -> Unit,
    onRemoveVoiceApiKey: () -> Unit,
    onFishAudioModelChange: (String) -> Unit,
    onFishAudioReferenceIdChange: (String) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onContinuousVoiceChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit
) {
    val colors = FiberThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    val savedFishKey = settings.keyForProvider(DetectedApiProvider.FISH_AUDIO)

    // Blank box by default — never pre-filled with any bundled or existing key.
    var voiceApiKeyDraft by remember { mutableStateOf("") }
    var showVoiceKey by remember { mutableStateOf(false) }

    var voiceModelDraft by remember { mutableStateOf(settings.fishAudioModel) }
    LaunchedEffect(settings.fishAudioModel) {
        if (settings.fishAudioModel != voiceModelDraft) {
            voiceModelDraft = settings.fishAudioModel
        }
    }

    var voiceIdDraft by remember { mutableStateOf(settings.fishAudioReferenceId) }
    LaunchedEffect(settings.fishAudioReferenceId) {
        if (settings.fishAudioReferenceId != voiceIdDraft) {
            voiceIdDraft = settings.fishAudioReferenceId
        }
    }

    val isScanning = voiceScanState is VoiceScanState.Scanning
    val keyForScan = voiceApiKeyDraft.ifBlank { savedFishKey }
    val hasAnyKey = ApiDetector.extractCleanKey(keyForScan).isNotEmpty()
    val modelSupportedLocally = VoiceApiProvider.isModelSupported(voiceModelDraft, VoiceApiProvider.FISH_AUDIO)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Voice API Setup & Live Scanner Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (savedFishKey.isNotBlank()) colors.sageSoft else colors.subtleSurface,
            border = BorderStroke(
                1.dp,
                if (savedFishKey.isNotBlank()) colors.sage.copy(alpha = 0.35f) else colors.border
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Voice API & Model Scanner",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val badgeText = when {
                        isScanning -> "Scanning..."
                        voiceScanState is VoiceScanState.Result && voiceScanState.isFullyReady ->
                            "Ready • ${voiceScanState.apiLatencyMs}ms"
                        voiceScanState is VoiceScanState.Result && voiceScanState.apiActive ->
                            "Check model"
                        voiceScanState is VoiceScanState.Result ->
                            "Inactive"
                        savedFishKey.isNotBlank() -> "Key saved"
                        else -> "Blank box"
                    }
                    val badgeColor = when {
                        isScanning -> FiberTerracotta
                        voiceScanState is VoiceScanState.Result && voiceScanState.isFullyReady -> colors.sage
                        voiceScanState is VoiceScanState.Result && voiceScanState.apiActive -> FiberTerracotta
                        voiceScanState is VoiceScanState.Result -> MaterialTheme.colorScheme.error
                        savedFishKey.isNotBlank() -> colors.sage
                        else -> FiberTerracotta
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = badgeColor,
                        modifier = Modifier.testTag("voice_scan_status_badge")
                    )
                }

                Text(
                    text = "Paste your Fish Audio API key, type any voice model and Voice ID, then scan to verify the API is active and the model is found and supported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Saved key strip
                if (savedFishKey.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.sheet,
                        border = BorderStroke(1.dp, colors.sage.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fish Audio (${ApiDetector.maskKey(savedFishKey)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Encrypted on this device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.sage
                                )
                            }
                            TextButton(
                                onClick = {
                                    voiceApiKeyDraft = ""
                                    onRemoveVoiceApiKey()
                                    onResetVoiceScan()
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("remove_voice_api_key_button")
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Typeable Voice API key box (protected blank box)
                OutlinedTextField(
                    value = voiceApiKeyDraft,
                    onValueChange = {
                        voiceApiKeyDraft = it
                        onResetVoiceScan()
                    },
                    singleLine = true,
                    label = { Text("Voice API key box (blank)") },
                    placeholder = { Text("Paste your Fish Audio API key") },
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
                                        voiceApiKeyDraft = clip
                                        onResetVoiceScan()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentPaste,
                                    contentDescription = "Paste voice API key",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { showVoiceKey = !showVoiceKey }) {
                                Icon(
                                    imageVector = if (showVoiceKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showVoiceKey) "Hide voice API key" else "Show voice API key",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    visualTransformation = if (showVoiceKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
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
                        .testTag("voice_api_key_input")
                )

                // Typeable Voice Model box + quick model chips
                OutlinedTextField(
                    value = voiceModelDraft,
                    onValueChange = {
                        voiceModelDraft = it
                        onFishAudioModelChange(it)
                        onResetVoiceScan()
                    },
                    singleLine = true,
                    label = { Text("Voice model (typeable)") },
                    placeholder = { Text(VoiceApiProvider.FISH_AUDIO.modelPlaceholder) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    supportingText = {
                        Text(
                            text = if (modelSupportedLocally) {
                                "Supported Fish Audio model"
                            } else {
                                "Custom model — tap Scan to check"
                            },
                            color = if (modelSupportedLocally) colors.sage else FiberTerracotta
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next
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
                        .testTag("voice_model_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceApiProvider.FISH_AUDIO.supportedModels.forEach { presetModel ->
                        val picked = voiceModelDraft.trim().equals(presetModel, ignoreCase = true)
                        Surface(
                            onClick = {
                                voiceModelDraft = presetModel
                                onFishAudioModelChange(presetModel)
                                onResetVoiceScan()
                            },
                            shape = CircleShape,
                            color = if (picked) colors.terracottaSoft else colors.sheet,
                            border = BorderStroke(1.dp, if (picked) FiberTerracotta else colors.border),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("voice_model_chip_$presetModel")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = presetModel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Typeable Voice ID (reference_id) box
                OutlinedTextField(
                    value = voiceIdDraft,
                    onValueChange = {
                        voiceIdDraft = it
                        onFishAudioReferenceIdChange(it)
                        onResetVoiceScan()
                    },
                    singleLine = true,
                    label = { Text(VoiceApiProvider.FISH_AUDIO.voiceIdLabel) },
                    placeholder = { Text(VoiceApiProvider.FISH_AUDIO.voiceIdPlaceholder) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val clip = clipboard.getText()?.text.orEmpty().trim()
                                if (clip.isNotBlank()) {
                                    voiceIdDraft = clip
                                    onFishAudioReferenceIdChange(clip)
                                    onResetVoiceScan()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = "Paste voice ID",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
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
                        .testTag("fish_audio_ref_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isDefaultVoice =
                        voiceIdDraft.trim() == FiberSettings.DEFAULT_FISH_AUDIO_REFERENCE_ID
                    Surface(
                        onClick = {
                            voiceIdDraft = FiberSettings.DEFAULT_FISH_AUDIO_REFERENCE_ID
                            onFishAudioReferenceIdChange(FiberSettings.DEFAULT_FISH_AUDIO_REFERENCE_ID)
                            onResetVoiceScan()
                        },
                        shape = CircleShape,
                        color = if (isDefaultVoice) colors.terracottaSoft else colors.sheet,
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
                                text = "Use default voice (8ccfe371)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (voiceIdDraft.isNotBlank()) {
                        TextButton(
                            onClick = {
                                voiceIdDraft = ""
                                onFishAudioReferenceIdChange("")
                                onResetVoiceScan()
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Scan + Save buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            onScanVoiceApi(keyForScan, voiceModelDraft, voiceIdDraft)
                        },
                        enabled = !isScanning,
                        shape = CircleShape,
                        color = colors.sheet,
                        border = BorderStroke(1.dp, FiberTerracotta),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_voice_api_button")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = FiberTerracotta
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Scanning...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Radar,
                                    contentDescription = null,
                                    tint = FiberTerracotta,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Scan voice",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = {
                            if (hasAnyKey) {
                                onSaveVoiceApiConfig(voiceApiKeyDraft, voiceModelDraft, voiceIdDraft)
                                voiceApiKeyDraft = ""
                            }
                        },
                        enabled = hasAnyKey,
                        shape = CircleShape,
                        color = if (hasAnyKey) colors.obsidian else colors.border,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_voice_api_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Save & activate",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasAnyKey) colors.onObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Detailed live scanner report card
                if (voiceScanState is VoiceScanState.Result) {
                    VoiceScanReportCard(
                        result = voiceScanState,
                        currentVoiceId = voiceIdDraft.trim(),
                        onPickVoice = { pickedId ->
                            voiceIdDraft = pickedId
                            onFishAudioReferenceIdChange(pickedId)
                        }
                    )
                }
            }
        }

        // Live Voice Engine & Playback Controls Card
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

                // Live voice runtime error or status right inside the Voice tab!
                when (voiceState) {
                    is VoiceRuntimeState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = voiceState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("voice_runtime_error_banner")
                            )
                        }
                    }
                    is VoiceRuntimeState.Synthesizing -> {
                        Text(
                            text = if (settings.voiceEngine == VoiceEngine.FISH_AUDIO) {
                                "Synthesizing audio with Fish Audio (${voiceModelDraft.ifBlank { "s1" }})..."
                            } else {
                                "Preparing device voice..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = FiberTerracotta
                        )
                    }
                    is VoiceRuntimeState.Speaking -> {
                        Text(
                            text = "Playing live voice...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.sage
                        )
                    }
                    else -> Unit
                }

                VoiceToggleRow(
                    title = "Speak chat replies aloud",
                    subtitle = "Automatically read answers after generation finishes.",
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = onAutoSpeakChange,
                    testTag = "toggle_auto_speak"
                )
                VoiceToggleRow(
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
                                "Test Fish Audio live voice"
                            } else {
                                "Test device voice"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onObsidian
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceScanReportCard(
    result: VoiceScanState.Result,
    currentVoiceId: String,
    onPickVoice: (String) -> Unit
) {
    val colors = FiberThemeTokens.colors
    val borderColor = when {
        result.isFullyReady -> colors.sage.copy(alpha = 0.55f)
        result.apiActive -> FiberTerracotta.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.sheet,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_scan_report_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = result.summary,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    result.isFullyReady -> colors.sage
                    result.apiActive -> FiberTerracotta
                    else -> MaterialTheme.colorScheme.error
                },
                modifier = Modifier.testTag("voice_scan_summary_text")
            )

            // 1. API Active row
            ScanCheckRow(
                label = "API status",
                detail = if (result.apiActive) {
                    val credit = result.creditBalance?.let { " • credit: $it" }.orEmpty()
                    "Active (${result.apiLatencyMs}ms)$credit"
                } else {
                    result.errorMessage ?: "Inactive"
                },
                ok = result.apiActive
            )

            // 2. Voice Model Supported row
            ScanCheckRow(
                label = "Voice model (${result.modelName})",
                detail = if (result.modelSupported) "Supported" else "Not recognized",
                ok = result.modelSupported
            )

            // 3. Voice ID Found row
            val voiceOk: Boolean? = when {
                result.voiceId.isBlank() -> true
                else -> result.voiceFound
            }
            ScanCheckRow(
                label = if (result.voiceId.isBlank()) "Voice ID" else "Voice ID (${result.voiceId.take(12)})",
                detail = result.voiceStatusNote,
                ok = voiceOk
            )

            if (result.discoveredVoices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Found voices (tap to use)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result.discoveredVoices.take(6).forEach { voice ->
                        val picked = currentVoiceId == voice.id
                        Surface(
                            onClick = { onPickVoice(voice.id) },
                            shape = CircleShape,
                            color = if (picked) colors.terracottaSoft else colors.subtleSurface,
                            border = BorderStroke(
                                1.dp,
                                if (picked) FiberTerracotta else colors.border
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = voice.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun ScanCheckRow(
    label: String,
    detail: String,
    ok: Boolean?
) {
    val colors = FiberThemeTokens.colors
    val tint: Color = when (ok) {
        true -> colors.sage
        false -> MaterialTheme.colorScheme.error
        null -> FiberTerracotta
    }
    val icon = when (ok) {
        true -> Icons.Rounded.CheckCircle
        false -> Icons.Rounded.ErrorOutline
        null -> Icons.Rounded.WarningAmber
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = tint
            )
        }
    }
}

@Composable
private fun VoiceToggleRow(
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
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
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
