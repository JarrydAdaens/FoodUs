package com.maksimowiczm.foodyou.app.ui.food.search


import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import com.maksimowiczm.foodyou.app.ui.common.component.FoodListItemSkeleton
import com.maksimowiczm.foodyou.app.ui.common.component.FullScreenCameraBarcodeScanner
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.extension.error
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.domain.entity.RemoteProductException
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearch
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import foodyou.app.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun FoodSearchApp(
    onFoodClick: (NutritionalItemSearch, Measurement) -> Unit,
    onUpdateUsdaApiKey: () -> Unit,
    onUpdateOpenFoodFactsCredentials: () -> Unit,
    modifier: Modifier = Modifier,
    excludedRecipe: NutritionalItemId.Recipe? = null,
    initialQuery: String? = null,
    appState: FoodSearchAppState = rememberFoodSearchAppState(),
) {
    val viewModel: FoodSearchViewModel = koinViewModel { parametersOf(excludedRecipe) }

    FoodSearchApp(
        uiState = viewModel.uiState.collectAsStateWithLifecycle().value,
        onSearch = viewModel::search,
        onSourceChange = viewModel::changeSource,
        onFoodClick = onFoodClick,
        onUpdateUsdaApiKey = onUpdateUsdaApiKey,
        onUpdateOpenFoodFactsCredentials = onUpdateOpenFoodFactsCredentials,
        initialQuery = initialQuery,
        appState = appState,
        modifier = (modifier).uiName("FoodSearchApp.FoodSearchApp.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchApp", uiInspectionSource, "FoodSearchApp"),
    )
}

@Composable
private fun FoodSearchApp(
    uiState: FoodSearchUiState,
    onSearch: (String?) -> Unit,
    onSourceChange: (FoodSearchSource) -> Unit,
    onFoodClick: (NutritionalItemSearch, Measurement) -> Unit,
    onUpdateUsdaApiKey: () -> Unit,
    onUpdateOpenFoodFactsCredentials: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String? = null,
    appState: FoodSearchAppState = rememberFoodSearchAppState(),
) {
    val coroutineScope = rememberCoroutineScope()
    val onSearch: (String?) -> Unit =
        remember(onSearch, appState, coroutineScope) {
            { query ->
                appState.searchTextFieldState.setTextAndPlaceCursorAtEnd(query ?: "")
                onSearch(query)
                coroutineScope.launch {
                    appState.listState.scrollToItem(0)
                    appState.searchBarState.animateToCollapsed()
                }
            }
        }

    // Pre-execute a query handed in by the placeholder AI route (Milestone 2, Story 9) so the user
    // lands on populated results with the search box already filled.
    var initialQueryApplied by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialQuery) {
        if (!initialQueryApplied && !initialQuery.isNullOrBlank()) {
            initialQueryApplied = true
            onSearch(initialQuery)
        }
    }

    val pages = uiState.sources.filter { it.selected }.associate { state ->
        state.source to key(state.source) { state.pages.collectAsLazyPagingItems() }
    }
    val snapshots = pages.mapValues { it.value.itemSnapshotList.items }
    val matches = remember(snapshots) { mergeMatches(snapshots) }
    val loading = pages.filter { (source, items) -> key(source) { items.delayedLoadingState() } }.keys
    val errors = pages.filterValues { it.loadState.hasError }
    val toggleSource: (FoodSearchSource) -> Unit = { source ->
        onSourceChange(source)
        coroutineScope.launch { appState.listState.scrollToItem(0) }
    }
    val shimmer = rememberShimmer(ShimmerBounds.View)

    FullScreenCameraBarcodeScanner(
        visible = appState.showBarcodeScanner,
        onBarcodeScan = {
            appState.showBarcodeScanner = false
            onSearch(it)
        },
        onClose = { appState.showBarcodeScanner = false },
    )

    val searchInputField =
        @Composable {
            FoodSearchBarInputField(
                searchBarState = appState.searchBarState,
                textFieldState = appState.searchTextFieldState,
                onSearch = onSearch,
                onBarcodeScanner = { appState.showBarcodeScanner = true }, modifier = Modifier.uiName("FoodSearchApp.FoodSearchBarInputField.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchBarInputField", uiInspectionSource, "FoodSearchApp")
            )
        }

    FoodSearchView(
        appState = appState,
        uiState = uiState,
        onFill = { search -> appState.searchTextFieldState.setTextAndPlaceCursorAtEnd(search) },
        onSearch = onSearch,
        onSource = toggleSource,
        inputField = searchInputField,
    )

    Scaffold((modifier).uiName("FoodSearchApp.Scaffold.1", "androidx.compose.material3.Scaffold", uiInspectionSource, "FoodSearchApp")) { paddingValues ->
        // Fix for searchbar issues on Android SDK 27 and below
        Box((Modifier.focusable().size(1.dp)).uiName("FoodSearchApp.Box.1", "androidx.compose.foundation.layout.Box", uiInspectionSource, "FoodSearchApp"))

        Column(
            modifier =
                (Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
                    .windowInsetsPadding(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                    )
                    .padding(top = paddingValues.calculateTopPadding())
                    .padding(vertical = 8.dp)).uiName("FoodSearchApp.Column.1", "androidx.compose.foundation.layout.Column", uiInspectionSource, "FoodSearchApp"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SearchBar(
                state = appState.searchBarState,
                inputField = searchInputField,
                modifier = (Modifier.padding(horizontal = 16.dp).fillMaxWidth()).uiName("FoodSearchApp.SearchBar.1", "androidx.compose.material3.SearchBar", uiInspectionSource, "FoodSearchApp"),
                colors =
                    SearchBarDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                shadowElevation = 2.dp,
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize().uiName("FoodSearchApp.LazyColumn.1", "androidx.compose.foundation.lazy.LazyColumn", uiInspectionSource, "FoodSearchApp"),
                contentPadding = PaddingValues(top = 8.dp, bottom = paddingValues.calculateBottomPadding() + 88.dp),
                state = appState.listState,
            ) {
                if (uiState.sources.isNotEmpty()) {
                    item(key = "filters") {
                        FoodSearchFilters(
                            uiState = uiState,
                            onSource = toggleSource,
                            loading = loading,
                            errors = errors.keys,
                            modifier = Modifier.fillMaxWidth().uiName("FoodSearchApp.FoodSearchFilters.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchFilters", uiInspectionSource, "FoodSearchApp"),
                        )
                    }
                }
                errors.forEach { (source, items) ->
                    val error = items.loadState.error as? RemoteProductException ?: return@forEach
                    item(key = "error-${source.key}") {
                        FoodSearchErrorCard(
                            error = error,
                            onRetry = items::retry,
                            onUsdaApiKey = onUpdateUsdaApiKey,
                            onUpdateOpenFoodFactsCredentials = onUpdateOpenFoodFactsCredentials,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).uiName("FoodSearchApp.FoodSearchErrorCard.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchErrorCard", uiInspectionSource, "FoodSearchApp"),
                        )
                    }
                }
                if (matches.isEmpty() && uiState.sources.isNotEmpty() && pages.values.none { it.loadState.refresh is LoadState.Loading }) {
                    item {
                        Box(Modifier.fillParentMaxSize().uiName("FoodSearchApp.Box.2", "androidx.compose.foundation.layout.Box", uiInspectionSource, "FoodSearchApp")) {
                            Text(
                                text = stringResource(if (pages.isEmpty()) Res.string.search_select_source else Res.string.neutral_no_food_found),
                                modifier = Modifier.align(Alignment.Center).uiName("FoodSearchApp.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "FoodSearchApp"),
                            )
                        }
                    }
                }
                items(
                    count = matches.size,
                    key = { index ->
                        val first = matches[index].first()
                        snapshots.getValue(first.source)[first.index].id.toString()
                    },
                ) { index ->
                    // Signal each provider when a shared result enters the viewport so paging continues.
                    val positions = matches[index]
                    positions.forEach { position ->
                        val page = pages.getValue(position.source)
                        if (position.index < page.itemCount) page[position.index]
                    }
                    val first = positions.first()
                    val food = snapshots.getValue(first.source)[first.index]
                    when (food) {
                        is NutritionalItemSearch.Product -> {
                            val measurement = food.suggestedMeasurement
                            FoodSearchListItem(
                                food = food,
                                measurement = measurement,
                                onClick = { onFoodClick(food, measurement) }, modifier = Modifier.uiName("FoodSearchApp.FoodSearchListItem.1", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchListItem", uiInspectionSource, "FoodSearchApp")
                            )
                        }

                        is NutritionalItemSearch.Recipe -> {
                            val measurement = food.suggestedMeasurement
                            FoodSearchListItem(
                                food = food,
                                measurement = measurement,
                                onClick = { onFoodClick(food, measurement) },
                                shimmer = shimmer, modifier = Modifier.uiName("FoodSearchApp.FoodSearchListItem.2", "com.maksimowiczm.foodyou.app.ui.food.search.FoodSearchListItem", uiInspectionSource, "FoodSearchApp")
                            )
                        }
                    }
                }
                if (uiState.sources.isEmpty() || loading.isNotEmpty()) {
                    items(3) { FoodListItemSkeleton(shimmer, modifier = Modifier.uiName("FoodSearchApp.FoodListItemSkeleton.2", "com.maksimowiczm.foodyou.app.ui.common.component.FoodListItemSkeleton", uiInspectionSource, "FoodSearchApp")) }
                }
            }
        }
    }
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.food.search",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/search/FoodSearchApp.kt",
)
