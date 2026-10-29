package com.maksimowiczm.foodyou.app.ui.food.diary.aiscan


/** UI state for the AI scanning screen (Milestone 2, Story 6). */
import com.maksimowiczm.foodyou.ai.domain.CaptureCallTrace
import com.maksimowiczm.foodyou.ai.domain.CaptureFailure
import com.maksimowiczm.foodyou.ai.domain.LabelNutritionReview

internal sealed interface AiScanUiState {

    /** The captured photo, or null before anything has been taken. */
    val jpeg: ByteArray?

    /** No photo yet: show the capture button. */
    data object NoPhoto : AiScanUiState {
        override val jpeg: ByteArray? = null
    }

    /** A photo is ready to send: show the preview and the Ask AI button. */
    data class Captured(override val jpeg: ByteArray) : AiScanUiState

    /** The photo is being analysed. */
    data class Scanning(override val jpeg: ByteArray?) : AiScanUiState

    /** The AI returned an estimate: show the result and the save/align actions. */
    data class Result(
        override val jpeg: ByteArray?,
        val review: AiScanReviewSession,
        val rejectedCount: Int = 0,
        val labelDerived: Boolean = false,
        val traces: List<CaptureCallTrace> = emptyList(),
    ) : AiScanUiState

    data class Label(override val jpeg: ByteArray?, val review: LabelNutritionReview,
        val traces: List<CaptureCallTrace> = emptyList()) : AiScanUiState {
        override fun toString(): String = "AiScanUiState.Label(redacted)"
    }

    /** The request failed; [message] is safe to display. */
    data class Failed(override val jpeg: ByteArray?, val message: String,
        val failure: CaptureFailure? = null, val traces: List<CaptureCallTrace> = emptyList()) : AiScanUiState
}
