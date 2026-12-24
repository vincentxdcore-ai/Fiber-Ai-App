package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.voice.VoiceEngine
import com.example.data.voice.VoiceRuntimeState
import com.example.ui.components.FiberRobotMood
import com.example.ui.components.FiberStarburstEmblem
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun LiveVoiceOverlay(
    modelShortName: String,
    voiceEngine: VoiceEngine = VoiceEngine.DEVICE_TTS,
    voiceState: VoiceRuntimeState,
    transcript: String,
    replyText: String,
    isThinking: Boolean,
    errorMessage: String?,
    onStartListening: () -> Unit,
    onInterrupt: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val colors = FiberThemeTokens.colors
    val rmsTarget = when (voiceState) {
        is VoiceRuntimeState.Listening -> voiceState.rmsDb
        is VoiceRuntimeState.Synthesizing -> 0.30f
        is VoiceRuntimeState.Speaking -> 0.45f
        else -> 0f
    }
    val smoothPulse by animateFloatAsState(
        targetValue = rmsTarget,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f),
        label = "voice_pulse"
    )

    val statusLabel = when {
        isThinking -> "Thinking"
        voiceState is VoiceRuntimeState.Synthesizing -> "Fish Audio..."
        voiceState is VoiceRuntimeState.Listening -> "Listening"
        voiceState is VoiceRuntimeState.Speaking -> if (voiceEngine == VoiceEngine.FISH_AUDIO) "Fish Audio Live" else "Speaking"
        voiceState is VoiceRuntimeState.Error -> "Tap mic to retry"
        else -> "Ready"
    }

    val liveCaption = when {
        voiceState is VoiceRuntimeState.Listening && voiceState.partialText.isNotBlank() -> voiceState.partialText
        replyText.isNotBlank() -> replyText
        transcript.isNotBlank() -> transcript
        else -> "Speak naturally. Fiber listens and answers without emojis."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasOuter)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = colors.pill,
                border = BorderStroke(1.dp, colors.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (voiceEngine == VoiceEngine.FISH_AUDIO) "Fish Audio" else "Voice",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (voiceEngine == VoiceEngine.FISH_AUDIO) FiberTerracotta else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = modelShortName,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (isThinking || voiceState is VoiceRuntimeState.Listening || voiceState is VoiceRuntimeState.Synthesizing) {
                    FiberTerracotta
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        // Center reactive filament orb + live caption
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val base = size.minDimension * 0.30f
                    drawCircle(
                        color = FiberTerracotta.copy(alpha = 0.14f + smoothPulse * 0.14f),
                        radius = base + smoothPulse * 56.dp.toPx()
                    )
                    drawCircle(
                        color = FiberTerracotta.copy(alpha = 0.25f),
                        radius = base + 18.dp.toPx() + smoothPulse * 28.dp.toPx(),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                Surface(
                    modifier = Modifier
                        .size(124.dp)
                        .shadow(12.dp, CircleShape, ambientColor = FiberTerracotta.copy(alpha = 0.22f)),
                    shape = CircleShape,
                    color = colors.sheet
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val liveMood = when {
                            isThinking || voiceState is VoiceRuntimeState.Synthesizing -> FiberRobotMood.THINKING
                            voiceState is VoiceRuntimeState.Listening -> FiberRobotMood.LISTENING
                            voiceState is VoiceRuntimeState.Speaking -> FiberRobotMood.SPEAKING
                            voiceState is VoiceRuntimeState.Error -> FiberRobotMood.ALERT
                            else -> FiberRobotMood.HAPPY
                        }
                        FiberStarburstEmblem(
                            size = 96.dp,
                            color = FiberTerracotta,
                            isThinking = isThinking || voiceState is VoiceRuntimeState.Synthesizing,
                            pulseStrength = smoothPulse,
                            mood = liveMood,
                            interactive = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(34.dp))

            Text(
                text = liveCaption,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            val shownError = (voiceState as? VoiceRuntimeState.Error)?.message ?: errorMessage
            if (!shownError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = shownError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Bottom controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                color = if (voiceState is VoiceRuntimeState.Listening) FiberTerracotta else colors.obsidian
            ) {
                IconButton(
                    onClick = {
                        when {
                            isThinking || voiceState is VoiceRuntimeState.Speaking || voiceState is VoiceRuntimeState.Synthesizing -> onInterrupt()
                            voiceState is VoiceRuntimeState.Listening -> onInterrupt()
                            else -> onStartListening()
                        }
                    },
                    modifier = Modifier.testTag("voice_overlay_primary_button")
                ) {
                    val stopVisible = isThinking ||
                        voiceState is VoiceRuntimeState.Speaking ||
                        voiceState is VoiceRuntimeState.Synthesizing ||
                        voiceState is VoiceRuntimeState.Listening
                    Icon(
                        imageVector = if (stopVisible) Icons.Rounded.Stop else Icons.Outlined.Mic,
                        contentDescription = if (stopVisible) "Stop listening or speaking" else "Start listening",
                        tint = if (voiceState is VoiceRuntimeState.Listening) colors.sheet else colors.onObsidian,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.size(64.dp),
                shape = CircleShape,
                color = colors.pill,
                border = BorderStroke(1.dp, colors.border)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("voice_overlay_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "End live voice session",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}
