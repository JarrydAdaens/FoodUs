package com.maksimowiczm.foodyou.app.infrastructure.room

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import com.osmerion.android.database.sqlite.OsmerionSQLiteOpenHelperFactory
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Force the pre-API 34 engine even when the test phone would normally use platform SQLite. */
class LegacyAndroidSQLiteTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val name = "sqlite-upgrade-${UUID.randomUUID()}.db"

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation, context.getDatabasePath(name), AndroidSQLiteDriver(), FoodYouDatabase::class
    )

    @Test
    fun bundledEngineMigratesAndReopensAnExistingDiary() {
        try {
            helper.createDatabase(43).use {
                it.execSQL("INSERT INTO Meal(id,name,fromHour,fromMinute,toHour,toMinute,rank) VALUES(1,'Lunch',12,0,14,0,0)")
            }
            repeat(2) { pass ->
                val db = Room.databaseBuilder(context, FoodYouDatabase::class.java, name)
                    .openHelperFactory(OsmerionSQLiteOpenHelperFactory())
                    .build()
                try {
                    val sql = db.openHelper.writableDatabase
                    assertEquals(FoodYouDatabase.VERSION, sql.version)
                    sql.query("SELECT sqlite_version(), name FROM Meal WHERE id = 1").use {
                        assertTrue(it.moveToFirst())
                        assertEquals("3.55.0", it.getString(0))
                        assertEquals(if (pass == 0) "Lunch" else "Updated", it.getString(1))
                    }
                    if (pass == 0) {
                        sql.execSQL("UPDATE Meal SET name = 'Updated' WHERE id = 1")
                        // Exercise the native tokenizer and options required by ProductFts.
                        sql.execSQL("CREATE VIRTUAL TABLE SearchProbe USING fts4(name, tokenize=unicode61 'remove_diacritics=2')")
                        sql.execSQL("INSERT INTO SearchProbe(name) VALUES('Café')")
                    }
                    sql.query("SELECT name FROM SearchProbe WHERE SearchProbe MATCH 'cafe'").use {
                        assertTrue(it.moveToFirst())
                        assertEquals("Café", it.getString(0))
                    }
                    sql.query("PRAGMA integrity_check").use {
                        assertTrue(it.moveToFirst())
                        assertEquals("ok", it.getString(0))
                    }
                } finally {
                    db.close()
                }
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
