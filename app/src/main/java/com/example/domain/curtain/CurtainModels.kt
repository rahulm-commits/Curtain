package com.example.domain.curtain

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset

enum class VisualisationStep(
    val index: Int,
    val shortTitle: String,
    val fullTitle: String
) {
    PHOTO(0, "Photo", "1. Capture or Upload Window Photo"),
    MARK_AREA(1, "Mark Area", "2. Mark Curtain Installation Area"),
    CURTAIN_TYPE(2, "Style", "3. Select Curtain Type"),
    CLOTH_MATERIAL(3, "Fabric", "4. Select Cloth Material"),
    PREVIEW_RESULT(4, "Preview", "5. AI Curtain Preview")
}

enum class CurtainCategory(val label: String) {
    DOUBLE("Double Layer"),
    SINGLE_OUTSIDE("Single Outside"),
    INSIDE_WINDOW("Inside Window")
}

enum class CurtainType(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val category: CurtainCategory,
    val isDouble: Boolean,
    val isInsideWindow: Boolean,
    val aiArchitecturalSpec: String
) {
    DOUBLE_FRONT_RING_BACK_PLEATED_RING(
        id = "double_front_ring_back_pleated_ring",
        displayName = "Double Curtain – Front Ring, Back Pleated Ring",
        shortLabel = "Double: Ring + Pleated Ring",
        subtitle = "Dual rod system with front eyelet rings & back pleated ring drape",
        category = CurtainCategory.DOUBLE,
        isDouble = true,
        isInsideWindow = false,
        aiArchitecturalSpec = "A two-layer double curtain mounted on dual curtain rods: the FRONT layer uses metallic eyelet rings threaded onto a decorative front rod with the FRONT cloth fabric, and the BACK layer behind it uses tailored pinch-pleat headings hanging from small rings on a parallel rear rod using the BACK cloth fabric. Render realistic depth separation and shadows between front and back layers."
    ),
    DOUBLE_FRONT_RING_BACK_PLEATED_RUNNER(
        id = "double_front_ring_back_pleated_runner",
        displayName = "Double Curtain – Front Ring, Back Pleated Runner",
        shortLabel = "Double: Ring + Pleated Runner",
        subtitle = "Front decorative eyelet rod paired with rear ceiling/wall track runner",
        category = CurtainCategory.DOUBLE,
        isDouble = true,
        isInsideWindow = false,
        aiArchitecturalSpec = "A two-layer double curtain: the FRONT layer features metallic eyelet rings on a visible decorative curtain rod using the FRONT cloth fabric, and the BACK layer behind it features tailored pinch-pleat headings gliding on a recessed ceiling/wall track with runners using the BACK cloth fabric."
    ),
    DOUBLE_FRONT_RIPPLE_BACK_PLEATED_RUNNER(
        id = "double_front_ripple_back_pleated_runner",
        displayName = "Double Curtain – Front Ripple, Back Pleated Runner",
        shortLabel = "Double: Ripple + Pleated Runner",
        subtitle = "Uniform S-fold wave track in front with pleated track behind",
        category = CurtainCategory.DOUBLE,
        isDouble = true,
        isInsideWindow = false,
        aiArchitecturalSpec = "A two-layer luxury track double curtain: the FRONT layer is a modern Ripple-fold (S-fold) curtain with smooth, uniform, architectural cylindrical waves hanging from a front track using the FRONT cloth fabric, and the BACK layer behind it is a classic tailored pleated curtain on a parallel rear track using the BACK cloth fabric."
    ),
    RIPPLE(
        id = "ripple",
        displayName = "Ripple Curtain",
        shortLabel = "Ripple Curtain",
        subtitle = "Clean continuous S-fold waves along concealed or sleek track",
        category = CurtainCategory.SINGLE_OUTSIDE,
        isDouble = false,
        isInsideWindow = false,
        aiArchitecturalSpec = "A single-layer Ripple-fold (S-fold) curtain mounted outside/above the window frame on a sleek track, featuring smooth, evenly spaced vertical S-curve cylindrical folds from top header to hem."
    ),
    RING(
        id = "ring",
        displayName = "Ring / Eyelet Curtain",
        shortLabel = "Eyelet / Ring",
        subtitle = "Classic metallic grommet eyelets on exposed decorative rod",
        category = CurtainCategory.SINGLE_OUTSIDE,
        isDouble = false,
        isInsideWindow = false,
        aiArchitecturalSpec = "A single-layer Eyelet Ring curtain mounted outside/above the window frame on an exposed decorative rod with metallic grommet rings punched cleanly along the top header, creating deep natural vertical folds."
    ),
    PLEATED(
        id = "pleated",
        displayName = "Pleated Curtain",
        shortLabel = "Pleated Curtain",
        subtitle = "Tailored pinch pleats gathered cleanly from header tape/track",
        category = CurtainCategory.SINGLE_OUTSIDE,
        isDouble = false,
        isInsideWindow = false,
        aiArchitecturalSpec = "A single-layer tailored Pinch-Pleated curtain mounted outside/above the window frame on a track or rod, with structured gathered pleats at the top header cascading into graceful tailored folds."
    ),
    RIPPLE_INSIDE_WINDOW(
        id = "ripple_inside_window",
        displayName = "Ripple Curtain (Inside the Window)",
        shortLabel = "Ripple (Inside Window)",
        subtitle = "Recessed S-fold curtain fitted neatly inside the window frame",
        category = CurtainCategory.INSIDE_WINDOW,
        isDouble = false,
        isInsideWindow = true,
        aiArchitecturalSpec = "An inside-mount Ripple-fold (S-fold) curtain installed strictly INSIDE the window recess/opening, fitted neatly within the inner reveal/frame from the top lintel down to the window sill without overlapping the outer wall or casing."
    ),
    RING_INSIDE_WINDOW(
        id = "ring_inside_window",
        displayName = "Ring / Eyelet Curtain (Inside the Window)",
        shortLabel = "Eyelet (Inside Window)",
        subtitle = "Recessed eyelet ring curtain mounted within the window opening",
        category = CurtainCategory.INSIDE_WINDOW,
        isDouble = false,
        isInsideWindow = true,
        aiArchitecturalSpec = "An inside-mount Eyelet Ring curtain on a fitted rod mounted strictly INSIDE the window recess/opening, neatly contained within the window reveal down to the sill without covering the outer wall."
    ),
    PLEATED_INSIDE_WINDOW(
        id = "pleated_inside_window",
        displayName = "Pleated Curtain (Inside the Window)",
        shortLabel = "Pleated (Inside Window)",
        subtitle = "Recessed pleated drape fitted cleanly inside the window reveal",
        category = CurtainCategory.INSIDE_WINDOW,
        isDouble = false,
        isInsideWindow = true,
        aiArchitecturalSpec = "An inside-mount Pinch-Pleated curtain on a recessed track fitted strictly INSIDE the window opening/reveal, neatly tailored from the inner top frame down to the window sill without overlapping the surrounding wall."
    )
}

enum class SelectionTool(val label: String) {
    PAN_ZOOM("Move / Zoom"),
    BRUSH("Brush"),
    POLYGON("Polygon"),
    ERASER("Eraser")
}

data class MaskStroke(
    val points: List<Offset>, // Normalized [0f..1f] coordinates relative to image bounds
    val strokeWidthNormalized: Float,
    val isEraser: Boolean = false
)

data class PolygonRegion(
    val vertices: List<Offset>, // Normalized [0f..1f] coordinates
    val isClosed: Boolean = true
)

data class MaskSnapshot(
    val strokes: List<MaskStroke>,
    val polygons: List<PolygonRegion>,
    val activePolygonVertices: List<Offset>
)

data class MaskEditorState(
    val tool: SelectionTool = SelectionTool.POLYGON,
    val brushSizeNormalized: Float = 0.045f,
    val strokes: List<MaskStroke> = emptyList(),
    val polygons: List<PolygonRegion> = emptyList(),
    val activePolygonVertices: List<Offset> = emptyList(),
    val undoStack: List<MaskSnapshot> = emptyList(),
    val redoStack: List<MaskSnapshot> = emptyList()
) {
    val hasSelection: Boolean
        get() = strokes.any { !it.isEraser && it.points.isNotEmpty() } ||
            polygons.any { it.vertices.size >= 3 }

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

data class ClothSelection(
    val frontClothBitmap: Bitmap? = null,
    val frontClothLabel: String = "",
    val backClothBitmap: Bitmap? = null,
    val backClothLabel: String = ""
)

enum class ComparisonMode(val label: String) {
    SLIDER("Split Slider"),
    AI_ONLY("AI Preview"),
    ORIGINAL_ONLY("Original"),
    SIDE_BY_SIDE("Side by Side")
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Loading(
        val elapsedSeconds: Int = 0,
        val statusMessage: String = "Preparing room & fabric references..."
    ) : GenerationUiState
    data class Success(
        val generatedBitmap: Bitmap,
        val savedMessage: String? = null
    ) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}
