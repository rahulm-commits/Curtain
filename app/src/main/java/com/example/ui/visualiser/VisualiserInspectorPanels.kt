package com.example.ui.visualiser

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Polyline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.curtain.ComparisonMode
import com.example.domain.curtain.CurtainCategory
import com.example.domain.curtain.CurtainType
import com.example.domain.curtain.GenerationUiState
import com.example.domain.curtain.MaskEditorState
import com.example.domain.curtain.SelectionTool
import com.example.domain.curtain.VisualisationStep
import com.example.ui.components.CurtainDiagramThumbnail
import kotlin.math.roundToInt

@Composable
fun PhotoStepPanel(
    hasPhoto: Boolean,
    frontClothBitmap: Bitmap?,
    onOpenCamera: () -> Unit,
    onUploadGallery: () -> Unit,
    onUploadClothGallery: () -> Unit,
    onCaptureClothCamera: () -> Unit,
    onClearCloth: () -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onNextStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Step 1 · Window & Cloth Photos",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Take a clear front-facing photo of the customer's window or door, or upload one from your device. You can also upload the cloth swatch right here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onOpenCamera,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("open_camera_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasPhoto) "Retake" else "Camera")
            }
            OutlinedButton(
                onClick = onUploadGallery,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("upload_image_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (hasPhoto) "Replace" else "Upload")
            }
        }

        if (hasPhoto) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Adjust orientation",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalIconButton(onClick = onRotateLeft) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate left 90 degrees")
                        }
                        FilledTonalIconButton(onClick = onRotateRight) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate right 90 degrees")
                        }
                    }
                }
            }
        }

        ClothSwatchCard(
            title = "Cloth Material Photo",
            subtitle = "Upload or photograph the cloth swatch alongside your room picture",
            bitmap = frontClothBitmap,
            onUploadGallery = onUploadClothGallery,
            onCaptureCamera = onCaptureClothCamera,
            onClear = onClearCloth,
            testTagPrefix = "step1_cloth"
        )

        if (hasPhoto) {
            Button(
                onClick = onNextStep,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("next_to_mark_button")
            ) {
                Text("Continue to Mark Curtain Area")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun MarkAreaStepPanel(
    maskState: MaskEditorState,
    onSelectTool: (SelectionTool) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onNextStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Step 2 · Mark Installation Area",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = when (maskState.tool) {
                SelectionTool.BRUSH -> "Paint directly over the wall/window region where the curtain should hang. Pinch with 2 fingers to zoom."
                SelectionTool.POLYGON -> "Tap corners to outline the curtain area. Tap the first point or 'Close Boundary' to finish, then drag any gold handle to refine."
                SelectionTool.ERASER -> "Drag over highlighted regions to erase unwanted areas."
                SelectionTool.PAN_ZOOM -> "Drag to pan and pinch or use +/- buttons to inspect details."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Tool selection chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectionToolChip(
                selected = maskState.tool == SelectionTool.BRUSH,
                label = "Brush",
                icon = Icons.Default.Brush,
                testTag = "tool_brush",
                onClick = { onSelectTool(SelectionTool.BRUSH) }
            )
            SelectionToolChip(
                selected = maskState.tool == SelectionTool.POLYGON,
                label = "Polygon",
                icon = Icons.Default.Polyline,
                testTag = "tool_polygon",
                onClick = { onSelectTool(SelectionTool.POLYGON) }
            )
            SelectionToolChip(
                selected = maskState.tool == SelectionTool.ERASER,
                label = "Eraser",
                icon = Icons.Default.AutoFixNormal,
                testTag = "tool_eraser",
                onClick = { onSelectTool(SelectionTool.ERASER) }
            )
            SelectionToolChip(
                selected = maskState.tool == SelectionTool.PAN_ZOOM,
                label = "Move",
                icon = Icons.Default.OpenWith,
                testTag = "tool_pan_zoom",
                onClick = { onSelectTool(SelectionTool.PAN_ZOOM) }
            )
        }

        // Brush / Eraser size slider
        if (maskState.tool == SelectionTool.BRUSH || maskState.tool == SelectionTool.ERASER) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (maskState.tool == SelectionTool.ERASER) "Eraser Size" else "Brush Size",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = "${(maskState.brushSizeNormalized * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = maskState.brushSizeNormalized,
                    onValueChange = onBrushSizeChange,
                    valueRange = 0.015f..0.12f,
                    modifier = Modifier.testTag("brush_size_slider")
                )
            }
        }

        // Undo / Redo / Clear row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onUndo,
                enabled = maskState.canUndo,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("mask_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Undo")
            }
            OutlinedButton(
                onClick = onRedo,
                enabled = maskState.canRedo,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("mask_redo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Redo")
            }
            OutlinedButton(
                onClick = onClear,
                enabled = maskState.hasSelection || maskState.activePolygonVertices.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("mask_clear_button")
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear selection", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear")
            }
        }

        Button(
            onClick = onNextStep,
            enabled = maskState.hasSelection || maskState.activePolygonVertices.size >= 3,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("next_to_style_button")
        ) {
            Text("Continue to Curtain Style")
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SelectionToolChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
fun CurtainTypeStepPanel(
    selectedType: CurtainType,
    onSelectType: (CurtainType) -> Unit,
    onNextStep: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<CurtainCategory?>(null) }
    val filteredTypes = remember(selectedCategory) {
        if (selectedCategory == null) CurtainType.entries
        else CurtainType.entries.filter { it.category == selectedCategory }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Step 3 · Curtain Type (${CurtainType.entries.size} Styles)",
            style = MaterialTheme.typography.titleMedium
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (9)") }
            )
            CurtainCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.label) }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredTypes.forEach { type ->
                val isSelected = type == selectedType
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onSelectType(type) }
                        .testTag("curtain_type_${type.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CurtainDiagramThumbnail(
                            curtainType = type,
                            isSelected = isSelected,
                            modifier = Modifier.size(64.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = type.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected curtain type",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onNextStep,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("next_to_fabric_button")
        ) {
            Text("Continue to Cloth Material")
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun ClothMaterialStepPanel(
    selectedType: CurtainType,
    frontClothBitmap: Bitmap?,
    backClothBitmap: Bitmap?,
    additionalInstructions: String,
    canGenerate: Boolean,
    isGenerating: Boolean,
    onPickFrontClothGallery: () -> Unit,
    onCaptureFrontClothCamera: () -> Unit,
    onClearFrontCloth: () -> Unit,
    onPickBackClothGallery: () -> Unit,
    onCaptureBackClothCamera: () -> Unit,
    onClearBackCloth: () -> Unit,
    onInstructionsChange: (String) -> Unit,
    onGeneratePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Step 4 · Cloth Material",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Upload a clear photo of the actual fabric swatch. The AI will preserve its exact color, texture, weave, and print.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ClothSwatchCard(
            title = if (selectedType.isDouble) "Front Curtain Cloth (Required)" else "Curtain Cloth Material (Required)",
            subtitle = if (selectedType.isDouble) "Applied to front ${selectedType.shortLabel.lowercase()} layer" else "Applied to ${selectedType.displayName}",
            bitmap = frontClothBitmap,
            onUploadGallery = onPickFrontClothGallery,
            onCaptureCamera = onCaptureFrontClothCamera,
            onClear = onClearFrontCloth,
            testTagPrefix = "front_cloth"
        )

        if (selectedType.isDouble) {
            ClothSwatchCard(
                title = "Back Curtain Cloth (Optional)",
                subtitle = "Upload a separate sheer or lining fabric for the rear pleated layer",
                bitmap = backClothBitmap,
                onUploadGallery = onPickBackClothGallery,
                onCaptureCamera = onCaptureBackClothCamera,
                onClear = onClearBackCloth,
                testTagPrefix = "back_cloth"
            )
        }

        OutlinedTextField(
            value = additionalInstructions,
            onValueChange = onInstructionsChange,
            label = { Text("Additional Instructions (Optional)") },
            placeholder = { Text("e.g., Floor-length drop, matte black rod, sheer daylight filter") },
            minLines = 2,
            maxLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("additional_instructions_input")
        )

        Button(
            onClick = onGeneratePreview,
            enabled = canGenerate && !isGenerating,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("generate_preview_button")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isGenerating) "Generating Preview..." else "Generate AI Preview",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ClothSwatchCard(
    title: String,
    subtitle: String,
    bitmap: Bitmap?,
    onUploadGallery: () -> Unit,
    onCaptureCamera: () -> Unit,
    onClear: () -> Unit,
    testTagPrefix: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (bitmap != null) {
                    IconButton(onClick = onClear, modifier = Modifier.testTag("${testTagPrefix}_clear")) {
                        Icon(Icons.Default.Close, contentDescription = "Remove cloth photo")
                    }
                }
            }

            if (bitmap != null) {
                val img = remember(bitmap) { bitmap.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Image(
                        bitmap = img,
                        contentDescription = title,
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onUploadGallery,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_upload")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (bitmap == null) "Upload Cloth" else "Replace")
                }
                OutlinedButton(
                    onClick = onCaptureCamera,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("${testTagPrefix}_camera")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Photo")
                }
            }
        }
    }
}

@Composable
fun PreviewResultPanel(
    generationState: GenerationUiState,
    comparisonMode: ComparisonMode,
    selectedCurtainType: CurtainType,
    onSelectComparisonMode: (ComparisonMode) -> Unit,
    onRegenerate: () -> Unit,
    onSaveImage: () -> Unit,
    onShareImage: () -> Unit,
    onNavigateToStep: (VisualisationStep) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Step 5 · AI Curtain Visualisation",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = selectedCurtainType.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )

        if (generationState is GenerationUiState.Success) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComparisonMode.entries.forEach { mode ->
                    FilterChip(
                        selected = comparisonMode == mode,
                        onClick = { onSelectComparisonMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("compare_mode_${mode.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveImage,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_preview_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save")
                }
                FilledTonalButton(
                    onClick = onShareImage,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("share_preview_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }

        OutlinedButton(
            onClick = onRegenerate,
            enabled = generationState !is GenerationUiState.Loading,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("regenerate_button")
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Regenerate AI Preview")
        }

        HorizontalDivider()

        Text(
            text = "Quick Adjustments",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onNavigateToStep(VisualisationStep.MARK_AREA) },
                modifier = Modifier.fillMaxWidth().testTag("adjust_mark_area_button")
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Adjust Marked Area")
            }
            OutlinedButton(
                onClick = { onNavigateToStep(VisualisationStep.CURTAIN_TYPE) },
                modifier = Modifier.fillMaxWidth().testTag("adjust_curtain_type_button")
            ) {
                Icon(Icons.Default.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Change Curtain Type")
            }
            OutlinedButton(
                onClick = { onNavigateToStep(VisualisationStep.CLOTH_MATERIAL) },
                modifier = Modifier.fillMaxWidth().testTag("adjust_cloth_button")
            ) {
                Icon(Icons.Default.Texture, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Replace Cloth Material")
            }
        }
    }
}
