package com.maksimowiczm.foodyou.fooddiary.infrastructure.repository

import com.maksimowiczm.foodyou.fooddiary.domain.entity.diaryNutrition
import androidx.room.RoomDatabase
import androidx.room.deferredTransaction
import androidx.room.useReaderConnection
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.domain.measurement.from
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryCalendarRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.MeasurementDao
import kotlinx.coroutines.flow.mapLatest
import kotlinx.datetime.LocalDate

internal class RoomDiaryCalendarRepository(
    private val database: RoomDatabase,
    private val dao: MeasurementDao,
) : DiaryCalendarRepository {
    private val snapshots = RoomNutritionalItemDiaryEntryRepository(database, dao)

    override fun observeLoggedDays(first: LocalDate, last: LocalDate) =
        database.invalidationTracker.createFlow(
            "Measurement", "ManualDiaryEntry", "DiaryProduct", "DiaryRecipe",
            "DiaryRecipeIngredient", "DiaryReportedRecipeComponent",
        ).mapLatest {
            database.useReaderConnection { reader ->
                reader.deferredTransaction { totals(first.toEpochDays(), last.toEpochDays()) }
            }
        }

    // Read a single consistent viewport without keeping an observer per ingredient alive.
    private suspend fun totals(first: Long, last: Long): Map<LocalDate, Double> {
        val days = dao.calendarManualTotals(first, last).associateTo(mutableMapOf()) {
            LocalDate.fromEpochDays(it.day) to it.kcal
        }
        for (entry in dao.calendarEntries(first, last)) {
            val date = LocalDate.fromEpochDays(entry.epochDay)
            val food = snapshots.readSnapshot(entry.productId, entry.recipeId)
            val amount = Measurement.from(entry.measurement, entry.quantity)
            val kcal = food?.diaryNutrition(amount)?.energy?.value ?: 0.0
            days[date] = (days[date] ?: 0.0) + kcal
        }
        return days
    }
}
