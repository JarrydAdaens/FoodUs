package com.maksimowiczm.foodyou.app.ui.food.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FoodSearchFilters(
    uiState: FoodSearchUiState,
    onSource: (FoodSearchSource) -> Unit,
    modifier: Modifier = Modifier,
    loading: Set<FoodSearchSource> = emptySet(),
    errors: Set<FoodSearchSource> = emptySet(),
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .uiName("FoodSearchFilters.Bounds", "androidx.compose.foundation.layout.BoxWithConstraints", uiInspectionSource, "FoodSearchFilters"),
    ) {
        val cellWidth = 56.dp + 54.dp * LocalDensity.current.fontScale
        val maxColumns = if (uiState.sources.size == 4) 2 else 3
        val columns = (maxWidth / cellWidth).toInt().coerceIn(1, maxColumns)
        Column(modifier = Modifier.fillMaxWidth().uiName("FoodSearchFilters.Grid", "androidx.compose.foundation.layout.Column", uiInspectionSource, "FoodSearchFilters")) {
            uiState.sources.chunked(columns).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth().uiName("FoodSearchFilters.Row", "androidx.compose.foundation.layout.Row", uiInspectionSource, "FoodSearchFilters")) {
                    row.forEach { state ->
                        SourceCheckbox(
                            state = state,
                            loading = state.source in loading,
                            failed = state.source in errors,
                            onToggle = { onSource(state.source) },
                            modifier = Modifier.weight(1f).uiName("FoodSearchFilters.Source", "com.maksimowiczm.foodyou.app.ui.food.search.SourceCheckbox", uiInspectionSource, "FoodSearchFilters"),
                        )
                    }
                    if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
                }
            }
            if (uiState.saveFailed) {
                Text(
                    stringResource(Res.string.search_filter_save_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.uiName("FoodSearchFilters.Error", "androidx.compose.material3.Text", uiInspectionSource, "FoodSearchFilters"),
                )
            }
        }
    }
}

@Composable
private fun SourceCheckbox(
    state: FoodSourceUiState,
    loading: Boolean,
    failed: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
) {
    val label = state.source.fullName()
    Row(
        modifier = modifier.heightIn(min = 48.dp)
            .toggleable(value = state.selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label }
            .uiName("SourceCheckbox.Target", "androidx.compose.foundation.layout.Row", uiInspectionSource, "SourceCheckbox"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Checkbox(
            checked = state.selected,
            onCheckedChange = null,
            modifier = Modifier.uiName("SourceCheckbox.Checkbox", "androidx.compose.material3.Checkbox", uiInspectionSource, "SourceCheckbox"),
        )
        state.source.Icon(Modifier.size(22.dp).clearAndSetSemantics {}
            .uiName("SourceCheckbox.Icon", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchSource.Icon", uiInspectionSource, "SourceCheckbox"))
        Column(modifier = Modifier.weight(1f).uiName("SourceCheckbox.Details", "androidx.compose.foundation.layout.Column", uiInspectionSource, "SourceCheckbox")) {
            Text(
                state.source.shortName(),
                style = MaterialTheme.typography.labelMedium,
                color = if (state.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics {}.uiName("SourceCheckbox.Label", "androidx.compose.material3.Text", uiInspectionSource, "SourceCheckbox"),
            )
            when {
                failed -> Icon(
                    Icons.Outlined.Warning, stringResource(Res.string.error_unknown_error),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp).uiName("SourceCheckbox.Warning", "androidx.compose.material3.Icon", uiInspectionSource, "SourceCheckbox"),
                )
                loading -> CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp).uiName("SourceCheckbox.Loading", "androidx.compose.material3.CircularProgressIndicator", uiInspectionSource, "SourceCheckbox"),
                )
                else -> Text(
                    state.count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.uiName("SourceCheckbox.Count", "androidx.compose.material3.Text", uiInspectionSource, "SourceCheckbox"),
                )
            }
        }
    }
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.food.search",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/search/FoodSearchFilters.kt",
)
