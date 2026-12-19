package com.maksimowiczm.foodyou.mcp

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.test.core.app.launchActivity
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.ScanTestDriver
import com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.UpdateQuickAddScreen
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import foodyou.app.generated.resources.*
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

/** Production editor and JSON-RPC adapter share only the isolated app's Room database. */
@SdkSuppress(minSdkVersion = 30)
class McpUiParityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    // Only the synthetic test activity may be shown on the dedicated locked test phone.
    // This never dismisses the keyguard or changes the installed app manifest.
    private fun launchSettings(): androidx.test.core.app.ActivityScenario<McpActivity> {
        if (InstrumentationRegistry.getArguments().getString("syntheticDisplay") != "true") {
            return launchActivity<McpActivity>()
        }
        check(context.packageName.endsWith(".mcptest"))
        val app = context.applicationContext as android.app.Application
        val callback = object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {
                if (activity is McpActivity) {
                    activity.setShowWhenLocked(true)
                    activity.setTurnScreenOn(true)
                }
            }
            override fun onActivityStarted(activity: android.app.Activity) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivityStopped(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        }
        app.registerActivityLifecycleCallbacks(callback)
        return try {
            launchActivity<McpActivity>()
        } finally {
            app.unregisterActivityLifecycleCallbacks(callback)
        }
    }

    @Test fun manualEntryAppearsInEditorAndUiSaveAppearsInMcp() {
        assumeTrue(context.packageName == "io.github.jarrydadaens.foodus.mcptest")
        check(!context.mcpController.state.value.enabled)
        val koin = GlobalContext.get()
        val tools = McpTools(koin)
        val protocol = McpProtocol(tools.diaryTools())
        fun call(name: String, args: String): JsonObject = runBlocking {
            val reply = protocol.handle("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$args}}""")
            val data = Json.parseToJsonElement(requireNotNull(reply)).jsonObject.getValue("result")
                .jsonObject.getValue("structuredContent").jsonObject
            check("error" !in data) { "$name failed" }
            data
        }
        val automation = instrumentation.uiAutomation
        val original = automation.serviceInfo
        val flagsBefore = original.flags
        var decor: View? = null
        val driver = ScanTestDriver(instrumentation, { decor }, { context.packageName }, { null })
        val saved = CountDownLatch(1)
        val initial = "Synthetic MCP entry"
        val edited = "Synthetic UI edit"
        try {
            automation.serviceInfo = automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            val slot = runBlocking { koin.get<DiarySlotRepository>().observeDiarySlots().first().first().id }
            val created = call("diary_add", """{"operationId":"${UUID.randomUUID()}","name":"$initial","slotId":$slot,"date":"2038-06-18","nutrition":{"energy":275}}""")
            val id = created.id()
            try {
                launchSettings().use { scenario ->
                    scenario.onActivity { activity ->
                        decor = activity.window.decorView
                        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                        activity.setContent {
                            MaterialTheme {
                                UpdateQuickAddScreen(onBack = {}, onSave = { saved.countDown() }, id = id)
                            }
                        }
                    }
                    instrumentation.waitForIdleSync()
                    driver.awaitField(Res.string.product_name, initial)
                    driver.awaitField(Res.string.unit_energy, "275")
                    driver.setField(Res.string.product_name, edited)
                    runBlocking {
                        val peer = async(Dispatchers.IO) {
                            val other = call("diary_add", """{"operationId":"${UUID.randomUUID()}","name":"Concurrent","slotId":$slot,"date":"2038-06-18","nutrition":{"energy":10}}""").id()
                            try {
                                repeat(12) { index ->
                                    call("diary_update", """{"operationId":"${UUID.randomUUID()}","id":$other,"kind":"manual","nutrition":{"energy":${index + 11}}}""")
                                    delay(20)
                                }
                                assertEquals(22.0, call("diary_get", """{"kind":"manual","id":$other}""").getValue("nutrition").jsonObject.number("energy"), 0.001)
                            } finally {
                                call("diary_delete", """{"operationId":"${UUID.randomUUID()}","kind":"manual","id":$other}""")
                            }
                        }
                        driver.clickText(driver.label(Res.string.action_save))
                        assertTrue("Quick Add save event", saved.await(10, TimeUnit.SECONDS))
                        peer.await()
                    }
                    val updated = call("diary_get", """{"kind":"manual","id":$id}""")
                    assertEquals(edited, updated.text("name"))
                    assertEquals(275.0, updated.getValue("nutrition").jsonObject.number("energy"), 0.001)
                    assertEquals(slot, updated.id("slotId"))
                    assertEquals("2038-06-18", updated.text("date"))
                }
            } finally {
                call("diary_delete", """{"operationId":"${UUID.randomUUID()}","kind":"manual","id":$id}""")
            }
        } finally {
            decor = null
            automation.serviceInfo = original.apply { flags = flagsBefore }
            tools.tasks.close()
        }
    }
}
