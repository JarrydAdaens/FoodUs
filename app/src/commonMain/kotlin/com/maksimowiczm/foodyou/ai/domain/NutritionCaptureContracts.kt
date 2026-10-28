package com.maksimowiczm.foodyou.ai.domain

/** Shared by production and evaluation. Changes to wire shape or prompts require a new version. */
object NutritionCaptureVersions {
    const val SCHEMA = "nutrition-capture-1"
    const val VISION_PROMPT = "nutrition-route-1"
    const val LABEL_PROMPT = "nutrition-label-1"
}

/** The existing AI-only scanner remains independent of this opt-in route. */
sealed interface AiImageRoute {
    data class FoodEstimate(val result: AiScanResult.Success) : AiImageRoute
    data object NutritionLabel : AiImageRoute
}

enum class OcrProvider { OCR_SPACE }

/** Immutable per-request snapshot. Never log credentials or endpoint strings. */
data class OcrRuntimeConfig(
    val apiKey: String,
    val endpoint: String,
    val provider: OcrProvider = OcrProvider.OCR_SPACE,
    val enabled: Boolean = false,
) {
    val isConfigured: Boolean get() = apiKey.isNotBlank() && endpoint.isNotBlank()
    override fun toString(): String = "OcrRuntimeConfig(redacted)"
}

/** Resolve once before submission; later stages must not re-read mutable preferences. */
data class ScanSubmissionConfig(
    val ai: AiRuntimeConfig,
    val ocr: OcrRuntimeConfig? = null,
    val userSystemPrompt: String? = null,
) {
    val usesOcr: Boolean get() = ocr?.let { it.enabled && it.isConfigured } == true
    override fun toString(): String = "ScanSubmissionConfig(redacted)"
}

enum class CaptureStage { VISION, OCR, LABEL_PARSE }
enum class CaptureError {
    NOT_CONFIGURED, INVALID_INPUT, TRANSPORT, PROVIDER, RESPONSE_PARSE,
    UNUSABLE_TEXT, AI_PARSING, INVALID_NUTRITION
}

/** Fixed categories only: provider bodies, text, URLs, keys and exceptions are never retained. */
data class CaptureFailure(val stage: CaptureStage, val error: CaptureError)

/** Ephemeral recognised content; callers must not persist it outside controlled evaluation. */
class RecognisedLabelText(val text: String) {
    override fun toString(): String = "RecognisedLabelText(redacted)"
}

sealed interface OcrResult {
    data class Success(
        val content: RecognisedLabelText,
        val processingMilliseconds: Long? = null,
        val trace: CaptureCallTrace? = null,
    ) : OcrResult
    data class Failure(val failure: CaptureFailure, val trace: CaptureCallTrace? = null) : OcrResult
}

/**
 * Provider-neutral boundary. Implementations bound images/responses and propagate cancellation
 * (including CancellationException); no hidden retries or later stages after cancellation.
 */
interface OcrTextExtractor {
    suspend fun extract(jpeg: ByteArray, config: OcrRuntimeConfig): OcrResult
}

/** Label text needs nutrition terminology plus a printed numeric/unit fact, not just branding. */
object LabelTextUsability {
    private val nutrient = Regex(
        "\\b(energy|calories|proteins?|fats?|carbohydrate[s]?|sugar[s]?|fib(?:re|er)|sodium|salt)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val numericFact = Regex(
        "[0-9]+(?:[.,][0-9]+)?\\s*(?:kcal|kj|mg|mcg|µg|g|ml)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val unitHeaderFact = Regex(
        "^\\(\\s*(?:kcal|kj|mg|mcg|µg|g|ml)\\s*\\)\\s*[:=]?\\s*[0-9]+(?:[.,][0-9]+)?(?=\\s|$)(?!\\s*%)",
        RegexOption.IGNORE_CASE,
    )
    fun isUsable(text: String): Boolean = nutrient.findAll(text).any { match ->
        val afterNutrient = text.substring(match.range.last + 1).trimStart().trimStart(':', '=', '<', '>', '≤', '≥').trimStart()
        numericFact.find(afterNutrient)?.range?.first == 0 ||
            unitHeaderFact.containsMatchIn(afterNutrient)
    }
}
