package com.maksimowiczm.foodyou.goals.domain.entity

internal enum class EnergyBand { Below, OnTarget, Over, High, NoGoal }

internal fun energyBand(kcal: Double, goal: Double): EnergyBand {
    if (!goal.isFinite() || goal <= 0 || !kcal.isFinite()) return EnergyBand.NoGoal
    val ratio = kcal / goal
    return when {
        ratio < 0.75 -> EnergyBand.Below
        ratio <= 1.0 -> EnergyBand.OnTarget
        ratio <= 1.1 -> EnergyBand.Over
        else -> EnergyBand.High
    }
}
