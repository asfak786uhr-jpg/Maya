package com.example.maya.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.maya.ui.MayaStatus
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.LuminousBorder
import com.example.ui.theme.MayaAmber
import com.example.ui.theme.MayaCyan
import com.example.ui.theme.MayaEmerald
import com.example.ui.theme.MayaViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MayaAiOrb(
    status: MayaStatus,
    rmsLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp
) {
    val infinite = rememberInfiniteTransition(label = "maya_orb")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "rms"
    )

    val (primaryGlow, secondaryGlow) = when (status) {
        MayaStatus.LISTENING -> MayaCyan to MayaEmerald
        MayaStatus.THINKING, MayaStatus.EXECUTING -> MayaAmber to MayaViolet
        MayaStatus.SPEAKING -> MayaEmerald to MayaCyan
        MayaStatus.AWAITING_CONFIRMATION -> MayaAmber to MayaCyan
        MayaStatus.IDLE -> MayaCyan to MayaViolet
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .testTag("maya_orb_button")
            .semantics {
                contentDescription = "Maya AI Orb, status ${status.name}. Tap to speak or interrupt."
            }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val reactiveBoost = if (status == MayaStatus.LISTENING) smoothRms * 0.16f else 0f

            // Ambient outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = 0.34f + reactiveBoost),
                        secondaryGlow.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (0.94f + reactiveBoost)
                ),
                radius = maxR,
                center = center
            )

            // Reactive sound rings
            for (ring in 0..2) {
                val r = maxR * (0.56f + ring * 0.13f) * (if (ring == 2) breathe else 1f) +
                    (smoothRms * 12f * (ring + 1))
                drawCircle(
                    color = (if (ring % 2 == 0) primaryGlow else secondaryGlow).copy(
                        alpha = (0.36f - ring * 0.09f).coerceAtLeast(0.08f)
                    ),
                    radius = r.coerceAtMost(maxR * 0.96f),
                    center = center,
                    style = Stroke(width = if (ring == 0) 2.2f else 1.2f)
                )
            }

            // Rotating neural orbital arcs & luminous nodes
            rotate(degrees = orbitAngle, pivot = center) {
                val orbitalR = maxR * 0.68f
                for (i in 0 until 6) {
                    val rad = (i * 60.0) * PI / 180.0
                    val node = Offset(
                        x = center.x + (orbitalR * cos(rad)).toFloat(),
                        y = center.y + (orbitalR * sin(rad)).toFloat()
                    )
                    drawCircle(
                        color = if (i % 2 == 0) primaryGlow else secondaryGlow,
                        radius = if (status == MayaStatus.EXECUTING || status == MayaStatus.LISTENING) 4.8f else 3.4f,
                        center = node
                    )
                }
            }

            // Inner glassmorphic core sphere
            val coreR = maxR * (0.43f * breathe + reactiveBoost * 0.35f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        primaryGlow.copy(alpha = 0.90f),
                        secondaryGlow.copy(alpha = 0.78f),
                        Color(0xFF0A1229)
                    ),
                    center = Offset(center.x - coreR * 0.18f, center.y - coreR * 0.2f),
                    radius = coreR * 1.15f
                ),
                radius = coreR,
                center = center
            )
        }

        Surface(
            color = Color(0xAA060913),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, primaryGlow.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = primaryGlow,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (status) {
                        MayaStatus.LISTENING -> "SUN RAHI HOON"
                        MayaStatus.THINKING -> "PLANNING"
                        MayaStatus.EXECUTING -> "EXECUTING"
                        MayaStatus.SPEAKING -> "SPEAKING"
                        MayaStatus.AWAITING_CONFIRMATION -> "CONFIRM"
                        MayaStatus.IDLE -> "HEY MAYA"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun GlassPanelCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LuminousBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ElevatedPanel.copy(alpha = 0.92f)),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.75f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun FirebaseRequiredNoticeBanner(
    text: String = "Sample AI Mode: Live Gemini AI & cloud sync require Firebase. All native Android controls run live.",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MayaAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MayaAmber.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Firebase notice",
                tint = MayaAmber,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFDE68A)
            )
        }
    }
}
