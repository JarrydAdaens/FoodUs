package com.maksimowiczm.foodyou.food.search.domain

import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferences

enum class FoodSearchSource(val key: String, val type: ProductSource.Type?) {
    Recent("recent", null),
    YourFood("user", ProductSource.Type.User),
    OpenFoodFacts("off", ProductSource.Type.OpenFoodFacts),
    USDA("usda", ProductSource.Type.USDA),
    SwissFoodCompositionDatabase("ch", ProductSource.Type.SwissFoodCompositionDatabase),
    AustralianFoodCompositionDatabase("au", ProductSource.Type.AustralianFoodCompositionDatabase),
}

data class FoodSearchPreferences(
    val openFoodFacts: OpenFoodFacts,
    val usda: Usda,
    val australianFoodCompositionDatabase: AustralianFoodCompositionDatabase,
    val selectedSources: Set<FoodSearchSource> = FoodSearchSource.entries.toSet(),
) : UserPreferences {
    fun toggle(source: FoodSearchSource) = copy(
        selectedSources = if (source in selectedSources) selectedSources - source else selectedSources + source
    )

    data class OpenFoodFacts(val enabled: Boolean)

    data class Usda(val enabled: Boolean, val apiKey: String?)

    data class AustralianFoodCompositionDatabase(val enabled: Boolean)

    val isOpenFoodFactsEnabled: Boolean
        get() = openFoodFacts.enabled

    val isUsdaEnabled: Boolean
        get() = usda.enabled

    val isAustralianFoodCompositionDatabaseEnabled: Boolean
        get() = australianFoodCompositionDatabase.enabled
}
