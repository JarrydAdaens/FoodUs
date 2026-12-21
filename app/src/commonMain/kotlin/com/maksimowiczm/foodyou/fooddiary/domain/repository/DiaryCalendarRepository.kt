package com.maksimowiczm.foodyou.fooddiary.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

internal fun interface DiaryCalendarRepository {
    /** Unrounded kcal for dates with at least one food or manual entry, including both range endpoints. */
    fun observeLoggedDays(first: LocalDate, last: LocalDate): Flow<Map<LocalDate, Double>>
}
