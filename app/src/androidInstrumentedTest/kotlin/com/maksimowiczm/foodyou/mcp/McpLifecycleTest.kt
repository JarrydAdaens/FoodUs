package com.maksimowiczm.foodyou.mcp

import android.app.NotificationManager
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.launchActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.common.compose.utility.ClipboardManager
import com.maksimowiczm.foodyou.common.compose.utility.ClipboardManagerProvider
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Requires the isolated build on a private Wi-Fi network. Never modify an existing diary app. */
class McpLifecycleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val server get() = context.mcpController

    @Before fun isolatedOnly() {
        assumeTrue(context.packageName == "io.github.jarrydadaens.foodus.mcptest")
        check(!server.state.value.enabled)
    }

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

    private fun await(status: String) = runBlocking {
        withTimeout(15000) { server.state.first { it.status == status } }
    }

    private fun withServer(background: Boolean, port: Int, check: (androidx.test.core.app.ActivityScenario<McpActivity>) -> Unit) {
        val previous = server.port to server.background
        launchSettings().use { scenario ->
            try {
                scenario.onActivity {
                    server.configure(port, background)
                    server.start()
                }
                check(scenario)
            } finally {
                instrumentation.runOnMainSync { server.stop() }
                runBlocking {
                    withTimeout(15000) {
                        server.state.first { !it.enabled && it.status != "Stopping" }
                    }
                }
                instrumentation.runOnMainSync { server.configure(previous.first, previous.second) }
            }
        }
    }

    private fun assertClosed(endpoint: URI) {
        Socket().use { socket ->
            try {
                socket.connect(InetSocketAddress(endpoint.host, endpoint.port), 1000)
                fail("Listener still accepts connections")
            } catch (_: java.net.ConnectException) {
                // The former listener no longer owns this port.
            }
        }
    }

    /** Opt-in Windows integration window. Start from the UI and stop from either control. */
    @Test fun codexWindow() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("codexWindow") == "true")
        launchSettings().use {
            try {
                runBlocking {
                    withTimeout(120000) { server.state.first { it.endpoint != null } }
                    withTimeout(300000) { server.state.first { it.status == "Off" } }
                }
            } finally {
                instrumentation.runOnMainSync { server.stop() }
            }
        }
    }

    @Test fun notificationOpensMcpSettings() {
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assumeTrue(manager.areNotificationsEnabled())
        withServer(true, ServerSocket(0).use { it.localPort }) {
            await("Running")
            val pending = manager.activeNotifications.first { it.notification.channelId == MCP_CHANNEL }
                .notification.contentIntent
            assertEquals(context.packageName, pending.creatorPackage)
            val monitor = instrumentation.addMonitor(McpActivity::class.java.name, null, false)
            try {
                pending.send()
                val opened = instrumentation.waitForMonitorWithTimeout(monitor, 4000)
                assertTrue(opened is McpActivity)
            } finally {
                instrumentation.removeMonitor(monitor)
            }
        }
    }

    @Test fun currentEndpointAndCodexCommand() {
        val port = ServerSocket(0).use { it.localPort }
        withServer(false, port) { scenario ->
            val url = requireNotNull(await("Running").endpoint)
            assertTrue(url.endsWith(":$port/mcp"))
            var decor: android.view.View? = null
            val copied = java.util.concurrent.atomic.AtomicReference<String>()
            val receiver = object : ClipboardManager {
                override fun copy(label: String, text: String) { copied.set(text) }
                override fun paste(): String? = copied.get()
            }
            scenario.onActivity { activity ->
                decor = activity.window.decorView
                activity.setContent {
                    ClipboardManagerProvider(receiver) { activity.McpScreen() }
                }
            }
            val driver = com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.ScanTestDriver(
                instrumentation, { decor }, { context.packageName }, { null }
            )
            val automation = instrumentation.uiAutomation
            val originalFlags = automation.serviceInfo.flags
            try {
                automation.serviceInfo = automation.serviceInfo.apply {
                    flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                }
                driver.findText(url)
                for ((label, expected) in listOf("Copy endpoint" to url, "Copy Codex command" to "codex mcp add foodus --url $url")) {
                    driver.clickText(label)
                    driver.await("Copied current MCP value") {
                        copied.get() == expected
                    }
                }
            } finally {
                automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
            }
        }
    }

    @Test fun inspectionWindow() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("inspect") == "true")
        val settings: com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository<com.maksimowiczm.foodyou.settings.domain.entity.Settings> =
            org.koin.core.context.GlobalContext.get().get(org.koin.core.qualifier.named(com.maksimowiczm.foodyou.settings.domain.entity.Settings::class.qualifiedName!!))
        val previous = runBlocking { settings.observe().first().uiNameBarEnabled }
        try {
            runBlocking { settings.update { copy(uiNameBarEnabled = true) } }
            launchSettings().use { scenario ->
                val automation = instrumentation.uiAutomation
                val info = automation.serviceInfo
                info.flags = info.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                automation.serviceInfo = info
                var decor: android.view.View? = null
                scenario.onActivity { decor = it.window.decorView }
                val driver = com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.ScanTestDriver(
                    instrumentation, { decor }, { context.packageName }, { null }
                )
                runBlocking {
                    delay(1000)
                    driver.findText("Experimental server. Use at your own risk.")
                    driver.findText(
                        "No sign-in, client permission checks or encryption. Anyone who can reach the server " +
                            "can read, change or delete your diary and library, change settings and download " +
                            "full backups and database copies. Others on the network may see the data. " +
                            "Use only test data on a trusted private network. Stop the server when done."
                    )
                    assertFalse(server.state.value.enabled)
                    val node = driver.findText("Start MCP Server")
                    val bounds = android.graphics.Rect().also(node::getBoundsInScreen)
                    val start = android.os.SystemClock.uptimeMillis()
                    fun touch(action: Int) {
                        val event = android.view.MotionEvent.obtain(start, android.os.SystemClock.uptimeMillis(), action,
                            bounds.exactCenterX(), bounds.exactCenterY(), 0)
                        event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                        automation.injectInputEvent(event, true)
                        event.recycle()
                    }
                    touch(android.view.MotionEvent.ACTION_DOWN)
                    delay(3400)
                    touch(android.view.MotionEvent.ACTION_UP)
                    withTimeout(5000) {
                        while (true) {
                            automation.clearCache()
                            val window = automation.windows.firstOrNull { it.root?.packageName == context.packageName }
                            fun selected(n: android.view.accessibility.AccessibilityNodeInfo): Boolean =
                                n.text?.toString()?.startsWith("mcp.toggle") == true ||
                                    (0 until n.childCount).any { n.getChild(it)?.let(::selected) == true }
                            if (window?.root?.let(::selected) == true) break
                            delay(200)
                        }
                    }
                    assertFalse(server.state.value.enabled)
                }
            }
        } finally {
            runBlocking { settings.update { copy(uiNameBarEnabled = previous) } }
        }
    }

    @Test fun foregroundPausesResumesAndStopsTwice() {
        withServer(false, ServerSocket(0).use { it.localPort }) { scenario ->
            val endpoint = URI(requireNotNull(await("Running").endpoint))
            assertEquals(server.port, endpoint.port)
            scenario.moveToState(Lifecycle.State.CREATED)
            assertNull(await("Paused").endpoint)
            runBlocking {
                withTimeout(5000) {
                    while (runCatching { assertClosed(endpoint) }.isFailure) delay(100)
                }
            }
            scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals(endpoint.toString(), await("Running").endpoint)
            scenario.onActivity {
                server.stop()
                server.stop()
            }
            assertFalse(await("Off").enabled)
            assertClosed(endpoint)
        }
    }

    @Test fun conflictCleansUp() {
        ServerSocket(0).use { occupied ->
            withServer(false, occupied.localPort) {
                val failed = await("Stopped")
                assertNotNull(failed.error)
                assertNull(failed.endpoint)
                assertFalse(failed.enabled)
            }
        }
    }

    @Test fun backgroundStopsFromSettingsWhenNotificationsDenied() {
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assumeTrue(!manager.areNotificationsEnabled())
        withServer(true, ServerSocket(0).use { it.localPort }) { scenario ->
            val endpoint = URI(requireNotNull(await("Running").endpoint))
            scenario.onActivity { server.stop() }
            assertNull(await("Off").endpoint)
            assertClosed(endpoint)
        }
    }

    @Test fun backgroundSurvivesMinimizeAndNotificationStopsIt() {
        val manager = requireNotNull(context.getSystemService(NotificationManager::class.java))
        assumeTrue(manager.areNotificationsEnabled())
        withServer(true, ServerSocket(0).use { it.localPort }) { scenario ->
            val endpoint = URI(requireNotNull(await("Running").endpoint))
            scenario.moveToState(Lifecycle.State.CREATED)
            val notification = runBlocking {
                withTimeout(8000) {
                    var item = manager.activeNotifications.firstOrNull { it.notification.channelId == MCP_CHANNEL }
                    while (item == null) {
                        delay(100)
                        item = manager.activeNotifications.firstOrNull { it.notification.channelId == MCP_CHANNEL }
                    }
                    item.notification
                }
            }
            Socket().use { it.connect(InetSocketAddress(endpoint.host, endpoint.port), 2000) }
            notification.actions.single().actionIntent.send()
            assertNull(await("Off").endpoint)
            assertClosed(endpoint)
            scenario.moveToState(Lifecycle.State.RESUMED)
            runBlocking {
                withTimeout(5000) {
                    while (manager.activeNotifications.any { it.notification.channelId == MCP_CHANNEL }) delay(100)
                }
            }
        }
    }
}
