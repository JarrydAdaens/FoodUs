package com.maksimowiczm.foodyou.fooddiary

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.result.isSuccess
import com.maksimowiczm.foodyou.food.ProductTestClock
import com.maksimowiczm.foodyou.fooddiary.domain.entity.*
import com.maksimowiczm.foodyou.fooddiary.domain.repository.*
import com.maksimowiczm.foodyou.fooddiary.domain.usecase.*
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.*
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class DiaryIdentityPersistenceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val filename = "identity-${UUID.randomUUID()}.db"
    private val file = context.getDatabasePath(filename)
    @get:Rule val helper = MigrationTestHelper(instrumentation, file, AndroidSQLiteDriver(), FoodYouDatabase::class)
    private fun open(name: String) = Room.databaseBuilder(context, FoodYouDatabase::class.java, name).build()

    @Test fun upgradeAndRecoverWithoutGuessingLinks() = runBlocking<Unit> {
        helper.createDatabase(43).use {
            it.execSQL("INSERT INTO Meal(id,name,fromHour,fromMinute,toHour,toMinute,rank) VALUES(1,'Slot',0,0,23,59,0)")
            it.execSQL("INSERT INTO ManualDiaryEntry(id,mealId,dateEpochDay,name,createdEpochSeconds,updatedEpochSeconds,isPlaceholder,energy,servingCount) VALUES(1,1,0,'Same',1,2,0,120.25,2)")
            it.execSQL("INSERT INTO MealTemplate(id,name,createdEpochSeconds) VALUES(1,'Saved',123)")
            it.execSQL("INSERT INTO MealTemplateItem(id,templateId,name,position,energy) VALUES(1,1,'Same',0,120.25)")
            it.execSQL("INSERT INTO LibraryImportIdentity VALUES('test','RECIPE','original','synthetic',17)")
            it.execSQL("""INSERT INTO MealTemplateItem(id,templateId,name,position,metadata)
                VALUES(2,1,'Same',1,'{"reference":{"kind":"RECIPE","namespace":"test","externalId":"original"}}')""")
            it.execSQL("""INSERT INTO MealTemplateItem(id,templateId,name,position,metadata)
                VALUES(3,1,'Same',2,'{"reference":{"kind":"RECIPE","namespace":"test","externalId":"original","localId":99}}')""")
            it.execSQL("INSERT INTO DiaryProduct(id,name,isLiquid,sourceType,energy) VALUES(1,'Same',0,0,120.25)")
            it.execSQL("INSERT INTO Measurement(id,mealId,epochDay,productId,measurement,quantity,createdAt,updatedAt) VALUES(1,1,0,1,0,100,1,2)")
        }
        val backup = "backup-$filename"
        file.copyTo(context.getDatabasePath(backup))
        try {
            helper.runMigrationsAndValidate(44, emptyList()).close()
            for (name in listOf(filename, backup)) {
                val db = open(name)
                try {
                    val manual = RoomManualDiaryEntryRepository(db.manualDiaryEntryDao).observe(ManualDiaryEntryId(1)).first()!!
                    val measured = RoomNutritionalItemDiaryEntryRepository(db, db.measurementDao)
                        .observe(NutritionalItemDiaryEntryId(1)).first()!!
                    val items = RoomMealRepository(db, db.mealDao).getMeal(MealId(1))!!.items
                    assertEquals("recipe:17", items[1].identityKey)
                    assertEquals("item:3", items[2].identityKey)
                    val item = items.first()
                    assertEquals(3, setOf(manual.identityKey, measured.identityKey, item.identityKey).filterNotNull().size)
                    assertNull(manual.savedMealId)
                    assertNull(manual.eaten)
                    assertNull(measured.eaten)
                    assertEquals(2.0, manual.servingCount)
                    assertEquals(120.25, manual.nutritionFacts.energy.value)
                    assertEquals(120.25, measured.nutritionFacts.energy.value)
                    assertEquals(120.25, item.nutritionFacts.energy.value)
                    val entries = RoomNutritionalItemDiaryEntryRepository(db, db.measurementDao)
                    assertTrue(entries.addServing(measured.id))
                    val repeated = entries.observeAll(measured.diarySlotId, measured.date).first()
                    assertEquals(2, repeated.size)
                    assertTrue(repeated.all { it.identityKey == measured.identityKey && it.eaten == null })
                    assertTrue(repeated.all { it.nutritionFacts.energy.value == 120.25 })
                } finally { db.close() }
            }
        } finally {
            context.deleteDatabase(backup)
            context.deleteDatabase(filename)
        }
    }

    @Test fun separateRepeatedLoadsAndPreserveSourceAcrossEditMoveCopyAndRestart() = runBlocking<Unit> {
        helper.createDatabase(44).use {
            it.execSQL("INSERT INTO Meal(id,name,fromHour,fromMinute,toHour,toMinute,rank) VALUES(1,'Slot',0,0,23,59,0)")
        }
        val from = LocalDate(2024, 1, 1)
        val planned = LocalDate(2031, 1, 1)
        val moved = LocalDate(2025, 1, 1)
        val db = open(filename)
        val expected: List<ManualDiaryEntry>
        try {
            val manual = RoomManualDiaryEntryRepository(db.manualDiaryEntryDao)
            val entries = RoomNutritionalItemDiaryEntryRepository(db, db.measurementDao)
            val meals = RoomMealRepository(db, db.mealDao)
            val facts = NutritionFacts(energy = NutrientValue.Complete(100.0))
            val product = ProductSnapshot("Same", facts, 100.0, null, false, ProductSource(ProductSource.Type.User), null, foodKey = "product:1")
            val recipe = RecipeSnapshot("Same", 1, listOf(RecipeIngredientSnapshot(product, Measurement.Gram(100.0))), false, null, foodKey = "recipe:1")
            val now = ProductTestClock.now()
            val quick = manual.insert("Same", 1, from, facts, now)
            val id = entries.insert(Measurement.Gram(50.0), 1, from, product, now)
            entries.insert(Measurement.Serving(1.0), 1, from, recipe, now)
            entries.update(entries.observe(id).first()!!.copy(measurement = Measurement.Gram(75.0)))
            assertTrue(SaveMealUseCase(entries, manual, meals, db).save("Saved", 1, from).isSuccess())
            val saved = meals.observeAll().first().single()
            val keys = setOf("product:1", "recipe:1", "manual:${quick.value}")
            assertEquals(keys, saved.items.map { it.identityKey }.toSet())
            val apply = ApplyMealUseCase(meals, manual, RoomDiarySlotRepository(db.diarySlotDao), db, ProductTestClock)
            repeat(2) { assertTrue(apply.apply(saved.id, 1, planned).isSuccess()) }
            val rows = manual.observeAll(1, planned).first()
            assertTrue(rows.all { it.eaten == false && it.savedMealId == saved.id })
            val groups = rows.groupBy { it.mealAddress }
            assertEquals(2, groups.size)
            groups.values.forEach { group ->
                assertEquals(keys, group.map { it.identityKey }.toSet())
                assertEquals(75.0, group.single { it.identityKey == "product:1" }.nutritionFacts.energy.value)
            }
            manual.update(rows.first().copy(name = "Edited"))
            val bulk = RoomDiaryBulkRepository(db, db.measurementDao, db.manualDiaryEntryDao, db.diarySlotDao)
            val endpoint = DiaryEndpoint(planned, 1)
            bulk.execute(DiaryBulkAction.Move, bulk.prepare(endpoint), DiaryEndpoint(moved, 1))
            expected = manual.observeAll(1, moved).first().sortedBy { it.id.value }
            assertEquals(rows.map { it.mealOccurrence }.toSet(), expected.map { it.mealOccurrence }.toSet())
            assertTrue(expected.all { it.eaten == false })
            assertEquals("Edited", expected.single { it.id == rows.first().id }.name)
            bulk.execute(DiaryBulkAction.Copy, bulk.prepare(DiaryEndpoint(moved, 1)), endpoint)
            val copies = manual.observeAll(1, planned).first()
            assertEquals(2, copies.groupBy { it.mealAddress }.size)
            assertTrue(copies.none { it.mealAddress in groups })
            assertEquals(keys, copies.map { it.identityKey }.toSet())
            meals.delete(saved.id)
            assertEquals(true, manual.observe(quick).first()!!.eaten)
        } finally { db.close() }
        val reopened = open(filename)
        try {
            val rows = RoomManualDiaryEntryRepository(reopened.manualDiaryEntryDao).observeAll(1, moved).first()
            assertEquals(expected, rows.sortedBy { it.id.value })
        } finally { reopened.close(); context.deleteDatabase(filename) }
    }
}
