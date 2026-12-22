package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.FiberTerracotta

/**
 * Fiber robot emblem replacing the previous starburst icon across the app.
 */
@Composable
fun FiberStarburstEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    color: Color = FiberTerracotta,
    isThinking: Boolean = false,
    pulseStrength: Float = 0f,
    contentDescriptionText: String = "Fiber robot icon"
) {
    val transition = rememberInfiniteTransition(label = "fiber_robot_emblem")
    val breathe by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "robot_breathe"
    )
    val dynamicScale = when {
        pulseStrength > 0.01f -> 1f + pulseStrength * 0.18f
        isThinking -> breathe
        else -> 1f
    }

    Box(
        modifier = modifier
            .size(size)
            .scale(dynamicScale)
            .clip(CircleShape)
            .background(Color.White)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_fiber_robot),
            contentDescription = contentDescriptionText,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding((size * 0.06f).coerceAtLeast(1.dp))
        )
    }
}

@Composable
fun MinimalMenuIcon(color: Color, modifier: Modifier = Modifier.size(22.dp)) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(
            color = color,
            start = Offset(w * 0.14f, h * 0.34f),
            end = Offset(w * 0.86f, h * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(w * 0.14f, h * 0.66f),
            end = Offset(w * 0.56f, h * 0.66f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun IncognitoGhostIcon(
    color: Color,
    filled: Boolean = false,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()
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
        drawCircle(color = eyeColor, radius = w * 0.06f, center = Offset(w * 0.39f, h * 0.47f))
        drawCircle(color = eyeColor, radius = w * 0.06f, center = Offset(w * 0.61f, h * 0.47f))
    }
}

@Composable
fun VoiceWaveformIcon(
    color: Color,
    modifier: Modifier = Modifier.size(22.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        val bars = listOf(
            0.16f to 0.24f,
            0.33f to 0.58f,
            0.50f to 0.80f,
            0.67f to 0.52f,
            0.84f to 0.28f
        )
        bars.forEach { (xFraction, heightFraction) ->
            val x = w * xFraction
            val halfH = (h * heightFraction) / 2f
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
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        drawLine(color = color, start = Offset(w * 0.32f, h * 0.16f), end = Offset(w * 0.68f, h * 0.16f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w * 0.23f, h * 0.31f), end = Offset(w * 0.77f, h * 0.31f), strokeWidth = stroke, cap = StrokeCap.Round)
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
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val rectPath = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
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
        val chevronColor = if (filled) Color.White else color
        val leftChev = Path().apply {
            moveTo(w * 0.42f, h * 0.39f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.42f, h * 0.61f)
        }
        val rightChev = Path().apply {
            moveTo(w * 0.58f, h * 0.39f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.58f, h * 0.61f)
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
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val backRect = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = w * 0.20f,
                    top = h * 0.16f,
                    right = w * 0.64f,
                    bottom = h * 0.68f,
                    radiusX = w * 0.08f,
                    radiusY = w * 0.08f
                )
            )
        }
        val frontRect = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = w * 0.36f,
                    top = h * 0.32f,
                    right = w * 0.80f,
                    bottom = h * 0.84f,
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
