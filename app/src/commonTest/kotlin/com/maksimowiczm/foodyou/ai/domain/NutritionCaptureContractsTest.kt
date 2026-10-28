package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import com.maksimowiczm.foodyou.common.domain.food.NutrientValue
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.common.domain.food.PortionDescription
import com.maksimowiczm.foodyou.common.domain.food.ReportedBasis
import com.maksimowiczm.foodyou.common.domain.food.ReportedNutrition
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class NutritionCaptureContractsTest {
    private val facts = NutritionFacts(energy = NutrientValue.Complete(100.0), sugars = NutrientValue.Complete(0.0))

    private fun metric(unit: MetricUnit = MetricUnit.GRAM, amount: Double = 100.0) = LabelNutritionReview(
        "Printed product",
        ReportedNutrition(facts, ReportedBasis.REFERENCE_SERVING,
            PortionDescription(metricAmount = amount, metricUnit = unit)),
        LabelReferenceKind.METRIC,
    )

    @Test fun metricColumnBecomesTotalsOnlyForExplicitCompatibleQuantity() {
        val source = metric()
        assertNull(source.resolve(null))
        assertNull(source.resolve(Measurement.Serving(1.0)))
        assertNull(source.resolve(Measurement.Package(1.0)))
        val resolved = source.resolve(Measurement.Gram(25.0))!!
        assertEquals(25.0, resolved.totals.energy.value)
        assertEquals(0.0, resolved.totals.sugars.value)
        assertNull(resolved.totals.proteins.value)
        assertEquals(100.0, source.reported.facts.energy.value)
        assertEquals(facts, resolved.source.reported.facts)
    }

    @Test fun gramsAndMillilitersNeverImplyDensity() {
        assertNull(metric().resolve(Measurement.Milliliter(50.0)))
        assertNull(metric(MetricUnit.MILLILITER).resolve(Measurement.Gram(50.0)))
        assertEquals(50.0, metric(MetricUnit.MILLILITER).resolve(Measurement.Milliliter(50.0))!!.totals.energy.value)
    }

    @Test fun otherExplicitReferenceQuantityIsNotAssumedToBe100() {
        assertEquals(200.0, metric(amount = 50.0).resolve(Measurement.Gram(100.0))!!.totals.energy.value)
    }

    @Test fun servingOnlyLabelsNeedNoInventedWeight() {
        val source = LabelNutritionReview("One slice", ReportedNutrition(facts,
            ReportedBasis.REFERENCE_SERVING, PortionDescription(amount = 1.0, unitText = "slice")),
            LabelReferenceKind.SERVING)
        assertEquals(200.0, source.resolve(Measurement.Serving(2.0))!!.totals.energy.value)
        assertNull(source.resolve(Measurement.Gram(50.0)))
        assertNull(source.resolve(Measurement.Package(1.0)))
    }

    @Test fun knownServingMetricAllowsExplicitMetricConversion() {
        val source = metric(amount = 25.0).copy(referenceKind = LabelReferenceKind.SERVING)
        assertEquals(200.0, source.resolve(Measurement.Gram(50.0))!!.totals.energy.value)
        assertEquals(200.0, source.resolve(Measurement.Serving(2.0))!!.totals.energy.value)
    }

    @Test fun missingNameUsesNeutralPresentationAndRequiresConfirmation() {
        val source = metric().copy(name = null)
        assertEquals("Nutrition label", source.displayName)
        assertTrue(source.requiresName)
        assertNull(source.resolve(Measurement.Gram(100.0)))
        assertNull(source.resolve(Measurement.Gram(100.0), "  "))
        assertEquals("User supplied name", source.resolve(Measurement.Gram(100.0), " User supplied name ")!!.name)
        assertNull(source.name)
    }

    @Test fun unresolvedMixedColumnsCannotProduceTotals() {
        assertNull(metric().copy(referenceKind = LabelReferenceKind.UNRESOLVED).resolve(Measurement.Gram(100.0)))
        val ambiguous = metric().let { it.copy(reported = it.reported.copy(needsReview = true)) }
        assertNull(ambiguous.resolve(Measurement.Gram(100.0)))
        val missingBasis = metric().let { it.copy(reported = it.reported.copy(basis = ReportedBasis.UNSPECIFIED)) }
        assertNull(missingBasis.resolve(Measurement.Gram(100.0)))
        val missingReference = metric().let { it.copy(reported = it.reported.copy(reference = null)) }
        assertNull(missingReference.resolve(Measurement.Gram(100.0)))
    }

    @Test fun wholeItemFactsRequireExplicitPackageOrKnownMetric() {
        val whole = LabelNutritionReview("Container", ReportedNutrition(facts, ReportedBasis.WHOLE_ITEM),
            LabelReferenceKind.WHOLE_ITEM)
        assertEquals(50.0, whole.resolve(Measurement.Package(0.5))!!.totals.energy.value)
        assertNull(whole.resolve(Measurement.Serving(1.0)))
        assertNull(whole.resolve(Measurement.Gram(100.0)))
    }

    @Test fun invalidAmountsAndFactsCannotProduceLoggableResults() {
        for (amount in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertNull(metric().resolve(Measurement.Gram(amount)))
            assertNull(metric(amount = amount).resolve(Measurement.Gram(100.0)))
        }
        for (bad in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val source = metric().let { it.copy(reported = it.reported.copy(facts = NutritionFacts(energy = NutrientValue.Complete(bad)))) }
            assertNull(source.resolve(Measurement.Gram(100.0)))
        }
        val noFacts = metric().let { it.copy(reported = it.reported.copy(facts = NutritionFacts())) }
        assertNull(noFacts.resolve(Measurement.Gram(100.0)))
    }

    @Test fun routeEnvelopeIsStrictAndFoodCollectionKeepsValidSiblings() {
        assertEquals(AiImageRoute.NutritionLabel, AiImageRouteParser.parse("""{"mode":"nutrition_label"}"""))
        val routed = assertIs<AiImageRoute.FoodEstimate>(AiImageRouteParser.parse(
            """{"mode":"food_estimate","foods":[{"name":"Egg","calories":80,"sugar":0},{"name":5},{"protein":2},{"name":"Milk","protein":3}]}"""))
        assertEquals(2, routed.result.estimates.size)
        assertEquals(2, routed.result.rejectedCount)
        assertEquals(0.0, routed.result.estimates.first().sugar)
        assertNull(routed.result.estimates.first().protein)
    }

    @Test fun malformedContradictoryAndUnknownRoutesFailBeforeAnyNextStage() {
        for (bad in listOf(
            "{}", "{mode:food_estimate}", "{", "[]", "garbage",
            """{"mode":5}""", """{"mode":"unknown"}""",
            """{"mode":"nutrition_label","foods":null}""",
            """{"mode":"nutrition_label","calories":100}""",
            """{"mode":"food_estimate"}""",
            """{"mode":"food_estimate","foods":[]}""",
            """{"mode":"food_estimate","foods":{}}""",
            """{"mode":"food_estimate","foods":[{"name":null}]}""",
            """{"mode":"food_estimate","foods":[{"name":" "}]}""",
            """{"mode":"food_estimate","foods":[{"name":"Egg"}],"nutrition":{}}""",
        )) assertNull(AiImageRouteParser.parse(bad), bad)
    }

    @Test fun existingAiOnlyPortionTotalsAreNeverMultipliedByMetadata() {
        val estimate = AiFoodEstimate("Toast", calories = 100.0, sugar = 0.0,
            servingCount = 2.0, weightGrams = 50.0)
        val converted = estimate.toNutritionFacts()
        assertEquals(100.0, converted.energy.value)
        assertEquals(0.0, converted.sugars.value)
        assertNull(converted.proteins.value)
    }

    @Test fun usefulOcrTextNeedsNutritionWordsAndPrintedUnits() {
        for (good in listOf("Energy 120 kJ", "Protein 4.5g", "Sodium 20 mg", "Fat 0g"))
            assertTrue(LabelTextUsability.isUsable(good), good)
        for (bad in listOf("", "ACME", "ACME 100g", "Energy", "Protein great taste", "Fat free 100g", "12345"))
            assertFalse(LabelTextUsability.isUsable(bad), bad)
    }

    @Test fun configurationIsDefaultOffAndDiagnosticOutputIsRedacted() {
        val ai = AiRuntimeConfig("synthetic-ai-key", "https://ai.invalid/?private=value", "model")
        val ocr = OcrRuntimeConfig("synthetic-ocr-key", "https://ocr.invalid/?private=value")
        val snapshot = ScanSubmissionConfig(ai, ocr, "personal context")
        assertFalse(snapshot.usesOcr)
        assertTrue(snapshot.copy(ocr = ocr.copy(enabled = true)).usesOcr)
        assertFalse(snapshot.copy(ocr = ocr.copy(enabled = true, apiKey = "")).usesOcr)
        assertFalse(snapshot.copy(ocr = null).usesOcr)
        for (description in listOf(ai.toString(), ocr.toString(), snapshot.toString(), RecognisedLabelText("private text").toString())) {
            assertFalse(description.contains("synthetic"))
            assertFalse(description.contains("private"))
            assertFalse(description.contains("personal"))
        }
    }

    @Test fun unknownMeasurementsStayUnavailableAndOcrHasNoTokens() {
        val trace = CaptureCallTrace(CaptureStage.OCR, CaptureProvider.OCR_SPACE, 1000, 20, CaptureCallStatus.SUCCESS)
        assertNull(trace.usage)
        assertNull(trace.estimatedCost)
        assertNull(trace.providerProcessingMilliseconds)
        assertNull(trace.imageBytes)
        assertFailsWith<IllegalArgumentException> { trace.copy(usage = AiTokenUsage(total = 0)) }
        assertFailsWith<IllegalArgumentException> { trace.copy(model = "ai-model") }
        assertFailsWith<IllegalArgumentException> { trace.copy(durationMilliseconds = -1) }
        assertFailsWith<IllegalArgumentException> { EstimatedCallCost(Double.NaN, "USD", "price-v1") }
        assertEquals(0.0, EstimatedCallCost(0.0, "USD", "documented-free-plan-v1").amount)
    }
}
