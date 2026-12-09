package com.example.ui.visualiser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ai.CurtainAiService
import com.example.core.ai.CurtainPreviewRequest
import com.example.core.ai.FirebaseCurtainAiService
import com.example.core.image.ImageStorageService
import com.example.domain.curtain.ClothSelection
import com.example.domain.curtain.ComparisonMode
import com.example.domain.curtain.CurtainType
import com.example.domain.curtain.GenerationUiState
import com.example.domain.curtain.MaskEditorState
import com.example.domain.curtain.MaskSnapshot
import com.example.domain.curtain.MaskStroke
import com.example.domain.curtain.PolygonRegion
import com.example.domain.curtain.SelectionTool
import com.example.domain.curtain.VisualisationStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VisualiserUiState(
    val currentStep: VisualisationStep = VisualisationStep.PHOTO,
    val roomBitmap: Bitmap? = null,
    val isLoadingRoomImage: Boolean = false,
    val isLoadingClothImage: Boolean = false,
    val imageError: String? = null,
    val maskState: MaskEditorState = MaskEditorState(),
    val selectedCurtainType: CurtainType = CurtainType.DOUBLE_FRONT_RING_BACK_PLEATED_RING,
    val clothSelection: ClothSelection = ClothSelection(),
    val additionalInstructions: String = "",
    val comparisonMode: ComparisonMode = ComparisonMode.SLIDER,
    val generationState: GenerationUiState = GenerationUiState.Idle,
    val actionBannerMessage: String? = null
) {
    val canProceedToMark: Boolean get() = roomBitmap != null
    val canGenerate: Boolean
        get() = roomBitmap != null &&
            (maskState.hasSelection || maskState.activePolygonVertices.size >= 3) &&
            clothSelection.frontClothBitmap != null &&
            generationState !is GenerationUiState.Loading
}

class VisualiserViewModel(
    private val aiService: CurtainAiService = FirebaseCurtainAiService()
) : ViewModel() {

    private val _uiState = MutableStateFlow(VisualiserUiState())
    val uiState: StateFlow<VisualiserUiState> = _uiState.asStateFlow()

    fun selectStep(step: VisualisationStep) {
        val state = _uiState.value
        if (step != VisualisationStep.PHOTO && state.roomBitmap == null) return
        if (step == VisualisationStep.PREVIEW_RESULT &&
            state.generationState is GenerationUiState.Idle
        ) {
            return
        }
        _uiState.update { it.copy(currentStep = step, imageError = null) }
    }

    fun loadRoomPhoto(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRoomImage = true, imageError = null) }
            ImageStorageService.loadOrientedBitmap(appContext, uri)
                .onSuccess { bitmap ->
                    _uiState.update {
                        it.copy(
                            roomBitmap = bitmap,
                            isLoadingRoomImage = false,
                            maskState = MaskEditorState(),
                            generationState = GenerationUiState.Idle,
                            currentStep = VisualisationStep.PHOTO,
                            imageError = null,
                            actionBannerMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingRoomImage = false,
                            imageError = err.localizedMessage ?: "Failed to load window photograph."
                        )
                    }
                }
        }
    }

    fun rotateRoomPhoto(degrees: Float) {
        val current = _uiState.value.roomBitmap ?: return
        viewModelScope.launch {
            val rotated = ImageStorageService.rotateBitmap(current, degrees)
            _uiState.update { state ->
                val transformedMask = transformMaskOnRotation(state.maskState, degrees)
                state.copy(
                    roomBitmap = rotated,
                    maskState = transformedMask,
                    generationState = GenerationUiState.Idle
                )
            }
        }
    }

    private fun transformMaskOnRotation(mask: MaskEditorState, degrees: Float): MaskEditorState {
        fun rotatePt(pt: Offset): Offset = when {
            degrees > 0f -> Offset(1f - pt.y, pt.x) // 90 deg CW
            degrees < 0f -> Offset(pt.y, 1f - pt.x) // 90 deg CCW
            else -> pt
        }
        return mask.copy(
            strokes = mask.strokes.map { s -> s.copy(points = s.points.map(::rotatePt)) },
            polygons = mask.polygons.map { p -> p.copy(vertices = p.vertices.map(::rotatePt)) },
            activePolygonVertices = mask.activePolygonVertices.map(::rotatePt),
            undoStack = emptyList(),
            redoStack = emptyList()
        )
    }

    fun loadClothPhoto(context: Context, uri: Uri, isFront: Boolean) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingClothImage = true, imageError = null) }
            ImageStorageService.loadOrientedBitmap(appContext, uri, maxDimension = 1024)
                .onSuccess { bitmap ->
                    _uiState.update { state ->
                        val updatedCloth = if (isFront) {
                            state.clothSelection.copy(
                                frontClothBitmap = bitmap,
                                frontClothLabel = "Front Fabric Swatch"
                            )
                        } else {
                            state.clothSelection.copy(
                                backClothBitmap = bitmap,
                                backClothLabel = "Back Fabric Swatch"
                            )
                        }
                        state.copy(
                            clothSelection = updatedCloth,
                            isLoadingClothImage = false,
                            imageError = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingClothImage = false,
                            imageError = err.localizedMessage ?: "Failed to load cloth photograph."
                        )
                    }
                }
        }
    }

    fun clearClothPhoto(isFront: Boolean) {
        _uiState.update { state ->
            val updated = if (isFront) {
                state.clothSelection.copy(frontClothBitmap = null, frontClothLabel = "")
            } else {
                state.clothSelection.copy(backClothBitmap = null, backClothLabel = "")
            }
            state.copy(clothSelection = updated)
        }
    }

    fun selectCurtainType(type: CurtainType) {
        _uiState.update { it.copy(selectedCurtainType = type) }
    }

    fun updateAdditionalInstructions(value: String) {
        _uiState.update { it.copy(additionalInstructions = value) }
    }

    fun setMaskTool(tool: SelectionTool) {
        _uiState.update { state ->
            // Auto-close valid polygon if switching away from Polygon tool
            var currentMask = state.maskState
            if (tool != SelectionTool.POLYGON && currentMask.activePolygonVertices.size >= 3) {
                currentMask = commitActivePolygonInternal(currentMask)
            }
            state.copy(maskState = currentMask.copy(tool = tool))
        }
    }

    fun setBrushSize(normalizedSize: Float) {
        _uiState.update { state ->
            state.copy(maskState = state.maskState.copy(brushSizeNormalized = normalizedSize))
        }
    }

    fun commitStroke(points: List<Offset>, isEraser: Boolean) {
        if (points.isEmpty()) return
        _uiState.update { state ->
            val current = state.maskState
            val snapshot = snapshotOf(current)
            val newStroke = MaskStroke(
                points = points,
                strokeWidthNormalized = current.brushSizeNormalized,
                isEraser = isEraser
            )
            state.copy(
                maskState = current.copy(
                    strokes = current.strokes + newStroke,
                    undoStack = (current.undoStack + snapshot).takeLast(30),
                    redoStack = emptyList()
                )
            )
        }
    }

    fun addPolygonVertex(point: Offset) {
        _uiState.update { state ->
            val current = state.maskState
            val snapshot = snapshotOf(current)
            state.copy(
                maskState = current.copy(
                    activePolygonVertices = current.activePolygonVertices + point,
                    undoStack = (current.undoStack + snapshot).takeLast(30),
                    redoStack = emptyList()
                )
            )
        }
    }

    fun closeActivePolygon() {
        _uiState.update { state ->
            val current = state.maskState
            if (current.activePolygonVertices.size < 3) return@update state
            state.copy(maskState = commitActivePolygonInternal(current))
        }
    }

    private fun commitActivePolygonInternal(current: MaskEditorState): MaskEditorState {
        val snapshot = snapshotOf(current)
        val newPoly = PolygonRegion(vertices = current.activePolygonVertices, isClosed = true)
        return current.copy(
            polygons = current.polygons + newPoly,
            activePolygonVertices = emptyList(),
            undoStack = (current.undoStack + snapshot).takeLast(30),
            redoStack = emptyList()
        )
    }

    fun pushVertexDragUndo() {
        _uiState.update { state ->
            val current = state.maskState
            val snapshot = snapshotOf(current)
            state.copy(
                maskState = current.copy(
                    undoStack = (current.undoStack + snapshot).takeLast(30),
                    redoStack = emptyList()
                )
            )
        }
    }

    fun movePolygonVertex(
        polygonIndex: Int,
        vertexIndex: Int,
        newNormalized: Offset,
        isActivePolygon: Boolean
    ) {
        val clamped = Offset(newNormalized.x.coerceIn(0f, 1f), newNormalized.y.coerceIn(0f, 1f))
        _uiState.update { state ->
            val current = state.maskState
            val updated = if (isActivePolygon) {
                val list = current.activePolygonVertices.toMutableList()
                if (vertexIndex in list.indices) {
                    list[vertexIndex] = clamped
                }
                current.copy(activePolygonVertices = list)
            } else {
                val polys = current.polygons.toMutableList()
                if (polygonIndex in polys.indices) {
                    val verts = polys[polygonIndex].vertices.toMutableList()
                    if (vertexIndex in verts.indices) {
                        verts[vertexIndex] = clamped
                        polys[polygonIndex] = polys[polygonIndex].copy(vertices = verts)
                    }
                }
                current.copy(polygons = polys)
            }
            state.copy(maskState = updated)
        }
    }

    fun undoMask() {
        _uiState.update { state ->
            val current = state.maskState
            val previous = current.undoStack.lastOrNull() ?: return@update state
            val redoSnapshot = snapshotOf(current)
            state.copy(
                maskState = current.copy(
                    strokes = previous.strokes,
                    polygons = previous.polygons,
                    activePolygonVertices = previous.activePolygonVertices,
                    undoStack = current.undoStack.dropLast(1),
                    redoStack = (current.redoStack + redoSnapshot).takeLast(30)
                )
            )
        }
    }

    fun redoMask() {
        _uiState.update { state ->
            val current = state.maskState
            val next = current.redoStack.lastOrNull() ?: return@update state
            val undoSnapshot = snapshotOf(current)
            state.copy(
                maskState = current.copy(
                    strokes = next.strokes,
                    polygons = next.polygons,
                    activePolygonVertices = next.activePolygonVertices,
                    undoStack = (current.undoStack + undoSnapshot).takeLast(30),
                    redoStack = current.redoStack.dropLast(1)
                )
            )
        }
    }

    fun clearMaskSelection() {
        _uiState.update { state ->
            val current = state.maskState
            if (!current.hasSelection && current.activePolygonVertices.isEmpty()) return@update state
            val snapshot = snapshotOf(current)
            state.copy(
                maskState = current.copy(
                    strokes = emptyList(),
                    polygons = emptyList(),
                    activePolygonVertices = emptyList(),
                    undoStack = (current.undoStack + snapshot).takeLast(30),
                    redoStack = emptyList()
                )
            )
        }
    }

    private fun snapshotOf(mask: MaskEditorState) = MaskSnapshot(
        strokes = mask.strokes,
        polygons = mask.polygons,
        activePolygonVertices = mask.activePolygonVertices
    )

    fun setComparisonMode(mode: ComparisonMode) {
        _uiState.update { it.copy(comparisonMode = mode) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(actionBannerMessage = null, imageError = null) }
    }

    fun generatePreview() {
        val currentState = _uiState.value
        val roomBitmap = currentState.roomBitmap ?: run {
            _uiState.update { it.copy(imageError = "Please capture or upload a window photograph first.") }
            return
        }

        // Auto-close active polygon if user placed 3+ points without clicking Close
        var effectiveMask = currentState.maskState
        if (effectiveMask.activePolygonVertices.size >= 3) {
            effectiveMask = commitActivePolygonInternal(effectiveMask)
            _uiState.update { it.copy(maskState = effectiveMask) }
        }

        if (!effectiveMask.hasSelection) {
            _uiState.update {
                it.copy(
                    currentStep = VisualisationStep.MARK_AREA,
                    imageError = "Please mark the curtain installation area on the photograph first."
                )
            }
            return
        }

        val frontCloth = currentState.clothSelection.frontClothBitmap ?: run {
            _uiState.update {
                it.copy(
                    currentStep = VisualisationStep.CLOTH_MATERIAL,
                    imageError = "Please upload a photograph of the cloth material first."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentStep = VisualisationStep.PREVIEW_RESULT,
                    generationState = GenerationUiState.Loading(
                        elapsedSeconds = 0,
                        statusMessage = "Analyzing marked installation boundary..."
                    ),
                    imageError = null,
                    actionBannerMessage = null
                )
            }

            val timerJob = launch {
                var seconds = 0
                while (true) {
                    delay(1000L)
                    seconds++
                    val message = when {
                        seconds < 6 -> "Encoding room perspective & fabric texture..."
                        seconds < 18 -> "Generating ${currentState.selectedCurtainType.shortLabel} folds..."
                        seconds < 35 -> "Matching ambient shadows & daylight..."
                        else -> "Finalizing photorealistic curtain preview..."
                    }
                    _uiState.update { state ->
                        if (state.generationState is GenerationUiState.Loading) {
                            state.copy(
                                generationState = GenerationUiState.Loading(
                                    elapsedSeconds = seconds,
                                    statusMessage = message
                                )
                            )
                        } else state
                    }
                }
            }

            try {
                val maskComposite = ImageStorageService.rasterizeMaskGuide(roomBitmap, effectiveMask)
                val request = CurtainPreviewRequest(
                    originalRoomBitmap = roomBitmap,
                    maskComposite = maskComposite,
                    curtainType = currentState.selectedCurtainType,
                    frontClothBitmap = frontCloth,
                    backClothBitmap = if (currentState.selectedCurtainType.isDouble) {
                        currentState.clothSelection.backClothBitmap
                    } else null,
                    additionalInstructions = currentState.additionalInstructions
                )

                val result = aiService.generateCurtainPreview(request)
                timerJob.cancel()

                result.onSuccess { previewBitmap ->
                    _uiState.update {
                        it.copy(
                            generationState = GenerationUiState.Success(previewBitmap),
                            comparisonMode = ComparisonMode.SLIDER
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            generationState = GenerationUiState.Error(
                                err.localizedMessage ?: "AI image generation failed."
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                timerJob.cancel()
                throw e
            } catch (e: Exception) {
                timerJob.cancel()
                _uiState.update {
                    it.copy(
                        generationState = GenerationUiState.Error(
                            e.localizedMessage ?: "Unexpected error generating curtain preview."
                        )
                    )
                }
            }
        }
    }

    fun saveGeneratedImage(context: Context) {
        val successState = _uiState.value.generationState as? GenerationUiState.Success ?: return
        viewModelScope.launch {
            ImageStorageService.saveBitmapToGallery(context, successState.generatedBitmap)
                .onSuccess { msg ->
                    _uiState.update {
                        it.copy(actionBannerMessage = msg)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(imageError = err.localizedMessage ?: "Failed to save image.")
                    }
                }
        }
    }

    fun shareGeneratedImage(context: Context, onLaunchChooser: (Intent) -> Unit) {
        val successState = _uiState.value.generationState as? GenerationUiState.Success ?: return
        viewModelScope.launch {
            ImageStorageService.createShareUri(context, successState.generatedBitmap)
                .onSuccess { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/jpeg"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Curtain Preview: ${_uiState.value.selectedCurtainType.displayName}"
                        )
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    onLaunchChooser(Intent.createChooser(shareIntent, "Share Curtain Preview"))
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(imageError = err.localizedMessage ?: "Failed to prepare image for sharing.")
                    }
                }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                VisualiserViewModel(aiService = FirebaseCurtainAiService())
            }
        }
    }
}
