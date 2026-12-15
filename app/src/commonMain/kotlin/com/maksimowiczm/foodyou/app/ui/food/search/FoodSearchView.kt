package com.maksimowiczm.foodyou.app.ui.food.search


import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceScope

import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NorthWest
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun FoodSearchView(
    appState: FoodSearchAppState,
    uiState: FoodSearchUiState,
    onFill: (String) -> Unit,
    onSearch: (String?) -> Unit,
    onSource: (FoodSearchSource) -> Unit,
    inputField: @Composable () -> Unit,
) {
    UiSourceScope(uiInspectionSource.element("FoodSearchView.ExpandedFullScreenSearchBar.1", "androidx.compose.material3.ExpandedFullScreenSearchBar", "FoodSearchView")) { ExpandedFullScreenSearchBar(state = appState.searchBarState, inputField = inputField, modifier = Modifier.uiName("FoodSearchView.ExpandedFullScreenSearchBar.1.root", "androidx.compose.material3.ExpandedFullScreenSearchBar", uiInspectionSource, "FoodSearchView")) {
        LazyColumn (modifier = Modifier.uiName("FoodSearchView.LazyColumn.1", "androidx.compose.foundation.lazy.LazyColumn", uiInspectionSource, "FoodSearchView")) {
            items(uiState.recentSearches.take(3)) {
                FoodSearchItem(
                    search = it,
                    onFill = { onFill(it) },
                    modifier = (Modifier.clickable { onSearch(it) }).uiName("FoodSearchView.FoodSearchItem.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchItem", uiInspectionSource, "FoodSearchView"),
                )
            }

            item {
                if (uiState.recentSearches.isNotEmpty()) {
                    HorizontalDivider( modifier = Modifier.uiName("FoodSearchView.HorizontalDivider.1", "androidx.compose.material3.HorizontalDivider", uiInspectionSource, "FoodSearchView"))
                }

                Column(
                    modifier = (Modifier.padding(vertical = 8.dp)).uiName("FoodSearchView.Column.1", "androidx.compose.foundation.layout.Column", uiInspectionSource, "FoodSearchView"),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.headline_filters),
                        modifier = (Modifier.padding(horizontal = 16.dp)).uiName("FoodSearchView.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "FoodSearchView"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FoodSearchFilters(
                        uiState = uiState,
                        onSource = onSource,
                        modifier = Modifier.uiName("FoodSearchView.Filters", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchFilters", uiInspectionSource, "FoodSearchView"),
                    )
                }

                HorizontalDivider( modifier = Modifier.uiName("FoodSearchView.HorizontalDivider.2", "androidx.compose.material3.HorizontalDivider", uiInspectionSource, "FoodSearchView"))
            }

            items(uiState.recentSearches.drop(3)) {
                FoodSearchItem(
                    search = it,
                    onFill = { onFill(it) },
                    modifier = (Modifier.clickable { onSearch(it) }).uiName("FoodSearchView.FoodSearchItem.2", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchItem", uiInspectionSource, "FoodSearchView"),
                )
            }
        }
    } }
}

@Composable
private fun FoodSearchItem(search: String, onFill: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        modifier = (modifier).uiName("FoodSearchItem.ListItem.1", "androidx.compose.material3.ListItem", uiInspectionSource, "FoodSearchItem"),
        headlineContent = { Text(search, modifier = Modifier.uiName("FoodSearchItem.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "FoodSearchItem")) },
        leadingContent = { Icon(imageVector = Icons.Outlined.History, contentDescription = null, modifier = Modifier.uiName("FoodSearchItem.Icon.1", "androidx.compose.material3.Icon", uiInspectionSource, "FoodSearchItem")) },
        trailingContent = {
            IconButton(onFill, modifier = Modifier.uiName("FoodSearchItem.IconButton.1", "androidx.compose.material3.IconButton", uiInspectionSource, "FoodSearchItem")) {
                Icon(
                    imageVector = Icons.Outlined.NorthWest,
                    contentDescription = stringResource(Res.string.action_insert_suggested_search), modifier = Modifier.uiName("FoodSearchItem.Icon.2", "androidx.compose.material3.Icon", uiInspectionSource, "FoodSearchItem")
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.food.search",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/search/FoodSearchView.kt",
)
