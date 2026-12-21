package com.maksimowiczm.foodyou.app.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationConstants
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

/**
 * Matches the shared-axis page motion in
 * [com.maksimowiczm.foodyou.app.navigation.forwardBackwardComposable], which takes its duration
 * from this same Compose default, so the bar and the page settle together.
 */
internal const val BAR_TRANSITION_MILLIS = AnimationConstants.DefaultDurationMillis

/**
 * Shows or hides the shell's bottom bar by animating its height.
 *
 * Shell visibility follows the navigation back stack, which flips at the very start of a
 * transition while the outgoing page is still drawn. Adding or removing the bar outright resized
 * the host Scaffold's content padding in a single frame, so the viewport below shrank underneath
 * a page that was still animating and the exit read as a shrink and a pop. Animating the height
 * makes the Scaffold report a padding that changes over the same span as the page motion, which
 * keeps the outgoing viewport stable.
 *
 * Expanding and shrinking is deliberate: the bar claims newly reserved space instead of drawing
 * over the page it is replacing. Callers pass the bar itself as [content].
 */
@Composable
internal fun ShellBottomBarMotion(visible: Boolean, content: @Composable () -> Unit) {
    val spec = tween<IntSize>(BAR_TRANSITION_MILLIS, easing = FastOutSlowInEasing)
    val fadeSpec = tween<Float>(BAR_TRANSITION_MILLIS, easing = FastOutSlowInEasing)
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(animationSpec = spec) + fadeIn(animationSpec = fadeSpec),
        exit = shrinkVertically(animationSpec = spec) + fadeOut(animationSpec = fadeSpec),
        modifier = Modifier.uiName(
            "ShellBottomBarMotion.AnimatedVisibility.1",
            "androidx.compose.animation.AnimatedVisibility",
            uiInspectionSource,
            "ShellBottomBarMotion",
        ),
    ) {
        content()
    }
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.shell",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/shell/ShellBottomBarMotion.kt",
)
