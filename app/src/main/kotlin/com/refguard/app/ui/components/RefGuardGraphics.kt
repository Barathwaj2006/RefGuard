package com.refguard.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.refguard.app.ui.theme.RefGuardThemeExtras

/**
 * Calm, softly pulsing shield emblem used in the Home Hero Banner to convey
 * active on-device protection without distracting visual noise.
 */
@Composable
fun AnimatedShieldCrest(
    modifier: Modifier = Modifier,
    size: Dp = 54.dp
) {
    val transition = rememberInfiniteTransition(label = "shield_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shield_scale"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shield_alpha"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxR = this.size.minDimension / 2f
            drawCircle(
                color = Color.White.copy(alpha = pulseAlpha),
                radius = maxR * pulseScale
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = maxR * 0.78f
            )
        }
        Icon(
            imageVector = Icons.Default.Shield,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

/**
 * Smooth radial sweep ring visualizing the calibrated risk score (0..100).
 */
@Composable
fun AnimatedRiskScoreRing(
    score: Int,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    val targetFraction = (score.coerceIn(0, 100) / 100f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "risk_ring_sweep"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 7.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor.copy(alpha = 0.7f), accentColor)
                ),
                startAngle = -90f,
                sweepAngle = 360f * animatedFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Text(
                text = "/100",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor.copy(alpha = 0.75f)
            )
        }
    }
}

/**
 * Visual comparison block highlighting psychological promise vs actual payment reality.
 */
@Composable
fun IntentInversionDiagram(
    statedPromise: String,
    actualDirectionText: String,
    isMismatch: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val semantics = RefGuardThemeExtras.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isMismatch) Color.Black.copy(alpha = if (semantics.isDark) 0.25f else 0.04f)
                else Color.Transparent
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PROMISED",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = statedPromise,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Surface(
            color = accentColor.copy(alpha = 0.16f),
            shape = CircleShape,
            modifier = Modifier.size(30.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isMismatch) "ACTUAL ACTION" else "PAYMENT ACTION",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = actualDirectionText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = if (isMismatch) accentColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Sleek QR viewfinder overlay with rounded corner brackets and an animated scan beam.
 */
@Composable
fun ScannerViewfinderOverlay(
    scanCaptured: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "qr_laser")
    val beamProgress by transition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "qr_beam"
    )
    val bracketColor = if (scanCaptured) Color(0xFF4ADE80) else Color.White

    Box(modifier = modifier.size(264.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = 34.dp.toPx()
            val stroke = 4.dp.toPx()

            // Subtle dark fill border hint
            drawRoundRect(
                color = bracketColor.copy(alpha = 0.15f),
                cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )

            // 4 corner brackets
            // Top-Left
            drawLine(bracketColor, Offset(0f, corner), Offset(0f, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, 0f), Offset(corner, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
            // Top-Right
            drawLine(bracketColor, Offset(w - corner, 0f), Offset(w, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(w, 0f), Offset(w, corner), strokeWidth = stroke, cap = StrokeCap.Round)
            // Bottom-Left
            drawLine(bracketColor, Offset(0f, h - corner), Offset(0f, h), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(0f, h), Offset(corner, h), strokeWidth = stroke, cap = StrokeCap.Round)
            // Bottom-Right
            drawLine(bracketColor, Offset(w - corner, h), Offset(w, h), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(w, h - corner), Offset(w, h), strokeWidth = stroke, cap = StrokeCap.Round)

            // Smooth horizontal laser sweep while actively scanning
            if (!scanCaptured) {
                val y = h * beamProgress
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, Color(0xFF60A5FA), Color.Transparent)
                    ),
                    start = Offset(16.dp.toPx(), y),
                    end = Offset(w - 16.dp.toPx(), y),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * Wrapping FlowRow of rounded signal chips so technical evidence scans cleanly at a glance.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignalChipFlow(
    signals: List<String>,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        signals.forEach { raw ->
            val label = raw.replace('_', ' ')
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(containerColor.copy(alpha = 0.65f))
                    .border(0.75.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
