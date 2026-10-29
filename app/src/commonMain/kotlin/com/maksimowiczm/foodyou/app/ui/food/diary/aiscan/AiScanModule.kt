package com.maksimowiczm.foodyou.app.ui.food.diary.aiscan

import com.maksimowiczm.foodyou.ai.domain.NutritionCapture
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel

fun Module.foodDiaryAiScan() {
    viewModel { AiScanViewModel(get(), get(), get(), get<NutritionCapture>()) }
}
