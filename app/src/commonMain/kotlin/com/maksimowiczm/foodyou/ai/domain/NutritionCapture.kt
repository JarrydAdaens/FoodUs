package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.food.hasValidValues
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.TimeSource
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow

/** Immutable configuration is selected once for the whole submission, including the legacy path. */
interface NutritionCaptureConfigSource {
    val ocrAvailable: Flow<Boolean>
    suspend fun snapshot(): ScanSubmissionConfig
}

/** Production capture boundary; no stage writes to the diary or persists recognised text. */
interface NutritionCapture {
    val ocrAvailable: Flow<Boolean>
    suspend fun capture(request: AiFoodScanRequest): NutritionCaptureResult
}

sealed interface NutritionCaptureResult {
    val traces: List<CaptureCallTrace>
    data class Foods(val result: AiScanResult.Success, override val traces: List<CaptureCallTrace> = emptyList()) : NutritionCaptureResult {
        override fun toString(): String = "NutritionCaptureResult.Foods(redacted)"
    }
    data class Label(val review: LabelNutritionReview, override val traces: List<CaptureCallTrace> = emptyList()) : NutritionCaptureResult {
        override fun toString(): String = "NutritionCaptureResult.Label(redacted)"
    }
    data class Failure(val failure: CaptureFailure, override val traces: List<CaptureCallTrace> = emptyList()) : NutritionCaptureResult
}

class DefaultNutritionCapture(
    private val configuration: NutritionCaptureConfigSource,
    private val legacy: AiFoodScanner,
    private val vision: AiImageRouteScanner,
    private val extractor: OcrTextExtractor,
    private val parser: LabelNutritionParser,
) : NutritionCapture {
    override val ocrAvailable: Flow<Boolean> = configuration.ocrAvailable

    override suspend fun capture(request: AiFoodScanRequest): NutritionCaptureResult {
        currentCoroutineContext().ensureActive()
        if (!request.isValid || (request.jpeg?.size ?: 0) > 5_242_880 ||
            (request.description?.length ?: 0) > 8_192) return failed(CaptureStage.VISION, CaptureError.INVALID_INPUT)
        // Neither a mutable image buffer nor changing preferences can alter a later stage.
        val input = request.copy(jpeg = request.jpeg?.copyOf())
        val traces = mutableListOf<CaptureCallTrace>()
        var stage = CaptureStage.VISION
        return try {
            val config = configuration.snapshot()
            currentCoroutineContext().ensureActive()
            if (!config.ai.isConfigured) return failed(stage, CaptureError.NOT_CONFIGURED)
            val jpeg = input.jpeg
            if (jpeg == null || !config.usesOcr) return legacyCapture(input, config)
            val routed = vision.scan(jpeg, config, input.description)
            currentCoroutineContext().ensureActive()
            when (routed) {
                is AiImageRouteResult.Failure -> {
                    routed.trace?.let(traces::add)
                    return failed(stage, routed.failure.error, traces)
                }
                is AiImageRouteResult.Success -> {
                    traces.add(routed.trace)
                    when (val route = routed.route) {
                        is AiImageRoute.FoodEstimate -> return NutritionCaptureResult.Foods(route.result, traces.toList())
                        AiImageRoute.NutritionLabel -> Unit
                    }
                }
            }
            stage = CaptureStage.OCR
            currentCoroutineContext().ensureActive()
            val extracted = extractor.extract(jpeg, requireNotNull(config.ocr))
            currentCoroutineContext().ensureActive()
            val content = when (extracted) {
                is OcrResult.Failure -> {
                    extracted.trace?.let(traces::add)
                    return failed(stage, extracted.failure.error, traces)
                }
                is OcrResult.Success -> {
                    extracted.trace?.let(traces::add)
                    if (extracted.content.text.length !in 1..65_536 || !LabelTextUsability.isUsable(extracted.content.text))
                        return failed(stage, CaptureError.UNUSABLE_TEXT, traces)
                    extracted.content
                }
            }
            stage = CaptureStage.LABEL_PARSE
            currentCoroutineContext().ensureActive()
            when (val parsed = parser.parse(content, config)) {
                is LabelParseResult.Failure -> {
                    parsed.trace?.let(traces::add)
                    failed(stage, parsed.failure.error, traces)
                }
                is LabelParseResult.Success -> {
                    currentCoroutineContext().ensureActive()
                    parsed.trace?.let(traces::add)
                    if (!parsed.review.reported.facts.hasValidValues()) failed(stage, CaptureError.INVALID_NUTRITION, traces)
                    else NutritionCaptureResult.Label(parsed.review, traces.toList())
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed(stage, CaptureError.TRANSPORT, traces)
        }
    }

    private suspend fun legacyCapture(input: AiFoodScanRequest, config: ScanSubmissionConfig): NutritionCaptureResult {
        val started = Clock.System.now().toEpochMilliseconds()
        val elapsed = TimeSource.Monotonic.markNow()
        val result = legacy.scan(input, config)
        currentCoroutineContext().ensureActive()
        val safeModel = config.ai.model.takeIf {
            it.matches(Regex("[A-Za-z0-9][A-Za-z0-9_./:@+-]{0,199}")) && !it.contains(config.ai.apiKey)
        }
        val trace = CaptureCallTrace(CaptureStage.VISION, CaptureProvider.CONFIGURED_AI,
            started, elapsed.elapsedNow().inWholeMilliseconds.coerceAtLeast(0),
            if (result is AiScanResult.Success) CaptureCallStatus.SUCCESS else CaptureCallStatus.FAILURE,
            model = safeModel, imageBytes = input.jpeg?.size?.toLong())
        return when (result) {
            is AiScanResult.Success -> NutritionCaptureResult.Foods(result, listOf(trace))
            is AiScanResult.Failure -> failed(CaptureStage.VISION, CaptureError.TRANSPORT, listOf(trace))
            AiScanResult.NotConfigured -> failed(CaptureStage.VISION, CaptureError.NOT_CONFIGURED)
        }
    }

    private fun failed(stage: CaptureStage, error: CaptureError, traces: List<CaptureCallTrace> = emptyList()) =
        NutritionCaptureResult.Failure(CaptureFailure(stage, error), traces.toList())
}
