package com.maksimowiczm.foodyou.app.ui.food.diary.quickadd

import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import com.maksimowiczm.foodyou.common.domain.food.PortionDescription
import com.maksimowiczm.foodyou.common.domain.food.ProductFactBasis
import com.maksimowiczm.foodyou.app.ui.common.utility.EnergyFormatter
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.common.domain.food.NutrientValue.Companion.toNutrientValue
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.domain.entity.Product
import kotlin.math.roundToInt

/**
 * Pure mapping from a Quick Add entry to the product/recipe drafts used by promotion (Story 19,
 * spec §6.2/§6.3). Kept free of Compose and persistence so it can be unit tested directly.
 */

/** Captures the current form values as a promotion seed (§6.5: a copy, never the live entry). */
internal fun QuickAddFormState.toPromotionSeed(
    energyFormatter: EnergyFormatter,
    original: NutritionFacts = NutritionFacts(),
) =
    QuickAddPromotionSeed(
        name = name.value,
        description = description.value,
        energyKcal = energy.value?.let(energyFormatter::toKcal),
        proteins = proteins.value,
        carbohydrates = carbohydrates.value,
        fats = fats.value,
        fibre = fibre.value,
        servingCount = servingCount.value,
        weightGrams = weightGrams.value,
        nutritionFacts = toNutritionFacts(energyFormatter, original),
    )

private val QuickAddPromotionSeed.knownWeight: Double?
    get() = weightGrams?.takeIf { it.isFinite() && it > 0.0 }

private fun QuickAddPromotionSeed.totals() = nutritionFacts ?: NutritionFacts(
    energy = energyKcal.toNutrientValue(),
    proteins = proteins.toNutrientValue(),
    carbohydrates = carbohydrates.toNutrientValue(),
    fats = fats.toNutrientValue(),
    dietaryFiber = fibre.toNutrientValue(),
)

/** Start the editor with one serving. A missing count means the entire logged portion. */
internal fun QuickAddPromotionSeed.toProductPrefill(): Product {
    val count = servingCount?.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
    val serving = knownWeight?.div(count)?.takeIf { it.isFinite() && it > 0.0 }
    return draft(totals() / count, ProductFactBasis.REFERENCE_SERVING, serving)
}

/** Recipe ingredients are measured in grams and retain their existing per-100 g calculation. */
internal fun QuickAddPromotionSeed.toRecipeIngredientPrefill(): Product =
    draft(totals() / recipeIngredientWeightGrams * 100.0, ProductFactBasis.METRIC_100, null)

private fun QuickAddPromotionSeed.draft(facts: NutritionFacts, basis: ProductFactBasis, serving: Double?) =
    Product(
        id = NutritionalItemId.Product(0L),
        name = name,
        brand = null,
        barcode = null,
        note = description,
        isLiquid = false,
        packageWeight = knownWeight,
        servingWeight = serving,
        source = ProductSource(ProductSource.Type.User),
        nutritionFacts = facts,
        factBasis = basis,
        referencePortion = serving?.let { PortionDescription(metricAmount = it, metricUnit = MetricUnit.GRAM) },
    )

/** Recipe yield: the entry's serving count rounded to a whole number, at least one (spec §6.3). */
internal val QuickAddPromotionSeed.recipeServings: Int
    get() = servingCount?.takeIf { it > 0.0 }?.roundToInt()?.coerceAtLeast(1) ?: 1

/**
 * Grams of the single placeholder ingredient seeded into a promoted recipe. Equal to the per-100 g
 * basis, so the placeholder's per-100 g nutrition times this weight reproduces the original Quick Add
 * estimate exactly, keeping Food You's ingredient-derived recipe model uncorrupted (spec §6.3, Story
 * 14 §10.6).
 */
internal val QuickAddPromotionSeed.recipeIngredientWeightGrams: Double
    get() = knownWeight ?: 100.0
