package com.maksimowiczm.foodyou.ai.domain

/** One vision call: classify a label, or return complete food estimates in the same response. */
interface AiImageRouteScanner {
    /** Configuration is resolved once by the caller; this operation never invokes OCR or ingests food. */
    suspend fun scan(jpeg: ByteArray, config: ScanSubmissionConfig, hint: String? = null): AiImageRouteResult
}

sealed interface AiImageRouteResult {
    data class Success(val route: AiImageRoute, val trace: CaptureCallTrace) : AiImageRouteResult {
        override fun toString(): String = "AiImageRouteResult.Success(redacted)"
    }
    data class Failure(val failure: CaptureFailure, val trace: CaptureCallTrace? = null) : AiImageRouteResult
}
