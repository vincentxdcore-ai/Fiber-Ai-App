package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FiberTerracotta
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FiberRobotMood {
    HAPPY,
    LISTENING,
    THINKING,
    SPEAKING,
    INCOGNITO,
    EXCITED,
    ALERT
}

private val RobotShellSilver = Color(0xFF8B93B2)
private val RobotShellHighlight = Color(0xFFB5BCD6)
private val RobotVisorNavy = Color(0xFF1E2438)
private val RobotCyanGlow = Color(0xFF34C8F6)
private val RobotGoldAccent = Color(0xFFF0C44B)
private val RobotAlertAmber = Color(0xFFE8873E)

/**
 * Interactive vector Fiber robot mascot with state-driven expressions, natural blinking,
 * speech equalizer mouth, antenna beacons, and tap reactions.
 */
@Composable
fun FiberStarburstEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    color: Color = FiberTerracotta,
    isThinking: Boolean = false,
    pulseStrength: Float = 0f,
    mood: FiberRobotMood? = null,
    interactive: Boolean = false,
    onTapReaction: (() -> Unit)? = null,
    contentDescriptionText: String = "Fiber robot icon"
) {
    val haptics = LocalHapticFeedback.current
    var tapCount by remember { mutableIntStateOf(0) }
    var excitedUntilMs by remember { mutableLongStateOf(0L) }
    var isLocalExcited by remember { mutableStateOf(false) }
    var isBlinking by remember { mutableStateOf(false) }

    LaunchedEffect(tapCount) {
        if (tapCount > 0) {
            isLocalExcited = true
            val currentTrigger = System.currentTimeMillis() + 1250L
            excitedUntilMs = currentTrigger
            delay(1250L)
            if (excitedUntilMs == currentTrigger) {
                isLocalExcited = false
            }
        }
    }

    val baseMood = mood ?: if (isThinking) FiberRobotMood.THINKING else FiberRobotMood.HAPPY
    val effectiveMood = if (isLocalExcited) FiberRobotMood.EXCITED else baseMood

    LaunchedEffect(effectiveMood) {
        if (effectiveMood == FiberRobotMood.HAPPY ||
            effectiveMood == FiberRobotMood.LISTENING ||
            effectiveMood == FiberRobotMood.SPEAKING
        ) {
            while (true) {
                delay(3300L)
                isBlinking = true
                delay(130L)
                isBlinking = false
            }
        } else {
            isBlinking = false
        }
    }

    val infinite = rememberInfiniteTransition(label = "fiber_robot_motion")
    val idleBob by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_bob"
    )
    val thinkPhase by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_think"
    )
    val talkPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 640, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "robot_talk"
    )
    val sparkleAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "robot_sparkle"
    )

    val targetScale = when {
        effectiveMood == FiberRobotMood.EXCITED -> 1.12f
        pulseStrength > 0.01f -> 1f + pulseStrength.coerceIn(0f, 1f) * 0.14f
        effectiveMood == FiberRobotMood.THINKING -> 1.03f + thinkPhase * 0.02f
        else -> 1f
    }
    val smoothScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "robot_scale"
    )

    val targetTilt = when (effectiveMood) {
        FiberRobotMood.EXCITED -> if (tapCount % 2 == 0) -7f else 7f
        FiberRobotMood.LISTENING -> 5f
        FiberRobotMood.ALERT -> -5f
        else -> 0f
    }
    val smoothTilt by animateFloatAsState(
        targetValue = targetTilt,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "robot_tilt"
    )

    val accentGlowColor by animateColorAsState(
        targetValue = when (effectiveMood) {
            FiberRobotMood.EXCITED -> color
            FiberRobotMood.SPEAKING -> color
            FiberRobotMood.ALERT -> RobotAlertAmber
            FiberRobotMood.INCOGNITO -> Color(0xFF9C8CE8)
            else -> RobotCyanGlow
        },
        animationSpec = tween(260),
        label = "robot_glow"
    )

    val clickModifier = if (interactive) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                tapCount += 1
                onTapReaction?.invoke()
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(clickModifier)
            .size(size)
            .scale(smoothScale)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val showDetailedEffects = w >= 60f
            val bobOffsetY = if (w >= 72f) idleBob * h * 0.025f else 0f

            // Subtle ambient halo behind the robot when active
            if (showDetailedEffects && (effectiveMood != FiberRobotMood.HAPPY || pulseStrength > 0.01f)) {
                val haloRadius = (w * 0.44f) + pulseStrength * w * 0.06f
                drawCircle(
                    color = accentGlowColor.copy(alpha = 0.13f + pulseStrength * 0.10f),
                    radius = haloRadius,
                    center = Offset(w * 0.5f, h * 0.54f)
                )
            }

            // Orbiting celebration sparks when EXCITED or rotating pulse dots when THINKING
            if (showDetailedEffects && (effectiveMood == FiberRobotMood.EXCITED || effectiveMood == FiberRobotMood.THINKING)) {
                val orbitRadius = w * 0.45f
                val count = if (effectiveMood == FiberRobotMood.EXCITED) 4 else 3
                for (i in 0 until count) {
                    val deg = sparkleAngle + i * (360f / count)
                    val rad = deg * (PI / 180.0)
                    val cx = w * 0.5f + cos(rad).toFloat() * orbitRadius
                    val cy = h * 0.53f + sin(rad).toFloat() * orbitRadius
                    val dotRadius = if (effectiveMood == FiberRobotMood.EXCITED) w * 0.032f else w * 0.026f
                    drawCircle(
                        color = if (effectiveMood == FiberRobotMood.EXCITED && i % 2 == 0) RobotGoldAccent else accentGlowColor,
                        radius = dotRadius,
                        center = Offset(cx, cy)
                    )
                }
            }

            rotate(degrees = smoothTilt, pivot = Offset(w * 0.5f, h * 0.56f)) {
                translate(top = bobOffsetY) {
                    // Top antenna stem + glowing orb
                    val antennaBaseY = h * 0.23f
                    val antennaTopY = h * 0.09f
                    val antennaX = w * 0.50f + if (effectiveMood == FiberRobotMood.EXCITED) thinkPhase * w * 0.03f else 0f
                    drawLine(
                        color = RobotShellSilver,
                        start = Offset(w * 0.50f, antennaBaseY),
                        end = Offset(antennaX, antennaTopY),
                        strokeWidth = (w * 0.042f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = accentGlowColor.copy(alpha = 0.28f),
                        radius = w * 0.095f,
                        center = Offset(antennaX, antennaTopY)
                    )
                    drawCircle(
                        color = accentGlowColor,
                        radius = w * 0.056f,
                        center = Offset(antennaX, antennaTopY)
                    )

                    // Side ear-pods (expand slightly when LISTENING or SPEAKING)
                    val earFlare = when (effectiveMood) {
                        FiberRobotMood.LISTENING -> w * 0.025f + pulseStrength * w * 0.025f
                        FiberRobotMood.SPEAKING -> w * 0.02f
                        else -> 0f
                    }
                    val earW = w * 0.085f
                    val earH = h * 0.26f
                    val earTop = h * 0.43f
                    drawRoundRect(
                        color = RobotShellSilver,
                        topLeft = Offset(w * 0.06f - earFlare, earTop),
                        size = Size(earW, earH),
                        cornerRadius = CornerRadius(earW * 0.5f, earW * 0.5f)
                    )
                    drawRoundRect(
                        color = RobotShellSilver,
                        topLeft = Offset(w * 0.855f + earFlare, earTop),
                        size = Size(earW, earH),
                        cornerRadius = CornerRadius(earW * 0.5f, earW * 0.5f)
                    )

                    // Outer rounded head shell
                    val headLeft = w * 0.13f
                    val headTop = h * 0.22f
                    val headW = w * 0.74f
                    val headH = h * 0.65f
                    drawRoundRect(
                        color = RobotShellSilver,
                        topLeft = Offset(headLeft, headTop),
                        size = Size(headW, headH),
                        cornerRadius = CornerRadius(w * 0.22f, w * 0.22f)
                    )
                    // Crisp inner highlight rim on shell top
                    drawRoundRect(
                        color = RobotShellHighlight.copy(alpha = 0.42f),
                        topLeft = Offset(headLeft + w * 0.03f, headTop + h * 0.025f),
                        size = Size(headW - w * 0.06f, headH * 0.35f),
                        cornerRadius = CornerRadius(w * 0.19f, w * 0.19f)
                    )

                    // Warm gold top-right corner accent pill inspired by ic_fiber_robot.png
                    drawRoundRect(
                        color = RobotGoldAccent,
                        topLeft = Offset(w * 0.63f, h * 0.175f),
                        size = Size(w * 0.21f, h * 0.095f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )

                    // Deep obsidian visor screen
                    val visorLeft = w * 0.19f
                    val visorTop = h * 0.30f
                    val visorW = w * 0.62f
                    val visorH = h * 0.49f
                    drawRoundRect(
                        color = RobotVisorNavy,
                        topLeft = Offset(visorLeft, visorTop),
                        size = Size(visorW, visorH),
                        cornerRadius = CornerRadius(w * 0.16f, w * 0.16f)
                    )

                    // Subtle scanning beam inside visor during THINKING
                    if (effectiveMood == FiberRobotMood.THINKING) {
                        val scanY = visorTop + visorH * (0.5f + thinkPhase * 0.32f)
                        drawLine(
                            color = RobotCyanGlow.copy(alpha = 0.28f),
                            start = Offset(visorLeft + w * 0.04f, scanY),
                            end = Offset(visorLeft + visorW - w * 0.04f, scanY),
                            strokeWidth = (w * 0.04f).coerceAtLeast(1.5f),
                            cap = StrokeCap.Round
                        )
                    }

                    // Eyes coordinates
                    val eyeSweepX = if (effectiveMood == FiberRobotMood.THINKING) thinkPhase * w * 0.045f else 0f
                    val leftEyeCenter = Offset(w * 0.365f + eyeSweepX, h * 0.495f)
                    val rightEyeCenter = Offset(w * 0.635f + eyeSweepX, h * 0.495f)
                    val eyeColor = when (effectiveMood) {
                        FiberRobotMood.ALERT -> RobotAlertAmber
                        FiberRobotMood.INCOGNITO -> Color(0xFFAFA2FF)
                        else -> RobotCyanGlow
                    }
                    val eyeStroke = (w * 0.042f).coerceAtLeast(1.8f)

                    when {
                        effectiveMood == FiberRobotMood.EXCITED -> {
                            // Joyful ^ ^ chevron eyes
                            val archR = w * 0.072f
                            listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                                val arch = Path().apply {
                                    moveTo(center.x - archR, center.y + archR * 0.28f)
                                    quadraticTo(center.x, center.y - archR * 0.85f, center.x + archR, center.y + archR * 0.28f)
                                }
                                drawPath(
                                    path = arch,
                                    color = eyeColor,
                                    style = Stroke(width = eyeStroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                        effectiveMood == FiberRobotMood.INCOGNITO -> {
                            // Stealth visor bridge + half-lidded cool eyes
                            drawLine(
                                color = Color(0xFF6B7394),
                                start = Offset(leftEyeCenter.x - w * 0.07f, leftEyeCenter.y - h * 0.02f),
                                end = Offset(rightEyeCenter.x + w * 0.07f, rightEyeCenter.y - h * 0.02f),
                                strokeWidth = eyeStroke * 0.8f,
                                cap = StrokeCap.Round
                            )
                            listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                                drawRoundRect(
                                    color = eyeColor,
                                    topLeft = Offset(center.x - w * 0.068f, center.y - h * 0.024f),
                                    size = Size(w * 0.136f, h * 0.056f),
                                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
                                )
                            }
                        }
                        effectiveMood == FiberRobotMood.ALERT -> {
                            // Slanted alert eyes
                            drawLine(
                                color = eyeColor,
                                start = Offset(leftEyeCenter.x - w * 0.058f, leftEyeCenter.y - h * 0.03f),
                                end = Offset(leftEyeCenter.x + w * 0.058f, leftEyeCenter.y + h * 0.025f),
                                strokeWidth = eyeStroke,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = eyeColor,
                                start = Offset(rightEyeCenter.x - w * 0.058f, rightEyeCenter.y + h * 0.025f),
                                end = Offset(rightEyeCenter.x + w * 0.058f, rightEyeCenter.y - h * 0.03f),
                                strokeWidth = eyeStroke,
                                cap = StrokeCap.Round
                            )
                        }
                        isBlinking -> {
                            // Natural quick blink line
                            listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                                drawLine(
                                    color = eyeColor,
                                    start = Offset(center.x - w * 0.065f, center.y),
                                    end = Offset(center.x + w * 0.065f, center.y),
                                    strokeWidth = eyeStroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        else -> {
                            val eyeRadius = when (effectiveMood) {
                                FiberRobotMood.LISTENING -> w * 0.072f + pulseStrength * w * 0.014f
                                FiberRobotMood.THINKING -> w * 0.056f
                                else -> w * 0.066f
                            }
                            listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                                drawCircle(color = eyeColor, radius = eyeRadius, center = center)
                                if (showDetailedEffects) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.72f),
                                        radius = eyeRadius * 0.30f,
                                        center = Offset(center.x - eyeRadius * 0.28f, center.y - eyeRadius * 0.28f)
                                    )
                                }
                            }
                        }
                    }

                    // Mouth / expression matrix
                    val mouthCenterY = h * 0.655f
                    val mouthStroke = (w * 0.036f).coerceAtLeast(1.6f)
                    when (effectiveMood) {
                        FiberRobotMood.SPEAKING -> {
                            val barCount = 5
                            val spacing = w * 0.054f
                            val startX = w * 0.50f - ((barCount - 1) * spacing) / 2f
                            for (i in 0 until barCount) {
                                val wave = (sin(talkPhase + i * 1.15f) + 1f) * 0.5f
                                val barH = h * (0.045f + wave * 0.085f)
                                val bx = startX + i * spacing
                                drawLine(
                                    color = eyeColor,
                                    start = Offset(bx, mouthCenterY - barH / 2f),
                                    end = Offset(bx, mouthCenterY + barH / 2f),
                                    strokeWidth = (w * 0.032f).coerceAtLeast(1.4f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        FiberRobotMood.LISTENING -> {
                            drawCircle(
                                color = eyeColor,
                                radius = w * 0.038f,
                                center = Offset(w * 0.50f, mouthCenterY)
                            )
                        }
                        FiberRobotMood.THINKING -> {
                            for (i in -1..1) {
                                val activeAlpha = if (((thinkPhase + 1f) * 1.5f).toInt().coerceIn(0, 2) == i + 1) 1f else 0.35f
                                drawCircle(
                                    color = eyeColor.copy(alpha = activeAlpha),
                                    radius = w * 0.025f,
                                    center = Offset(w * 0.50f + i * w * 0.068f, mouthCenterY)
                                )
                            }
                        }
                        FiberRobotMood.ALERT -> {
                            drawLine(
                                color = eyeColor,
                                start = Offset(w * 0.41f, mouthCenterY),
                                end = Offset(w * 0.59f, mouthCenterY),
                                strokeWidth = mouthStroke,
                                cap = StrokeCap.Round
                            )
                        }
                        FiberRobotMood.INCOGNITO -> {
                            val smirk = Path().apply {
                                moveTo(w * 0.43f, mouthCenterY)
                                quadraticTo(w * 0.52f, mouthCenterY + h * 0.035f, w * 0.59f, mouthCenterY - h * 0.02f)
                            }
                            drawPath(
                                path = smirk,
                                color = eyeColor,
                                style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                            )
                        }
                        FiberRobotMood.EXCITED -> {
                            val bigSmile = Path().apply {
                                moveTo(w * 0.38f, mouthCenterY - h * 0.015f)
                                quadraticTo(w * 0.50f, mouthCenterY + h * 0.115f, w * 0.62f, mouthCenterY - h * 0.015f)
                            }
                            drawPath(
                                path = bigSmile,
                                color = eyeColor,
                                style = Stroke(width = mouthStroke * 1.1f, cap = StrokeCap.Round)
                            )
                        }
                        FiberRobotMood.HAPPY -> {
                            // Classic pixel smile inspired by ic_fiber_robot.png
                            val smile = Path().apply {
                                moveTo(w * 0.39f, mouthCenterY - h * 0.01f)
                                lineTo(w * 0.44f, mouthCenterY + h * 0.045f)
                                lineTo(w * 0.56f, mouthCenterY + h * 0.045f)
                                lineTo(w * 0.61f, mouthCenterY - h * 0.01f)
                            }
                            drawPath(
                                path = smile,
                                color = eyeColor,
                                style = Stroke(width = mouthStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MinimalMenuIcon(
    color: Color,
    isOpen: Boolean = false,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val openProgress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "menu_morph"
    )
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height
        val topEnd = w * (0.86f - openProgress * 0.16f)
        val bottomEnd = w * (0.56f + openProgress * 0.24f)
        rotate(degrees = openProgress * -12f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawLine(
                color = color,
                start = Offset(w * 0.14f, h * 0.34f),
                end = Offset(topEnd, h * 0.34f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(w * 0.14f, h * 0.66f),
                end = Offset(bottomEnd, h * 0.66f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun IncognitoGhostIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val scale by animateFloatAsState(
        targetValue = if (filled) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "ghost_scale"
    )
    val infinite = rememberInfiniteTransition(label = "ghost_float")
    val floatPhase by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ghost_bob"
    )
    Canvas(modifier = modifier.scale(scale)) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()
        val bobY = if (filled) floatPhase * h * 0.055f else 0f
        val eyeShiftX = if (filled) floatPhase * w * 0.035f else 0f

        translate(top = bobY) {
            val path = Path().apply {
                moveTo(w * 0.18f, h * 0.82f)
                lineTo(w * 0.18f, h * 0.45f)
                cubicTo(w * 0.18f, h * 0.12f, w * 0.82f, h * 0.12f, w * 0.82f, h * 0.45f)
                lineTo(w * 0.82f, h * 0.82f)
                lineTo(w * 0.70f, h * 0.72f)
                lineTo(w * 0.58f, h * 0.82f)
                lineTo(w * 0.50f, h * 0.72f)
                lineTo(w * 0.42f, h * 0.82f)
                lineTo(w * 0.30f, h * 0.72f)
                close()
            }
            if (filled) {
                drawPath(path = path, color = color)
            } else {
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            val eyeColor = if (filled) Color.White else color
            drawCircle(color = eyeColor, radius = w * 0.06f, center = Offset(w * 0.39f + eyeShiftX, h * 0.47f))
            drawCircle(color = eyeColor, radius = w * 0.06f, center = Offset(w * 0.61f + eyeShiftX, h * 0.47f))
        }
    }
}

@Composable
fun VoiceWaveformIcon(
    color: Color,
    isActive: Boolean = false,
    modifier: Modifier = Modifier.size(22.dp)
) {
    val infinite = rememberInfiniteTransition(label = "voice_waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 700 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        val baseBars = listOf(
            0.16f to 0.24f,
            0.33f to 0.58f,
            0.50f to 0.80f,
            0.67f to 0.52f,
            0.84f to 0.28f
        )
        baseBars.forEachIndexed { idx, (xFraction, baseHeight) ->
            val amp = if (isActive) 0.26f else 0.07f
            val modulated = (baseHeight + sin(phase + idx * 1.1f) * amp).coerceIn(0.18f, 0.90f)
            val x = w * xFraction
            val halfH = (h * modulated) / 2f
            drawLine(
                color = color,
                start = Offset(x, h / 2f - halfH),
                end = Offset(x, h / 2f + halfH),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun HistoryTrayIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier.size(23.dp)
) {
    val lift by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "history_tray_lift"
    )
    Canvas(modifier = modifier.scale(1f + lift * 0.08f)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val lineOffsetY = -lift * h * 0.045f
        drawLine(
            color = color,
            start = Offset(w * 0.32f, h * 0.16f + lineOffsetY),
            end = Offset(w * 0.68f, h * 0.16f + lineOffsetY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.23f, h * 0.31f + lineOffsetY * 0.6f),
            end = Offset(w * 0.77f, h * 0.31f + lineOffsetY * 0.6f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        val tray = Path().apply {
            moveTo(w * 0.16f, h * 0.46f)
            lineTo(w * 0.84f, h * 0.46f)
            lineTo(w * 0.77f, h * 0.86f)
            lineTo(w * 0.23f, h * 0.86f)
            close()
        }
        if (filled) {
            drawPath(path = tray, color = color)
        } else {
            drawPath(path = tray, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun CodeStudioIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier.size(23.dp)
) {
    val pop by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "code_studio_pop"
    )
    Canvas(modifier = modifier.scale(1f + pop * 0.08f)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val rectPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = w * 0.14f,
                    top = h * 0.22f,
                    right = w * 0.86f,
                    bottom = h * 0.78f,
                    radiusX = w * 0.12f,
                    radiusY = w * 0.12f
                )
            )
        }
        if (filled) {
            drawPath(rectPath, color = color)
        } else {
            drawPath(rectPath, color = color, style = Stroke(width = stroke))
        }
        val spread = pop * w * 0.035f
        val chevronColor = if (filled) Color.White else color
        val leftChev = Path().apply {
            moveTo(w * 0.42f - spread, h * 0.39f)
            lineTo(w * 0.30f - spread, h * 0.50f)
            lineTo(w * 0.42f - spread, h * 0.61f)
        }
        val rightChev = Path().apply {
            moveTo(w * 0.58f + spread, h * 0.39f)
            lineTo(w * 0.70f + spread, h * 0.50f)
            lineTo(w * 0.58f + spread, h * 0.61f)
        }
        drawPath(leftChev, chevronColor, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(rightChev, chevronColor, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun LayeredToolsIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier.size(23.dp)
) {
    val shift by animateFloatAsState(
        targetValue = if (filled) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "tools_shift"
    )
    Canvas(modifier = modifier.scale(1f + shift * 0.08f)) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val delta = shift * w * 0.035f
        val backRect = Path().apply {
            addRoundRect(
                RoundRect(
                    left = w * 0.20f - delta,
                    top = h * 0.16f - delta,
                    right = w * 0.64f - delta,
                    bottom = h * 0.68f - delta,
                    radiusX = w * 0.08f,
                    radiusY = w * 0.08f
                )
            )
        }
        val frontRect = Path().apply {
            addRoundRect(
                RoundRect(
                    left = w * 0.36f + delta,
                    top = h * 0.32f + delta,
                    right = w * 0.80f + delta,
                    bottom = h * 0.84f + delta,
                    radiusX = w * 0.08f,
                    radiusY = w * 0.08f
                )
            )
        }
        drawPath(backRect, color = color, style = Stroke(width = stroke))
        if (filled) {
            drawPath(frontRect, color = color)
        } else {
            drawPath(frontRect, color = Color.Transparent)
            drawPath(frontRect, color = color, style = Stroke(width = stroke))
        }
    }
}
