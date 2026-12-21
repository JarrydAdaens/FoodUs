package com.maksimowiczm.foodyou.fooddiary.domain.repository

import kotlinx.datetime.LocalTime

internal interface DiarySlotEdits {
    suspend fun update(id: Long, name: String, from: LocalTime, to: LocalTime): Boolean
    suspend fun reorder(ids: List<Long>): Boolean
}
