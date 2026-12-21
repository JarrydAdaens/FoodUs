package com.maksimowiczm.foodyou.fooddiary.domain.entity

import com.maksimowiczm.foodyou.common.domain.food.hasValidValues
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.common.domain.measurement.MeasurementType
import com.maksimowiczm.foodyou.common.domain.measurement.from
import com.maksimowiczm.foodyou.common.domain.measurement.MeasurementResolver
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.domain.measurement.rawValue

/**
 * Represents a food item in the food diary.
 *
 * @param name The name of the food item.
 * @param nutritionFacts The nutrition facts of the food item per 100g or 100ml.
 * @param servingWeight The weight of a single serving of the food item, if applicable.
 * @param totalWeight The total weight of the food item, if applicable.
 * @param isLiquid Indicates whether the food item is a liquid.
 */
sealed interface NutritionalItemSnapshot {
    val foodKey: String?
    val name: String
    val nutritionFacts: NutritionFacts
    val servingWeight: Double?
    val totalWeight: Double?
    val isLiquid: Boolean
    val note: String?

    fun weight(measurement: Measurement): Double?
    fun supportedMeasurementTypes(): List<MeasurementType> =
        MeasurementType.entries.filter { nutritionFor(Measurement.from(it, 1.0)) != null }

    fun nutritionFor(measurement: Measurement): NutritionFacts? {
        val amount = MeasurementResolver.metricAmount(measurement, isLiquid, totalWeight, servingWeight) ?: return null
        if (amount / 100.0 <= 0.0) return null
        return (nutritionFacts * (amount / 100.0)).takeIf { it.hasValidValues() }
    }
}

/** Add one reference serving in the logged unit, without assuming a weight for a serving. */
internal fun NutritionalItemSnapshot.withOneMoreServing(current: Measurement): Measurement? {
    if (!current.rawValue.isFinite() || current.rawValue <= 0.0) return null
    val next = when (current) {
        is Measurement.Serving -> Measurement.Serving(current.quantity + 1.0)
        is Measurement.Package -> {
            val fraction = when (this) {
                is RecipeSnapshot -> 1.0 / (servings?.takeIf { it > 0 } ?: return null)
                is ProductSnapshot -> (weight(Measurement.Serving(1.0)) ?: return null) /
                    (totalWeight?.takeIf { it > 0.0 } ?: return null)
            }
            Measurement.Package(current.quantity + fraction)
        }
        is Measurement.ImmutableMeasurement -> {
            val amount = weight(Measurement.Serving(1.0)) ?: return null
            when (current) {
                is Measurement.Gram -> Measurement.Gram(current.value + amount)
                is Measurement.Milliliter -> Measurement.Milliliter(current.value + amount)
                is Measurement.Ounce -> Measurement.Ounce(current.value + amount * Measurement.Ounce.OUNCES_IN_GRAM)
                is Measurement.FluidOunce -> Measurement.FluidOunce(current.value + amount * Measurement.FluidOunce.FLUID_OUNCES_IN_MILLILITER)
            }
        }
    }
    return next.takeIf { it.rawValue > current.rawValue && nutritionFor(it) != null }
}

/** Without a serving definition, repeat the logged portion without guessing a conversion. */
internal fun NutritionalItemSnapshot.canRepeatPortion(current: Measurement): Boolean =
    current.rawValue.isFinite() && current.rawValue > 0.0 &&
        nutritionFor(current) != null && nutritionFor(Measurement.Serving(1.0)) == null
