package com.maksimowiczm.foodyou.goals.domain.entity

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

data class WeeklyGoals(
    val useSeparateGoals: Boolean,
    val monday: DailyGoal,
    val tuesday: DailyGoal,
    val wednesday: DailyGoal,
    val thursday: DailyGoal,
    val friday: DailyGoal,
    val saturday: DailyGoal,
    val sunday: DailyGoal,
) {
    operator fun get(date: LocalDate): DailyGoal = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> monday
        DayOfWeek.TUESDAY -> tuesday
        DayOfWeek.WEDNESDAY -> wednesday
        DayOfWeek.THURSDAY -> thursday
        DayOfWeek.FRIDAY -> friday
        DayOfWeek.SATURDAY -> saturday
        DayOfWeek.SUNDAY -> sunday
    }

    companion object {
        val defaultGoals =
            WeeklyGoals(
                useSeparateGoals = false,
                monday = DailyGoal.defaultGoals,
                tuesday = DailyGoal.defaultGoals,
                wednesday = DailyGoal.defaultGoals,
                thursday = DailyGoal.defaultGoals,
                friday = DailyGoal.defaultGoals,
                saturday = DailyGoal.defaultGoals,
                sunday = DailyGoal.defaultGoals,
            )
    }
}
