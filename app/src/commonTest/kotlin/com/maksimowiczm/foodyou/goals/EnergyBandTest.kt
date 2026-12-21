package com.maksimowiczm.foodyou.goals

import androidx.compose.ui.graphics.Color
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.common.domain.food.NutrientValue
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.fooddiary.domain.entity.ProductSnapshot
import com.maksimowiczm.foodyou.fooddiary.domain.entity.diaryNutrition
import com.maksimowiczm.foodyou.app.ui.home.goals.colorOn
import com.maksimowiczm.foodyou.goals.domain.entity.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class EnergyBandTest {
    @Test fun historicLiquidInGramsUsesDiaryWeight() {
        val drink = ProductSnapshot(
            "Synthetic drink", NutritionFacts(energy = NutrientValue.Complete(50.0)),
            null, null, true, ProductSource(ProductSource.Type.User), null,
        )
        assertEquals(75.0, drink.diaryNutrition(Measurement.Gram(150.0)).energy.value)
    }

    @Test fun exactAndFractionalThresholds() {
        val samples = listOf(
            1499.99 to EnergyBand.Below, 1500.0 to EnergyBand.OnTarget, 1500.01 to EnergyBand.OnTarget,
            1999.99 to EnergyBand.OnTarget, 2000.0 to EnergyBand.OnTarget, 2000.01 to EnergyBand.Over,
            2199.99 to EnergyBand.Over, 2200.0 to EnergyBand.Over, 2200.01 to EnergyBand.High,
        )
        for ((energy, expected) in samples) assertEquals(expected, energyBand(energy, 2000.0))
        for (goal in listOf(-1.0, 0.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertEquals(EnergyBand.NoGoal, energyBand(100.0, goal))
        }
    }

    @Test fun datedGoalsAndPalette() {
        val week = WeeklyGoals.defaultGoals.copy(useSeparateGoals = true,
            tuesday = DailyGoal.defaultGoals.copy(macronutrientGoal =
                MacronutrientGoal.Distribution(1000.0, 0.2, 0.3, 0.5)))
        assertEquals(EnergyBand.Below, energyBand(900.0, week[LocalDate(2026, 12, 21)].macronutrientGoal.energyKcal))
        assertEquals(EnergyBand.OnTarget, energyBand(900.0, week[LocalDate(2026, 12, 22)].macronutrientGoal.energyKcal))
        for (surface in listOf(Color.White, Color.Black)) {
            assertEquals(Color.Magenta, EnergyBand.NoGoal.colorOn(surface, Color.Magenta))
            assertEquals(5, EnergyBand.entries.map { it.colorOn(surface, Color.Magenta) }.distinct().size)
        }
    }
}
