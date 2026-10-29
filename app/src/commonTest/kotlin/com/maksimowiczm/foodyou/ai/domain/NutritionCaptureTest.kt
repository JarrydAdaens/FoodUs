package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class NutritionCaptureTest {
    @Test fun ordinaryPhotoUsesOneVisionCallAndPreservesMultiFoodRejections(): Unit = runBlocking {
        val fixture = Fixture()
        val foods = AiScanResult.Success(listOf(AiFoodEstimate("one", protein = 0.0), AiFoodEstimate("two", calories = null)), 1)
        fixture.visionResult = AiImageRouteResult.Success(AiImageRoute.FoodEstimate(foods), trace(CaptureStage.VISION))
        val result = assertIs<NutritionCaptureResult.Foods>(fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertEquals(foods, result.result)
        assertEquals(listOf("vision"), fixture.events)
        assertEquals(listOf(CaptureStage.VISION), result.traces.map { it.stage })
    }

    @Test fun labelUsesVisionThenOcrThenParserWithSameSnapshot(): Unit = runBlocking {
        val fixture = Fixture()
        val result = assertIs<NutritionCaptureResult.Label>(fixture.capture.capture(AiFoodScanRequest(JPEG, "one-off hint")))
        assertEquals(listOf("vision", "ocr", "parser"), fixture.events)
        assertSame(fixture.visionConfig, fixture.parserConfig)
        assertEquals(BASE.ocr, fixture.ocrConfig)
        assertEquals("one-off hint", fixture.hint)
        assertEquals(label(), result.review)
        assertEquals(listOf(CaptureStage.VISION, CaptureStage.OCR, CaptureStage.LABEL_PARSE), result.traces.map { it.stage })
        assertFalse(result.toString().contains("Protein"))
    }

    @Test fun disabledAndMissingOcrUseOneLegacyCallFromTheStart(): Unit = runBlocking {
        for (ocr in listOf(null, BASE.ocr!!.copy(enabled = false))) {
            val fixture = Fixture(BASE.copy(ocr = ocr))
            assertIs<NutritionCaptureResult.Foods>(fixture.capture.capture(AiFoodScanRequest(JPEG)))
            assertEquals(listOf("legacy"), fixture.events)
            assertEquals(fixture.config, fixture.legacyConfig)
        }
    }

    @Test fun textOnlyInputAlwaysUsesLegacyWithoutAnImageOrOcr(): Unit = runBlocking {
        val fixture = Fixture()
        val result = assertIs<NutritionCaptureResult.Foods>(fixture.capture.capture(AiFoodScanRequest(description = "synthetic soup")))
        assertEquals(listOf("legacy"), fixture.events)
        assertNull(fixture.legacyInput!!.jpeg)
        assertEquals("synthetic soup", fixture.legacyInput!!.description)
        assertNull(result.traces.single().imageBytes)
    }

    @Test fun missingAiKeyAndInvalidInputMakeNoProviderCall(): Unit = runBlocking {
        val fixture = Fixture(BASE.copy(ai = BASE.ai.copy(apiKey = "")))
        assertFailure(CaptureStage.VISION, CaptureError.NOT_CONFIGURED, fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertTrue(fixture.events.isEmpty())
        assertFailure(CaptureStage.VISION, CaptureError.INVALID_INPUT, fixture.capture.capture(AiFoodScanRequest()))
        assertFailure(CaptureStage.VISION, CaptureError.INVALID_INPUT, fixture.capture.capture(AiFoodScanRequest(ByteArray(5_242_881))))
        assertTrue(fixture.events.isEmpty())
    }

    @Test fun initialVisionFailureNeverCallsOcrOrLegacyFallback(): Unit = runBlocking {
        val fixture = Fixture()
        fixture.visionResult = AiImageRouteResult.Failure(CaptureFailure(CaptureStage.VISION, CaptureError.AI_PARSING))
        assertFailure(CaptureStage.VISION, CaptureError.AI_PARSING, fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertEquals(listOf("vision"), fixture.events)
    }

    @Test fun ocrFailureNeverParsesOrFallsBack(): Unit = runBlocking {
        val fixture = Fixture()
        fixture.ocrResult = OcrResult.Failure(CaptureFailure(CaptureStage.OCR, CaptureError.PROVIDER))
        assertFailure(CaptureStage.OCR, CaptureError.PROVIDER, fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertEquals(listOf("vision", "ocr"), fixture.events)
    }

    @Test fun emptyBrandOnlyAndOversizedOcrNeverReachParser(): Unit = runBlocking {
        for (text in listOf("", "Synthetic Brand 100 g", "Protein 1 g" + "x".repeat(65_536))) {
            val fixture = Fixture()
            fixture.ocrResult = OcrResult.Success(RecognisedLabelText(text))
            assertFailure(CaptureStage.OCR, CaptureError.UNUSABLE_TEXT, fixture.capture.capture(AiFoodScanRequest(JPEG)))
            assertEquals(listOf("vision", "ocr"), fixture.events)
        }
    }

    @Test fun parserFailureRemainsDistinctAndCannotProduceFood(): Unit = runBlocking {
        val fixture = Fixture()
        fixture.parserResult = LabelParseResult.Failure(CaptureFailure(CaptureStage.LABEL_PARSE, CaptureError.INVALID_NUTRITION))
        assertFailure(CaptureStage.LABEL_PARSE, CaptureError.INVALID_NUTRITION, fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertEquals(listOf("vision", "ocr", "parser"), fixture.events)
    }

    @Test fun invalidNutritionSuccessCannotReachTheReviewOrIngestionBoundary(): Unit = runBlocking {
        val fixture = Fixture()
        val invalid = label().copy(reported = label().reported.copy(facts = NutritionFacts(proteins = NutrientValue.Complete(-1.0))))
        fixture.parserResult = LabelParseResult.Success(invalid)
        assertFailure(CaptureStage.LABEL_PARSE, CaptureError.INVALID_NUTRITION, fixture.capture.capture(AiFoodScanRequest(JPEG)))
        assertEquals(listOf("vision", "ocr", "parser"), fixture.events)
    }

    @Test fun changedPreferencesAndMutableCallerImageCannotMixTheSubmission(): Unit = runBlocking {
        val fixture = Fixture()
        val image = JPEG.copyOf()
        fixture.onVision = {
            image[3] = 99
            fixture.config = BASE.copy(ai = BASE.ai.copy(apiKey = "changed-key", model = "changed/model"), ocr = BASE.ocr!!.copy(endpoint = "https://changed.test/ocr"))
        }
        assertIs<NutritionCaptureResult.Label>(fixture.capture.capture(AiFoodScanRequest(image)))
        assertEquals(BASE, fixture.visionConfig)
        assertEquals(BASE, fixture.parserConfig)
        assertEquals(BASE.ocr, fixture.ocrConfig)
        assertEquals(1, fixture.snapshots)
        assertEquals(1, fixture.ocrImage!![3].toInt())
    }

    @Test fun cancellationPropagatesWithoutLaterStages(): Unit = runBlocking {
        val fixture = Fixture()
        fixture.onVision = { throw CancellationException("synthetic") }
        assertFailsWith<CancellationException> { fixture.capture.capture(AiFoodScanRequest(JPEG)) }
        assertEquals(listOf("vision"), fixture.events)
    }

    @Test fun lateNonCooperativeOcrCannotStartParserAfterCancellation(): Unit = runBlocking {
        val fixture = Fixture()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        fixture.onOcr = { withContext(NonCancellable) { entered.complete(Unit); release.await() } }
        val job = async { fixture.capture.capture(AiFoodScanRequest(JPEG)) }
        entered.await()
        job.cancel()
        release.complete(Unit)
        assertFailsWith<CancellationException> { job.await() }
        assertEquals(listOf("vision", "ocr"), fixture.events)
    }

    @Test fun unexpectedExceptionsExposeOnlySafeStageCategories(): Unit = runBlocking {
        val fixture = Fixture()
        fixture.onOcr = { throw IllegalStateException(BASE.ocr!!.apiKey + " recognised private text") }
        val result = fixture.capture.capture(AiFoodScanRequest(JPEG))
        assertFailure(CaptureStage.OCR, CaptureError.TRANSPORT, result)
        assertFalse(result.toString().contains(BASE.ocr!!.apiKey))
        assertFalse(result.toString().contains("recognised private text"))
    }

    @Test fun resolvedMetricTotalsRoundTripAllNullableNutrientsWithoutScalingTwice() {
        val source = label()
        val resolved = assertNotNull(source.resolve(Measurement.Gram(40.0), "Synthetic label"))
        val estimate = resolved.toScanEstimate()
        assertEquals(resolved.totals, estimate.toNutritionFacts())
        assertNull(estimate.calories)
        assertEquals(4.0, estimate.protein)
        assertEquals(0.0, estimate.sugar)
        assertEquals(0.0004, estimate.sodium!!, 0.0000001)
        assertEquals(40.0, estimate.weightGrams)
        assertNull(estimate.servingCount)
        assertTrue(estimate.description!!.contains("per 100.0 g"))
        assertTrue(estimate.description!!.contains("consumed 40.0 g"))
        assertEquals(10.0, source.reported.facts.proteins.value)
        assertNull(source.resolve(Measurement.Milliliter(40.0), "Synthetic label"))
    }

    @Test fun servingAndVolumeDoNotInventWeightOrServingConversions() {
        val serving = label().copy(referenceKind = LabelReferenceKind.SERVING,
            reported = label().reported.copy(reference = PortionDescription(amount = 1.0, unitText = "serving")))
        val estimate = assertNotNull(serving.resolve(Measurement.Serving(2.0), "serving food")).toScanEstimate()
        assertEquals(20.0, estimate.protein)
        assertEquals(2.0, estimate.servingCount)
        assertNull(estimate.weightGrams)
        val volume = label().copy(reported = label().reported.copy(reference = PortionDescription(metricAmount = 100.0, metricUnit = MetricUnit.MILLILITER)))
        val liquid = assertNotNull(volume.resolve(Measurement.Milliliter(50.0), "liquid")).toScanEstimate()
        assertEquals(5.0, liquid.protein)
        assertNull(liquid.weightGrams)
        assertNull(liquid.servingCount)
    }

    @Test fun explicitPrintedServingMassIsKeptButVolumeDoesNotBecomeWeight() {
        val serving = label().copy(referenceKind = LabelReferenceKind.SERVING,
            reported = label().reported.copy(reference = PortionDescription(amount = 1.0, unitText = "serving",
                metricAmount = 25.0, metricUnit = MetricUnit.GRAM)))
        val grams = assertNotNull(serving.resolve(Measurement.Serving(2.0), "serving food")).toScanEstimate()
        assertEquals(50.0, grams.weightGrams)
        assertTrue(grams.description!!.contains("per printed serving (25.0 g)"))
        val liquid = serving.copy(reported = serving.reported.copy(reference = serving.reported.reference!!.copy(metricUnit = MetricUnit.MILLILITER)))
        assertNull(assertNotNull(liquid.resolve(Measurement.Serving(2.0), "liquid")).toScanEstimate().weightGrams)
    }

    @Test fun missingNameAndUnresolvedReferenceCannotBecomeLoggableEstimates() {
        assertNull(label().resolve(Measurement.Gram(100.0)))
        val unresolved = label().copy(referenceKind = LabelReferenceKind.UNRESOLVED,
            reported = label().reported.copy(needsReview = true))
        assertNull(unresolved.resolve(Measurement.Gram(100.0), "confirmed name"))
    }

    private class Fixture(var config: ScanSubmissionConfig = BASE) {
        val events = mutableListOf<String>()
        var snapshots = 0
        var hint: String? = null
        var visionConfig: ScanSubmissionConfig? = null
        var parserConfig: ScanSubmissionConfig? = null
        var legacyConfig: ScanSubmissionConfig? = null
        var legacyInput: AiFoodScanRequest? = null
        var ocrConfig: OcrRuntimeConfig? = null
        var ocrImage: ByteArray? = null
        var onVision: suspend () -> Unit = {}
        var onOcr: suspend () -> Unit = {}
        var visionResult: AiImageRouteResult = AiImageRouteResult.Success(AiImageRoute.NutritionLabel, trace(CaptureStage.VISION))
        var ocrResult: OcrResult = OcrResult.Success(RecognisedLabelText("Per 100 g\nProtein 10 g\nSugar 0 g"), trace = trace(CaptureStage.OCR))
        var parserResult: LabelParseResult = LabelParseResult.Success(label(), trace(CaptureStage.LABEL_PARSE))
        val source = object : NutritionCaptureConfigSource {
            override val ocrAvailable = MutableStateFlow(config.usesOcr)
            override suspend fun snapshot(): ScanSubmissionConfig { snapshots++; return config }
        }
        val legacy = object : AiFoodScanner {
            override suspend fun scan(jpeg: ByteArray, hint: String?): AiScanResult = error("Use captured overload")
            override suspend fun scan(request: AiFoodScanRequest, config: ScanSubmissionConfig): AiScanResult {
                events.add("legacy"); legacyInput = request; legacyConfig = config
                return AiScanResult.Success(AiFoodEstimate("legacy", protein = 0.0))
            }
        }
        val vision = object : AiImageRouteScanner {
            override suspend fun scan(jpeg: ByteArray, config: ScanSubmissionConfig, hint: String?): AiImageRouteResult {
                events.add("vision"); visionConfig = config; this@Fixture.hint = hint
                onVision(); return visionResult
            }
        }
        val extractor = object : OcrTextExtractor {
            override suspend fun extract(jpeg: ByteArray, config: OcrRuntimeConfig): OcrResult {
                events.add("ocr"); ocrImage = jpeg.copyOf(); ocrConfig = config
                onOcr(); return ocrResult
            }
        }
        val parser = object : LabelNutritionParser {
            override suspend fun parse(text: RecognisedLabelText, config: ScanSubmissionConfig): LabelParseResult {
                events.add("parser"); parserConfig = config; return parserResult
            }
        }
        val capture = DefaultNutritionCapture(source, legacy, vision, extractor, parser)
    }

    private fun assertFailure(stage: CaptureStage, error: CaptureError, result: NutritionCaptureResult) {
        val failure = assertIs<NutritionCaptureResult.Failure>(result)
        assertEquals(CaptureFailure(stage, error), failure.failure)
    }

    private companion object {
        val JPEG = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 1, 0xff.toByte(), 0xd9.toByte())
        val BASE = ScanSubmissionConfig(AiRuntimeConfig("synthetic-ai-key", "https://example.test/chat", "synthetic/model"),
            OcrRuntimeConfig("synthetic-ocr-key", "https://example.test/ocr", enabled = true), "synthetic context")
        fun trace(stage: CaptureStage) = CaptureCallTrace(stage,
            if (stage == CaptureStage.OCR) CaptureProvider.OCR_SPACE else CaptureProvider.CONFIGURED_AI,
            0, 1, CaptureCallStatus.SUCCESS)
        fun label() = LabelNutritionReview(null, ReportedNutrition(
            facts = NutritionFacts(proteins = NutrientValue.Complete(10.0), sugars = NutrientValue.Complete(0.0), sodium = NutrientValue.Complete(0.001)),
            basis = ReportedBasis.REFERENCE_SERVING,
            reference = PortionDescription(metricAmount = 100.0, metricUnit = MetricUnit.GRAM)), LabelReferenceKind.METRIC)
    }
}
