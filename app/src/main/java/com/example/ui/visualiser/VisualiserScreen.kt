package com.example.ui.visualiser

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.image.ImageStorageService
import com.example.domain.curtain.GenerationUiState
import com.example.domain.curtain.VisualisationStep
import com.example.ui.components.ComparisonPreviewPane
import com.example.ui.components.InteractiveMaskCanvas

private enum class CaptureTarget {
    ROOM_PHOTO,
    FRONT_CLOTH,
    BACK_CLOTH
}

@Composable
fun VisualiserScreen(
    viewModel: VisualiserViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingCaptureTargetName by rememberSaveable { mutableStateOf(CaptureTarget.ROOM_PHOTO.name) }
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    fun handleSelectedUri(uri: Uri) {
        val target = CaptureTarget.entries.firstOrNull { it.name == pendingCaptureTargetName }
            ?: CaptureTarget.ROOM_PHOTO
        when (target) {
            CaptureTarget.ROOM_PHOTO -> viewModel.loadRoomPhoto(context, uri)
            CaptureTarget.FRONT_CLOTH -> viewModel.loadClothPhoto(context, uri, isFront = true)
            CaptureTarget.BACK_CLOTH -> viewModel.loadClothPhoto(context, uri, isFront = false)
        }
    }

    val fallbackGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            handleSelectedUri(uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleSelectedUri(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUriString?.let { Uri.parse(it) }
        if (success && uri != null) {
            handleSelectedUri(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageStorageService.createCameraCaptureUri(context)
            pendingCameraUriString = uri.toString()
            try {
                takePictureLauncher.launch(uri)
            } catch (_: ActivityNotFoundException) {
                permissionNotice = "No camera app found on this device. Please use Upload Image instead."
            }
        } else {
            permissionNotice = context.getString(R.string.camera_permission_rationale)
        }
    }

    fun launchGallery(target: CaptureTarget) {
        pendingCaptureTargetName = target.name
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            try {
                fallbackGetContentLauncher.launch("image/*")
            } catch (_: ActivityNotFoundException) {
                permissionNotice = "No gallery or file picker available on this device."
            }
        }
    }

    fun launchCamera(target: CaptureTarget) {
        pendingCaptureTargetName = target.name
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            val uri = ImageStorageService.createCameraCaptureUri(context)
            pendingCameraUriString = uri.toString()
            try {
                takePictureLauncher.launch(uri)
            } catch (_: ActivityNotFoundException) {
                permissionNotice = "No camera app found on this device. Please use Upload Image instead."
            }
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(uiState.actionBannerMessage) {
        val msg = uiState.actionBannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    LaunchedEffect(permissionNotice) {
        val msg = permissionNotice
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            permissionNotice = null
        }
    }

    BackHandler(enabled = uiState.currentStep != VisualisationStep.PHOTO) {
        val prevIndex = (uiState.currentStep.index - 1).coerceAtLeast(0)
        viewModel.selectStep(VisualisationStep.entries[prevIndex])
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedLayout = maxWidth >= 840.dp

            Column(modifier = Modifier.fillMaxSize()) {
                StudioHeaderBar(
                    uiState = uiState,
                    onSelectStep = viewModel::selectStep
                )

                AnimatedVisibility(visible = uiState.imageError != null) {
                    uiState.imageError?.let { errorMsg ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = viewModel::dismissBanner) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Dismiss error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                if (isExpandedLayout) {
                    // Desktop / Tablet / Monitor Two-Pane Studio Layout
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        StudioCanvasStage(
                            uiState = uiState,
                            viewModel = viewModel,
                            onOpenCamera = { launchCamera(CaptureTarget.ROOM_PHOTO) },
                            onUploadGallery = { launchGallery(CaptureTarget.ROOM_PHOTO) },
                            onRetryGeneration = viewModel::generatePreview,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        Surface(
                            modifier = Modifier
                                .width(390.dp)
                                .fillMaxHeight(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(18.dp)
                            ) {
                                ActiveStepInspector(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenRoomCamera = { launchCamera(CaptureTarget.ROOM_PHOTO) },
                                    onUploadRoomGallery = { launchGallery(CaptureTarget.ROOM_PHOTO) },
                                    onPickFrontClothGallery = { launchGallery(CaptureTarget.FRONT_CLOTH) },
                                    onCaptureFrontClothCamera = { launchCamera(CaptureTarget.FRONT_CLOTH) },
                                    onPickBackClothGallery = { launchGallery(CaptureTarget.BACK_CLOTH) },
                                    onCaptureBackClothCamera = { launchCamera(CaptureTarget.BACK_CLOTH) },
                                    onSaveImage = { viewModel.saveGeneratedImage(context) },
                                    onShareImage = {
                                        viewModel.shareGeneratedImage(context) { intent ->
                                            context.startActivity(intent)
                                        }
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Compact Phone Layout: Prioritize large preview/canvas + scrollable controls below
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val canvasWeight = when (uiState.currentStep) {
                            VisualisationStep.MARK_AREA,
                            VisualisationStep.PREVIEW_RESULT -> 0.56f
                            VisualisationStep.PHOTO -> 0.54f
                            VisualisationStep.CURTAIN_TYPE,
                            VisualisationStep.CLOTH_MATERIAL -> 0.34f
                        }

                        StudioCanvasStage(
                            uiState = uiState,
                            viewModel = viewModel,
                            onOpenCamera = { launchCamera(CaptureTarget.ROOM_PHOTO) },
                            onUploadGallery = { launchGallery(CaptureTarget.ROOM_PHOTO) },
                            onRetryGeneration = viewModel::generatePreview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(canvasWeight)
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f - canvasWeight),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp)
                            ) {
                                ActiveStepInspector(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenRoomCamera = { launchCamera(CaptureTarget.ROOM_PHOTO) },
                                    onUploadRoomGallery = { launchGallery(CaptureTarget.ROOM_PHOTO) },
                                    onPickFrontClothGallery = { launchGallery(CaptureTarget.FRONT_CLOTH) },
                                    onCaptureFrontClothCamera = { launchCamera(CaptureTarget.FRONT_CLOTH) },
                                    onPickBackClothGallery = { launchGallery(CaptureTarget.BACK_CLOTH) },
                                    onCaptureBackClothCamera = { launchCamera(CaptureTarget.BACK_CLOTH) },
                                    onSaveImage = { viewModel.saveGeneratedImage(context) },
                                    onShareImage = {
                                        viewModel.shareGeneratedImage(context) { intent ->
                                            context.startActivity(intent)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioHeaderBar(
    uiState: VisualiserUiState,
    onSelectStep: (VisualisationStep) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = stringResource(R.string.studio_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.roomBitmap != null && uiState.currentStep != VisualisationStep.PREVIEW_RESULT) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = uiState.selectedCurtainType.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Interactive 5-Step Progress Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisualisationStep.entries.forEach { step ->
                    val isCurrent = step == uiState.currentStep
                    val isEnabled = when (step) {
                        VisualisationStep.PHOTO -> true
                        VisualisationStep.MARK_AREA,
                        VisualisationStep.CURTAIN_TYPE,
                        VisualisationStep.CLOTH_MATERIAL -> uiState.roomBitmap != null
                        VisualisationStep.PREVIEW_RESULT -> uiState.generationState !is GenerationUiState.Idle
                    }
                    val isCompleted = when (step) {
                        VisualisationStep.PHOTO -> uiState.roomBitmap != null
                        VisualisationStep.MARK_AREA -> uiState.maskState.hasSelection
                        VisualisationStep.CURTAIN_TYPE -> uiState.roomBitmap != null
                        VisualisationStep.CLOTH_MATERIAL -> uiState.clothSelection.frontClothBitmap != null
                        VisualisationStep.PREVIEW_RESULT -> uiState.generationState is GenerationUiState.Success
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            isCompleted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(enabled = isEnabled) { onSelectStep(step) }
                            .testTag("step_tab_${step.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCurrent -> MaterialTheme.colorScheme.secondary
                                            isCompleted -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isCompleted && !isCurrent) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                } else {
                                    Text(
                                        text = "${step.index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            Text(
                                text = step.shortTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.onPrimary
                                    isEnabled -> MaterialTheme.colorScheme.onSurface
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioCanvasStage(
    uiState: VisualiserUiState,
    viewModel: VisualiserViewModel,
    onOpenCamera: () -> Unit,
    onUploadGallery: () -> Unit,
    onRetryGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        val roomBitmap = uiState.roomBitmap
        when {
            uiState.isLoadingRoomImage -> {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Loading room photograph...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            roomBitmap == null -> {
                EmptyStudioHeroStage(
                    frontClothBitmap = uiState.clothSelection.frontClothBitmap,
                    onOpenCamera = onOpenCamera,
                    onUploadGallery = onUploadGallery,
                    modifier = Modifier.fillMaxSize()
                )
            }

            uiState.currentStep == VisualisationStep.PREVIEW_RESULT -> {
                when (val genState = uiState.generationState) {
                    is GenerationUiState.Loading -> {
                        GeneratingShimmerStage(
                            roomBitmap = roomBitmap,
                            elapsedSeconds = genState.elapsedSeconds,
                            statusMessage = genState.statusMessage,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is GenerationUiState.Success -> {
                        ComparisonPreviewPane(
                            originalBitmap = roomBitmap,
                            generatedBitmap = genState.generatedBitmap,
                            mode = uiState.comparisonMode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is GenerationUiState.Error -> {
                        GenerationErrorStage(
                            errorMessage = genState.message,
                            onRetry = onRetryGeneration,
                            onBackToEdit = { viewModel.selectStep(VisualisationStep.CLOTH_MATERIAL) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    GenerationUiState.Idle -> {
                        InteractiveMaskCanvas(
                            roomBitmap = roomBitmap,
                            maskState = uiState.maskState,
                            isMarkingEnabled = false,
                            onRotateLeft = { viewModel.rotateRoomPhoto(-90f) },
                            onRotateRight = { viewModel.rotateRoomPhoto(90f) },
                            onStrokeCommit = viewModel::commitStroke,
                            onAddPolygonVertex = viewModel::addPolygonVertex,
                            onCloseActivePolygon = viewModel::closeActivePolygon,
                            onPolygonVertexMoveStart = viewModel::pushVertexDragUndo,
                            onPolygonVertexMove = viewModel::movePolygonVertex,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    InteractiveMaskCanvas(
                        roomBitmap = roomBitmap,
                        maskState = uiState.maskState,
                        isMarkingEnabled = uiState.currentStep == VisualisationStep.MARK_AREA,
                        onRotateLeft = { viewModel.rotateRoomPhoto(-90f) },
                        onRotateRight = { viewModel.rotateRoomPhoto(90f) },
                        onStrokeCommit = viewModel::commitStroke,
                        onAddPolygonVertex = viewModel::addPolygonVertex,
                        onCloseActivePolygon = viewModel::closeActivePolygon,
                        onPolygonVertexMoveStart = viewModel::pushVertexDragUndo,
                        onPolygonVertexMove = viewModel::movePolygonVertex,
                        modifier = Modifier.fillMaxSize()
                    )

                    uiState.clothSelection.frontClothBitmap?.let { clothBmp ->
                        val clothImg = remember(clothBmp) { clothBmp.asImageBitmap() }
                        val backImg = uiState.clothSelection.backClothBitmap?.let { backBmp ->
                            remember(backBmp) { backBmp.asImageBitmap() }
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.selectStep(VisualisationStep.CLOTH_MATERIAL) }
                                .testTag("canvas_cloth_badge"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Image(
                                    bitmap = clothImg,
                                    contentDescription = "Selected front cloth swatch",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                if (uiState.selectedCurtainType.isDouble && backImg != null) {
                                    Image(
                                        bitmap = backImg,
                                        contentDescription = "Selected back cloth swatch",
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(modifier = Modifier.padding(end = 6.dp)) {
                                    Text(
                                        text = "Selected Cloth",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (uiState.selectedCurtainType.isDouble && backImg != null) {
                                            "Front + Back"
                                        } else {
                                            "Ready on screen"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStudioHeroStage(
    frontClothBitmap: Bitmap?,
    onOpenCamera: () -> Unit,
    onUploadGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "Sunlit interior living room with linen curtains",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            frontClothBitmap?.let { clothBmp ->
                val clothImg = remember(clothBmp) { clothBmp.asImageBitmap() }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            bitmap = clothImg,
                            contentDescription = "Uploaded cloth swatch",
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(modifier = Modifier.padding(end = 6.dp)) {
                            Text(
                                text = "Cloth Uploaded",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Now add window photo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.20f),
                                Color(0xFF101C19).copy(alpha = 0.84f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 520.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Visualise Custom Curtains On-Site",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Capture a customer's window, mark the exact installation boundary, pick from 9 curtain architectures, and apply real fabric photos with AI.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onOpenCamera,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Camera")
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onUploadGallery)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Upload Image",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneratingShimmerStage(
    roomBitmap: android.graphics.Bitmap,
    elapsedSeconds: Int,
    statusMessage: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "curtain_shimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val roomImage = remember(roomBitmap) { roomBitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(Color(0xFF141A18)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = roomImage,
            contentDescription = "Original room photo while AI preview generates",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            alpha = 0.42f
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        start = Offset(shimmerOffset, 0f),
                        end = Offset(shimmerOffset + 420f, 600f)
                    )
                )
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Rendering Curtain Preview",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Elapsed: ${elapsedSeconds}s (typically 20-45s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun GenerationErrorStage(
    errorMessage: String,
    onRetry: () -> Unit,
    onBackToEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Preview Generation Failed",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp)
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onRetry, modifier = Modifier.testTag("retry_generation_button")) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry Generation")
                }
                OutlinedButton(onClick = onBackToEdit) {
                    Text("Edit Inputs")
                }
            }
        }
    }
}

@Composable
private fun ActiveStepInspector(
    uiState: VisualiserUiState,
    viewModel: VisualiserViewModel,
    onOpenRoomCamera: () -> Unit,
    onUploadRoomGallery: () -> Unit,
    onPickFrontClothGallery: () -> Unit,
    onCaptureFrontClothCamera: () -> Unit,
    onPickBackClothGallery: () -> Unit,
    onCaptureBackClothCamera: () -> Unit,
    onSaveImage: () -> Unit,
    onShareImage: () -> Unit
) {
    when (uiState.currentStep) {
        VisualisationStep.PHOTO -> PhotoStepPanel(
            hasPhoto = uiState.roomBitmap != null,
            frontClothBitmap = uiState.clothSelection.frontClothBitmap,
            onOpenCamera = onOpenRoomCamera,
            onUploadGallery = onUploadRoomGallery,
            onUploadClothGallery = onPickFrontClothGallery,
            onCaptureClothCamera = onCaptureFrontClothCamera,
            onClearCloth = { viewModel.clearClothPhoto(isFront = true) },
            onRotateLeft = { viewModel.rotateRoomPhoto(-90f) },
            onRotateRight = { viewModel.rotateRoomPhoto(90f) },
            onNextStep = { viewModel.selectStep(VisualisationStep.MARK_AREA) }
        )

        VisualisationStep.MARK_AREA -> MarkAreaStepPanel(
            maskState = uiState.maskState,
            onSelectTool = viewModel::setMaskTool,
            onBrushSizeChange = viewModel::setBrushSize,
            onUndo = viewModel::undoMask,
            onRedo = viewModel::redoMask,
            onClear = viewModel::clearMaskSelection,
            onNextStep = { viewModel.selectStep(VisualisationStep.CURTAIN_TYPE) }
        )

        VisualisationStep.CURTAIN_TYPE -> CurtainTypeStepPanel(
            selectedType = uiState.selectedCurtainType,
            onSelectType = viewModel::selectCurtainType,
            onNextStep = { viewModel.selectStep(VisualisationStep.CLOTH_MATERIAL) }
        )

        VisualisationStep.CLOTH_MATERIAL -> ClothMaterialStepPanel(
            selectedType = uiState.selectedCurtainType,
            frontClothBitmap = uiState.clothSelection.frontClothBitmap,
            backClothBitmap = uiState.clothSelection.backClothBitmap,
            additionalInstructions = uiState.additionalInstructions,
            canGenerate = uiState.canGenerate,
            isGenerating = uiState.generationState is GenerationUiState.Loading,
            onPickFrontClothGallery = onPickFrontClothGallery,
            onCaptureFrontClothCamera = onCaptureFrontClothCamera,
            onClearFrontCloth = { viewModel.clearClothPhoto(isFront = true) },
            onPickBackClothGallery = onPickBackClothGallery,
            onCaptureBackClothCamera = onCaptureBackClothCamera,
            onClearBackCloth = { viewModel.clearClothPhoto(isFront = false) },
            onInstructionsChange = viewModel::updateAdditionalInstructions,
            onGeneratePreview = viewModel::generatePreview
        )

        VisualisationStep.PREVIEW_RESULT -> PreviewResultPanel(
            generationState = uiState.generationState,
            comparisonMode = uiState.comparisonMode,
            selectedCurtainType = uiState.selectedCurtainType,
            onSelectComparisonMode = viewModel::setComparisonMode,
            onRegenerate = viewModel::generatePreview,
            onSaveImage = onSaveImage,
            onShareImage = onShareImage,
            onNavigateToStep = viewModel::selectStep
        )
    }
}
