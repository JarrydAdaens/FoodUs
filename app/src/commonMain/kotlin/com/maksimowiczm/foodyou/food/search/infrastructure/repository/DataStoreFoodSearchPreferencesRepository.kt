package com.maksimowiczm.foodyou.food.search.infrastructure.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import com.maksimowiczm.foodyou.common.infrastructure.datastore.AbstractDataStoreUserPreferencesRepository
import com.maksimowiczm.foodyou.common.infrastructure.datastore.set
import com.maksimowiczm.foodyou.food.search.domain.FoodSearchPreferences

internal class DataStoreFoodSearchPreferencesRepository(dataStore: DataStore<Preferences>) :
    AbstractDataStoreUserPreferencesRepository<FoodSearchPreferences>(dataStore) {
    override fun Preferences.toUserPreferences(): FoodSearchPreferences =
        FoodSearchPreferences(
            selectedSources = this[FoodPreferencesKeys.SelectedSources]?.let { keys ->
                FoodSearchSource.entries.filterTo(mutableSetOf()) { it.key in keys }
            } ?: FoodSearchSource.entries.toSet(),
            openFoodFacts =
                FoodSearchPreferences.OpenFoodFacts(
                    enabled = this[FoodPreferencesKeys.UseOpenFoodFacts] ?: false
                ),
            usda =
                FoodSearchPreferences.Usda(
                    enabled = this[FoodPreferencesKeys.UseUsda] ?: false,
                    apiKey = this[FoodPreferencesKeys.UsdaApiKey],
                ),
            australianFoodCompositionDatabase =
                FoodSearchPreferences.AustralianFoodCompositionDatabase(
                    enabled = this[FoodPreferencesKeys.UseAustralianFoodCompositionDatabase] ?: false
                ),
        )

    override fun MutablePreferences.applyUserPreferences(updated: FoodSearchPreferences) {
        this[FoodPreferencesKeys.SelectedSources] = updated.selectedSources.mapTo(mutableSetOf()) { it.key }
        this[FoodPreferencesKeys.UseOpenFoodFacts] = updated.openFoodFacts.enabled
        this[FoodPreferencesKeys.UseUsda] = updated.usda.enabled
        this[FoodPreferencesKeys.UsdaApiKey] = updated.usda.apiKey
        this[FoodPreferencesKeys.UseAustralianFoodCompositionDatabase] =
            updated.australianFoodCompositionDatabase.enabled
    }
}

private object FoodPreferencesKeys {
    val SelectedSources = stringSetPreferencesKey("food:selected_search_sources")
    val UseOpenFoodFacts = booleanPreferencesKey("food:use_open_food_facts")
    val UseUsda = booleanPreferencesKey("food:use_usda")
    val UsdaApiKey = stringPreferencesKey("food:usda_api_key")
    val UseAustralianFoodCompositionDatabase =
        booleanPreferencesKey("food:use_australian_food_composition_database")
}
