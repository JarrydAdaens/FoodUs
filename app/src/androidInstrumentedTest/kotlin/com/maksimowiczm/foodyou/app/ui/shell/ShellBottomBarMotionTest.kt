package com.maksimowiczm.foodyou.app.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.test.core.app.launchActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.android.DeveloperActivity
import java.util.Collections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FOODUS-016. Hiding the shell's bottom bar must release its height over the transition rather
 * than in a single frame, so a page that is still animating keeps a stable viewport.
 *
 * This measures the content area the shell gives its NavHost, not the final destination, because
 * the defect reproduced while both the outgoing page and the correct destination were right.
 */
class ShellBottomBarMotionTest {

    @Test
    fun hidingTheBarReleasesItsHeightAcrossFramesInsteadOfOneJump() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val visible = mutableStateOf(true)
        val heights = Collections.synchronizedList(mutableListOf<Int>())

        launchActivity<DeveloperActivity>().use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        Scaffold(
                            contentWindowInsets = WindowInsets(0),
                            bottomBar = {
                                ShellBottomBarMotion(visible = visible.value) {
                                    NavigationBar {
                                        NavigationBarItem(
                                            selected = true,
                                            onClick = {},
                                            icon = { Text("Log") },
                                        )
                                    }
                                }
                            },
                        ) { padding ->
                            Box(
                                Modifier.fillMaxSize()
                                    .padding(bottom = padding.calculateBottomPadding())
                                    .onSizeChanged { heights.add(it.height) }
                            )
                        }
                    }
                }
            }

            // Let the bar reach its resting height before measuring the transition.
            instrumentation.waitForIdleSync()
            Thread.sleep(SETTLE_MILLIS)
            val resting = synchronized(heights) { heights.lastOrNull() }
            requireNotNull(resting) { "The content area never reported a size" }
            synchronized(heights) { heights.clear() }

            instrumentation.runOnMainSync { visible.value = false }
            Thread.sleep(BAR_TRANSITION_MILLIS * 3L)
            instrumentation.waitForIdleSync()
        }

        val observed = synchronized(heights) { heights.toList() }.distinct()
        // Toggling the bar outright produces exactly one new height. An animated release reports a
        // run of intermediate heights, so anything at or below two values is the old single jump.
        assertTrue(
            "Expected intermediate content heights while the bar hid, saw $observed",
            observed.size > 2,
        )
        assertEquals(
            "The content area should finish taller, with the bar's height released",
            observed.max(),
            observed.last(),
        )
    }

    private companion object {
        const val SETTLE_MILLIS = 600L
    }
}
