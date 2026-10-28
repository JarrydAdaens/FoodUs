package com.maksimowiczm.foodyou.ai.domain

/** Trusted identifiers only; never include endpoint, request/response bodies or personal context. */
enum class CaptureProvider { CONFIGURED_AI, OCR_SPACE }
enum class CaptureCallStatus { SUCCESS, FAILURE, CANCELLED }

data class AiTokenUsage(val input: Long? = null, val output: Long? = null, val total: Long? = null) {
    init { require(listOfNotNull(input, output, total).all { it >= 0 }) }
}

/** Null cost means unavailable. A documented free price is an explicit zero with provenance. */
data class EstimatedCallCost(val amount: Double, val currency: String, val priceSource: String) {
    init {
        require(amount.isFinite() && amount >= 0.0)
        require(currency.matches(Regex("[A-Z]{3}")))
        require(priceSource.isNotBlank())
    }
}

/** Content-free and ephemeral in production. Monetary components remain separate by call/stage. */
data class CaptureCallTrace(
    val stage: CaptureStage,
    val provider: CaptureProvider,
    val startedAtEpochMilliseconds: Long,
    val durationMilliseconds: Long,
    val status: CaptureCallStatus,
    val model: String? = null,
    val usage: AiTokenUsage? = null,
    val estimatedCost: EstimatedCallCost? = null,
    val providerProcessingMilliseconds: Long? = null,
    val imageBytes: Long? = null,
    val schemaVersion: String = NutritionCaptureVersions.SCHEMA,
) {
    init {
        require(startedAtEpochMilliseconds >= 0 && durationMilliseconds >= 0)
        require(providerProcessingMilliseconds == null || providerProcessingMilliseconds >= 0)
        require(imageBytes == null || imageBytes >= 0)
        require(model == null || model.matches(Regex("[A-Za-z0-9][A-Za-z0-9_./:@+-]{0,199}")))
        require(stage != CaptureStage.OCR || usage == null) { "OCR has no AI token count" }
        require(stage != CaptureStage.OCR || model == null) { "OCR has no AI model" }
        require((stage == CaptureStage.OCR) == (provider == CaptureProvider.OCR_SPACE))
    }
}
