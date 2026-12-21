package com.maksimowiczm.foodyou.app.ui.food.search

import androidx.compose.runtime.*
import androidx.paging.PagingData
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearch
import kotlinx.coroutines.flow.Flow

@Immutable
internal data class FoodSearchUiState(
    val sources: List<FoodSourceUiState> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val saveFailed: Boolean = false,
)

@Immutable
internal data class FoodSourceUiState(
    val source: FoodSearchSource,
    val selected: Boolean,
    val pages: Flow<PagingData<NutritionalItemSearch>>,
    val count: Int,
)

internal data class SearchMatch(val source: FoodSearchSource, val index: Int)

/** Interleave providers by rank. Keep every paging position for foods also found in Recent. */
internal fun mergeMatches(
    items: Map<FoodSearchSource, List<NutritionalItemSearch>>
): List<List<SearchMatch>> {
    val matches = linkedMapOf<NutritionalItemId, MutableList<SearchMatch>>()
    repeat(items.values.maxOfOrNull { it.size } ?: 0) { index ->
        for ((source, results) in items) {
            val food = results.getOrNull(index) ?: continue
            val positions = matches.getOrPut(food.id) { mutableListOf() }
            val match = SearchMatch(source, index)
            // Keep the first rank, but prefer the portion the user actually logged.
            if (source == FoodSearchSource.Recent) positions.add(0, match) else positions.add(match)
        }
    }
    return matches.values.toList()
}
