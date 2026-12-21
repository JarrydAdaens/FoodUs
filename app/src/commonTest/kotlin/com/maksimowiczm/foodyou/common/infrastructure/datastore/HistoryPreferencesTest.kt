package com.maksimowiczm.foodyou.common.infrastructure.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.maksimowiczm.foodyou.common.domain.edit.EditAvailability
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.system.SystemDetails
import com.maksimowiczm.foodyou.settings.infrastructure.TranslationRepositoryImpl
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class HistoryPreferencesTest {
    private val storage = object : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }
    private val session = EditSession()
    private val store = HistoryPreferences(storage, session)
    private val layout = intPreferencesKey("settings:weekLayout")
    private val option = booleanPreferencesKey("theme:amoled")
    private val excluded = stringPreferencesKey("ai:api_key")

    @Test fun languageAndTranslationWarningAreOneEdit() = runBlocking {
        val system = object : SystemDetails {
            override val languageTag = MutableStateFlow("en-US")
            override var applicationLanguageTags = ""
            override fun setLanguage(tag: String) { applicationLanguageTags = tag }
            override fun setSystemLanguage() { applicationLanguageTags = "" }
        }
        val translation = TranslationRepositoryImpl(system, store, session)
        val warning = booleanPreferencesKey("settings:showTranslationWarning")
        storage.edit { it[warning] = false }
        val selected = translation.observe().first().first()
        translation.setTranslation(selected)
        assertEquals(selected.languageTag, system.applicationLanguageTags)
        assertTrue(storage.data.value[warning] == true)
        assertTrue(session.undo())
        assertEquals("", system.applicationLanguageTags)
        assertTrue(storage.data.value[warning] == false)
        assertEquals(EditAvailability(false, true), session.availability.first())
        assertTrue(session.redo())
        assertEquals(selected.languageTag, system.applicationLanguageTags)
    }

    @Test fun launchBookkeepingCannotInvalidateRedo() = runBlocking {
        store.edit { it[layout] = 2 }
        assertTrue(session.undo())
        store.edit { it[intPreferencesKey("launches_count")] = 1; it[option] = false }
        assertEquals(EditAvailability(false, true), session.availability.first())
    }

    @Test fun oneStepPreservesUnlistedFieldsAndHandlesRemoval() = runBlocking {
        store.edit { it[excluded] = "synthetic" }
        assertEquals(EditAvailability(false, false), session.availability.first())
        store.edit { it[layout] = 1; it[option] = true; it[excluded] = "changed" }
        assertTrue(session.undo())
        assertNull(storage.data.value[layout])
        assertNull(storage.data.value[option])
        assertEquals("changed", storage.data.value[excluded])
        store.edit { it.remove(excluded) }
        assertTrue(session.redo())
        assertEquals(1, storage.data.value[layout])
        assertTrue(storage.data.value[option] == true)
        assertNull(storage.data.value[excluded])
        store.edit { it.remove(layout) }
        assertTrue(session.undo())
        assertEquals(1, storage.data.value[layout])
    }

    @Test fun staleUpdateFailsAtomicallyAndCanRetry() = runBlocking {
        store.edit { it[layout] = 1; it[option] = true }
        storage.edit { it[option] = false }
        assertFalse(session.undo())
        assertEquals(1, storage.data.value[layout])
        storage.edit { it[option] = true }
        assertTrue(session.undo())
        store.edit { it[layout] = 0 }
        assertEquals(EditAvailability(true, false), session.availability.first())
    }
}
