package com.maksimowiczm.foodyou.ai.infrastructure

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.ai.domain.OcrSettings
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Test

/** Private synthetic DataStore file; the application settings and diary are never opened. */
class OcrSettingsPersistenceTest {
    @Test fun defaultsPersistenceReopenAndClearPreserveUnrelatedPreferences() = runBlocking {
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,
            "ocr-synthetic-" + UUID.randomUUID() + ".preferences_pb")
        val firstJob = SupervisorJob()
        val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + firstJob),
            produceFile = { file.absolutePath.toPath() })
        val unrelated = stringPreferencesKey("synthetic:unrelated")
        try {
            store.edit { it[unrelated] = "preserved" }
            val repository = DataStoreOcrSettingsRepository(store)
            assertEquals(OcrSettings(), repository.observe().first())
            repository.update { OcrSettings(enabled = true, apiKey = "synthetic-ocr-key", endpoint = "https://synthetic.example/ocr") }
        } finally { firstJob.cancelAndJoin() }
        val reopenedJob = SupervisorJob()
        val reopenedStore = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + reopenedJob),
            produceFile = { file.absolutePath.toPath() })
        try {
            val repository = DataStoreOcrSettingsRepository(reopenedStore)
            assertEquals(OcrSettings(enabled = true, apiKey = "synthetic-ocr-key", endpoint = "https://synthetic.example/ocr"), repository.observe().first())
            repository.update { copy(enabled = false, apiKey = "", endpoint = "") }
            assertEquals(OcrSettings(), repository.observe().first())
            assertEquals("preserved", reopenedStore.data.first()[unrelated])
            assertNull(reopenedStore.data.first()[stringPreferencesKey("ocr:api_key")])
        } finally { reopenedJob.cancelAndJoin(); file.delete() }
    }
}
