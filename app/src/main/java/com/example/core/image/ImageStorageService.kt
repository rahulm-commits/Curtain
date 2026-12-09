package com.example.core.image

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.domain.curtain.MaskEditorState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class MaskCompositeResult(
    val annotatedRoomBitmap: Bitmap,
    val binaryMaskBitmap: Bitmap,
    val boundingBoxSummary: String
)

object ImageStorageService {

    private const val MAX_DIMENSION_PX = 1600

    suspend fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION_PX
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext

            // 1. Direct file read if file:// URI or our own camera FileProvider URI
            resolveDirectFile(appContext, uri)?.takeIf { it.exists() && it.length() > 0L }?.let { file ->
                val bytes = file.readBytes()
                return@runCatching decodeOrientedFromBytes(bytes, maxDimension)
            }

            // 2. Modern ImageDecoder on Android 9+ (API 28+), handles Photo Picker & EXIF automatically
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val decodedWithImageDecoder = runCatching {
                    val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                        val w = info.size.width
                        val h = info.size.height
                        val maxSide = max(w, h)
                        if (maxSide > maxDimension && maxSide > 0) {
                            val ratio = maxDimension.toFloat() / maxSide.toFloat()
                            decoder.setTargetSize(
                                max(1, (w * ratio).toInt()),
                                max(1, (h * ratio).toInt())
                            )
                        }
                    }
                }.getOrNull()

                if (decodedWithImageDecoder != null) {
                    return@runCatching decodedWithImageDecoder
                }
            }

            // 3. Single-pass byte read fallback via openInputStream or openAssetFileDescriptor
            val bytes = readUriBytesOnce(appContext, uri)
                ?: error("Could not read the selected image. Please try choosing or capturing the photo again.")

            decodeOrientedFromBytes(bytes, maxDimension)
        }
    }

    private fun resolveDirectFile(context: Context, uri: Uri): File? {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it) }
        }
        val expectedAuthority = "${context.packageName}.fileprovider"
        if (uri.scheme == "content" && uri.authority == expectedAuthority) {
            val fileName = uri.lastPathSegment ?: return null
            val cameraCandidate = File(File(context.cacheDir, "camera"), fileName)
            if (cameraCandidate.exists()) return cameraCandidate
            val sharedCandidate = File(File(context.cacheDir, "shared"), fileName)
            if (sharedCandidate.exists()) return sharedCandidate
        }
        return null
    }

    private fun readUriBytesOnce(context: Context, uri: Uri): ByteArray? {
        val resolver = context.contentResolver
        runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }

        runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.createInputStream()?.use { it.readBytes() }
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }

        return null
    }

    private fun decodeOrientedFromBytes(bytes: ByteArray, maxDimension: Int): Bitmap {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            error("Selected file is not a supported image.")
        }

        val sampleSize = calculateInSampleSize(
            boundsOptions.outWidth,
            boundsOptions.outHeight,
            maxDimension,
            maxDimension
        )

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
            ?: error("Failed to decode image.")

        val exifRotation = runCatching {
            ByteArrayInputStream(bytes).use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
        }.getOrDefault(0f)

        val rotated = if (exifRotation != 0f) {
            rotateBitmapInternal(decoded, exifRotation).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return scaleDownIfNeeded(rotated, maxDimension)
    }

    suspend fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap = withContext(Dispatchers.Default) {
        rotateBitmapInternal(bitmap, degrees)
    }

    private fun rotateBitmapInternal(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val targetW = max(1, (bitmap.width * ratio).toInt())
        val targetH = max(1, (bitmap.height * ratio).toInt())
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    suspend fun rasterizeMaskGuide(
        roomBitmap: Bitmap,
        maskState: MaskEditorState
    ): MaskCompositeResult = withContext(Dispatchers.Default) {
        val w = roomBitmap.width
        val h = roomBitmap.height
        val minDim = min(w, h).toFloat()

        val maskLayer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(maskLayer)

        val polygonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        for (polygon in maskState.polygons) {
            if (polygon.vertices.size >= 3) {
                val path = Path().apply {
                    val first = polygon.vertices.first()
                    moveTo(first.x * w, first.y * h)
                    for (i in 1 until polygon.vertices.size) {
                        val pt = polygon.vertices[i]
                        lineTo(pt.x * w, pt.y * h)
                    }
                    close()
                }
                layerCanvas.drawPath(path, polygonPaint)
            }
        }

        for (stroke in maskState.strokes) {
            if (stroke.points.isEmpty()) continue
            val strokePx = max(6f, stroke.strokeWidthNormalized * minDim)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = strokePx
                if (stroke.isEraser) {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                } else {
                    color = Color.WHITE
                }
            }
            if (stroke.points.size == 1) {
                val pt = stroke.points.first()
                paint.style = Paint.Style.FILL
                layerCanvas.drawCircle(pt.x * w, pt.y * h, strokePx / 2f, paint)
            } else {
                val path = Path().apply {
                    val first = stroke.points.first()
                    moveTo(first.x * w, first.y * h)
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        lineTo(pt.x * w, pt.y * h)
                    }
                }
                layerCanvas.drawPath(path, paint)
            }
        }

        val binaryMask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val binaryCanvas = Canvas(binaryMask)
        binaryCanvas.drawColor(Color.BLACK)
        binaryCanvas.drawBitmap(maskLayer, 0f, 0f, null)

        val bounds = computeMaskBounds(maskLayer)

        val annotated = roomBitmap.copy(Bitmap.Config.ARGB_8888, true)
        val annotatedCanvas = Canvas(annotated)
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = android.graphics.PorterDuffColorFilter(
                Color.argb(145, 0, 229, 255),
                PorterDuff.Mode.SRC_IN
            )
        }
        val tintedOverlay = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(tintedOverlay).drawBitmap(maskLayer, 0f, 0f, tintPaint)
        annotatedCanvas.drawBitmap(tintedOverlay, 0f, 0f, null)

        val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 214, 0)
            style = Paint.Style.STROKE
            strokeWidth = max(4f, minDim * 0.006f)
        }
        for (polygon in maskState.polygons) {
            if (polygon.vertices.size >= 3) {
                val path = Path().apply {
                    val first = polygon.vertices.first()
                    moveTo(first.x * w, first.y * h)
                    for (i in 1 until polygon.vertices.size) {
                        val pt = polygon.vertices[i]
                        lineTo(pt.x * w, pt.y * h)
                    }
                    close()
                }
                annotatedCanvas.drawPath(path, outlinePaint)
            }
        }

        maskLayer.recycle()
        tintedOverlay.recycle()

        val summary = if (bounds != null) {
            val leftPct = ((bounds.left / w) * 100).toInt()
            val topPct = ((bounds.top / h) * 100).toInt()
            val rightPct = ((bounds.right / w) * 100).toInt()
            val bottomPct = ((bounds.bottom / h) * 100).toInt()
            "Marked region spans approximately X: ${leftPct}%-${rightPct}% and Y: ${topPct}%-${bottomPct}% of the photograph."
        } else {
            "Use the highlighted region in the annotated mask image."
        }

        MaskCompositeResult(
            annotatedRoomBitmap = annotated,
            binaryMaskBitmap = binaryMask,
            boundingBoxSummary = summary
        )
    }

    private fun computeMaskBounds(maskLayer: Bitmap): RectF? {
        val w = maskLayer.width
        val h = maskLayer.height
        val step = max(1, min(w, h) / 200)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val alpha = Color.alpha(maskLayer.getPixel(x, y))
                if (alpha > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += step
            }
            y += step
        }

        return if (maxX >= minX && maxY >= minY) {
            RectF(minX.toFloat(), minY.toFloat(), maxX.toFloat(), maxY.toFloat())
        } else {
            null
        }
    }

    fun createCameraCaptureUri(context: Context): Uri {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(cameraDir, "window_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun createShareUri(context: Context, bitmap: Bitmap): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                val shareDir = File(context.cacheDir, "shared").apply { mkdirs() }
                val file = File(shareDir, "curtain_preview_${System.currentTimeMillis()}.jpg")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "CurtainStudio_$timestamp.jpg"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/CurtainStudio"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create MediaStore entry.")
                    resolver.openOutputStream(uri)?.use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                            error("Failed to compress preview image.")
                        }
                    } ?: error("Failed to open output stream for saved image.")

                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Saved to Pictures/CurtainStudio/$fileName"
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                        "CurtainStudio"
                    ).apply { mkdirs() }
                    val file = File(dir, fileName)
                    FileOutputStream(file).use { out ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                            error("Failed to write preview image.")
                        }
                    }
                    "Saved to ${file.name}"
                }
            }
        }
}
