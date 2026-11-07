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
                        Color(0xFF034078),
                        Color(0xFF001F54),
                        Color(0xFF0A1128)
                    ),
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                // Tap to skip
                onSplashFinished()
            }
            .testTag("animated_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Ambient background glow circle
        Box(
            modifier = Modifier
                .size(280.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            ZestCyan.copy(alpha = 0.18f),
                            ZestOrange.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Official Zest Logo with spring scale and alpha
            Box(
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                ZestBrandLogo(size = 96.dp)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Animated "Zest Media" Title
            Row(
                modifier = Modifier
                    .offset(y = textOffsetY.value.dp)
                    .alpha(textAlpha.value),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Zest",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZestCyan,
                    letterSpacing = letterSpacingAnim.value.sp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Media",
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ZestOrange,
                    letterSpacing = letterSpacingAnim.value.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // "MALAWI" Badge with flag accent
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.10f),
                border = androidx.compose.foundation.BorderStroke(1.dp, ZestCyan.copy(alpha = 0.35f)),
                modifier = Modifier
                    .alpha(textAlpha.value)
                    .offset(y = (textOffsetY.value * 0.5f).dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🇲🇼 MALAWI",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 2.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Animated Equalizer Wave Indicators
            Box(
                modifier = Modifier.alpha(subtitleAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                EqualizerWaveAnimation(
                    color = ZestCyan,
                    modifier = Modifier
                        .width(120.dp)
                        .height(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtitle
            Text(
                text = "Made in Malawi. Heard Everywhere.",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                letterSpacing = 0.5.sp,
                modifier = Modifier.alpha(subtitleAlpha.value)
            )
        }

        // Tap to skip hint at bottom
        Text(
            text = "Tap to enter",
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.4f),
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
                0 -> ZestCyan
                1 -> ZestOrange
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
