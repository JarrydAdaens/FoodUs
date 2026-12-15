package com.maksimowiczm.foodyou.food.search.domain

import androidx.paging.ExperimentalPagingApi
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.RemoteMediator
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.event.EventBus
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.common.domain.search.SearchQuery
import com.maksimowiczm.foodyou.common.domain.search.searchQuery
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.runBlocking

class NutritionalItemSearchUseCase(
    private val foodSearchRepository: NutritionalItemSearchRepository,
    private val foodSearchPreferencesRepository: UserPreferencesRepository<FoodSearchPreferences>,
    private val foodRemoteMediatorFactoryAggregate: FoodRemoteMediatorFactoryAggregate,
    private val eventBus: EventBus,
    private val dateProvider: DateProvider,
) {
    /** Record a submitted query once, even when several providers supply results. */
    internal fun submit(text: String?): SearchQuery {
        val query = searchQuery(text)
        if (query is SearchQuery.Text) {
            eventBus.publish(NutritionalItemSearchEvent(query, dateProvider.nowInstant()))
        }
        return query
    }

    fun search(
        query: String?,
        source: ProductSource.Type,
        excludedRecipeId: NutritionalItemId.Recipe?,
    ): Flow<PagingData<NutritionalItemSearch>> = search(submit(query), source, excludedRecipeId)

    internal fun search(
        query: SearchQuery,
        source: ProductSource.Type,
        excludedRecipeId: NutritionalItemId.Recipe?,
    ): Flow<PagingData<NutritionalItemSearch>> {
        return foodSearchPreferencesRepository.observe()
            .distinctUntilChangedBy { it.openFoodFacts to it.usda }
            .flatMapLatest { prefs ->
                foodSearchRepository.search(
                    query = query,
                    source = source,
                    config = PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false),
                    remoteMediatorFactory = prefs.remoteMediatorFactory(source)?.wrap(query),
                    excludedRecipeId = excludedRecipeId,
                )
            }
    }

    internal fun searchRecent(
        query: SearchQuery,
        excludedRecipeId: NutritionalItemId.Recipe?,
    ): Flow<PagingData<NutritionalItemSearch>> {
        return foodSearchRepository.searchRecent(
            query = query,
            config = PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false),
            now = dateProvider.now(),
            excludedRecipeId = excludedRecipeId,
        )
    }

    private fun FoodSearchPreferences.remoteMediatorFactory(
        source: ProductSource.Type
    ): ProductRemoteMediatorFactory? =
        when (source) {
            ProductSource.Type.OpenFoodFacts if this.openFoodFacts.enabled ->
                foodRemoteMediatorFactoryAggregate.openFoodFactsRemoteMediatorFactory

            ProductSource.Type.USDA if this.usda.enabled ->
                foodRemoteMediatorFactoryAggregate.usdaRemoteMediatorFactory
            else -> null
        }

    @OptIn(ExperimentalPagingApi::class)
    private fun ProductRemoteMediatorFactory.wrap(query: SearchQuery): RemoteMediatorFactory =
        object : RemoteMediatorFactory {
            override fun <K : Any, T : Any> create(): RemoteMediator<K, T>? = runBlocking {
                this@wrap.create(query, PAGE_SIZE)
            }
        }

    private companion object {
        const val PAGE_SIZE = 30
    }
}
