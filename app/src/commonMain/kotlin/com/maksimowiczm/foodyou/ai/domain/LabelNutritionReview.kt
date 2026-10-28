package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import com.maksimowiczm.foodyou.common.domain.food.NutritionFactsField
import com.maksimowiczm.foodyou.common.domain.food.get
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.common.domain.food.ReportedBasis
import com.maksimowiczm.foodyou.common.domain.food.ReportedNutrition
import com.maksimowiczm.foodyou.common.domain.food.hasValidValues
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement

/** Context for the selected printed column, not another nutrient model. */
enum class LabelReferenceKind { METRIC, SERVING, WHOLE_ITEM, UNRESOLVED }

/**
 * One selected printed column. Multiple conflicting columns stay unresolved until selected/reviewed.
 * For per-100 g/mL (or another explicit metric quantity), use REFERENCE_SERVING with that exact
 * PortionDescription.metricAmount/metricUnit and METRIC kind. A metric column is NOT one serving.
 * For a printed per-serving column, use REFERENCE_SERVING with SERVING kind. No metric is invented.
 */
data class LabelNutritionReview(
    val name: String?,
    val reported: ReportedNutrition,
    val referenceKind: LabelReferenceKind,
) {
    val displayName: String get() = name?.trim()?.takeIf { it.isNotEmpty() } ?: "Nutrition label"
    val requiresName: Boolean get() = name.isNullOrBlank()

    /**
     * Requires an explicit consumed quantity and a real name before creating absolute totals.
     * A missing/ambiguous reference remains unloggable; the neutral display name is never a fact.
     * This is pure calculation: source facts and historical diary snapshots are not mutated.
     */
    fun resolve(quantity: Measurement?, confirmedName: String? = name): ResolvedLabelPortion? {
        val resolvedName = confirmedName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (quantity == null || reported.needsReview || !reported.facts.hasValidValues()) return null
        if (NutritionFactsField.entries.none { reported.facts[it].value != null }) return null
        if (!hasValidReference()) return null
        val isLiquid = reported.reference?.metricUnit == MetricUnit.MILLILITER
        if (!acceptsQuantity(quantity)) return null
        val totals = reported.nutritionFor(quantity, isLiquid, yield = null) ?: return null
        return ResolvedLabelPortion(resolvedName, totals, quantity, this)
    }

    private fun acceptsQuantity(quantity: Measurement): Boolean = when (referenceKind) {
        LabelReferenceKind.UNRESOLVED -> false
        LabelReferenceKind.METRIC ->
            reported.basis == ReportedBasis.REFERENCE_SERVING && hasMetricReference() && matchingMetric(quantity)
        LabelReferenceKind.SERVING ->
            reported.basis == ReportedBasis.REFERENCE_SERVING && reported.reference != null &&
                (quantity is Measurement.Serving || hasMetricReference() && matchingMetric(quantity))
        LabelReferenceKind.WHOLE_ITEM ->
            reported.basis == ReportedBasis.WHOLE_ITEM &&
                (quantity is Measurement.Package || hasMetricReference() && matchingMetric(quantity))
    }

    private fun hasValidReference(): Boolean {
        val reference = reported.reference ?: return referenceKind == LabelReferenceKind.WHOLE_ITEM
        if (reference.amount?.let { !it.isFinite() || it <= 0.0 } == true) return false
        if ((reference.metricAmount == null) != (reference.metricUnit == null)) return false
        if (reference.metricAmount?.let { !it.isFinite() || it <= 0.0 } == true) return false
        return reference.metricAmount != null || !reference.unitText.isNullOrBlank() || !reference.text.isNullOrBlank()
    }

    private fun hasMetricReference(): Boolean = reported.reference?.let {
        it.metricUnit != null && it.metricAmount?.let { amount -> amount.isFinite() && amount > 0.0 } == true
    } == true

    private fun matchingMetric(quantity: Measurement): Boolean = when (reported.reference?.metricUnit) {
        MetricUnit.GRAM -> quantity is Measurement.Gram || quantity is Measurement.Ounce
        MetricUnit.MILLILITER -> quantity is Measurement.Milliliter || quantity is Measurement.FluidOunce
        null -> false
    }
}

/** Common nutrition vocabulary with absolute totals after explicit review, not per-reference facts. */
data class ResolvedLabelPortion(
    val name: String,
    val totals: NutritionFacts,
    val quantity: Measurement,
    val source: LabelNutritionReview,
)

sealed interface LabelParseResult {
    data class Success(val review: LabelNutritionReview, val trace: CaptureCallTrace? = null) : LabelParseResult
    data class Failure(val failure: CaptureFailure, val trace: CaptureCallTrace? = null) : LabelParseResult
}

/** Text-only, source-only parser; all stages use the same submission snapshot and propagate cancellation. */
interface LabelNutritionParser {
    suspend fun parse(text: RecognisedLabelText, config: ScanSubmissionConfig): LabelParseResult
}
