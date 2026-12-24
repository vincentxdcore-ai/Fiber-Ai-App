package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.FiberTab
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens

@Composable
fun FiberComposerBar(
    inputText: String,
    attachedImageUri: String?,
    isGenerating: Boolean,
    isListening: Boolean,
    isVoiceSpeaking: Boolean = false,
    isActionsSheetOpen: Boolean = false,
    onInputChange: (String) -> Unit,
    onRemoveAttachment: () -> Unit,
    onPlusClick: () -> Unit,
    onDictateClick: () -> Unit,
    onLiveVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FiberThemeTokens.colors
    val hasDraft = inputText.isNotBlank() || attachedImageUri != null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(32.dp),
                ambientColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                spotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
            ),
        shape = RoundedCornerShape(32.dp),
        color = colors.pill,
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!attachedImageUri.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(56.dp)) {
                        AsyncImage(
                            model = attachedImageUri,
                            contentDescription = "Attached image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Surface(
                            shape = CircleShape,
                            color = colors.obsidian,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clickable(onClick = onRemoveAttachment)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove image",
                                tint = colors.onObsidian,
                                modifier = Modifier
                                    .padding(3.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Image attached",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left '+' circular button with smooth rotation reaction
                val plusRotation by animateFloatAsState(
                    targetValue = if (isActionsSheetOpen) 45f else 0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "composer_plus_rotate"
                )
                IconButton(
                    onClick = onPlusClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("composer_add_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isActionsSheetOpen) colors.terracottaSoft else colors.subtleSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_attachment),
                            tint = if (isActionsSheetOpen) FiberTerracotta else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(plusRotation)
                        )
                    }
                }

                // Input field ("Ask Fiber")
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isListening) "Listening..." else stringResource(R.string.ask_fiber_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isListening) FiberTerracotta else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(FiberTerracotta),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ask_fiber_input")
                    )
                }

                // Dictation microphone button with live listening pulse halo
                val micPulseTransition = rememberInfiniteTransition(label = "mic_pulse")
                val micHaloScale by micPulseTransition.animateFloat(
                    initialValue = 0.85f,
                    targetValue = 1.22f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 700),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "mic_halo_scale"
                )
                IconButton(
                    onClick = onDictateClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dictate_mic_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isListening) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .scale(micHaloScale)
                                    .clip(CircleShape)
                                    .background(FiberTerracotta.copy(alpha = 0.18f))
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.cd_voice_dictation),
                            tint = if (isListening) FiberTerracotta else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(23.dp)
                                .scale(if (isListening) 1.08f else 1f)
                        )
                    }
                }

                // Right solid obsidian action circle (Waveform / Send / Stop)
                val primaryButtonScale by animateFloatAsState(
                    targetValue = if (isGenerating || hasDraft || isVoiceSpeaking) 1.05f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "primary_action_scale"
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .scale(primaryButtonScale)
                        .clip(CircleShape)
                        .clickable {
                            when {
                                isGenerating -> onStopClick()
                                hasDraft -> onSendClick()
                                else -> onLiveVoiceClick()
                            }
                        }
                        .testTag(
                            when {
                                isGenerating -> "stop_generation_button"
                                hasDraft -> "send_message_button"
                                else -> "live_voice_button"
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.obsidian),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = when {
                                isGenerating -> 2
                                hasDraft -> 1
                                else -> 0
                            },
                            transitionSpec = { (fadeIn() + scaleIn()) togetherWith (fadeOut() + scaleOut()) },
                            label = "composer_primary_action"
                        ) { mode ->
                            when (mode) {
                                2 -> Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_generation),
                                    tint = colors.onObsidian,
                                    modifier = Modifier.size(20.dp)
                                )
                                1 -> Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = stringResource(R.string.cd_send_message),
                                    tint = colors.onObsidian,
                                    modifier = Modifier.size(22.dp)
                                )
                                else -> VoiceWaveformIcon(
                                    color = colors.onObsidian,
                                    isActive = isListening || isVoiceSpeaking,
                                    modifier = Modifier.size(22.dp)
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
fun FiberBottomNavigation(
    activeTab: FiberTab,
    onSelectTab: (FiberTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FiberThemeTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FiberNavItem(
            selected = activeTab == FiberTab.CHAT,
            contentDescription = stringResource(R.string.cd_tab_chat),
            testTag = "tab_chat",
            onClick = { onSelectTab(FiberTab.CHAT) }
        ) { selected ->
            Icon(
                imageVector = if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }

        FiberNavItem(
            selected = activeTab == FiberTab.HISTORY,
            contentDescription = stringResource(R.string.cd_tab_history),
            testTag = "tab_history",
            onClick = { onSelectTab(FiberTab.HISTORY) }
        ) { selected ->
            HistoryTrayIcon(
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                filled = selected
            )
        }

        FiberNavItem(
            selected = activeTab == FiberTab.STUDIO,
            contentDescription = stringResource(R.string.cd_tab_studio),
            testTag = "tab_studio",
            onClick = { onSelectTab(FiberTab.STUDIO) }
        ) { selected ->
            CodeStudioIcon(
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                filled = selected
            )
        }

        FiberNavItem(
            selected = activeTab == FiberTab.MODELS,
            contentDescription = stringResource(R.string.cd_tab_tools),
            testTag = "tab_models",
            onClick = { onSelectTab(FiberTab.MODELS) }
        ) { selected ->
            LayeredToolsIcon(
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                filled = selected
            )
        }
    }
}

@Composable
private fun FiberNavItem(
    selected: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable (Boolean) -> Unit
) {
    val colors = FiberThemeTokens.colors
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_icon_scale"
    )
    val pillColor by animateColorAsState(
        targetValue = if (selected) colors.navActivePill else colors.canvasOuter,
        animationSpec = tween(220),
        label = "nav_pill_color"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = pillColor,
        modifier = Modifier
            .height(48.dp)
            .width(68.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.scale(iconScale)
        ) {
            icon(selected)
        }
    }
}
