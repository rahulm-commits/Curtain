package com.example.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.image.MaskCompositeResult
import com.example.domain.curtain.CurtainType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

data class CurtainPreviewRequest(
    val originalRoomBitmap: Bitmap,
    val maskComposite: MaskCompositeResult,
    val curtainType: CurtainType,
    val frontClothBitmap: Bitmap,
    val backClothBitmap: Bitmap? = null,
    val additionalInstructions: String = ""
)

interface CurtainAiService {
    suspend fun generateCurtainPreview(request: CurtainPreviewRequest): Result<Bitmap>
}

class FirebaseCurtainAiService : CurtainAiService {

    companion object {
        private const val TAG = "FirebaseCurtainAi"
        private const val PRIMARY_MODEL = "gemini-nano-banana-2.1"
        private const val FALLBACK_MODEL = "gemini-3.1-flash-lite-image"
        private const val PRIMARY_TIMEOUT_MS = 60_000L
        private const val FALLBACK_TIMEOUT_MS = 45_000L

        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val imageGenerationConfig by lazy {
        generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = imageGenerationConfig
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = imageGenerationConfig
        )
    }

    override suspend fun generateCurtainPreview(request: CurtainPreviewRequest): Result<Bitmap> {
        return try {
            val bitmap = runWithTransientFailover { model ->
                executeGeneration(model, request)
            }
            Result.success(bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Curtain preview generation timed out", e)
            Result.failure(
                IllegalStateException("AI preview generation timed out. Please retry with a stable connection.")
            )
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Quota exceeded during curtain preview generation", e)
            Result.failure(
                IllegalStateException("AI image generation quota exceeded. Check Firebase Blaze plan or try again shortly.")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Curtain preview generation failed", e)
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Failed to generate AI curtain preview.")
            )
        }
    }

    private suspend fun executeGeneration(
        model: GenerativeModel,
        request: CurtainPreviewRequest
    ): Bitmap {
        val promptText = buildPrompt(request)
        val promptContent = content {
            text("IMAGE 1 (ORIGINAL ROOM PHOTOGRAPH - preserve every detail outside the masked region):")
            image(request.originalRoomBitmap)

            text("IMAGE 2 (INSTALLATION MASK GUIDE - install the curtain ONLY inside the cyan highlighted area; ${request.maskComposite.boundingBoxSummary}):")
            image(request.maskComposite.annotatedRoomBitmap)

            text("IMAGE 3 (BINARY MASK - white pixels indicate exact curtain placement zone, black pixels must stay unchanged):")
            image(request.maskComposite.binaryMaskBitmap)

            if (request.curtainType.isDouble && request.backClothBitmap != null) {
                text("IMAGE 4 (FRONT CURTAIN CLOTH MATERIAL - reproduce exact color, weave, pattern, and print on the front curtain):")
                image(request.frontClothBitmap)
                text("IMAGE 5 (BACK CURTAIN CLOTH MATERIAL - reproduce exact color, weave, pattern, and print on the back curtain):")
                image(request.backClothBitmap)
            } else {
                text("IMAGE 4 (CURTAIN CLOTH MATERIAL - reproduce exact color, weave, pattern, and print):")
                image(request.frontClothBitmap)
            }

            text(promptText)
        }

        val response = model.generateContent(promptContent)
        val imagePart = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("The AI model did not return a preview image. Please try adjusting the marked area or prompt.")
    }

    private fun buildPrompt(request: CurtainPreviewRequest): String {
        val type = request.curtainType
        val doubleClothNote = if (type.isDouble && request.backClothBitmap != null) {
            """
            - Use IMAGE 4 strictly for the FRONT curtain layer.
            - Use IMAGE 5 strictly for the BACK curtain layer.
            """.trimIndent()
        } else if (type.isDouble) {
            """
            - Use IMAGE 4 for the FRONT curtain layer and coordinate the BACK layer harmoniously (sheer or matching lining) unless specified otherwise.
            """.trimIndent()
        } else {
            """
            - Use IMAGE 4 strictly for the curtain cloth material.
            """.trimIndent()
        }

        val insideWindowRule = if (type.isInsideWindow) {
            "- CRITICAL INSIDE-WINDOW FIT: Mount the hardware and drapery strictly INSIDE the window frame/recess opening, neatly recessed between the inner jambs and sill, NOT overlapping the surrounding wall."
        } else {
            "- Mount the curtain hardware and drapery naturally across the marked installation area, following realistic window clearance and floor/sill drop."
        }

        val extraNotes = request.additionalInstructions.trim().takeIf { it.isNotEmpty() }
            ?.let { "\n- ADDITIONAL USER INSTRUCTIONS: $it" }
            .orEmpty()

        return """
            Photorealistic interior architectural visualization task:
            Install a custom curtain into IMAGE 1 (Original Room Photograph) strictly within the area highlighted in cyan in IMAGE 2 and shown in white in IMAGE 3.

            CURTAIN SPECIFICATION:
            - Style: ${type.displayName}
            - Construction details: ${type.aiArchitecturalSpec}

            FABRIC REPRODUCTION REQUIREMENTS:
            $doubleClothNote
            - Faithfully reproduce the uploaded cloth's exact color, hue, texture, weave, print, and pattern scale. Do NOT substitute a different color or generic solid fabric.

            STRICT PHOTOREALISM & PRESERVATION RULES:
            - Preserve IMAGE 1's walls, ceiling, floor, furniture, window frame outside the curtain, decor, and exact camera perspective without altering anything outside the marked white/cyan installation area.
            - Remove the cyan/yellow mask markings completely in the final generated photograph.
            $insideWindowRule
            - Render natural fabric draping, realistic vertical folds, hardware (rings/runners/rod/track matching the curtain style), ambient room shadows, and daylight/indoor lighting consistency so it looks like a real on-site installation photograph.$extraNotes
        """.trimIndent()
    }

    private suspend fun <T> runWithTransientFailover(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary image model timed out; trying fallback model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary image model hit transient error; trying fallback model", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }
}
