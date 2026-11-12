package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ZestBrandLogo
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AnimatedSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.2f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(35f) }
    val letterSpacingAnim = remember { Animatable(1f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val glowPulse = rememberInfiniteTransition(label = "glow")

    val pulseScale by glowPulse.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    LaunchedEffect(Unit) {
        // Step 1: Logo zoom in & fade in
        launch {
            logoScale.animateTo(
                targetValue = 1.05f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
            )
            logoScale.animateTo(1.0f, animationSpec = tween(200))
        }
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(500))
        }

        delay(350)

        // Step 2: "Zest Media" text slide up, fade in, and expanding letter-spacing
        launch {
            textAlpha.animateTo(1f, animationSpec = tween(650, easing = LinearOutSlowInEasing))
        }
        launch {
            textOffsetY.animateTo(0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow))
        }
        launch {
            letterSpacingAnim.animateTo(2.5f, animationSpec = tween(800, easing = FastOutSlowInEasing))
        }

        delay(400)

        // Step 3: Subtitle & Equalizer fade in
        subtitleAlpha.animateTo(1f, animationSpec = tween(500))

        // Total display duration before transitioning to app
        delay(1400)
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ZestBlueDeep,
                        ZestBlack,
                        ZestBlack
                    ),
                    radius = 1100f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onSplashFinished()
            }
            .testTag("animated_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Ambient Zest Blue glow circle
        Box(
            modifier = Modifier
                .size(280.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ZestBluePrimary.copy(alpha = 0.22f),
                            ZestCyan.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Official Zest Media Malawi Logo
            Box(
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                ZestBrandLogo(size = 112.dp)
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Animated "Zest Media" Title
            Row(
                modifier = Modifier
                    .offset(y = textOffsetY.value.dp)
                    .alpha(textAlpha.value),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zest",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZestWhite,
                    letterSpacing = letterSpacingAnim.value.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Media",
                    fontSize = 36.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZestBluePrimary,
                    letterSpacing = letterSpacingAnim.value.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Clean "MALAWI" Origin Pill (no emojis)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ZestCharcoalElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, ZestBluePrimary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset(y = (textOffsetY.value * 0.5f).dp)
            ) {
                Text(
                    text = "MALAWI",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZestCyan,
                    letterSpacing = 3.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Animated Equalizer Wave Indicators
            Box(
                modifier = Modifier.alpha(subtitleAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                EqualizerWaveAnimation(
                    color = ZestBluePrimary,
                    modifier = Modifier
                        .width(120.dp)
                        .height(26.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtitle
            Text(
                text = "Made in Malawi. Heard Everywhere.",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = ZestTextSecondary,
                letterSpacing = 0.4.sp,
                modifier = Modifier.alpha(subtitleAlpha.value)
            )
        }

        // Tap to skip hint at bottom
        Text(
            text = "Tap anywhere to continue",
            fontSize = 11.sp,
            color = ZestTextTertiary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp)
                .alpha(subtitleAlpha.value)
        )
    }
}

/**
 * Animated audio equalizer bars for musical opening presence
 */
@Composable
fun EqualizerWaveAnimation(
    color: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    val barCount = 7

    val barHeights = List(barCount) { i ->
        infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 350 + (i * 90),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$i"
        )
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        barHeights.forEachIndexed { index, anim ->
            val barColor = when (index % 3) {
                0 -> ZestBluePrimary
                1 -> ZestCyan
                else -> Color.White
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(anim.value)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor)
            )
        }
    }
}
