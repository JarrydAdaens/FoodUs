package com.maksimowiczm.foodyou.fooddiary.domain.entity

import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AddServingTest {
    private val facts = NutritionFacts(energy = NutrientValue.Complete(200.0))
    private val food = ProductSnapshot(
        name = "Food", nutritionFacts = facts, servingWeight = 25.0, totalWeight = 100.0,
        isLiquid = false, source = ProductSource(ProductSource.Type.User), note = null,
    )

    @Test
    fun addsExactlyOneServingToFractionAndRecalculatesNutrition() {
        val next = requireNotNull(food.withOneMoreServing(Measurement.Serving(1.5)))
        assertEquals<Measurement>(Measurement.Serving(2.5), next)
        assertEquals(125.0, food.nutritionFor(next)?.energy?.value)
        assertEquals<Measurement?>(Measurement.Serving(3.5), food.withOneMoreServing(next))
    }

    @Test
    fun addsServingInTheOriginalUnit() {
        val drink = food.copy(isLiquid = true)
        assertEquals<Measurement?>(Measurement.Gram(65.0), food.withOneMoreServing(Measurement.Gram(40.0)))
        assertEquals<Measurement?>(Measurement.Milliliter(65.0), drink.withOneMoreServing(Measurement.Milliliter(40.0)))
        assertEquals<Measurement?>(Measurement.Package(0.75), food.withOneMoreServing(Measurement.Package(0.5)))
        val ounces = food.withOneMoreServing(Measurement.Ounce(2.0)) as Measurement.Ounce
        val fluid = drink.withOneMoreServing(Measurement.FluidOunce(2.0)) as Measurement.FluidOunce
        assertEquals(25.0, ounces.metric - Measurement.Ounce(2.0).metric, 1e-9)
        assertEquals(25.0, fluid.metric - Measurement.FluidOunce(2.0).metric, 1e-9)
    }

    @Test
    fun referenceServingUsesCapturedBasisEvenWithoutWeight() {
        val captured = food.copy(factBasis = ProductFactBasis.REFERENCE_SERVING, servingWeight = null)
        assertEquals<Measurement?>(Measurement.Serving(2.0), captured.withOneMoreServing(Measurement.Serving(1.0)))
        assertNull(captured.withOneMoreServing(Measurement.Gram(25.0)))
        val measured = captured.copy(referencePortion = PortionDescription(metricAmount = 30.0, metricUnit = MetricUnit.GRAM))
        assertEquals<Measurement?>(Measurement.Gram(55.0), measured.withOneMoreServing(Measurement.Gram(25.0)))
    }

    @Test
    fun recipeYieldSupportsPackageFractionsWithoutMetricWeight() {
        val recipe = RecipeSnapshot(
            name = "Recipe", servings = 4, ingredients = emptyList(), isLiquid = false, note = null,
            calculationVersion = 2, reportedNutrition = ReportedNutrition(facts, ReportedBasis.WHOLE_ITEM),
        )
        val next = requireNotNull(recipe.withOneMoreServing(Measurement.Package(0.5)))
        assertEquals<Measurement>(Measurement.Package(0.75), next)
        assertEquals(150.0, recipe.nutritionFor(next)?.energy?.value)
        assertNull(recipe.copy(servings = null).withOneMoreServing(Measurement.Package(0.5)))
    }

    @Test
    fun rejectsMissingBasisInvalidAmountsAndUnsupportedUnits() {
        assertNull(food.copy(servingWeight = null).withOneMoreServing(Measurement.Gram(50.0)))
        assertNull(food.copy(totalWeight = null).withOneMoreServing(Measurement.Package(1.0)))
        assertNull(food.withOneMoreServing(Measurement.Milliliter(10.0)))
        for (value in listOf(0.0, -0.5, Double.NaN, Double.POSITIVE_INFINITY, Double.MAX_VALUE)) {
            assertNull(food.withOneMoreServing(Measurement.Serving(value)))
        }
    }
}
