package com.maksimowiczm.foodyou.app.ui.food.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.search.SearchQuery
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.common.extension.combine
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.domain.repository.NutritionalItemSearchHistoryRepository
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchPreferences
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearchRepository
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearchUseCase
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import androidx.paging.PagingData
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

internal class FoodSearchViewModel(
    private val excludedRecipeId: NutritionalItemId.Recipe?,
    private val foodSearchPreferencesRepository: UserPreferencesRepository<FoodSearchPreferences>,
    searchHistoryRepository: NutritionalItemSearchHistoryRepository,
    private val foodSearchRepository: NutritionalItemSearchRepository,
    private val foodSearchUseCase: NutritionalItemSearchUseCase,
    private val dateProvider: DateProvider,
) : ViewModel() {

    private val searchQuery = MutableSharedFlow<SearchQuery>(replay = 1).apply { tryEmit(SearchQuery.Blank) }
    private val preferences = foodSearchPreferencesRepository.observe().distinctUntilChanged()
    private val saveFailed = MutableStateFlow(false)

    fun search(query: String?) {
        viewModelScope.launch { searchQuery.emit(foodSearchUseCase.submit(query)) }
    }

    fun changeSource(source: FoodSearchSource) {
        viewModelScope.launch {
            try {
                foodSearchPreferencesRepository.update { toggle(source) }
                saveFailed.value = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                saveFailed.value = true
            }
        }
    }

    private fun count(source: FoodSearchSource, query: SearchQuery) =
        source.type?.let { foodSearchRepository.searchFoodCount(query, it, excludedRecipeId) }
            ?: foodSearchRepository.searchRecentFoodCount(query, dateProvider.now(), excludedRecipeId)

    // Availability depends on installed data and provider settings, never on the current search text.
    private fun available(source: FoodSearchSource): Flow<Boolean> = when (source) {
        FoodSearchSource.Recent, FoodSearchSource.YourFood -> flowOf(true)
        FoodSearchSource.AustralianFoodCompositionDatabase ->
            preferences.map { it.isAustralianFoodCompositionDatabaseEnabled }
        else -> combine(count(source, SearchQuery.Blank), preferences) { total, prefs ->
            total > 0 || when (source) {
                FoodSearchSource.OpenFoodFacts -> prefs.isOpenFoodFactsEnabled
                FoodSearchSource.USDA -> prefs.isUsdaEnabled
                else -> false
            }
        }
    }

    private fun sourceState(source: FoodSearchSource): Flow<FoodSourceUiState?> {
        val visible = available(source).distinctUntilChanged()
        val checked = preferences.map { source in it.selectedSources }.distinctUntilChanged()
        // Stop even previously cached remote searches when their checkbox is cleared.
        val pages = combine(visible, checked) { shown, selected -> shown && selected }
            .distinctUntilChanged()
            .flatMapLatest { active ->
                if (!active) return@flatMapLatest flowOf(PagingData.empty<NutritionalItemSearch>())
                searchQuery.flatMapLatest { query ->
                    source.type?.let { foodSearchUseCase.search(query, it, excludedRecipeId) }
                        ?: foodSearchUseCase.searchRecent(query, excludedRecipeId)
                }
            }
            .cachedIn(viewModelScope)
        val matches = searchQuery.flatMapLatest { count(source, it) }
        return combine(visible, checked, matches) { shown, selected, total ->
            if (shown) FoodSourceUiState(source, selected, pages, total) else null
        }
    }

    val uiState = combine(
        FoodSearchSource.entries.map(::sourceState).combine(),
        searchHistoryRepository.observeHistory(limit = 10),
        saveFailed,
    ) { sources, history, failed ->
        FoodSearchUiState(sources.filterNotNull(), history.map { it.query.query }, failed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), FoodSearchUiState())
}
