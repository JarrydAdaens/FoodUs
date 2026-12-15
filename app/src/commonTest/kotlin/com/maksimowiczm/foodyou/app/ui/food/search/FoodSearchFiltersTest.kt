package com.maksimowiczm.foodyou.app.ui.food.search

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.maksimowiczm.foodyou.common.domain.food.NutritionFacts
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearch
import com.maksimowiczm.foodyou.food.search.infrastructure.repository.DataStoreFoodSearchPreferencesRepository
import kotlin.test.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class FoodSearchFiltersTest {
    private val recent = FoodSearchSource.Recent
    private val mine = FoodSearchSource.YourFood
    private val store = object : DataStore<Preferences> {
        override val data = MutableStateFlow<Preferences>(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences) =
            transform(data.value).also { data.value = it }
    }

    @Test fun independentSelectionsSurviveReopeningAndProviderChanges() = runBlocking {
        val repo = DataStoreFoodSearchPreferencesRepository(store)
        val initial = repo.observe().first()
        assertEquals(FoodSearchSource.entries.toSet(), initial.selectedSources)
        repo.update { toggle(recent) }
        repo.update { toggle(FoodSearchSource.USDA) }
        val reopened = DataStoreFoodSearchPreferencesRepository(store)
        val expected = initial.selectedSources - recent - FoodSearchSource.USDA
        assertEquals(initial.copy(selectedSources = expected), reopened.observe().first())
        reopened.update { copy(usda = usda.copy(enabled = true)) }
        assertEquals(expected, repo.observe().first().selectedSources)
        reopened.update { toggle(recent) }
        assertEquals(expected + recent, repo.observe().first().selectedSources)
        assertTrue(repo.observe().first().isUsdaEnabled)
    }

    @Test fun clearingAllIsDistinctFromFirstLaunch() = runBlocking {
        val repo = DataStoreFoodSearchPreferencesRepository(store)
        FoodSearchSource.entries.forEach { source -> repo.update { toggle(source) } }
        assertTrue(DataStoreFoodSearchPreferencesRepository(store).observe().first().selectedSources.isEmpty())
        repo.update { toggle(mine) }
        assertEquals(setOf(mine), repo.observe().first().selectedSources)
    }

    private fun recipe(id: Long) = NutritionalItemSearch.Recipe(
        NutritionalItemId.Recipe(id), "Recipe", false, Measurement.Serving(1.0)
    )

    @Test fun interleavesUnevenSourcesAndRetainsBothPagingPositionsForDuplicates() {
        val matches = mergeMatches(mapOf(
            recent to listOf(recipe(1), recipe(2)),
            mine to listOf(recipe(3), recipe(1), recipe(4)),
        ))
        assertEquals(listOf(
            listOf(SearchMatch(recent, 0), SearchMatch(mine, 1)),
            listOf(SearchMatch(mine, 0)),
            listOf(SearchMatch(recent, 1)),
            listOf(SearchMatch(mine, 2)),
        ), matches)
        assertTrue(mergeMatches(emptyMap()).isEmpty())
    }

    @Test fun recentPortionWinsEvenWhenMineRanksTheFoodHigher() {
        val previous = recipe(1).copy(suggestedMeasurement = Measurement.Serving(2.5))
        val sources = mapOf(recent to listOf(recipe(2), previous), mine to listOf(recipe(1)))
        val match = mergeMatches(sources)[1]
        assertEquals(listOf(SearchMatch(recent, 1), SearchMatch(mine, 0)), match)
        val first = match.first()
        assertEquals(previous, sources.getValue(first.source)[first.index])
    }

    @Test fun productAndRecipeWithSameNumericIdBothRemainVisible() {
        val product = NutritionalItemSearch.Product(
            NutritionalItemId.Product(1), "Product", false, NutritionFacts(), null, null, Measurement.Gram(50.0)
        )
        assertEquals(2, mergeMatches(mapOf(recent to listOf(recipe(1)), mine to listOf(product))).size)
    }
}
