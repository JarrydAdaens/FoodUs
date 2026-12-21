package com.maksimowiczm.foodyou.app.ui.home.goals

import androidx.compose.runtime.*

@Immutable
internal data class DaySummaryModel(
    val date: kotlinx.datetime.LocalDate,
    val band: com.maksimowiczm.foodyou.goals.domain.entity.EnergyBand,
    val energy: Int,
    val energyGoal: Int,
    val proteins: Int,
    val proteinsGoal: Int,
    val carbohydrates: Int,
    val carbohydratesGoal: Int,
    val fats: Int,
    val fatsGoal: Int,
)
