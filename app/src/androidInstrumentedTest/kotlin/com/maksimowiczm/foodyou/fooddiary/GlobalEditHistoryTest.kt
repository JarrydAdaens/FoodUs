package com.maksimowiczm.foodyou.fooddiary

import androidx.room.Room
import androidx.test.core.app.launchActivity
import com.maksimowiczm.foodyou.app.infrastructure.android.MainActivity
import com.maksimowiczm.foodyou.common.domain.edit.EditDraft
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.ManualDiaryEntryRepository
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import org.koin.core.context.GlobalContext
import androidx.room.TransactionScope
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.common.domain.edit.EditAvailability
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.infrastructure.room.RoomEditHistory
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotRepository
import com.maksimowiczm.foodyou.mcp.McpLedger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryBulkAction
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryEndpoint
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiaryBulkRepository
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GlobalEditHistoryTest {
    private val session = EditSession()

    private fun fixture(test: suspend FoodYouDatabase.() -> Unit) = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, FoodYouDatabase::class.java).build()
        try {
            db.history = RoomEditHistory(db, session)
            db.test()
        } finally {
            db.close()
        }
    }

    private suspend fun TransactionScope<*>.execute(sql: String) {
        usePrepared(sql) { it.step() }
    }

    private fun FoodYouDatabase.count(table: String) =
        openHelper.readableDatabase.query("SELECT count(*) FROM $table").use {
            check(it.moveToFirst())
            it.getInt(0)
        }

    private val slot = "INSERT INTO Meal(id,name,fromHour,fromMinute,toHour,toMinute,rank) VALUES(1,'A',1,0,2,0,3)"
    private val manual = "INSERT INTO ManualDiaryEntry(mealId,dateEpochDay,name,createdEpochSeconds,updatedEpochSeconds,isPlaceholder) VALUES(1,1,'Test',1,1,0)"

    @Test fun finishDropsHistoryButKeepsSavedRows() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        org.junit.Assume.assumeTrue(context.packageName == "io.github.jarrydadaens.foodus.mcptest")
        val app = GlobalContext.get()
        val live = app.get<EditSession>()
        val slots = app.get<DiarySlotRepository>()
        val entries = app.get<ManualDiaryEntryRepository>()
        val synthetic = "Test-" + java.util.UUID.randomUUID()
        suspend fun findSlot() = slots.observeDiarySlots().first().singleOrNull { it.name == synthetic }
        try {
            launchActivity<MainActivity>().use {
                live.close()
                slots.insertDiarySlotWithLastRank(synthetic, LocalTime(0,0), LocalTime(0,0))
                val id = requireNotNull(findSlot()).id
                val entry = entries.insert("Synthetic", id, LocalDate(2026,1,2), NutritionFacts(),
                    LocalDateTime(2026,1,2,1,0), isPlaceholder = true)
                assertTrue(live.undo())
                assertNull(entries.observe(entry).first())
                assertTrue(live.undo())
                assertNull(findSlot())
                assertTrue(live.redo())
                assertTrue(live.redo())
                assertNotNull(entries.observe(entry).first())
            }
            assertEquals(EditAvailability(false, false), live.availability.first())
            launchActivity<MainActivity>().use {
                assertNotNull(findSlot())
                assertEquals(EditAvailability(false, false), live.availability.first())
            }
        } finally {
            findSlot()?.let { slots.deleteDiarySlot(it.id) }
            live.close()
        }
    }

    @Test fun backingIngredientFollowsRecipeAndCancellationPreservesRedo() = fixture {
        val draft = EditDraft()
        val ingredient = "INSERT INTO Product(name,sourceType,isLiquid) VALUES('Backing',0,0)"
        withContext(draft.prepare) { edit { execute(ingredient) } }
        assertEquals(EditAvailability(false, false), session.availability.first())
        withContext(draft.save) { edit { execute("INSERT INTO Recipe(name,isLiquid) VALUES('Recipe',0)") } }
        assertTrue(session.undo())
        assertEquals(0, count("Product"))
        assertEquals(0, count("Recipe"))
        val canceled = EditDraft()
        withContext(canceled.prepare) { edit { execute(ingredient) } }
        withContext(canceled.discard) { edit { execute("DELETE FROM Product") } }
        assertTrue(session.redo())
        assertEquals(1, count("Product"))
        assertEquals(1, count("Recipe"))
    }

    @Test fun firstProviderInstallReturnsToAbsentWithoutReplayingDiagnostics() = fixture {
        edit {
            execute("INSERT INTO ProviderMetadata(sourceType, installedVersion) VALUES(1,'first')")
        }
        val sql = openHelper.writableDatabase
        sql.execSQL("UPDATE ProviderMetadata SET lastSuccessfulCheckEpochSeconds=8,lastError='synthetic'")
        assertTrue(session.undo())
        assertEquals(0, count("ProviderMetadata"))
        assertTrue(session.redo())
        sql.query("SELECT installedVersion,lastSuccessfulCheckEpochSeconds,lastError FROM ProviderMetadata").use {
            assertTrue(it.moveToFirst())
            assertEquals("first", it.getString(0))
            assertTrue(it.isNull(1) && it.isNull(2))
        }
    }

    @Test fun failedWriterLeavesRedoAndNoPartialData() = fixture {
        edit { execute(slot) }
        assertTrue(session.undo())
        val failure = runCatching {
            edit<Unit> {
                execute(slot)
                execute(manual)
                error("synthetic abort")
            }
        }
        assertTrue(failure.isFailure)
        assertEquals(0, count("ManualDiaryEntry"))
        assertEquals(0, count("Meal"))
        assertTrue(session.redo())
        assertEquals(1, count("Meal"))
        assertEquals(0, count("ManualDiaryEntry"))
    }

    @Test fun laterProviderChecksCannotBlockUndoOrChangeInstalledState() = fixture {
        val sql = openHelper.writableDatabase
        sql.execSQL("INSERT INTO ProviderMetadata(sourceType, installedVersion) VALUES(1,'first')")
        edit {
            execute("INSERT OR REPLACE INTO ProviderMetadata(sourceType, installedVersion) VALUES(1,'second')")
            execute("INSERT INTO Product(name,sourceType,isLiquid) VALUES('Imported',1,0)")
        }
        sql.execSQL("UPDATE ProviderMetadata SET lastSuccessfulCheckEpochSeconds=5,lastError='synthetic'")
        assertTrue(session.undo())
        assertEquals(0, count("Product"))
        sql.query("SELECT installedVersion,lastSuccessfulCheckEpochSeconds,lastError FROM ProviderMetadata").use {
            assertTrue(it.moveToFirst())
            assertEquals("first", it.getString(0))
            assertEquals(5L, it.getLong(1))
            assertEquals("synthetic", it.getString(2))
        }
        assertTrue(session.redo())
        sql.execSQL("UPDATE ProviderMetadata SET checksum='changed'")
        assertFalse(session.undo())
        assertEquals(1, count("Product"))
    }

    @Test fun bulkChangesAreSingleActions() = fixture {
        val dao = manualDiaryEntryDao
        val bulk = RoomDiaryBulkRepository(this, measurementDao, dao, diarySlotDao)
        edit { execute(slot); execute(manual); execute(manual) }
        val source = DiaryEndpoint(LocalDate.fromEpochDays(1), 1)
        val destination = DiaryEndpoint(LocalDate.fromEpochDays(2), 1)
        val original = dao.entries(1, 1)
        for (action in DiaryBulkAction.entries) {
            val preview = bulk.prepare(source)
            bulk.execute(action, preview, if (action == DiaryBulkAction.Delete) null else destination)
            val changed = dao.entries(1, 1) to dao.entries(1, 2)
            assertTrue(session.undo())
            assertEquals(original, dao.entries(1, 1))
            assertTrue(dao.entries(1, 2).isEmpty())
            assertTrue(session.redo())
            assertEquals(changed, dao.entries(1, 1) to dao.entries(1, 2))
            assertTrue(session.undo())
        }
    }

    @Test fun suggestionsFollowLogAndSearchLeavesRedoAlone() = fixture {
        edit { execute(slot); execute("INSERT INTO Product(name,sourceType,isLiquid) VALUES('A',0,0)") }
        edit {
            execute(manual)
            execute("INSERT INTO MeasurementSuggestion(productId,type,value,epochSeconds) VALUES(1,1,1.25,1)")
        }
        assertTrue(session.undo())
        assertEquals(0, count("MeasurementSuggestion"))
        assertTrue(session.undo())
        withCacheTransaction {
            openHelper.writableDatabase.execSQL("INSERT INTO Product(name,sourceType,isLiquid) VALUES('Cache',0,0)")
        }
        assertEquals(EditAvailability(false, true), session.availability.first())
        assertTrue(session.redo())
        assertTrue(session.redo())
        assertEquals(1, count("MeasurementSuggestion"))
        assertEquals(2, count("Product"))
    }

    @Test fun compoundDiaryAndCascade() = fixture {
        edit {
            execute(slot)
            edit { execute(manual) }
            execute("INSERT INTO Measurement(mealId,epochDay,measurement,quantity,createdAt,updatedAt) VALUES(1,1,1,1.25,1,1)")
        }
        assertTrue(session.undo())
        assertEquals(0, count("Meal"))
        assertEquals(EditAvailability(false, true), session.availability.first())
        assertTrue(session.redo())
        val slots = RoomDiarySlotRepository(diarySlotDao, this)
        slots.deleteDiarySlot(1)
        assertEquals(0, count("ManualDiaryEntry"))
        assertTrue(session.undo())
        assertEquals(1, count("ManualDiaryEntry"))
        assertEquals(1, count("Measurement"))
        assertTrue(session.redo())
        assertEquals(0, count("Measurement"))
        assertTrue(session.undo())
        slots.insertDiarySlotWithLastRank("B", LocalTime(2,0), LocalTime(3,0))
        assertEquals(EditAvailability(true, false), session.availability.first())
        assertTrue(session.undo())
        assertEquals(1, count("Meal"))
    }

    @Test fun rejectsStaleCascadeAndRetries() = fixture {
        edit { execute(slot) }
        openHelper.writableDatabase.execSQL(manual)
        assertFalse(session.undo())
        assertEquals(1, count("ManualDiaryEntry"))
        assertEquals(1, count("Meal"))
        openHelper.writableDatabase.execSQL("DELETE FROM ManualDiaryEntry")
        assertTrue(session.undo())
        assertEquals(0, count("Meal"))
        assertTrue(session.redo())
        edit { execute("UPDATE Meal SET name='B'"); execute("UPDATE Meal SET name='A'") }
        assertTrue(session.undo())
        assertEquals(0, count("Meal"))
    }

    @Test fun replayReceiptDoesNotRepeatOrResurrectAnUndoneWrite() = fixture {
        val ledger = McpLedger(this)
        suspend fun deliver() = ledger.execute("test", buildJsonObject { put("operationId", "test-operation") }) {
            edit {
                execute("INSERT INTO Product(name,sourceType,isLiquid) VALUES('Test',0,0)")
                execute("INSERT INTO Recipe(name,isLiquid) VALUES('Test',0)")
                execute("INSERT INTO MealTemplate(name,createdEpochSeconds) VALUES('Test',1)")
                execute("INSERT INTO MealTemplateItem(templateId,name,position) VALUES(1,'Test',0)")
            }
            buildJsonObject { put("ok", true) }
        }
        val first = deliver()
        assertEquals(first, deliver())
        assertTrue(session.undo())
        assertEquals(first, deliver())
        for (table in listOf("Product", "Recipe", "MealTemplate", "MealTemplateItem")) assertEquals(0, count(table))
        assertEquals(EditAvailability(false, true), session.availability.first())
        assertTrue(session.redo())
        for (table in listOf("Product", "Recipe", "MealTemplate", "MealTemplateItem")) assertEquals(1, count(table))
    }
}
