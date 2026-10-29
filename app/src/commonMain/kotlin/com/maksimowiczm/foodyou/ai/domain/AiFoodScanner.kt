package com.maksimowiczm.foodyou.ai.domain

/** Outcome of an AI food-scan request. */
sealed interface AiScanResult {
    data class Success(val estimates: List<AiFoodEstimate>, val rejectedCount: Int = 0) : AiScanResult {
        constructor(estimate: AiFoodEstimate) : this(listOf(estimate))
    }

    /** No API key is configured (user settings and developer fallback are blank); no request was made. */
    data object NotConfigured : AiScanResult

    /** The request or its response failed; [message] is safe to show to the user. */
    data class Failure(val message: String) : AiScanResult
}

/** Validated at the scanner boundary; description is ephemeral per-request user input. */
data class AiFoodScanRequest(val jpeg: ByteArray? = null, val description: String? = null) {
    val isValid: Boolean get() = (jpeg != null && jpeg.isNotEmpty()) || !description.isNullOrBlank()
}

/**
 * Sends a downscaled food photo to the AI endpoint and returns a structured estimate
 * (Milestone 2, Story 6).
 *
 * This is the reusable endpoint boundary: Story 9's text-only AI flow will share the same
 * infrastructure client behind a sibling operation rather than duplicating the transport.
 */
interface AiFoodScanner {
    /**
     * @param jpeg a downscaled JPEG-encoded photo of the food.
     * @param hint optional one-off context for this scan only (layer 3), e.g. "I'm at a
     *   restaurant"; applied to this call alone and never persisted. Ignored when blank.
     */
    suspend fun scan(jpeg: ByteArray, hint: String? = null): AiScanResult

    /** Captured submission overload; existing test/custom scanners retain their legacy operation. */
    suspend fun scan(request: AiFoodScanRequest, config: ScanSubmissionConfig): AiScanResult = scan(request)

    suspend fun scan(request: AiFoodScanRequest): AiScanResult = request.jpeg?.takeIf { it.isNotEmpty() }
        ?.let { scan(it, request.description) } ?: AiScanResult.Failure("Text input is unavailable.")
}
