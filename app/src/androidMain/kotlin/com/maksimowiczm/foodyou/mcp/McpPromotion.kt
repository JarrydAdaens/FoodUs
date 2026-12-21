package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.app.ui.food.diary.quickadd.*
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.food.ProductFactBasis
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemHistory
import com.maksimowiczm.foodyou.food.domain.entity.ProductNutritionBasis
import com.maksimowiczm.foodyou.food.domain.usecase.CreateProductUseCase
import com.maksimowiczm.foodyou.food.domain.usecase.CreateRecipeUseCase
import com.maksimowiczm.foodyou.fooddiary.domain.entity.ManualDiaryEntry
import com.maksimowiczm.foodyou.fooddiary.domain.entity.ManualDiaryEntryId
import com.maksimowiczm.foodyou.fooddiary.domain.repository.ManualDiaryEntryRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

internal fun McpTools.promotionTools(): List<McpTool> = listOf(
    mutation(
        "diary_promote",
        "Copy a saved manual Quick Add to target product or recipe without changing the diary. A recipe creates a backing product too. Resolve placeholders first.",
        "id" to "integer", "target" to "string",
    ) { args ->
        val target = args.text("target")
        require(target == "product" || target == "recipe")
        val source = koin.get<ManualDiaryEntryRepository>().observe(ManualDiaryEntryId(args.id())).first()
            ?: throw McpToolError("entry_not_found")
        if (source.isPlaceholder) throw McpToolError("unresolved_placeholder")
        val seed = source.seed()
        val recipe = target == "recipe"
        val draft = if (recipe) seed.toRecipeIngredientPrefill() else seed.toProductPrefill()
        // Product editor shows one serving, then saves per 100 g when its weight is known.
        val weighed = !recipe && draft.servingWeight != null
        val multiplier = if (weighed) requireNotNull(ProductNutritionBasis.multiplier(
            Measurement.Serving(1.0), draft.isLiquid, draft.packageWeight, draft.servingWeight,
        )) else 1.0
        val history = NutritionalItemHistory.Created(koin.get<DateProvider>().nowInstant())
        val product = koin.get<CreateProductUseCase>().create(
            name = draft.name, brand = draft.brand, barcode = draft.barcode, note = draft.note,
            isLiquid = draft.isLiquid, packageWeight = draft.packageWeight,
            servingWeight = draft.servingWeight, source = draft.source,
            nutritionFacts = draft.nutritionFacts * multiplier, history = history,
            factBasis = if (weighed) ProductFactBasis.METRIC_100 else draft.factBasis,
        ).committed()
        val saved = if (recipe) {
            koin.get<CreateRecipeUseCase>().create(
                name = seed.name, servings = seed.recipeServings, note = seed.description,
                isLiquid = false,
                ingredients = listOf(product to Measurement.Gram(seed.recipeIngredientWeightGrams)),
                history = history,
            ).committed().id
        } else product.id
        buildJsonObject {
            put("id", saved)
            put("target", target)
            put("manualEntryId", source.id.value)
            if (recipe) put("ingredientProductId", product.id)
        }
    },
)

private fun ManualDiaryEntry.seed() = QuickAddPromotionSeed(
    name = name, description = description, energyKcal = nutritionFacts.energy.value,
    proteins = nutritionFacts.proteins.value, carbohydrates = nutritionFacts.carbohydrates.value,
    fats = nutritionFacts.fats.value, fibre = nutritionFacts.dietaryFiber.value,
    servingCount = servingCount, weightGrams = weightGrams, nutritionFacts = nutritionFacts,
)
