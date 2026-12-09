package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.curtain.MaskEditorState
import com.example.domain.curtain.SelectionTool
import com.example.ui.theme.MaskBoundaryGold
import com.example.ui.theme.MaskHighlightTeal
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun InteractiveMaskCanvas(
    roomBitmap: Bitmap,
    maskState: MaskEditorState,
    isMarkingEnabled: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onStrokeCommit: (points: List<Offset>, isEraser: Boolean) -> Unit,
    onAddPolygonVertex: (normalizedPoint: Offset) -> Unit,
    onCloseActivePolygon: () -> Unit,
    onPolygonVertexMoveStart: () -> Unit,
    onPolygonVertexMove: (polygonIndex: Int, vertexIndex: Int, newNormalized: Offset, isActivePolygon: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(roomBitmap) { roomBitmap.asImageBitmap() }
    var zoom by remember(roomBitmap) { mutableFloatStateOf(1f) }
    var pan by remember(roomBitmap) { mutableStateOf(Offset.Zero) }

    // Live stroke preview while finger/mouse is down
    var liveStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    val currentMaskState by rememberUpdatedState(maskState)
    val currentIsMarkingEnabled by rememberUpdatedState(isMarkingEnabled)
    val density = LocalDensity.current
    val vertexHitRadiusPx = with(density) { 24.dp.toPx() }

    BoxWithConstraints(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(Color(0xFF141A18))
            .clipToBounds()
    ) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val imgW = roomBitmap.width.toFloat().coerceAtLeast(1f)
        val imgH = roomBitmap.height.toFloat().coerceAtLeast(1f)

        val fitScale = min(containerW / imgW, containerH / imgH)
        val drawnW = imgW * fitScale
        val drawnH = imgH * fitScale
        val baseLeft = (containerW - drawnW) / 2f
        val baseTop = (containerH - drawnH) / 2f
        val canvasCenter = Offset(containerW / 2f, containerH / 2f)

        fun screenToNormalized(screenPos: Offset): Offset {
            val ux = (screenPos.x - canvasCenter.x - pan.x) / zoom + canvasCenter.x
            val uy = (screenPos.y - canvasCenter.y - pan.y) / zoom + canvasCenter.y
            val nx = ((ux - baseLeft) / drawnW).coerceIn(0f, 1f)
            val ny = ((uy - baseTop) / drawnH).coerceIn(0f, 1f)
            return Offset(nx, ny)
        }

        fun normalizedToUntransformed(norm: Offset): Offset {
            return Offset(
                x = baseLeft + norm.x * drawnW,
                y = baseTop + norm.y * drawnH
            )
        }

        fun normalizedToScreen(norm: Offset): Offset {
            val u = normalizedToUntransformed(norm)
            return Offset(
                x = (u.x - canvasCenter.x) * zoom + canvasCenter.x + pan.x,
                y = (u.y - canvasCenter.y) * zoom + canvasCenter.y + pan.y
            )
        }

        fun clampPan(candidate: Offset, targetZoom: Float): Offset {
            if (targetZoom <= 1f) return Offset.Zero
            val maxPanX = (drawnW * targetZoom - containerW).coerceAtLeast(0f) / 2f + 120f
            val maxPanY = (drawnH * targetZoom - containerH).coerceAtLeast(0f) / 2f + 120f
            return Offset(
                x = candidate.x.coerceIn(-maxPanX, maxPanX),
                y = candidate.y.coerceIn(-maxPanY, maxPanY)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(roomBitmap, isMarkingEnabled, drawnW, drawnH) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        val startPos = firstDown.position

                        val stateSnapshot = currentMaskState
                        val tool = if (!currentIsMarkingEnabled) SelectionTool.PAN_ZOOM else stateSnapshot.tool

                        var draggingVertexInfo: Triple<Int, Int, Boolean>? = null
                        if (tool == SelectionTool.POLYGON) {
                            // Check active polygon vertices first
                            stateSnapshot.activePolygonVertices.forEachIndexed { vIdx, normPt ->
                                val scr = normalizedToScreen(normPt)
                                if (hypot(scr.x - startPos.x, scr.y - startPos.y) <= vertexHitRadiusPx) {
                                    draggingVertexInfo = Triple(-1, vIdx, true)
                                }
                            }
                            // Then check closed polygon vertices
                            if (draggingVertexInfo == null) {
                                stateSnapshot.polygons.forEachIndexed { pIdx, poly ->
                                    poly.vertices.forEachIndexed { vIdx, normPt ->
                                        val scr = normalizedToScreen(normPt)
                                        if (hypot(scr.x - startPos.x, scr.y - startPos.y) <= vertexHitRadiusPx) {
                                            draggingVertexInfo = Triple(pIdx, vIdx, false)
                                        }
                                    }
                                }
                            }
                        }

                        var didMultitouch = false
                        var movedDistance = 0f
                        var hasStartedVertexUndo = false
                        val strokeAccumulator = mutableListOf<Offset>()

                        if (tool == SelectionTool.BRUSH || tool == SelectionTool.ERASER) {
                            val norm = screenToNormalized(startPos)
                            strokeAccumulator.add(norm)
                            liveStrokePoints = strokeAccumulator.toList()
                        }

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChanges = event.changes.filter { it.pressed }

                            if (activeChanges.isEmpty()) {
                                // Gesture ended
                                if (!didMultitouch) {
                                    when (tool) {
                                        SelectionTool.BRUSH, SelectionTool.ERASER -> {
                                            if (strokeAccumulator.isNotEmpty()) {
                                                onStrokeCommit(
                                                    strokeAccumulator.toList(),
                                                    tool == SelectionTool.ERASER
                                                )
                                            }
                                            liveStrokePoints = emptyList()
                                        }
                                        SelectionTool.POLYGON -> {
                                            if (draggingVertexInfo == null && movedDistance < 20f) {
                                                val norm = screenToNormalized(startPos)
                                                val firstActive = currentMaskState.activePolygonVertices.firstOrNull()
                                                if (firstActive != null &&
                                                    currentMaskState.activePolygonVertices.size >= 3
                                                ) {
                                                    val firstScreen = normalizedToScreen(firstActive)
                                                    if (hypot(firstScreen.x - startPos.x, firstScreen.y - startPos.y) <= vertexHitRadiusPx) {
                                                        onCloseActivePolygon()
                                                    } else {
                                                        onAddPolygonVertex(norm)
                                                    }
                                                } else {
                                                    onAddPolygonVertex(norm)
                                                }
                                            }
                                        }
                                        SelectionTool.PAN_ZOOM -> Unit
                                    }
                                } else {
                                    liveStrokePoints = emptyList()
                                }
                                break
                            }

                            if (activeChanges.size >= 2) {
                                // Two-finger pinch zoom & pan works in ANY tool mode
                                if (!didMultitouch) {
                                    didMultitouch = true
                                    liveStrokePoints = emptyList()
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val oldZoom = zoom
                                val newZoom = (oldZoom * zoomChange).coerceIn(1f, 5f)
                                val zoomFactor = if (oldZoom != 0f) newZoom / oldZoom else 1f
                                val updatedPan = (pan + panChange) +
                                    (centroid - canvasCenter - pan) * (1f - zoomFactor)
                                zoom = newZoom
                                pan = clampPan(updatedPan, newZoom)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else {
                                val change = activeChanges.first()
                                val delta = change.position - change.previousPosition
                                movedDistance += hypot(delta.x, delta.y)

                                if (!didMultitouch) {
                                    when (tool) {
                                        SelectionTool.PAN_ZOOM -> {
                                            pan = clampPan(pan + delta, zoom)
                                            change.consume()
                                        }
                                        SelectionTool.BRUSH, SelectionTool.ERASER -> {
                                            val norm = screenToNormalized(change.position)
                                            val last = strokeAccumulator.lastOrNull()
                                            if (last == null || hypot(norm.x - last.x, norm.y - last.y) > 0.003f) {
                                                strokeAccumulator.add(norm)
                                                liveStrokePoints = strokeAccumulator.toList()
                                            }
                                            change.consume()
                                        }
                                        SelectionTool.POLYGON -> {
                                            val target = draggingVertexInfo
                                            if (target != null && movedDistance > 4f) {
                                                if (!hasStartedVertexUndo) {
                                                    onPolygonVertexMoveStart()
                                                    hasStartedVertexUndo = true
                                                }
                                                val norm = screenToNormalized(change.position)
                                                onPolygonVertexMove(
                                                    target.first,
                                                    target.second,
                                                    norm,
                                                    target.third
                                                )
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            // Layer 1: Room Photograph + Mask Overlay rendered with exact zoom/pan transform
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                    }
            ) {
                drawImage(
                    image = imageBitmap,
                    dstOffset = IntOffset(baseLeft.roundToInt(), baseTop.roundToInt()),
                    dstSize = IntSize(drawnW.roundToInt(), drawnH.roundToInt())
                )
            }

            // Layer 2: Transparent mask layer with offscreen compositing so Eraser punches cleanly
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
            ) {
                val minDrawn = min(drawnW, drawnH)

                // Draw closed polygons
                for (polygon in maskState.polygons) {
                    if (polygon.vertices.size >= 3) {
                        val path = Path().apply {
                            val p0 = normalizedToUntransformed(polygon.vertices.first())
                            moveTo(p0.x, p0.y)
                            for (i in 1 until polygon.vertices.size) {
                                val pt = normalizedToUntransformed(polygon.vertices[i])
                                lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(
                            path = path,
                            color = MaskHighlightTeal.copy(alpha = 0.42f)
                        )
                    }
                }

                // Draw committed strokes (brush and eraser)
                for (stroke in maskState.strokes) {
                    if (stroke.points.isEmpty()) continue
                    val strokePx = (stroke.strokeWidthNormalized * minDrawn).coerceAtLeast(6f)
                    val blend = if (stroke.isEraser) BlendMode.Clear else BlendMode.SrcOver
                    val color = if (stroke.isEraser) Color.Transparent else MaskHighlightTeal.copy(alpha = 0.45f)

                    if (stroke.points.size == 1) {
                        val c = normalizedToUntransformed(stroke.points.first())
                        drawCircle(
                            color = color,
                            radius = strokePx / 2f,
                            center = c,
                            blendMode = blend
                        )
                    } else {
                        val path = Path().apply {
                            val p0 = normalizedToUntransformed(stroke.points.first())
                            moveTo(p0.x, p0.y)
                            for (i in 1 until stroke.points.size) {
                                val pt = normalizedToUntransformed(stroke.points[i])
                                lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            ),
                            blendMode = blend
                        )
                    }
                }

                // Draw live in-progress brush/eraser stroke
                if (liveStrokePoints.isNotEmpty()) {
                    val isEraser = maskState.tool == SelectionTool.ERASER
                    val strokePx = (maskState.brushSizeNormalized * minDrawn).coerceAtLeast(6f)
                    val blend = if (isEraser) BlendMode.Clear else BlendMode.SrcOver
                    val color = if (isEraser) Color.Transparent else MaskHighlightTeal.copy(alpha = 0.50f)

                    if (liveStrokePoints.size == 1) {
                        val c = normalizedToUntransformed(liveStrokePoints.first())
                        drawCircle(color = color, radius = strokePx / 2f, center = c, blendMode = blend)
                    } else {
                        val path = Path().apply {
                            val p0 = normalizedToUntransformed(liveStrokePoints.first())
                            moveTo(p0.x, p0.y)
                            for (i in 1 until liveStrokePoints.size) {
                                val pt = normalizedToUntransformed(liveStrokePoints[i])
                                lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = color,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            ),
                            blendMode = blend
                        )
                    }
                }
            }

            // Layer 3: Crisp vector boundary lines & draggable vertex handles (unscaled handle size!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)

                // Closed polygon borders & handles
                maskState.polygons.forEach { polygon ->
                    if (polygon.vertices.size >= 3) {
                        val path = Path().apply {
                            val p0 = normalizedToScreen(polygon.vertices.first())
                            moveTo(p0.x, p0.y)
                            for (i in 1 until polygon.vertices.size) {
                                val pt = normalizedToScreen(polygon.vertices[i])
                                lineTo(pt.x, pt.y)
                            }
                            close()
                        }
                        drawPath(
                            path = path,
                            color = MaskBoundaryGold,
                            style = Stroke(width = 3f, pathEffect = dashEffect)
                        )
                    }
                    if (isMarkingEnabled && maskState.tool == SelectionTool.POLYGON) {
                        polygon.vertices.forEach { v ->
                            val scr = normalizedToScreen(v)
                            drawCircle(color = Color.White, radius = 9.dp.toPx(), center = scr)
                            drawCircle(color = MaskBoundaryGold, radius = 6.dp.toPx(), center = scr)
                        }
                    }
                }

                // Active polygon in progress
                val active = maskState.activePolygonVertices
                if (active.isNotEmpty()) {
                    if (active.size >= 2) {
                        val path = Path().apply {
                            val p0 = normalizedToScreen(active.first())
                            moveTo(p0.x, p0.y)
                            for (i in 1 until active.size) {
                                val pt = normalizedToScreen(active[i])
                                lineTo(pt.x, pt.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = Color.White,
                            style = Stroke(width = 3f)
                        )
                    }
                    active.forEachIndexed { idx, v ->
                        val scr = normalizedToScreen(v)
                        val isFirstCloseable = idx == 0 && active.size >= 3
                        drawCircle(
                            color = if (isFirstCloseable) MaskHighlightTeal else Color.White,
                            radius = if (isFirstCloseable) 11.dp.toPx() else 8.dp.toPx(),
                            center = scr
                        )
                        drawCircle(
                            color = MaskBoundaryGold,
                            radius = if (isFirstCloseable) 7.dp.toPx() else 5.dp.toPx(),
                            center = scr
                        )
                    }
                }
            }
        }

        // Top-left floating Zoom & Rotate Controls (accessible on phone, tablet, and desktop mouse!)
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            tonalElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val next = (zoom / 1.35f).coerceIn(1f, 5f)
                        zoom = next
                        if (next <= 1.02f) {
                            zoom = 1f
                            pan = Offset.Zero
                        }
                    },
                    modifier = Modifier.size(40.dp).testTag("zoom_out_button")
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "${(zoom * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                FilledTonalIconButton(
                    onClick = { zoom = (zoom * 1.35f).coerceIn(1f, 5f) },
                    modifier = Modifier.size(40.dp).testTag("zoom_in_button")
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                }
                if (zoom > 1.02f || pan != Offset.Zero) {
                    FilledTonalIconButton(
                        onClick = {
                            zoom = 1f
                            pan = Offset.Zero
                        },
                        modifier = Modifier.size(40.dp).testTag("zoom_reset_button")
                    ) {
                        Icon(
                            Icons.Default.CenterFocusStrong,
                            contentDescription = "Reset zoom and position",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = {
                        zoom = 1f
                        pan = Offset.Zero
                        onRotateLeft()
                    },
                    modifier = Modifier.size(40.dp).testTag("rotate_left_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.RotateLeft,
                        contentDescription = "Rotate photo left",
                        modifier = Modifier.size(18.dp)
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        zoom = 1f
                        pan = Offset.Zero
                        onRotateRight()
                    },
                    modifier = Modifier.size(40.dp).testTag("rotate_right_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = "Rotate photo right",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Floating "Close Polygon" pill when user has placed >= 3 polygon points
        if (isMarkingEnabled &&
            maskState.tool == SelectionTool.POLYGON &&
            maskState.activePolygonVertices.size >= 3
        ) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp
            ) {
                TextButton(
                    onClick = onCloseActivePolygon,
                    modifier = Modifier.testTag("close_polygon_button")
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = "Complete polygon selection",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = " Close Boundary (${maskState.activePolygonVertices.size} pts)",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
