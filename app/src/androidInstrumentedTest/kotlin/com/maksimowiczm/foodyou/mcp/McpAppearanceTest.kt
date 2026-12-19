package com.maksimowiczm.foodyou.mcp

import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.fooddiary.domain.entity.DiarySlotsPreferences
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.DataStoreDiarySlotsPreferencesRepository
import com.maksimowiczm.foodyou.theme.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class McpAppearanceTest {
    @Test fun appearanceRoundTripAndRejectInvalidColors() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName.endsWith(".mcptest"))
        runBlocking {
            val file = File(context.cacheDir, "appearance-${UUID.randomUUID()}.preferences_pb")
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + job)) {
                file.absolutePath.toPath()
            }
            val themes = DataStoreThemeSettingsRepository(store)
            val colors = DataStoreNutrientsColorsRepository(store)
            val cards = DataStoreDiarySlotsPreferencesRepository(store)
            val app = koinApplication {
                modules(module {
                    single<UserPreferencesRepository<ThemeSettings>>(named(ThemeSettings::class.qualifiedName!!)) { themes }
                    single<UserPreferencesRepository<NutrientsColors>>(named(NutrientsColors::class.qualifiedName!!)) { colors }
                    single<UserPreferencesRepository<DiarySlotsPreferences>>(named(DiarySlotsPreferences::class.qualifiedName!!)) { cards }
                })
            }
            val tools = McpTools(app.koin)
            try {
                val protocol = McpProtocol(tools.appearanceTools())
                suspend fun call(name: String, args: String = "{}"): JsonObject {
                    val response = protocol.handle("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$args}}""")
                    return Json.parseToJsonElement(requireNotNull(response)).jsonObject.getValue("result")
                        .jsonObject.getValue("structuredContent").jsonObject
                }
                withTimeout(15000) {
                    val custom = """{"mode":"Custom","seedColor":"#FFAABBCC","option":"Dark","style":"Vibrant","contrast":"Medium","amoled":true}"""
                    val theme = call("theme_update", custom)
                    assertEquals("#FFAABBCC", theme.text("seedColor"))
                    assertEquals(theme, call("theme_update", custom))
                    assertEquals(Theme.Custom(Color(0xFFAABBCC.toInt()).value, ThemeStyle.Vibrant, ThemeContrast.Medium, true),
                        themes.observe().first().theme)
                    assertEquals(ThemeOption.Dark, themes.observe().first().themeOption)
                    val changed = call("nutrient_colors_update", """{"proteins":"#FF123456","fats":"#80998877"}""")
                    assertEquals(Color(0xFF123456.toInt()).value, colors.observe().first().proteins)
                    assertEquals("#80998877", changed.text("fats"))
                    assertTrue("error" in call("nutrient_colors_update", """{"proteins":"default","fats":"xyz"}"""))
                    assertTrue("error" in call("theme_update", """{"mode":"Dynamic","amoled":true}"""))
                    val layout = call("slot_cards_update", """{"layout":"Vertical","useTimeBasedSorting":true,"ignoreAllDayDiarySlots":true}""")
                    assertTrue(cards.observe().first().ignoreAllDayDiarySlots)
                    val result = call("appearance_get")
                    assertEquals(theme, result["theme"])
                    assertEquals(changed, result["colors"])
                    assertEquals(layout, result["cards"])
                    call("nutrient_colors_update", """{"proteins":"default"}""")
                    assertNull(colors.observe().first().proteins)
                    themes.update { copy(theme = Theme.Default) }
                    assertEquals("Default", call("appearance_get").getValue("theme").jsonObject.text("mode"))
                }
            } finally {
                tools.tasks.close()
                app.close()
                job.cancelAndJoin()
                file.delete()
            }
        }
    }
}
