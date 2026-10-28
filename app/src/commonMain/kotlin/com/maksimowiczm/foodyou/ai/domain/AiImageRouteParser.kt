package com.maksimowiczm.foodyou.ai.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Strict discriminated envelope; food members retain existing partial-valid-result behavior. */
object AiImageRouteParser {
    private val json = Json

    fun parse(content: String): AiImageRoute? {
        val root = runCatching { json.parseToJsonElement(content) as? JsonObject }.getOrNull()
            ?: return null
        val mode = root["mode"] as? JsonPrimitive ?: return null
        if (!mode.isString) return null
        return when (mode.content) {
            "nutrition_label" -> if (root.keys == setOf("mode")) AiImageRoute.NutritionLabel else null
            "food_estimate" -> parseFoods(root)
            else -> null
        }
    }

    private fun parseFoods(root: JsonObject): AiImageRoute.FoodEstimate? {
        if (root.keys != setOf("mode", "foods")) return null
        val foods = root["foods"] as? JsonArray ?: return null
        // Required food names are strings, never coerced numbers, objects or missing fields.
        val validMembers = foods.filter { member ->
            val name = (member as? JsonObject)?.get("name") as? JsonPrimitive
            name?.isString == true && name.content.isNotBlank()
        }
        val result = AiFoodEstimateCollectionParser.parse(
            JsonObject(mapOf("foods" to JsonArray(validMembers))).toString()
        ) ?: return null
        return AiImageRoute.FoodEstimate(
            result.copy(rejectedCount = result.rejectedCount + foods.size - validMembers.size)
        )
    }
}
