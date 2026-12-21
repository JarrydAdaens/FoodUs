package com.maksimowiczm.foodyou.mcp

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.infrastructure.room.RoomEditHistory
import com.maksimowiczm.foodyou.common.infrastructure.datastore.HistoryPreferences
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotRepository
import com.maksimowiczm.foodyou.goals.domain.repository.GoalsRepository
import com.maksimowiczm.foodyou.goals.infrastructure.DataStoreGoalsRepository
import com.maksimowiczm.foodyou.profile.domain.Profile
import com.maksimowiczm.foodyou.profile.domain.ProfileRepository
import com.maksimowiczm.foodyou.profile.domain.RenameProfileUseCase
import com.maksimowiczm.foodyou.profile.infrastructure.RoomProfileRepository
import com.maksimowiczm.foodyou.settings.domain.entity.Settings
import com.maksimowiczm.foodyou.settings.infrastructure.DataStoreSettingsRepository
import com.maksimowiczm.foodyou.notification.domain.*
import com.maksimowiczm.foodyou.notification.infrastructure.RoomAppNotificationRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class McpSettingsTest {
    @Test fun isolatedPreferencesGoalsSlotsAndProfile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName.endsWith(".mcptest"))
        runBlocking {
            val db = Room.inMemoryDatabaseBuilder(context, FoodYouDatabase::class.java).build()
            val file = File(context.cacheDir, "mcp-${UUID.randomUUID()}.preferences_pb")
            val job = SupervisorJob()
            val session = EditSession()
            db.history = RoomEditHistory(db, session)
            val raw = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + job)) {
                file.absolutePath.toPath()
            }
            val store = HistoryPreferences(raw, session)
            val notifications = RoomAppNotificationRepository(db.notificationDao)
            val profiles = RoomProfileRepository(db.profileDao)
            val slots = RoomDiarySlotRepository(db.diarySlotDao)
            val settings = DataStoreSettingsRepository(store)
            var imports = 0
            val app = koinApplication {
                modules(module {
                    single { db }
                    single<AppNotificationRepository> { notifications }
                    single {
                        com.maksimowiczm.foodyou.importexport.swissfoodcompositiondatabase.domain.ImportSwissFoodCompositionDatabaseUseCase {
                            imports++
                            kotlinx.coroutines.flow.flowOf(0, 1)
                        }
                    }
                    single<ProfileRepository> { profiles }
                    single { RenameProfileUseCase(profiles, GlobalContext.get().get<DateProvider>()) }
                    single<DiarySlotRepository> { slots }
                    single<GoalsRepository> { DataStoreGoalsRepository(store) }
                    single<UserPreferencesRepository<Settings>>(named(Settings::class.qualifiedName!!)) { settings }
                })
            }
            val tools = McpTools(app.koin)
            try {
                val protocol = McpProtocol(tools.settingsTools() + tools.additionalTools())
                suspend fun call(name: String, input: String = "{}"): JsonObject {
                    val response = protocol.handle("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$input}}""")
                    val result = Json.parseToJsonElement(requireNotNull(response)).jsonObject.getValue("result")
                    return result.jsonObject.getValue("structuredContent").jsonObject
                }
                withTimeout(30000) {
                    val swiss = """{"operationId":"swiss","language":"ENGLISH"}"""
                    repeat(2) { assertEquals(JsonPrimitive(2), call("providers_import", swiss)["rows"]) }
                    assertEquals(1, imports)
                    settings.update { copy(secureScreen = true) }
                    assertFalse("secureScreen" in call("settings_get"))
                    assertTrue("error" in call("settings_update", """{"secureScreen":false}"""))
                    val display = """{"energyFormat":"Kilojoules","graphStyle":"Pie"}"""
                    assertEquals(call("settings_update", display), call("settings_update", display))
                    assertEquals("Kilojoules", call("settings_get").text("energyFormat"))
                    assertTrue(settings.observe().first().secureScreen)

                    val before = call("goals_get")
                    assertTrue("error" in call("goals_update", """{"monday":{"energy":-1}}"""))
                    assertEquals(before, call("goals_get"))
                    val patch = """{"monday":{"energy":2100,"dietaryFiber":33}}"""
                    assertEquals(call("goals_update", patch), call("goals_update", patch))
                    val after = call("goals_get")
                    assertEquals(2100.0, after.getValue("monday").jsonObject.number("energy"), 0.0)
                    assertEquals(before["tuesday"], after["tuesday"])
                    assertTrue(session.undo())
                    assertEquals(before, call("goals_get"))
                    assertTrue(session.undo())
                    assertTrue(settings.observe().first().secureScreen)
                    assertTrue(session.redo())
                    assertEquals("Kilojoules", call("settings_get").text("energyFormat"))
                    assertTrue(session.redo())
                    assertEquals(after, call("goals_get"))

                    val create = """{"operationId":"create","name":"Synthetic","from":"08:00","to":"09:00"}"""
                    val slot = call("slots_create", create).id()
                    assertEquals(slot, call("slots_create", create).id())
                    assertEquals(1, slots.observeDiarySlots().first().size)
                    call("slots_update", """{"operationId":"edit","id":$slot,"name":"Updated","from":"10:00","to":"11:00"}""")
                    assertEquals("Updated", slots.observeDiarySlots().first().single().name)
                    assertTrue("error" in call("slots_reorder", """{"operationId":"bad","items":[]}"""))
                    call("slots_delete", """{"operationId":"delete","id":$slot}""")
                    assertTrue(slots.observeDiarySlots().first().isEmpty())

                    repeat(2) {
                        notifications.insert(AppNotification(0, "entry_failed_to_add", 50L + it, false, listOf("Synthetic")))
                    }
                    val items = call("notifications_list").getValue("items").jsonArray
                    assertEquals(2, items.size)
                    val first = items.first().jsonObject
                    assertEquals("Synthetic", first.getValue("arguments").jsonArray.single().jsonPrimitive.content)
                    call("notifications_dismiss", """{"operationId":"one","id":${first.id()}}""")
                    assertEquals(1, notifications.observe(false).first().size)
                    call("notifications_dismiss_all", """{"operationId":"all"}""")
                    assertTrue(notifications.observe(false).first().isEmpty())
                    assertTrue(session.undo())
                    assertEquals(1, notifications.observe(false).first().size)
                    assertTrue(session.undo())
                    assertEquals(2, notifications.observe(false).first().size)
                    assertTrue(session.undo())
                    assertEquals("Updated", slots.observeDiarySlots().first().single().name)
                    repeat(3) { assertTrue(session.redo()) }
                    assertTrue(slots.observeDiarySlots().first().isEmpty())
                    assertEquals(2, notifications.observe(true).first().size)

                    profiles.insert(Profile("synthetic", "Initial", 1L, 1L))
                    assertEquals(setOf("username"), call("profile_get").keys)
                    call("profile_rename", """{"operationId":"rename","username":"Updated"}""")
                    assertEquals("Updated", call("profile_get").text("username"))
                    assertEquals("synthetic", profiles.get()?.id)
                }
            } finally {
                tools.tasks.close()
                app.close()
                job.cancelAndJoin()
                db.close()
                file.delete()
            }
        }
    }
}
