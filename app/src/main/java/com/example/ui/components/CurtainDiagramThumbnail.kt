package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.domain.curtain.CurtainType

@Composable
fun CurtainDiagramThumbnail(
    curtainType: CurtainType,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val wallColor = MaterialTheme.colorScheme.surface
    val frameColor = MaterialTheme.colorScheme.outline
    val frontCurtainColor = if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFF3E5B53)
    val backCurtainColor = Color(0xFF9EB4AD)
    val hardwareColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Window opening coordinates
            val winLeft = if (curtainType.isInsideWindow) w * 0.14f else w * 0.22f
            val winRight = if (curtainType.isInsideWindow) w * 0.86f else w * 0.78f
            val winTop = if (curtainType.isInsideWindow) h * 0.14f else h * 0.22f
            val winBottom = if (curtainType.isInsideWindow) h * 0.86f else h * 0.82f

            // Window glass backdrop
            drawRoundRect(
                color = wallColor,
                topLeft = Offset(winLeft, winTop),
                size = Size(winRight - winLeft, winBottom - winTop),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Window panes
            drawLine(
                color = frameColor.copy(alpha = 0.45f),
                start = Offset((winLeft + winRight) / 2f, winTop),
                end = Offset((winLeft + winRight) / 2f, winBottom),
                strokeWidth = 1.5f
            )
            drawLine(
                color = frameColor.copy(alpha = 0.45f),
                start = Offset(winLeft, (winTop + winBottom) / 2f),
                end = Offset(winRight, (winTop + winBottom) / 2f),
                strokeWidth = 1.5f
            )

            // Outer window casing when Inside-Window mount
            if (curtainType.isInsideWindow) {
                drawRoundRect(
                    color = frameColor,
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winRight - winLeft, winBottom - winTop),
                    cornerRadius = CornerRadius(4f, 4f),
                    style = Stroke(width = 4f)
                )
            } else {
                drawRoundRect(
                    color = frameColor.copy(alpha = 0.6f),
                    topLeft = Offset(winLeft, winTop),
                    size = Size(winRight - winLeft, winBottom - winTop),
                    cornerRadius = CornerRadius(3f, 3f),
                    style = Stroke(width = 2f)
                )
            }

            val rodLeft = if (curtainType.isInsideWindow) winLeft + 4f else w * 0.08f
            val rodRight = if (curtainType.isInsideWindow) winRight - 4f else w * 0.92f
            val curtainTop = if (curtainType.isInsideWindow) winTop + 8f else h * 0.14f
            val curtainBottom = if (curtainType.isInsideWindow) winBottom - 3f else h * 0.92f

            when (curtainType) {
                CurtainType.DOUBLE_FRONT_RING_BACK_PLEATED_RING -> {
                    // Back pleated ring sheer center layer
                    drawCurtainPanel(
                        left = w * 0.24f,
                        right = w * 0.76f,
                        top = curtainTop - 4f,
                        bottom = curtainBottom - 4f,
                        color = backCurtainColor.copy(alpha = 0.78f),
                        foldCount = 7,
                        isRipple = false,
                        isPleated = true
                    )
                    drawRodWithRings(rodLeft, rodRight, curtainTop - 5f, hardwareColor.copy(alpha = 0.75f), 8, small = true)
                    // Front eyelet ring outer drapes
                    drawCurtainPanel(rodLeft, w * 0.36f, curtainTop + 4f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawCurtainPanel(w * 0.64f, rodRight, curtainTop + 4f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawRodWithRings(rodLeft - 2f, rodRight + 2f, curtainTop + 4f, hardwareColor, 8, small = false)
                }

                CurtainType.DOUBLE_FRONT_RING_BACK_PLEATED_RUNNER -> {
                    // Back track + pleated drape
                    drawTrackBar(rodLeft, rodRight, curtainTop - 6f, frameColor)
                    drawCurtainPanel(
                        left = w * 0.24f,
                        right = w * 0.76f,
                        top = curtainTop - 4f,
                        bottom = curtainBottom - 4f,
                        color = backCurtainColor.copy(alpha = 0.78f),
                        foldCount = 7,
                        isRipple = false,
                        isPleated = true
                    )
                    // Front rod + eyelet rings
                    drawCurtainPanel(rodLeft, w * 0.36f, curtainTop + 5f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawCurtainPanel(w * 0.64f, rodRight, curtainTop + 5f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawRodWithRings(rodLeft - 2f, rodRight + 2f, curtainTop + 5f, hardwareColor, 8, small = false)
                }

                CurtainType.DOUBLE_FRONT_RIPPLE_BACK_PLEATED_RUNNER -> {
                    // Back track + pleated drape
                    drawTrackBar(rodLeft, rodRight, curtainTop - 6f, frameColor)
                    drawCurtainPanel(
                        left = w * 0.24f,
                        right = w * 0.76f,
                        top = curtainTop - 4f,
                        bottom = curtainBottom - 4f,
                        color = backCurtainColor.copy(alpha = 0.78f),
                        foldCount = 7,
                        isRipple = false,
                        isPleated = true
                    )
                    // Front sleek track + smooth ripple S-folds
                    drawTrackBar(rodLeft - 2f, rodRight + 2f, curtainTop + 3f, hardwareColor)
                    drawCurtainPanel(rodLeft, w * 0.38f, curtainTop + 4f, curtainBottom, frontCurtainColor, 4, true, false)
                    drawCurtainPanel(w * 0.62f, rodRight, curtainTop + 4f, curtainBottom, frontCurtainColor, 4, true, false)
                }

                CurtainType.RIPPLE, CurtainType.RIPPLE_INSIDE_WINDOW -> {
                    drawTrackBar(rodLeft, rodRight, curtainTop, hardwareColor)
                    drawCurtainPanel(rodLeft, rodLeft + (rodRight - rodLeft) * 0.34f, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, true, false)
                    drawCurtainPanel(rodRight - (rodRight - rodLeft) * 0.34f, rodRight, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, true, false)
                }

                CurtainType.RING, CurtainType.RING_INSIDE_WINDOW -> {
                    drawCurtainPanel(rodLeft, rodLeft + (rodRight - rodLeft) * 0.34f, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawCurtainPanel(rodRight - (rodRight - rodLeft) * 0.34f, rodRight, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, false, false)
                    drawRodWithRings(rodLeft, rodRight, curtainTop + 2f, hardwareColor, 8, small = false)
                }

                CurtainType.PLEATED, CurtainType.PLEATED_INSIDE_WINDOW -> {
                    drawTrackBar(rodLeft, rodRight, curtainTop, hardwareColor)
                    drawCurtainPanel(rodLeft, rodLeft + (rodRight - rodLeft) * 0.35f, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, false, true)
                    drawCurtainPanel(rodRight - (rodRight - rodLeft) * 0.35f, rodRight, curtainTop + 2f, curtainBottom, frontCurtainColor, 4, false, true)
                }
            }
        }
    }
}

private fun DrawScope.drawTrackBar(left: Float, right: Float, y: Float, color: Color) {
    drawLine(
        color = color,
        start = Offset(left, y),
        end = Offset(right, y),
        strokeWidth = 3.5f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawRodWithRings(
    left: Float,
    right: Float,
    y: Float,
    color: Color,
    ringCount: Int,
    small: Boolean
) {
    drawLine(
        color = color,
        start = Offset(left, y),
        end = Offset(right, y),
        strokeWidth = if (small) 2.5f else 3.5f,
        cap = StrokeCap.Round
    )
    // Finials
    drawCircle(color = color, radius = if (small) 3f else 4.5f, center = Offset(left, y))
    drawCircle(color = color, radius = if (small) 3f else 4.5f, center = Offset(right, y))

    val span = (right - left) * 0.28f
    val r = if (small) 2.2f else 3.5f
    val leftCluster = 3
    for (i in 0 until leftCluster) {
        val x = left + 7f + (span / leftCluster) * i
        drawCircle(color = Color.White, radius = r, center = Offset(x, y))
        drawCircle(color = color, radius = r, center = Offset(x, y), style = Stroke(width = 1.6f))
    }
    for (i in 0 until leftCluster) {
        val x = right - 7f - (span / leftCluster) * i
        drawCircle(color = Color.White, radius = r, center = Offset(x, y))
        drawCircle(color = color, radius = r, center = Offset(x, y), style = Stroke(width = 1.6f))
    }
}

private fun DrawScope.drawCurtainPanel(
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
    color: Color,
    foldCount: Int,
    isRipple: Boolean,
    isPleated: Boolean
) {
    val panelW = right - left
    if (panelW <= 2f) return
    val path = Path().apply {
        moveTo(left, top)
        if (isRipple) {
            val step = panelW / foldCount
            for (i in 0 until foldCount) {
                val x1 = left + i * step
                val xMid = x1 + step * 0.5f
                val x2 = x1 + step
                quadraticTo(xMid, top - 3f, x2, top)
            }
        } else {
            lineTo(right, top)
        }
        lineTo(right, bottom)
        // Soft bottom wave hem
        val step = panelW / foldCount
        for (i in foldCount - 1 downTo 0) {
            val xRight = left + (i + 1) * step
            val xMid = left + i * step + step * 0.5f
            val xLeft = left + i * step
            quadraticTo(xMid, bottom + if (i % 2 == 0) 2.5f else -1.5f, xLeft, bottom)
        }
        close()
    }
    drawPath(path = path, color = color)

    // Vertical fold / pleat shading lines
    val step = panelW / foldCount
    for (i in 1 until foldCount) {
        val x = left + i * step
        drawLine(
            color = Color.Black.copy(alpha = if (isPleated) 0.25f else 0.16f),
            start = Offset(x, top + (if (isPleated) 6f else 2f)),
            end = Offset(x, bottom),
            strokeWidth = 1.4f
        )
        if (isPleated) {
            // Pinch pleat V at header
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(x - 2.5f, top),
                end = Offset(x, top + 7f),
                strokeWidth = 1.2f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(x + 2.5f, top),
                end = Offset(x, top + 7f),
                strokeWidth = 1.2f
            )
        }
    }
}
