package com.maksimowiczm.foodyou.ai.infrastructure

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.maksimowiczm.foodyou.ai.domain.OcrProvider
import com.maksimowiczm.foodyou.ai.domain.OcrSettings
import com.maksimowiczm.foodyou.common.infrastructure.datastore.AbstractDataStoreUserPreferencesRepository
import com.maksimowiczm.foodyou.common.infrastructure.datastore.set

/** Same on-device DataStore protection as AI settings; this is not an encryption claim. */
internal class DataStoreOcrSettingsRepository(dataStore: DataStore<Preferences>) :
    AbstractDataStoreUserPreferencesRepository<OcrSettings>(dataStore) {
    override fun Preferences.toUserPreferences(): OcrSettings {
        val storedProvider = this[OcrPreferencesKeys.Provider]
        return OcrSettings(
            enabled = this[OcrPreferencesKeys.Enabled] ?: false,
            provider = if (storedProvider == null) OcrProvider.OCR_SPACE
                else OcrProvider.entries.firstOrNull { it.name == storedProvider },
            endpoint = this[OcrPreferencesKeys.Endpoint],
            apiKey = this[OcrPreferencesKeys.ApiKey],
        )
    }

    override fun MutablePreferences.applyUserPreferences(updated: OcrSettings) {
        this[OcrPreferencesKeys.Enabled] = updated.enabled
        this[OcrPreferencesKeys.Provider] = updated.provider?.name ?: "unsupported"
        this[OcrPreferencesKeys.Endpoint] = updated.endpoint?.trim()?.takeIf { it.isNotEmpty() }
        this[OcrPreferencesKeys.ApiKey] = updated.apiKey?.trim()?.takeIf { it.isNotEmpty() }
    }
}

private object OcrPreferencesKeys {
    val Enabled = booleanPreferencesKey("ocr:enabled")
    val Provider = stringPreferencesKey("ocr:provider")
    val Endpoint = stringPreferencesKey("ocr:endpoint")
    val ApiKey = stringPreferencesKey("ocr:api_key")
}
