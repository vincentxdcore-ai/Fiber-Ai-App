package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.GreetingHelper
import com.example.data.local.MessageEntity
import com.example.ui.components.FiberMarkdownText
import com.example.ui.components.FiberRobotMood
import com.example.ui.components.FiberStarburstEmblem
import com.example.ui.theme.FiberTerracotta
import com.example.ui.theme.FiberThemeTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
    userName: String,
    messages: List<MessageEntity>,
    isGenerating: Boolean,
    streamingMessageId: String?,
    isIncognito: Boolean,
    isListening: Boolean = false,
    isVoiceSpeaking: Boolean = false,
    speakingMessageId: String? = null,
    activeModelShortName: String,
    errorMessage: String?,
    statusNotice: String?,
    onSpeakMessage: (String, String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val greeting = remember(userName) { GreetingHelper.greetingForTime(userName) }
    var reactionTapCount by remember { mutableIntStateOf(0) }
    var reactionBubble by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reactionTapCount) {
        if (reactionTapCount > 0) {
            val cues = listOf(
                "Robot online and ready to help.",
                "Tap the waveform anytime for Fish Audio Live Voice.",
                "Switch AI engines or add keys in Voice and Engines."
            )
            reactionBubble = cues[(reactionTapCount - 1) % cues.size]
            delay(2800L)
            reactionBubble = null
        }
    }

    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (messages.isEmpty()) {
            val heroMood = when {
                !errorMessage.isNullOrBlank() -> FiberRobotMood.ALERT
                isGenerating -> FiberRobotMood.THINKING
                isListening -> FiberRobotMood.LISTENING
                isVoiceSpeaking -> FiberRobotMood.SPEAKING
                isIncognito -> FiberRobotMood.INCOGNITO
                else -> FiberRobotMood.HAPPY
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FiberStarburstEmblem(
                    size = 104.dp,
                    color = FiberTerracotta,
                    isThinking = isGenerating,
                    mood = heroMood,
                    interactive = true,
                    onTapReaction = { reactionTapCount += 1 }
                )
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                AnimatedVisibility(
                    visible = !reactionBubble.isNullOrBlank(),
                    enter = fadeIn() + scaleIn(initialScale = 0.92f),
                    exit = fadeOut() + scaleOut(targetScale = 0.94f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = FiberThemeTokens.colors.terracottaSoft,
                        border = BorderStroke(1.dp, FiberTerracotta.copy(alpha = 0.35f)),
                        modifier = Modifier.padding(top = 12.dp)
                    ) {
                        Text(
                            text = reactionBubble.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = FiberTerracotta,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
                if (isIncognito) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Private chat is not saved on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    if (msg.role == "user") {
                        UserMessageBubble(msg)
                    } else {
                        AssistantMessageBlock(
                            message = msg,
                            isStreaming = isGenerating && msg.id == streamingMessageId,
                            isSpeakingThisMessage = isVoiceSpeaking && speakingMessageId == msg.id,
                            fallbackModelName = activeModelShortName,
                            onSpeak = { onSpeakMessage(msg.id, msg.content) }
                        )
                    }
                }
            }
        }

        // Subtle inline error / notice banner floating at top of sheet
        if (!errorMessage.isNullOrBlank() || !statusNotice.isNullOrBlank()) {
            val isError = !errorMessage.isNullOrBlank()
            val text = errorMessage ?: statusNotice.orEmpty()
            Surface(
                onClick = onDismissBanner,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .widthIn(max = 560.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (isError) MaterialTheme.colorScheme.errorContainer else FiberThemeTokens.colors.subtleSurface,
                border = BorderStroke(
                    1.dp,
                    if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.25f) else FiberThemeTokens.colors.border
                )
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun UserMessageBubble(message: MessageEntity) {
    val colors = FiberThemeTokens.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        if (!message.imageUri.isNullOrBlank()) {
            AsyncImage(
                model = message.imageUri,
                contentDescription = "Sent image attachment",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
            color = colors.userBubble
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (message.isVoiceInput) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Voice message",
                        tint = FiberTerracotta,
                        modifier = Modifier
                            .size(15.dp)
                            .padding(end = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: MessageEntity,
    isStreaming: Boolean,
    isSpeakingThisMessage: Boolean,
    fallbackModelName: String,
    onSpeak: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    val avatarMood = when {
        isStreaming -> FiberRobotMood.THINKING
        isSpeakingThisMessage -> FiberRobotMood.SPEAKING
        else -> FiberRobotMood.HAPPY
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FiberStarburstEmblem(
                size = 28.dp,
                color = FiberTerracotta,
                isThinking = isStreaming,
                mood = avatarMood,
                interactive = true
            )
            Text(
                text = "Fiber",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val label = message.modelLabel ?: fallbackModelName
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = FiberThemeTokens.colors.inkMuted
                )
            }
        }

        if (message.content.isBlank() && isStreaming) {
            Text(
                text = "Thinking...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FiberMarkdownText(markdown = message.content)
        }

        if (!isStreaming && message.content.isNotBlank()) {
            val copyScale by animateFloatAsState(
                targetValue = if (copied) 1.15f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "copy_icon_scale"
            )
            val speakTransition = rememberInfiniteTransition(label = "speak_icon_pulse")
            val speakPulse by speakTransition.animateFloat(
                initialValue = 0.94f,
                targetValue = 1.14f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "speak_pulse"
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(message.content))
                        copied = true
                    }
                ) {
                    AnimatedContent(
                        targetState = copied,
                        transitionSpec = { (fadeIn() + scaleIn()) togetherWith (fadeOut() + scaleOut()) },
                        label = "copy_icon_swap"
                    ) { isCopied ->
                        Icon(
                            imageVector = if (isCopied) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (isCopied) "Copied reply" else "Copy reply",
                            tint = if (isCopied) FiberThemeTokens.colors.sage else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .scale(copyScale)
                        )
                    }
                }
                AnimatedVisibility(visible = copied) {
                    Text(
                        text = "Copied",
                        style = MaterialTheme.typography.labelSmall,
                        color = FiberThemeTokens.colors.sage,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }

                IconButton(onClick = onSpeak) {
                    Icon(
                        imageVector = if (isSpeakingThisMessage) Icons.Rounded.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (isSpeakingThisMessage) "Stop speaking" else "Read reply aloud",
                        tint = if (isSpeakingThisMessage) FiberTerracotta else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(19.dp)
                            .scale(if (isSpeakingThisMessage) speakPulse else 1f)
                    )
                }
                AnimatedVisibility(visible = isSpeakingThisMessage) {
                    Text(
                        text = "Speaking",
                        style = MaterialTheme.typography.labelSmall,
                        color = FiberTerracotta,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                }

                message.latencyMs?.let { ms ->
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = String.format("%.1fs", ms / 1000f),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = FiberThemeTokens.colors.inkMuted
                    )
                }
            }
        }
    }
}
