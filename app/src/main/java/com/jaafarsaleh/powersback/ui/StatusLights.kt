package com.jaafarsaleh.powersback.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaafarsaleh.powersback.ui.theme.LampAmber
import com.jaafarsaleh.powersback.ui.theme.LampOff
import com.jaafarsaleh.powersback.ui.theme.LampOffIcon

/**
 * One indicator lamp. Glows amber when [active], greyed out otherwise.
 * Shows either a glowing [text] (number) or an [icon].
 */
@Composable
fun StatusLight(
    active: Boolean,
    caption: String,
    description: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: Painter? = null,
) {
    val fg by animateColorAsState(if (active) LampAmber else LampOffIcon, tween(350), label = "fg")
    Column(
        modifier
            .width(64.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(56.dp)) {
                val r = size.minDimension / 2f
                if (active) {
                    drawCircle(
                        Brush.radialGradient(
                            listOf(LampAmber.copy(alpha = 0.45f), Color.Transparent),
                            radius = r,
                        ),
                        radius = r,
                    )
                }
                drawCircle(Color(0xFF0E0C0A), radius = r * 0.78f)
                drawCircle(
                    if (active) Brush.radialGradient(listOf(Color(0xFF5A3F0A), Color(0xFF241A06)), radius = r * 0.72f)
                    else Brush.radialGradient(listOf(LampOff, Color(0xFF1A1714)), radius = r * 0.72f),
                    radius = r * 0.72f,
                )
                drawCircle(Color(0xFF4A453D), radius = r * 0.78f, style = Stroke(width = 1.5f))
            }
            when {
                text != null -> Text(
                    text,
                    color = fg,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (text.length > 3) 13.sp else 18.sp,
                        shadow = if (active) Shadow(LampAmber, blurRadius = 18f) else null,
                    ),
                )
                icon != null -> Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            caption,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
