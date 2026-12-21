package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.common.domain.food.sum
import com.maksimowiczm.foodyou.fooddiary.domain.entity.*
import com.maksimowiczm.foodyou.fooddiary.domain.repository.*
import com.maksimowiczm.foodyou.fooddiary.domain.usecase.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

private fun Meal.output() = buildJsonObject {
    put("id", id.value)
    put("name", name)
    put("nutrition", items.map { it.nutritionFacts }.sum().toMcp())
    putJsonArray("items") {
        items.forEach { item -> addJsonObject {
            put("name", item.name)
            put("nutrition", item.nutritionFacts.toMcp())
            portion(item.capturedPortion)
        } }
    }
}

private suspend fun McpTools.mealItems(args: JsonObject) =
    args.getValue("items").jsonArray.map {
        val item = it.jsonObject
        require(item.keys == setOf("productId", "quantity", "unit") ||
            item.keys == setOf("recipeId", "quantity", "unit"))
        val food = snapshot(item)
        val portion = item.measurement()
        val facts = food.nutritionFor(portion) ?: throw McpToolError("invalid_portion")
        MealItem(food.name, facts.captureMealNutrition(), capturedPortion = portion, foodKey = food.foodKey)
    }

internal fun McpTools.mealTools(): List<McpTool> {
    val repo = koin.get<MealRepository>()
    suspend fun get(id: Long) = repo.getMeal(MealId(id)) ?: throw McpToolError("meal_not_found")
    return listOf(
        tool("meals_search", "Find reusable meals.", "query?" to "string", *paging) { args ->
            val query = args["query"]?.let { args.text("query") }.orEmpty()
            val matches = repo.observeAll().first().filter { it.name.contains(query, true) }
            buildJsonObject {
                put("count", matches.size)
                put("items", JsonArray(matches.page(args).map { it.output() }))
            }
        },
        tool("meals_get", "Read a reusable meal.", "id" to "integer") { get(it.id()).output() },
        mutation("meals_from_slot", "Save the selected diary slot as a reusable meal without changing the diary.",
            "date" to "string", "slotId" to "integer", "name" to "string") {
            val id = koin.get<SaveMealUseCase>().save(it.text("name"), slot(it), it.date()).committed()
            get(id.value).output()
        },
        mutation("meals_create", "Save without logging. Each item needs productId or recipeId, quantity and unit (g, ml, oz, flOz, serving, package).",
            "name" to "string", "items" to "array") {
            val id = koin.get<CreateMealDefinitionUseCase>().create(it.text("name"), mealItems(it)).committed()
            get(id.value).output()
        },
        mutation("meals_update", "Rename or replace meal items using the meals_create format.",
            "id" to "integer", "name?" to "string", "items?" to "array") { args ->
            val meal = get(args.id())
            val name = if ("name" in args) args.text("name") else meal.name
            val items = if ("items" in args) mealItems(args) else meal.items
            koin.get<UpdateMealUseCase>().update(meal.id, name, items).committed()
            get(meal.id.value).output()
        },
        mutation("meals_delete", "Delete a reusable meal without changing logged snapshots.", "id" to "integer") {
            repo.delete(get(it.id()).id)
            buildJsonObject { put("id", it.id()) }
        },
        mutation("diary_add_meal", "Log one saved meal as separate manual snapshots.",
            "mealId" to "integer", "slotId" to "integer", "date" to "string") { args ->
            val meal = get(args.id("mealId"))
            val target = slot(args)
            val day = args.date()
            val entries = koin.get<ManualDiaryEntryRepository>().observeAll(target, day)
            val before = entries.first().map { it.id }.toSet()
            koin.get<ApplyMealUseCase>().apply(meal.id, target, day).committed()
            val created = entries.first().filterNot { it.id in before }
            check(created.size == meal.items.size)
            buildJsonObject {
                put("mealId", meal.id.value)
                put("entries", JsonArray(created.map { it.output() }))
                put("nutrition", created.map { it.nutritionFacts }.sum().toMcp())
            }
        },
    )
}
