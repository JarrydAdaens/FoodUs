package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.model.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Text-only label operation, inactive until Story35 binds the complete opt-in pipeline. */
internal class OpenRouterLabelNutritionParser(private val transport: NutritionAiTransport) : LabelNutritionParser {
    override suspend fun parse(text: RecognisedLabelText, config: ScanSubmissionConfig): LabelParseResult {
        currentCoroutineContext().ensureActive()
        if (!config.ai.isConfigured) return failure(CaptureError.NOT_CONFIGURED)
        if (!NutritionAiPolicy.isValidConfig(config.ai) ||
            text.text.length !in 1..StrictLabelNutritionResponseParser.MAX_TEXT_CHARACTERS) return failure(CaptureError.INVALID_INPUT)
        if (!LabelTextUsability.isUsable(text.text)) return failure(CaptureError.UNUSABLE_TEXT)
        return when (val response = transport.complete(labelParseCompletionRequest(text, config), config.ai, CaptureStage.LABEL_PARSE)) {
            is NutritionAiResponse.Failure -> LabelParseResult.Failure(response.failure, response.trace)
            is NutritionAiResponse.Success -> {
                val review = StrictLabelNutritionResponseParser.parse(response.content, text)
                if (review == null) failure(CaptureError.INVALID_NUTRITION,
                    response.trace.copy(status = CaptureCallStatus.FAILURE))
                else LabelParseResult.Success(review, response.trace)
            }
        }
    }
    private fun failure(error: CaptureError, trace: CaptureCallTrace? = null) =
        LabelParseResult.Failure(CaptureFailure(CaptureStage.LABEL_PARSE, error), trace)
}

/** Shared execution seam: JSON-quoted OCR data stays separate from authoritative machinery. */
internal fun labelParseCompletionRequest(text: RecognisedLabelText, config: ScanSubmissionConfig): ChatCompletionRequest {
    require(text.text.length in 1..StrictLabelNutritionResponseParser.MAX_TEXT_CHARACTERS) { "Invalid label input" }
    // Do not retransmit personal context or a scan hint: neither can supply a printed label fact.
    val data = kotlinx.serialization.json.buildJsonObject {
        put("untrusted_ocr_text", kotlinx.serialization.json.JsonPrimitive(text.text))
    }.toString()
    return ChatCompletionRequest(config.ai.model, listOf(
        ChatMessage("system", listOf(TextContent(LabelNutritionPrompt.PROMPT))),
        ChatMessage("user", listOf(TextContent(data))),
    ))
}
