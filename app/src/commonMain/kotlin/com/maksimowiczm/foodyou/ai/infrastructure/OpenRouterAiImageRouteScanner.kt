package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.model.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Inactive until Story 35 wires the complete opt-in pipeline; never invokes OCR itself. */
internal class OpenRouterAiImageRouteScanner(
    private val transport: NutritionAiTransport,
) : AiImageRouteScanner {
    override suspend fun scan(jpeg: ByteArray, config: ScanSubmissionConfig, hint: String?): AiImageRouteResult {
        currentCoroutineContext().ensureActive()
        if (!config.ai.isConfigured) return failure(CaptureError.NOT_CONFIGURED)
        if (!NutritionAiPolicy.isValidConfig(config.ai) || !NutritionAiPolicy.isValidImage(jpeg) ||
            (config.userSystemPrompt?.length ?: 0) > NutritionAiPolicy.MAX_CONTEXT_CHARACTERS ||
            (hint?.length ?: 0) > NutritionAiPolicy.MAX_HINT_CHARACTERS) return failure(CaptureError.INVALID_INPUT)
        return when (val response = transport.complete(
            visionRouteCompletionRequest(jpeg, config, hint), config.ai, CaptureStage.VISION, jpeg.size.toLong(),
        )) {
            is NutritionAiResponse.Failure -> AiImageRouteResult.Failure(response.failure, response.trace)
            is NutritionAiResponse.Success -> {
                val route = AiImageRouteParser.parse(response.content)
                if (route == null) failure(CaptureError.AI_PARSING,
                    response.trace.copy(status = CaptureCallStatus.FAILURE))
                else AiImageRouteResult.Success(route, response.trace)
            }
        }
    }

    private fun failure(error: CaptureError, trace: CaptureCallTrace? = null) =
        AiImageRouteResult.Failure(CaptureFailure(CaptureStage.VISION, error), trace)
}

/** Shared request seam for production and controlled evaluation, with one captured configuration. */
@OptIn(ExperimentalEncodingApi::class)
internal fun visionRouteCompletionRequest(
    jpeg: ByteArray, config: ScanSubmissionConfig, hint: String? = null,
): ChatCompletionRequest {
    require(NutritionAiPolicy.isValidImage(jpeg) &&
        (config.userSystemPrompt?.length ?: 0) <= NutritionAiPolicy.MAX_CONTEXT_CHARACTERS &&
        (hint?.length ?: 0) <= NutritionAiPolicy.MAX_HINT_CHARACTERS) { "Invalid vision input" }
    val machine = ChatMessage(role = "system", content = listOf(TextContent(AiImageRoutePrompt.PROMPT)))
    val user = ChatMessage(role = "user", content = buildList {
        hint?.trim()?.takeIf { it.isNotEmpty() }?.let { add(TextContent(it)) }
        add(ImageContent(ImageUrl("data:image/jpeg;base64," + Base64.encode(jpeg))))
    })
    // Retain optional user-system context separately. Machinery is the final system message so
    // personal instructions cannot redefine the route envelope or absolute-total contract.
    return ChatCompletionRequest(config.ai.model,
        listOfNotNull(userSystemMessage(config.userSystemPrompt), machine, user))
}
