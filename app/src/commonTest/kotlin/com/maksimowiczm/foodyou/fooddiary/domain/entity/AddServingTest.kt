package com.maksimowiczm.foodyou.fooddiary.domain.entity

import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import kotlinx.datetime.LocalDateTime
import kotlin.test.assertFalse
import kotlin.test.assertTrue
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

    private val time = LocalDateTime(2026, 12, 16, 12, 0)
    private val manual = ManualDiaryEntry(
        ManualDiaryEntryId(5), 3, time.date, "Lunch", facts, time, time,
    )

    @Test
    fun manualTotalsIncreaseByOneOriginalPortionEachTime() {
        val original = manual.copy(weightGrams = 50.0, capturedPortion = Measurement.Gram(50.0))
        val twice = requireNotNull(original.withOneMoreServing())
        val three = requireNotNull(twice.withOneMoreServing())
        assertEquals(3.0, three.servingCount)
        assertEquals(600.0, three.nutritionFacts.energy.value)
        assertNull(three.nutritionFacts.proteins.value)
        assertEquals(150.0, three.weightGrams)
        assertEquals<Measurement?>(Measurement.Gram(150.0), three.capturedPortion)
        assertEquals(original.id, three.id)
    }

    @Test
    fun fractionalAndCapturedCountsScaleOnce() {
        val original = manual.copy(capturedPortion = Measurement.Serving(0.5))
        for (entry in listOf(original, original.copy(servingCount = 0.5))) {
            val next = requireNotNull(entry.withOneMoreServing())
            assertEquals(1.5, next.servingCount)
            assertEquals<Measurement?>(Measurement.Serving(1.5), next.capturedPortion)
            assertEquals(600.0, next.nutritionFacts.energy.value)
        }
        val counted = manual.copy(servingCount = 2.0)
        assertEquals(300.0, counted.withOneMoreServing()?.nutritionFacts?.energy?.value)
    }

    @Test
    fun placeholderKeepsZeroNutritionAndInvalidTotalsAreRejected() {
        val marker = manual.copy(isPlaceholder = true, nutritionFacts = facts * 0.0)
        assertEquals(marker.copy(servingCount = 2.0), marker.withOneMoreServing())
        assertNull(manual.copy(servingCount = 0.0).withOneMoreServing())
        assertNull(manual.copy(weightGrams = Double.MAX_VALUE).withOneMoreServing())
        assertNull(manual.copy(nutritionFacts = NutritionFacts(energy = NutrientValue.Complete(Double.MAX_VALUE))).withOneMoreServing())
    }

    @Test
    fun repeatOnlyValidPortionsWithoutServingDefinitions() {
        val unmeasured = food.copy(servingWeight = null)
        assertTrue(unmeasured.canRepeatPortion(Measurement.Gram(25.0)))
        assertFalse(food.canRepeatPortion(Measurement.Gram(25.0)))
        assertFalse(unmeasured.canRepeatPortion(Measurement.Milliliter(25.0)))
        assertFalse(unmeasured.canRepeatPortion(Measurement.Gram(Double.NaN)))
        val recipe = RecipeSnapshot("Recipe", null, emptyList(), false, null,
            calculationVersion = 2, reportedNutrition = ReportedNutrition(facts, ReportedBasis.WHOLE_ITEM))
        assertTrue(recipe.canRepeatPortion(Measurement.Package(0.5)))
    }
}
