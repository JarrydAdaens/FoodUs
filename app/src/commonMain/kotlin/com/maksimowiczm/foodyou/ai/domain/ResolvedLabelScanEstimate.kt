package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.domain.measurement.MeasurementResolver
import com.maksimowiczm.foodyou.common.domain.measurement.rawValue

/** Only already-resolved absolute totals enter the existing nullable Quick Add scan handoff. */
fun ResolvedLabelPortion.toScanEstimate(): AiFoodEstimate = AiFoodEstimate(
    name = name,
    description = labelPortionDescription(source, quantity),
    servingCount = (quantity as? Measurement.Serving)?.quantity,
    weightGrams = explicitWeightGrams(),
    calories = totals.energy.value,
    protein = totals.proteins.value,
    fat = totals.fats.value,
    fibre = totals.dietaryFiber.value,
    sugar = totals.sugars.value,
    carbohydrates = totals.carbohydrates.value,
    saturatedFats = totals.saturatedFats.value,
    transFats = totals.transFats.value,
    monounsaturatedFats = totals.monounsaturatedFats.value,
    polyunsaturatedFats = totals.polyunsaturatedFats.value,
    omega3 = totals.omega3.value,
    omega6 = totals.omega6.value,
    addedSugars = totals.addedSugars.value,
    solubleFiber = totals.solubleFiber.value,
    insolubleFiber = totals.insolubleFiber.value,
    salt = totals.salt.value,
    cholesterol = totals.cholesterol.value,
    caffeine = totals.caffeine.value,
    vitaminA = totals.vitaminA.value,
    vitaminB1 = totals.vitaminB1.value,
    vitaminB2 = totals.vitaminB2.value,
    vitaminB3 = totals.vitaminB3.value,
    vitaminB5 = totals.vitaminB5.value,
    vitaminB6 = totals.vitaminB6.value,
    vitaminB7 = totals.vitaminB7.value,
    vitaminB9 = totals.vitaminB9.value,
    vitaminB12 = totals.vitaminB12.value,
    vitaminC = totals.vitaminC.value,
    vitaminD = totals.vitaminD.value,
    vitaminE = totals.vitaminE.value,
    vitaminK = totals.vitaminK.value,
    manganese = totals.manganese.value,
    magnesium = totals.magnesium.value,
    potassium = totals.potassium.value,
    calcium = totals.calcium.value,
    copper = totals.copper.value,
    zinc = totals.zinc.value,
    sodium = totals.sodium.value,
    iron = totals.iron.value,
    phosphorus = totals.phosphorus.value,
    selenium = totals.selenium.value,
    iodine = totals.iodine.value,
    chromium = totals.chromium.value,
)

/** A printed mass ratio may describe the consumed serving; volume never becomes grams. */
private fun ResolvedLabelPortion.explicitWeightGrams(): Double? {
    val reference = source.reported.reference
    if (reference?.metricUnit == MetricUnit.MILLILITER) return null
    val grams = reference?.metric(false)
    return MeasurementResolver.metricAmount(quantity, false,
        if (source.referenceKind == LabelReferenceKind.WHOLE_ITEM) grams else null,
        if (source.referenceKind == LabelReferenceKind.SERVING) grams else null)
}

/** Canonical context only: no OCR excerpts, provider bodies or guessed serving conversion. */
fun labelReferenceDescription(review: LabelNutritionReview): String = when (review.referenceKind) {
    LabelReferenceKind.METRIC -> {
        val reference = review.reported.reference
        val amount = reference?.metricAmount
        if (reference == null || amount == null || !amount.isFinite() || amount <= 0.0 || reference.metricUnit == null) "reference unresolved"
        else "per " + amount + " " + if (reference.metricUnit == MetricUnit.MILLILITER) "mL" else "g"
    }
    LabelReferenceKind.SERVING -> {
        val reference = review.reported.reference
        val amount = reference?.metricAmount
        val unit = reference?.metricUnit
        if (amount == null || !amount.isFinite() || amount <= 0.0 || unit == null) "per printed serving"
        else "per printed serving (" + amount + " " + (if (unit == MetricUnit.MILLILITER) "mL" else "g") + ")"
    }
    LabelReferenceKind.WHOLE_ITEM -> "per whole item"
    LabelReferenceKind.UNRESOLVED -> "reference unresolved"
}

private fun labelPortionDescription(review: LabelNutritionReview, quantity: Measurement): String {
    val unit = when (quantity) {
        is Measurement.Gram -> "g"
        is Measurement.Milliliter -> "mL"
        is Measurement.Ounce -> "oz"
        is Measurement.FluidOunce -> "fl oz"
        is Measurement.Serving -> "printed servings"
        is Measurement.Package -> "whole items"
    }
    return "Nutrition label: " + labelReferenceDescription(review) + "; consumed " + quantity.rawValue + " " + unit
}
