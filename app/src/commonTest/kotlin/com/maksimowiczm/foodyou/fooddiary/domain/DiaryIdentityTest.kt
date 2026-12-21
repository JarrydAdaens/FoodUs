package com.maksimowiczm.foodyou.fooddiary.domain

import com.maksimowiczm.foodyou.app.ui.food.diary.add.toDiaryFood
import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.food.domain.entity.*
import com.maksimowiczm.foodyou.fooddiary.domain.entity.*
import kotlin.test.*

class DiaryIdentityTest {
    private val product = Product(
        NutritionalItemId.Product(1), "Same", "Brand", null, null, false, null, null,
        ProductSource(ProductSource.Type.AustralianFoodCompositionDatabase), NutritionFacts(),
        sourceRecordId = "public-1",
    )

    @Test fun providerRefreshRequiresExactRecordAndKind() {
        val refreshed = product.copy(id = NutritionalItemId.Product(2), name = "Changed")
        assertEquals("afcd:public-1", product.identityKey)
        assertEquals(product.identityKey, refreshed.toDiaryFood().foodKey)
        assertNotEquals(product.identityKey, product.copy(sourceRecordId = "public-2").identityKey)
        assertNotEquals(product.identityKey, product.copy(source = ProductSource(ProductSource.Type.User)).identityKey)
        assertNotEquals(product.copy(sourceRecordId = null).identityKey, refreshed.copy(sourceRecordId = null).identityKey)
    }

    @Test fun onlyProviderSpecificRecordLinksSurviveRefresh() {
        val usda = product.copy(source = ProductSource(ProductSource.Type.USDA, "https://fdc.nal.usda.gov/food-details/123/nutrients"))
        assertEquals("usda:123", usda.identityKey)
        assertEquals("usda:123", usda.copy(id = NutritionalItemId.Product(17)).identityKey)
        val off = product.copy(source = ProductSource(ProductSource.Type.OpenFoodFacts, "https://world.openfoodfacts.org/product/00123/name"))
        assertEquals("off:00123", off.identityKey)
        assertEquals("product:1", off.copy(source = off.source.copy(url = "https://other.example/product/00123")).identityKey)
    }

    @Test fun sameNumericIdsAndNamesNeverMerge() {
        val recipe = Recipe(NutritionalItemId.Recipe(1), "Same", 1, emptyList(), null, false)
        val item = MealItem("Same", NutritionFacts(), MealItemId(1))
        val local = product.copy(sourceRecordId = null)
        assertEquals(setOf("product:1", "recipe:1", "item:1"),
            setOf(local.toDiaryFood().foodKey, recipe.toDiaryFood().foodKey, item.identityKey).filterNotNull().toSet())
        val imported = item.copy(metadata = NutritionMetadata(reference = DefinitionProvenance(DefinitionKind.RECIPE, localId = 1)))
        assertEquals(item.identityKey, imported.identityKey, "Unverified metadata cannot select a live definition")
        assertEquals(recipe.identityKey, imported.copy(foodKey = recipe.identityKey).identityKey)
    }
}
