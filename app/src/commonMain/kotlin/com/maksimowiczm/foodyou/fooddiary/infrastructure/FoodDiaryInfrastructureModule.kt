package com.maksimowiczm.foodyou.fooddiary.infrastructure

import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotEdits
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotEdits
import com.maksimowiczm.foodyou.common.infrastructure.koin.userPreferencesRepositoryOf
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.NutritionalItemDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.ManualDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.MealRepository
import com.maksimowiczm.foodyou.fooddiary.domain.service.LocalizedDiarySlotsProvider
import com.maksimowiczm.foodyou.fooddiary.infrastructure.compose.ComposeLocalizedDiarySlotsProvider
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.DataStoreDiarySlotsPreferencesRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomNutritionalItemDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomManualDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomMealRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.FoodDiaryDatabase
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.InitializeDiarySlotsCallback
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryBulkRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiaryBulkRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryCalendarRepository
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

internal fun Module.foodDiaryInfrastructureModule() {
    factoryOf(::ComposeLocalizedDiarySlotsProvider).bind<LocalizedDiarySlotsProvider>()

    userPreferencesRepositoryOf(::DataStoreDiarySlotsPreferencesRepository)
    factoryOf(::RoomNutritionalItemDiaryEntryRepository).bind<NutritionalItemDiaryEntryRepository>()
    factoryOf(::RoomManualDiaryEntryRepository).bind<ManualDiaryEntryRepository>()
    single { EditSession() }
    factoryOf(::RoomDiarySlotEdits).bind<DiarySlotEdits>()
    factoryOf(::RoomDiarySlotRepository).bind<DiarySlotRepository>()
    factoryOf(::RoomDiaryBulkRepository).bind<DiaryBulkRepository>()
    factoryOf(::RoomMealRepository).bind<MealRepository>()

    factoryOf(::InitializeDiarySlotsCallback)

    factory { database.diarySlotDao }
    factory { database.manualDiaryEntryDao }
    factory { database.measurementDao }
    factory {
        val dao = database.measurementDao
        DiaryCalendarRepository { first, last ->
            dao.observeLoggedDays(first.toEpochDays(), last.toEpochDays()).map { days ->
                days.mapTo(mutableSetOf()) { LocalDate.fromEpochDays(it) }
            }
        }
    }
    factory { database.mealDao }
}

private val Scope.database: FoodDiaryDatabase
    get() = get()
