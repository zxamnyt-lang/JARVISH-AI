package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AssistantCoreState
import com.example.data.model.AssistantPersonality
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldPulse
import com.example.ui.theme.MikasaCrimson
import com.example.ui.theme.MikasaRoseSoft
import com.example.ui.theme.SolarAmber
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactorCore(
    state: AssistantCoreState,
    personality: AssistantPersonality,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
) {
    val contentDesc = stringResource(R.string.cd_jarvis_core)
    val infiniteTransition = rememberInfiniteTransition(label = "assistant_core")
    val isMikasa = personality == AssistantPersonality.MIKASA

    val rotationSlow by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    state == AssistantCoreState.THINKING -> 2600
                    isMikasa -> 18000
                    else -> 13500
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation_slow",
    )

    val rotationReverse by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when {
                    state == AssistantCoreState.THINKING -> 1800
                    isMikasa -> 11500
                    else -> 9200
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation_reverse",
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.89f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AssistantCoreState.SPEAKING -> 400
                    AssistantCoreState.THINKING -> 620
                    AssistantCoreState.LISTENING -> 540
                    else -> if (isMikasa) 2600 else 2100
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "core_pulse",
    )

    val smoothRms by animateFloatAsState(
        targetValue = if (state == AssistantCoreState.LISTENING) rmsLevel else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f),
        label = "smooth_rms",
    )

    val basePersonaGlow = if (isMikasa) MikasaCrimson else ArcCyan
    val softPersonaGlow = if (isMikasa) MikasaRoseSoft else ArcCyanSoft

    val primaryGlow by animateColorAsState(
        targetValue = when (state) {
            AssistantCoreState.IDLE -> basePersonaGlow
            AssistantCoreState.LISTENING -> EmeraldPulse
            AssistantCoreState.THINKING -> SolarAmber
            AssistantCoreState.SPEAKING -> softPersonaGlow
            AssistantCoreState.ERROR -> CrimsonAlert
        },
        animationSpec = tween(320),
        label = "primary_glow",
    )

    val secondaryAccent by animateColorAsState(
        targetValue = when (state) {
            AssistantCoreState.SPEAKING -> if (isMikasa) ArcCyanSoft else SolarAmber
            AssistantCoreState.LISTENING -> basePersonaGlow
            AssistantCoreState.THINKING -> basePersonaGlow
            else -> softPersonaGlow.copy(alpha = 0.6f)
        },
        animationSpec = tween(320),
        label = "secondary_accent",
    )

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim * 0.42f
            val dynamicBoost = baseRadius * (smoothRms * 0.14f)

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.36f),
                        primaryGlow.copy(alpha = 0.09f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = minDim * 0.52f * pulse + dynamicBoost,
                ),
                radius = minDim * 0.52f * pulse + dynamicBoost,
                center = center,
            )

            // Outer telemetry tick ring
            rotate(degrees = rotationSlow * 0.35f, pivot = center) {
                val tickRadiusOuter = baseRadius * 1.13f
                val tickRadiusInner = baseRadius * 1.04f
                val tickCount = if (isMikasa) 24 else 36
                val stepDeg = 360.0 / tickCount
                for (i in 0 until tickCount) {
                    val angleRad = Math.toRadians(i * stepDeg)
                    val isMajor = if (isMikasa) i % 2 == 0 else i % 3 == 0
                    val inner = if (isMajor) baseRadius * 0.99f else tickRadiusInner
                    val start = Offset(
                        center.x + cos(angleRad).toFloat() * inner,
                        center.y + sin(angleRad).toFloat() * inner,
                    )
                    val end = Offset(
                        center.x + cos(angleRad).toFloat() * tickRadiusOuter,
                        center.y + sin(angleRad).toFloat() * tickRadiusOuter,
                    )
                    drawLine(
                        color = if (isMajor) primaryGlow.copy(alpha = 0.85f) else primaryGlow.copy(alpha = 0.28f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) minDim * 0.012f else minDim * 0.006f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Counter-rotating segmented energy ring
            rotate(degrees = rotationReverse, pivot = center) {
                val ringRadius = baseRadius * 0.88f + dynamicBoost * 0.6f
                val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                val arcSize = Size(ringRadius * 2f, ringRadius * 2f)
                val stroke = Stroke(width = minDim * 0.026f, cap = StrokeCap.Round)

                if (isMikasa) {
                    // Graceful twin crescent arcs for Mikasa
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.95f),
                        startAngle = 15f,
                        sweepAngle = 135f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                    drawArc(
                        color = secondaryAccent.copy(alpha = 0.88f),
                        startAngle = 195f,
                        sweepAngle = 135f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                } else {
                    // Tactical triple arc-reactor segments for Jarvis
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.92f),
                        startAngle = 0f,
                        sweepAngle = 78f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                    drawArc(
                        color = secondaryAccent.copy(alpha = 0.85f),
                        startAngle = 120f,
                        sweepAngle = 64f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.68f),
                        startAngle = 225f,
                        sweepAngle = 92f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke,
                    )
                }
            }

            // Inner rotating precision ring
            rotate(degrees = rotationSlow, pivot = center) {
                val innerRadius = baseRadius * 0.64f * pulse + dynamicBoost * 0.4f
                val topLeft = Offset(center.x - innerRadius, center.y - innerRadius)
                val arcSize = Size(innerRadius * 2f, innerRadius * 2f)

                drawCircle(
                    color = primaryGlow.copy(alpha = 0.25f),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = minDim * 0.01f),
                )

                val segments = if (isMikasa) 4 else 6
                val step = 360f / segments
                for (i in 0 until segments) {
                    drawArc(
                        color = primaryGlow.copy(alpha = 0.9f),
                        startAngle = i * step + 10f,
                        sweepAngle = if (isMikasa) 50f else 32f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = minDim * 0.02f, cap = StrokeCap.Round),
                    )
                }
            }

            // Core reactive nucleus
            val coreRadius = baseRadius * 0.30f * pulse + dynamicBoost * 0.35f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f),
                        primaryGlow.copy(alpha = 0.92f),
                        primaryGlow.copy(alpha = 0.22f),
                    ),
                    center = center,
                    radius = coreRadius * 1.45f,
                ),
                radius = coreRadius * 1.35f,
                center = center,
            )

            drawCircle(
                color = primaryGlow,
                radius = coreRadius * 0.72f,
                center = center,
                style = Stroke(width = minDim * 0.012f),
            )
        }
    }
}
