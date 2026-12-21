package com.maksimowiczm.foodyou.app.ui.theme

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.core.app.launchActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.android.DeveloperActivity
import com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.ScanTestDriver
import com.maksimowiczm.foodyou.theme.ThemeOption
import foodyou.app.generated.resources.*
import org.junit.Test

class ThemePickerTest {
    @Test fun switchModesWithCustomPalette() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        val info = automation.serviceInfo
        val initialFlags = info.flags
        val option = mutableStateOf(ThemeOption.System)
        var decor: View? = null
        val driver = ScanTestDriver(instrumentation, { decor }, { instrumentation.targetContext.packageName }, { null })
        try {
            automation.serviceInfo = info.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            launchActivity<DeveloperActivity>().use { scenario ->
                scenario.onActivity { activity ->
                    decor = activity.window.decorView
                    activity.setContent {
                        val dark = option.value == ThemeOption.Dark
                        val palette = rememberThemes().first()
                        MaterialTheme(colorScheme = palette.rememberColorScheme(dark)) {
                            Column(Modifier.safeDrawingPadding()) {
                                ThemePicker(option.value, { option.value = it })
                                PalettePicker(dark, palette, {})
                            }
                        }
                    }
                }
                instrumentation.waitForIdleSync()
                for ((label, mode) in listOf(
                    Res.string.headline_dark to ThemeOption.Dark,
                    Res.string.headline_light to ThemeOption.Light,
                    Res.string.headline_system to ThemeOption.System,
                )) {
                    driver.clickText(driver.label(label))
                    driver.await("selected theme mode") { option.value == mode }
                }
            }
        } finally {
            automation.serviceInfo = info.apply { flags = initialFlags }
        }
    }
}
