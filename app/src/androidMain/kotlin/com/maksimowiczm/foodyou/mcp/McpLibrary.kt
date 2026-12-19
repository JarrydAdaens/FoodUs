package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.common.domain.food.ProductFactBasis
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import com.maksimowiczm.foodyou.common.result.Result
import com.maksimowiczm.foodyou.food.domain.entity.*
import com.maksimowiczm.foodyou.food.domain.repository.ProductRepository
import com.maksimowiczm.foodyou.food.domain.repository.RecipeRepository
import com.maksimowiczm.foodyou.food.domain.usecase.*
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

internal fun McpTools.libraryTools(): List<McpTool> {
    val id = "id" to "integer"
    val metadata = arrayOf("note?" to "string", "isLiquid?" to "boolean")
    val productFields = arrayOf(
        "brand?" to "string", "barcode?" to "string", "packageWeight?" to "number",
        "servingWeight?" to "number", *metadata,
    )
    val recipeHelp = "Ingredients each need productId or recipeId, quantity and unit (g, ml, serving, package, oz, flOz)."
    return listOf(
        tool("products_search", "Search personal product names.", "query?" to "string", *paging) {
            searchLibrary(it, true)
        },
        tool("recipes_search", "Search personal recipe names.", "query?" to "string", *paging) {
            searchLibrary(it, false)
        },
        tool("products_get", "Read product facts and their reference basis.", id) {
            product(it.id()).details()
        },
        tool("recipes_get", "Read recipe composition and whole-recipe nutrition.", id) {
            recipe(it.id()).details()
        },
        mutation(
            "products_create",
            "Create a personal product. Nutrition (energy in kcal, proteins, carbohydrates, fats in grams) defaults to METRIC_100 per 100 g or ml. REFERENCE_SERVING requires omitting servingWeight.",
            "name" to "string", "nutrition" to "object", "factBasis?" to "string", *productFields,
        ) { saveProduct(it, null) },
        mutation(
            "products_update",
            "Patch a personal product. Supplied nutrition replaces all facts on the existing basis.",
            id, "name?" to "string", "nutrition?" to "object", *productFields,
        ) { saveProduct(it, product(it.id())) },
        mutation(
            "recipes_create", "Create a linked recipe without logging it. $recipeHelp",
            "name" to "string", "servings" to "integer", "ingredients" to "array", *metadata,
        ) { saveRecipe(it, null) },
        mutation(
            "recipes_update", "Patch a recipe. Supplied ingredients replace the full linked list. $recipeHelp",
            id, "name?" to "string", "servings?" to "integer", "ingredients?" to "array", *metadata,
        ) { saveRecipe(it, recipe(it.id())) },
        mutation("products_delete", "Delete a personal product.", id) {
            val target = product(it.id())
            require(target.source.type == ProductSource.Type.User)
            deleteLibraryItem(target.id, it.id())
        },
        mutation("recipes_delete", "Delete a recipe.", id) {
            deleteLibraryItem(NutritionalItemId.Recipe(it.id()), it.id())
        },
    )
}

private suspend fun McpTools.product(id: Long) =
    koin.get<ProductRepository>().observeProduct(NutritionalItemId.Product(id)).first()
        ?: throw McpToolError("product_not_found")

private suspend fun McpTools.recipe(id: Long) =
    koin.get<RecipeRepository>().observeRecipe(NutritionalItemId.Recipe(id)).first()
        ?: throw McpToolError("recipe_not_found")

private suspend fun McpTools.searchLibrary(args: JsonObject, products: Boolean): JsonObject {
    val query = args["query"]?.let { args.text("query") }.orEmpty()
    val names = if (products) koin.get<ProductRepository>().observeLibraryNames()
        else koin.get<RecipeRepository>().observeLibraryNames()
    val matches = names.first().filter { it.name.contains(query, ignoreCase = true) }
    val rows = matches.page(args).map { row ->
        when (val ref = row.id) {
            is NutritionalItemId.Product -> product(ref.id).details()
            is NutritionalItemId.Recipe -> buildJsonObject {
                put("id", ref.id)
                put("name", row.name)
                put("note", row.note)
                put("createdEpochSeconds", row.createdEpochSeconds)
            }
        }
    }
    return buildJsonObject {
        put("total", matches.size)
        put("items", JsonArray(rows))
    }
}

private fun <T> Result<T, *>.saved(): T = when (this) {
    is Result.Success -> data
    is Result.Error -> throw McpToolError(when (error) {
        CreateRecipeError.CircularIngredient, UpdateRecipeError.CircularIngredient -> "recipe_cycle"
        is CreateRecipeError.IngredientNotFound, is UpdateRecipeError.IngredientNotFound -> "ingredient_not_found"
        DeleteNutritionalItemError.FoodNotFound -> "item_not_found"
        CreateRecipeError.SaveFailed, UpdateRecipeError.SaveFailed -> "save_failed"
        else -> "invalid_definition"
    })
}

private suspend fun McpTools.deleteLibraryItem(ref: NutritionalItemId, id: Long): JsonObject {
    koin.get<DeleteNutritionalItemUseCase>().delete(ref).saved()
    return buildJsonObject { put("id", id) }
}

private suspend fun McpTools.saveProduct(args: JsonObject, old: Product?): JsonObject {
    val name = args["name"]?.let { args.text("name", 512) } ?: requireNotNull(old).name
    val note = args["note"]?.let { args.text("note", 4096) } ?: old?.note
    val brand = args["brand"]?.let { args.text("brand") } ?: old?.brand
    val barcode = args["barcode"]?.let { args.text("barcode") } ?: old?.barcode
    val liquid = args["isLiquid"]?.jsonPrimitive?.boolean ?: old?.isLiquid ?: false
    val pack = args["packageWeight"]?.let { args.number("packageWeight") } ?: old?.packageWeight
    val serving = args["servingWeight"]?.let { args.number("servingWeight") } ?: old?.servingWeight
    val facts = args["nutrition"]?.jsonObject?.facts() ?: requireNotNull(old).nutritionFacts
    val id = if (old == null) {
        val basis = args["factBasis"]?.let { ProductFactBasis.valueOf(args.text("factBasis")) }
            ?: ProductFactBasis.METRIC_100
        koin.get<CreateProductUseCase>().create(
            name, brand, barcode, note, liquid, pack, serving, ProductSource(ProductSource.Type.User),
            facts, NutritionalItemHistory.Created(Clock.System.now()), basis,
        ).saved()
    } else {
        require(old.source.type == ProductSource.Type.User)
        if (old.referencePortion != null || old.nutritionMetadata != null ||
            old.factBasis == ProductFactBasis.REFERENCE_SERVING) {
            val candidate = old.copy(
                name = name, brand = brand, barcode = barcode, note = note, isLiquid = liquid,
                packageWeight = pack, servingWeight = serving, nutritionFacts = facts,
            )
            if (!koin.get<UpdateCapturedDefinitionUseCase>().product(candidate, referenceConfirmed = false)) {
                throw McpToolError("invalid_or_unconfirmed_reference")
            }
        } else {
            koin.get<UpdateProductUseCase>().update(
                old.id, name, brand, facts, barcode, pack, serving, note, old.source, liquid,
            ).saved()
        }
        old.id
    }
    return product(id.id).details()
}

private suspend fun McpTools.saveRecipe(args: JsonObject, old: Recipe?): JsonObject {
    val name = args["name"]?.let { args.text("name", 512) } ?: requireNotNull(old).name
    val note = args["note"]?.let { args.text("note", 4096) } ?: old?.note
    val liquid = args["isLiquid"]?.jsonPrimitive?.boolean ?: old?.isLiquid ?: false
    val servings = args["servings"]?.jsonPrimitive?.int ?: old?.servings
    if (old?.isReported == true) {
        require("ingredients" !in args && servings == old.servings && liquid == old.isLiquid)
        if (!koin.get<UpdateCapturedDefinitionUseCase>().recipe(old.copy(name = name, note = note), false)) {
            throw McpToolError("invalid_definition")
        }
        return recipe(old.id.id).details()
    }
    requireNotNull(servings)
    val ingredients = args["ingredients"]?.jsonArray?.map { it.jsonObject.ingredient() }
        ?: requireNotNull(old).ingredients.map { it.food.id to it.measurement }
    val id = if (old == null) {
        koin.get<CreateRecipeUseCase>().create(
            name, servings, note, liquid, ingredients, NutritionalItemHistory.Created(Clock.System.now()),
        ).saved()
    } else {
        koin.get<UpdateRecipeUseCase>().update(old.id, name, servings, note, liquid, ingredients).saved()
        old.id
    }
    return recipe(id.id).details()
}

private fun JsonObject.ingredient(): Pair<NutritionalItemId, Measurement> {
    require(keys == setOf("productId", "quantity", "unit") || keys == setOf("recipeId", "quantity", "unit"))
    require(!getValue("quantity").jsonPrimitive.isString)
    val key = if ("productId" in this) "productId" else "recipeId"
    require(!getValue(key).jsonPrimitive.isString)
    val ref = if (key == "productId") NutritionalItemId.Product(id(key)) else NutritionalItemId.Recipe(id(key))
    return ref to measurement()
}

private fun Product.details() = buildJsonObject {
    put("id", id.id)
    put("name", name)
    put("note", note)
    put("brand", brand)
    put("barcode", barcode)
    put("source", source.type.name)
    put("isLiquid", isLiquid)
    put("packageWeight", packageWeight)
    put("servingWeight", servingWeight)
    put("factBasis", factBasis.name)
    put("nutrition", nutritionFacts.toMcp())
}

private fun Recipe.details() = buildJsonObject {
    put("id", id.id)
    put("name", name)
    put("note", note)
    put("servings", servings)
    put("isLiquid", isLiquid)
    put("servingWeight", servingWeight)
    put("reported", isReported)
    put("resolvable", isResolvable)
    put("factBasis", "WHOLE_ITEM")
    put("nutrition", totalNutrition.toMcp())
    reportedNutrition?.let {
        put("reportedBasis", it.basis.name)
        put("reportedNutrition", it.facts.toMcp())
    }
    putJsonArray("ingredients") {
        ingredients.forEach { ingredient ->
            addJsonObject {
                when (val ref = ingredient.food.id) {
                    is NutritionalItemId.Product -> put("productId", ref.id)
                    is NutritionalItemId.Recipe -> put("recipeId", ref.id)
                }
                portion(ingredient.measurement)
            }
        }
    }
}
