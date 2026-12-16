package com.maksimowiczm.foodyou.app.ui.food.diary.quickadd

import com.maksimowiczm.foodyou.common.domain.food.ProductFactBasis
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.food.domain.entity.ProductNutritionBasis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Covers the pure Quick Add promotion mapping (Milestone 2, Story 19, spec §6.2/§6.3): the
 * per-serving product draft, the absent-value rule, and the placeholder
 * ingredient that seeds a promoted recipe without corrupting its derived nutrition.
 */
class QuickAddPromotionMappingTest {

    private fun seed(
        name: String = "Beef and onion bakery pie",
        description: String? = "From the bakery",
        energyKcal: Double? = 500.0,
        proteins: Double? = 20.0,
        carbohydrates: Double? = 40.0,
        fats: Double? = 30.0,
        fibre: Double? = 10.0,
        servingCount: Double? = 2.0,
        weightGrams: Double? = 200.0,
    ) =
        QuickAddPromotionSeed(
            name = name,
            description = description,
            energyKcal = energyKcal,
            proteins = proteins,
            carbohydrates = carbohydrates,
            fats = fats,
            fibre = fibre,
            servingCount = servingCount,
            weightGrams = weightGrams,
        )

    @Test
    fun multiple_servings_display_one_serving_and_keep_package_weight() {
        // Two servings in a 300 g package.
        val product = seed(weightGrams = 300.0).toProductPrefill()

        assertEquals(250.0, product.nutritionFacts.energy.value)
        assertEquals(10.0, product.nutritionFacts.proteins.value)
        assertEquals(20.0, product.nutritionFacts.carbohydrates.value)
        assertEquals(15.0, product.nutritionFacts.fats.value)
        assertEquals(5.0, product.nutritionFacts.dietaryFiber.value)
        assertEquals(300.0, product.packageWeight)
        assertEquals(150.0, product.servingWeight)
        assertEquals("From the bakery", product.note)
    }

    @Test
    fun without_weight_preserves_serving_values_without_inventing_grams() {
        val product = seed(weightGrams = null, servingCount = null).toProductPrefill()

        assertEquals(ProductFactBasis.REFERENCE_SERVING, product.factBasis)
        assertNull(product.servingWeight)
        assertNull(product.metricNutrition())
        assertEquals(1000.0, product.nutritionFor(Measurement.Serving(2.0))?.energy?.value)
        assertEquals(500.0, product.nutritionFacts.energy.value)
        assertEquals(20.0, product.nutritionFacts.proteins.value)
        assertNull(product.packageWeight)
    }

    @Test
    fun single_serving_opens_on_logged_totals_and_round_trips_to_metric() {
        val product = seed(energyKcal = 594.0, proteins = 39.0, fats = 17.7, carbohydrates = 68.7,
            weightGrams = 300.0, servingCount = 1.0).toProductPrefill()
        assertEquals(ProductFactBasis.REFERENCE_SERVING, product.factBasis)
        assertEquals(300.0, product.servingWeight)
        assertEquals(594.0, product.nutritionFacts.energy.value)
        assertEquals(39.0, product.nutritionFacts.proteins.value)
        assertEquals(17.7, product.nutritionFacts.fats.value)
        assertEquals(68.7, product.nutritionFacts.carbohydrates.value)
        val multiplier = requireNotNull(ProductNutritionBasis.multiplier(
            Measurement.Serving(1.0), false, product.packageWeight, product.servingWeight))
        assertEquals(198.0, (product.nutritionFacts * multiplier).energy.value)
    }

    @Test
    fun fractional_count_is_not_rounded_to_recipe_yield() {
        val draft = seed(weightGrams = 300.0, servingCount = 2.5).toProductPrefill()
        assertEquals(120.0, draft.servingWeight)
        assertEquals(200.0, draft.nutritionFacts.energy.value)
        assertEquals(500.0, draft.nutritionFor(Measurement.Package(1.0))?.energy?.value)
    }

    @Test
    fun absent_nutrients_are_not_invented() {
        val product = seed(proteins = null, fibre = null, energyKcal = null).toProductPrefill()

        assertNull(product.nutritionFacts.proteins.value)
        assertNull(product.nutritionFacts.dietaryFiber.value)
        assertNull(product.nutritionFacts.energy.value)
    }

    @Test
    fun recipe_placeholder_reproduces_estimate_and_maps_servings() {
        // The placeholder's per-100 g nutrition times its weight must reproduce the original total,
        // so the ingredient-derived recipe model stays exact.
        fun reproducedEnergy(s: QuickAddPromotionSeed): Double {
            val per100 = s.toRecipeIngredientPrefill().nutritionFacts.energy.value!!
            return per100 * s.recipeIngredientWeightGrams / 100.0
        }

        assertEquals(500.0, reproducedEnergy(seed(weightGrams = 200.0)), 1e-9)
        assertEquals(500.0, reproducedEnergy(seed(weightGrams = null)), 1e-9)

        // Servings: rounded to a whole number, at least one.
        assertEquals(2, seed(servingCount = 2.0).recipeServings)
        assertEquals(3, seed(servingCount = 2.6).recipeServings)
        assertEquals(1, seed(servingCount = null).recipeServings)
        assertEquals(1, seed(servingCount = 0.0).recipeServings)
    }
}
