package com.maksimowiczm.foodyou.app.navigation

import android.accessibilityservice.AccessibilityServiceInfo
import androidx.navigation.NavHostController
import androidx.test.core.app.launchActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.BuildConfig
import com.maksimowiczm.foodyou.app.infrastructure.android.MainActivity
import com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.ScanTestDriver
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.settings.domain.entity.Settings
import foodyou.app.generated.resources.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext
import org.koin.core.qualifier.named

class SettingsFlowTest {
    @Test
    fun returningUserCanLaunchDiaryOpenSettingsAndReturn() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val pkg = instrumentation.targetContext.packageName
        assumeTrue(pkg.endsWith(".mcptest") || pkg.endsWith(".minitest"))
        val preferences: UserPreferencesRepository<Settings> =
            GlobalContext.get().get(named(Settings::class.qualifiedName!!))
        val original = runBlocking { preferences.observe().first() }
        val automation = instrumentation.uiAutomation
        val originalFlags = automation.serviceInfo.flags
        try {
            automation.serviceInfo = automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            runBlocking {
                preferences.update {
                    copy(
                        onboardingFinished = true,
                        hidePreviewDialog = true,
                        showTranslationWarning = false,
                        lastRememberedVersion = BuildConfig.FORK_VERSION_NAME,
                        uiNameBarEnabled = false,
                    )
                }
            }
            launchActivity<MainActivity>().use { scenario ->
                var decor: android.view.View? = null
                scenario.onActivity { decor = it.window.decorView }
                val driver = ScanTestDriver(instrumentation, { decor }, { pkg }, { null })
                val settings = driver.label(Res.string.action_go_to_settings)
                driver.clickText(settings)
                driver.findText(driver.label(Res.string.headline_settings))
                driver.clickText(driver.label(Res.string.action_go_back))
                driver.findText(settings)
            }
        } finally {
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
            runBlocking { preferences.update { original } }
        }
    }

    @Test
    fun shellCanCheckSettingsBeforeNavHostInstallsGraph() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var settingsOpen = true
        instrumentation.runOnMainSync {
            settingsOpen = NavHostController(instrumentation.targetContext).isInSettingsFlow()
        }
        assertFalse(settingsOpen)
    }
}
