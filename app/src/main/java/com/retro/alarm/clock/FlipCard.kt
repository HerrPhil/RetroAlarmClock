package com.retro.alarm.clock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FlipDigitCard(
    value: String,
    width: Dp = 110.dp,
    height: Dp = 140.dp,
    fontSize: TextUnit = (height.value * 0.6f).sp,
    cardColor: Color = Color(0xFF1E1E1E),
    textColor: Color = Color(0xFFF2ECE1),
    cornerBadge: String? = null, // e.g., "AM" or "PM" in 12-hour mode
    onFlip: () -> Unit = {}
) {
    var currentValue by remember { mutableStateOf(value) }
    var previousValue by remember { mutableStateOf(value) }
    val flipAngle = remember { Animatable(0f) }

    LaunchedEffect(value) {
        if (value != currentValue) {
            previousValue = currentValue
            currentValue = value
            onFlip() // Plays mechanical click on digit change
            flipAngle.snapTo(0f)
            flipAngle.animateTo(
                targetValue = -180f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
    }

    val isSecondHalf = flipAngle.value <= -90f
    // Top static half reveals the NEW number immediately as the old top flap folds down
    val staticTopValue = currentValue
    // Bottom static half shows the OLD number until the new flap covers it
    val staticBottomValue = previousValue
    val rotatingDegree = if (!isSecondHalf) flipAngle.value else 180f + flipAngle.value

    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0C0C0C)),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HalfCard(
                text = staticTopValue,
                isTop = true,
                fullHeight = height,
                fontSize = fontSize,
                cardColor = cardColor,
                textColor = textColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            HalfCard(
                text = staticBottomValue,
                isTop = false,
                fullHeight = height,
                fontSize = fontSize,
                cardColor = cardColor.copy(alpha = 0.88f),
                textColor = textColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }

        // Animated flap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height/2)
                .align(if(!isSecondHalf) Alignment.TopCenter else Alignment.BottomCenter)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    transformOrigin = if (!isSecondHalf) {
                        TransformOrigin(0.5f, 1f)
                    } else {
                        TransformOrigin(0.5f, 0f)
                    }
                    rotationX = rotatingDegree
                }
        ) {
            HalfCard(
                text = if(!isSecondHalf) previousValue else currentValue,
                isTop = !isSecondHalf,
                fullHeight = height,
                fontSize = fontSize,
                cardColor = cardColor,
                textColor = textColor,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Centre split seam
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color(0xFF090909))
                .align(Alignment.Center)
        )

        // Retro AM/PM Badge in the bottom-left corner
        if (cornerBadge != null) {
            Text(
                text = cornerBadge,
                color = textColor.copy(alpha = 0.75f),
                fontSize = (height.value * 0.11f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun HalfCard(
    text: String,
    isTop: Boolean,
    fullHeight: Dp,
    fontSize: TextUnit,
    cardColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .background(cardColor),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .requiredHeight(fullHeight)
                .offset(y = if (isTop) fullHeight / 4 else -fullHeight / 4),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}