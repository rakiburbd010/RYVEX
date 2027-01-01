package com.ryvex.ai.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Cyan = Color(0xFF00D9FF)
private val Navy = Color(0xFF020B18)

@Composable
fun HologramScreen(speaking: Boolean, status: String, onCoreTap: (Boolean) -> Unit) {
    var bangla by rememberSaveable { mutableStateOf(false) }
    val motion = rememberInfiniteTransition(label = "core")
    val angle by motion.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "angle"
    )
    val pulse by motion.animateFloat(
        0.85f, 1.1f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Navy)
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("R Y V E X", color = Cyan, fontSize = 32.sp, fontFamily = FontFamily.Monospace)

        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clickable { onCoreTap(bangla) }
        ) {
            val r = size.minDimension / 2
            val glow = if (speaking) pulse else 1f
            drawCircle(
                Brush.radialGradient(
                    listOf(Color.White, Cyan.copy(alpha = 0.6f), Color.Transparent),
                    radius = r * 0.5f * glow
                ),
                radius = r * 0.5f * glow
            )
            listOf(0.9f, 0.72f, 0.55f).forEachIndexed { i, scale ->
                val d = r * scale * 2
                rotate(if (i % 2 == 0) angle else -angle) {
                    repeat(3) { part ->
                        drawArc(
                            color = Cyan.copy(alpha = 1f - i * 0.25f),
                            startAngle = part * 120f,
                            sweepAngle = 70f + i * 10f,
                            useCenter = false,
                            topLeft = Offset(center.x - d / 2, center.y - d / 2),
                            size = Size(d, d),
                            style = Stroke(width = (6 - i).dp.toPx())
                        )
                    }
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(status, color = Cyan, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = { bangla = !bangla }) {
                Text(if (bangla) "ভাষা: বাংলা" else "Language: English", color = Cyan)
            }
        }
    }
}
