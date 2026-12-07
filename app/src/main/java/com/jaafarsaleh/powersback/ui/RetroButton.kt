package com.jaafarsaleh.powersback.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Illuminated red rocker switch: a black housing around a textured translucent
 * lens marked I/O. Mounted upside down: O on top, and the raised lip rocks to the
 * top as the lamp lights when on.
 */
@Composable
fun RetroPowerButton(
    on: Boolean,
    onClick: () -> Unit,
    label: String,
    stateLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 240.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    val rock by animateFloatAsState(
        if (on) 1f else 0f, tween(130, easing = FastOutSlowInEasing), label = "rock",
    )
    val glow by animateFloatAsState(if (on) 1f else 0f, tween(320), label = "glow")

    val breathe = rememberInfiniteTransition(label = "breathe")
    val pulse by breathe.animateFloat(
        initialValue = 0.9f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Spacer(
        modifier
            .size(width = size * 0.72f, height = size)
            .scale(scale)
            .semantics {
                contentDescription = label
                stateDescription = stateLabel
            }
            .clickable(interactionSource = interaction, indication = null, role = Role.Switch) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .rotate(180f)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val housing = Rect(w * 0.06f, h * 0.045f, w * 0.94f, h * 0.955f)
                val well = housing.deflate(w * 0.085f)
                val rocker = well.deflate(w * 0.014f)
                val lipHeight = rocker.height * 0.17f
                val faceHeight = rocker.height - lipHeight
                val rockerClip = Path().apply {
                    addRoundRect(RoundRect(rocker, CornerRadius(w * 0.02f)))
                }

                // Moulded lens texture, built once and moved with the face.
                val cell = rocker.width / 26f
                val grid = Path().apply {
                    var x = cell
                    while (x < rocker.width) {
                        moveTo(x, 0f)
                        lineTo(x, faceHeight)
                        x += cell
                    }
                    var y = cell
                    while (y < faceHeight) {
                        moveTo(0f, y)
                        lineTo(rocker.width, y)
                        y += cell
                    }
                }
                val gridStroke = Stroke(width = cell * 0.2f)

                onDrawBehind {
                    val light = glow * (if (on) pulse else 1f)
                    val faceTop = rocker.top + lipHeight * (1f - rock)
                    val face = Rect(rocker.left, faceTop, rocker.right, faceTop + faceHeight)
                    val lampCenter = face.center

                    // Light spilling around the switch.
                    if (glow > 0f) {
                        drawCircle(
                            Brush.radialGradient(
                                0f to Color(0xFFFF2A1A).copy(alpha = 0.5f * light),
                                0.6f to Color(0xFFFF2A1A).copy(alpha = 0.16f * light),
                                1f to Color.Transparent,
                                center = center, radius = h * 0.62f,
                            ),
                            radius = h * 0.62f, center = center,
                        )
                    }

                    // Mounting clips.
                    val clipSize = Size(w * 0.5f, h * 0.05f)
                    val clipX = (w - clipSize.width) / 2f
                    drawRect(Color(0xFF151515), Offset(clipX, housing.top - clipSize.height * 0.7f), clipSize)
                    drawRect(Color(0xFF151515), Offset(clipX, housing.bottom - clipSize.height * 0.3f), clipSize)

                    // Black housing.
                    drawRoundRect(
                        Brush.linearGradient(
                            listOf(Color(0xFF3B3B3B), Color(0xFF1D1D1D), Color(0xFF0E0E0E)),
                            start = housing.topLeft, end = housing.bottomRight,
                        ),
                        housing.topLeft, housing.size, CornerRadius(w * 0.035f),
                    )
                    drawRoundRect(
                        Color.Black, well.topLeft, well.size, CornerRadius(w * 0.03f),
                    )

                    clipPath(rockerClip) {
                        // Raised lip, visible at whichever end is sticking out.
                        drawRect(
                            Brush.verticalGradient(
                                listOf(
                                    lerp(Color(0xFF8E1A10), Color(0xFFFF8A24), glow),
                                    lerp(Color(0xFFC92C16), Color(0xFFFF4A14), glow),
                                    lerp(Color(0xFF8E1A10), Color(0xFFD51B0E), glow),
                                ),
                                startY = rocker.top, endY = rocker.bottom,
                            ),
                            rocker.topLeft, rocker.size,
                        )

                        // Lens face, with the lamp behind its centre.
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(
                                    lerp(Color(0xFF9C1710), Color(0xFFFFB03A), light),
                                    lerp(Color(0xFF7E100B), Color(0xFFFF3D12), light),
                                    lerp(Color(0xFF4F0806), Color(0xFFB30F08), light),
                                ),
                                center = lampCenter, radius = face.height * 0.68f,
                            ),
                            face.topLeft, face.size,
                        )
                        clipRect(face.left, face.top, face.right, face.bottom) {
                            translate(face.left, face.top) {
                                drawPath(grid, Color.Black.copy(alpha = 0.3f), style = gridStroke)
                            }
                        }

                        // Bright edges where the lip meets the face.
                        val seam = w * 0.009f
                        val topLip = (1f - rock).coerceIn(0f, 1f)
                        val bottomLip = rock.coerceIn(0f, 1f)
                        drawLine(
                            Color(0xFFFFD9C2).copy(alpha = 0.85f * topLip),
                            Offset(face.left, face.top), Offset(face.right, face.top), seam,
                        )
                        drawLine(
                            Color(0xFFFFD9C2).copy(alpha = 0.85f * bottomLip),
                            Offset(face.left, face.bottom), Offset(face.right, face.bottom), seam,
                        )

                        // I and O markings.
                        val mark = lerp(Color(0xFFD9CFCB), Color(0xFFFFF4EA), glow)
                        val markWidth = face.width * 0.07f
                        val iCenter = face.center.y - face.height * 0.22f
                        val iHalf = face.height * 0.1f
                        drawLine(
                            mark,
                            Offset(face.center.x, iCenter - iHalf),
                            Offset(face.center.x, iCenter + iHalf),
                            markWidth,
                        )
                        drawCircle(
                            mark,
                            radius = face.height * 0.1f,
                            center = Offset(face.center.x, face.center.y + face.height * 0.23f),
                            style = Stroke(width = markWidth * 0.85f),
                        )

                        // Glassy sheen down the lens.
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.White.copy(alpha = 0.13f),
                                0.22f to Color.Transparent,
                                0.85f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.2f),
                                startX = rocker.left, endX = rocker.right,
                            ),
                            rocker.topLeft, rocker.size,
                        )
                    }
                }
            },
    )
}

private fun lerp(a: Color, b: Color, t: Float) =
    androidx.compose.ui.graphics.lerp(a, b, t.coerceIn(0f, 1f))
