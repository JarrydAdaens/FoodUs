package com.maksimowiczm.foodyou.fooddiary.domain.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

internal fun interface DiaryCalendarRepository {
    /** Dates with at least one food or manual entry, including both range endpoints. */
    fun observeLoggedDays(first: LocalDate, last: LocalDate): Flow<Set<LocalDate>>
}
