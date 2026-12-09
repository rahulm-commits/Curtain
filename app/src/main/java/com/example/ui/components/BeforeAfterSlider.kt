package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.curtain.ComparisonMode
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ComparisonPreviewPane(
    originalBitmap: Bitmap,
    generatedBitmap: Bitmap,
    mode: ComparisonMode,
    modifier: Modifier = Modifier
) {
    val originalImage = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val generatedImage = remember(generatedBitmap) { generatedBitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(Color(0xFF141A18))
    ) {
        when (mode) {
            ComparisonMode.SLIDER -> {
                var splitFraction by remember(generatedBitmap) { mutableFloatStateOf(0.55f) }
                val density = LocalDensity.current

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                splitFraction = (splitFraction + dragAmount / width).coerceIn(0.04f, 0.96f)
                            }
                        }
                        .testTag("before_after_slider")
                ) {
                    val cW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val cH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val imgW = originalBitmap.width.toFloat().coerceAtLeast(1f)
                    val imgH = originalBitmap.height.toFloat().coerceAtLeast(1f)
                    val fitScale = min(cW / imgW, cH / imgH)
                    val drawnW = imgW * fitScale
                    val drawnH = imgH * fitScale
                    val left = (cW - drawnW) / 2f
                    val top = (cH - drawnH) / 2f
                    val splitX = cW * splitFraction

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Left side: Original room
                        clipRect(left = 0f, top = 0f, right = splitX, bottom = cH) {
                            drawImage(
                                image = originalImage,
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(drawnW.roundToInt(), drawnH.roundToInt())
                            )
                        }
                        // Right side: AI Preview
                        clipRect(left = splitX, top = 0f, right = cW, bottom = cH) {
                            drawImage(
                                image = generatedImage,
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(drawnW.roundToInt(), drawnH.roundToInt())
                            )
                        }
                        // Divider line
                        drawLine(
                            color = Color.White,
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, cH),
                            strokeWidth = 3.dp.toPx()
                        )
                    }

                    // Draggable handle pill
                    val handleSize = 44.dp
                    val handleOffsetX = with(density) { (splitX - handleSize.toPx() / 2f).roundToInt() }
                    Surface(
                        modifier = Modifier
                            .offset { IntOffset(handleOffsetX, 0) }
                            .align(Alignment.CenterStart)
                            .size(handleSize),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CompareArrows,
                                contentDescription = "Drag to compare original and AI curtain preview",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Corner labels
                    ComparisonBadge(
                        text = "ORIGINAL",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
                    ComparisonBadge(
                        text = "AI PREVIEW",
                        isAccent = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                }
            }

            ComparisonMode.AI_ONLY -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = generatedImage,
                        contentDescription = "AI Generated Curtain Preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    ComparisonBadge(
                        text = "AI PREVIEW",
                        isAccent = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                }
            }

            ComparisonMode.ORIGINAL_ONLY -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = originalImage,
                        contentDescription = "Original Room Photograph",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    ComparisonBadge(
                        text = "ORIGINAL",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
                }
            }

            ComparisonMode.SIDE_BY_SIDE -> {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1211))
                    ) {
                        Image(
                            bitmap = originalImage,
                            contentDescription = "Original Room Photograph",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        ComparisonBadge(
                            text = "ORIGINAL",
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0E1211))
                    ) {
                        Image(
                            bitmap = generatedImage,
                            contentDescription = "AI Curtain Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                        ComparisonBadge(
                            text = "AI PREVIEW",
                            isAccent = true,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonBadge(
    text: String,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (isAccent) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f)
        } else {
            Color.Black.copy(alpha = 0.65f)
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
