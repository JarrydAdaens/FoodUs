package com.maksimowiczm.foodyou.fooddiary.domain.repository

import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.fooddiary.domain.entity.NutritionalItemSnapshot
import com.maksimowiczm.foodyou.fooddiary.domain.entity.NutritionalItemDiaryEntry
import com.maksimowiczm.foodyou.fooddiary.domain.entity.NutritionalItemDiaryEntryId
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

interface NutritionalItemDiaryEntryRepository {
    fun observe(id: NutritionalItemDiaryEntryId): Flow<NutritionalItemDiaryEntry?>

    fun observeAll(diarySlotId: Long, date: LocalDate): Flow<List<NutritionalItemDiaryEntry>>

    suspend fun insert(
        measurement: Measurement,
        diarySlotId: Long,
        date: LocalDate,
        food: NutritionalItemSnapshot,
        createdAt: LocalDateTime,
        eaten: Boolean? = date <= createdAt.date,
    ): NutritionalItemDiaryEntryId

    suspend fun update(entry: NutritionalItemDiaryEntry)

    /** Increment the stored portion atomically, returning false if missing or unsupported. */
    suspend fun addServing(id: NutritionalItemDiaryEntryId): Boolean

    suspend fun delete(id: NutritionalItemDiaryEntryId)
}
