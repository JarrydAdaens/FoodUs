package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.config.AppConfig
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal class DefaultNutritionCaptureConfigSource(
    private val ai: UserPreferencesRepository<AiSettings>,
    private val ocr: UserPreferencesRepository<OcrSettings>,
    private val appConfig: AppConfig,
    private val validator: OcrConfigurationValidator,
) : NutritionCaptureConfigSource {
    override val ocrAvailable: Flow<Boolean> = ocr.observe()
        .map { validator.resolve(it)?.enabled == true }.distinctUntilChanged()

    override suspend fun snapshot(): ScanSubmissionConfig {
        val aiSettings = ai.observe().first()
        val ocrSettings = ocr.observe().first()
        return ScanSubmissionConfig(AiRuntimeConfig.resolve(aiSettings, appConfig),
            validator.resolve(ocrSettings), aiSettings.userSystemPrompt)
    }
}
