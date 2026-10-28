package com.maksimowiczm.foodyou.app.ui.settings.ocr

import com.maksimowiczm.foodyou.common.infrastructure.koin.userPreferencesRepository
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel

internal fun Module.ocrSettingsModule() {
    viewModel { OcrSettingsViewModel(repository = userPreferencesRepository(), validator = get(), tester = get()) }
}
