package com.maksimowiczm.foodyou.mcp

import androidx.paging.*
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.search.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

internal fun McpTools.searchTools() = listOf(
    tool("diary_search", "Use diary search and save query history. Source: ${FoodSearchSource.entries}. Online sources require local provider consent. Up to 300 matches.",
        "source" to "string", "query?" to "string", *paging) { args ->
        val source = FoodSearchSource.valueOf(args.text("source"))
        if (source == FoodSearchSource.OpenFoodFacts || source == FoodSearchSource.USDA) checkProviderAccess()
        val offset = args["offset"]?.jsonPrimitive?.int ?: 0
        val limit = args["limit"]?.jsonPrimitive?.int ?: 25
        require(offset in 0..299 && limit in 1..100 && offset + limit <= 300)
        val search = koin.get<NutritionalItemSearchUseCase>()
        val query = search.submit(args["query"]?.let { args.text("query") })
        val flow = source.type?.let { search.search(query, it, null) } ?: search.searchRecent(query, null)
        val hits = withTimeoutOrNull(15_000) { flow.matches(offset + limit) }
            ?: throw McpToolError("search_timeout")
        buildJsonObject {
            put("source", source.name)
            putJsonArray("items") {
                hits.drop(offset).take(limit).forEach { item -> addJsonObject {
                    when (val id = item.id) {
                        is NutritionalItemId.Product -> put("productId", id.id)
                        is NutritionalItemId.Recipe -> put("recipeId", id.id)
                    }
                    put("name", item.headline)
                    put("isLiquid", item.isLiquid)
                    portion(item.suggestedMeasurement)
                } }
            }
        }
    },
)

// The UI pager owns provider refresh, filtering and ordering. Stop collecting after this page.
private suspend fun Flow<PagingData<NutritionalItemSearch>>.matches(count: Int) =
    withContext(Dispatchers.Main.immediate) {
        val pager = object : PagingDataPresenter<NutritionalItemSearch>() {
            override suspend fun presentPagingDataEvent(event: PagingDataEvent<NutritionalItemSearch>) = Unit
        }
        val collection = launch { collectLatest { pager.collectFrom(it) } }
        try {
            pager.loadStateFlow.filterNotNull().first { state ->
                if (state.refresh is LoadState.Error || state.append is LoadState.Error)
                    throw McpToolError("search_failed")
                if (state.refresh is LoadState.Loading || state.append is LoadState.Loading) false
                else if (pager.size >= count || pager.size == 0 || state.append.endOfPaginationReached) true
                else {
                    pager[pager.size - 1]
                    false
                }
            }
            pager.snapshot().items
        } finally {
            collection.cancel()
        }
    }
