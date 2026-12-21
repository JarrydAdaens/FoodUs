package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.app.ui.food.diary.add.toDiaryFood
import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.common.domain.measurement.*
import com.maksimowiczm.foodyou.common.result.Result
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.domain.usecase.ObserveNutritionalItemUseCase
import com.maksimowiczm.foodyou.fooddiary.domain.entity.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*

internal fun <T> Result<T, *>.committed(): T =
    (this as? Result.Success)?.data ?: throw McpToolError("domain_rejected")

internal fun NutritionFacts.toMcp(): JsonObject = buildJsonObject {
    val partial = mutableListOf<String>()
    Json.encodeToJsonElement(this@toMcp).jsonObject.forEach { (name, stored) ->
        val field = stored.jsonObject
        val value = field["value"] ?: return@forEach
        if (value != JsonNull) {
            put(name, value)
            if (field.getValue("complete").jsonPrimitive.boolean.not()) partial += name
        }
    }
    if (partial.isNotEmpty()) putJsonArray("incomplete") { partial.forEach { add(it) } }
}

internal fun JsonObject.facts(): NutritionFacts {
    val stored = JsonObject(mapValues { (_, raw) ->
        val number = raw.jsonPrimitive
        require(!number.isString && number.double.isFinite() && number.double >= 0)
        buildJsonObject { put("value", number); put("complete", true) }
    })
    return Json.decodeFromJsonElement<NutritionFacts>(stored).also { require(it.hasValidValues()) }
}

internal fun JsonObject.measurement(): Measurement {
    require(!getValue("quantity").jsonPrimitive.isString)
    val amount = number("quantity").also { require(it > 0) }
    return when (text("unit")) {
        "g" -> Measurement.Gram(amount)
        "ml" -> Measurement.Milliliter(amount)
        "oz" -> Measurement.Ounce(amount)
        "flOz" -> Measurement.FluidOunce(amount)
        "serving" -> Measurement.Serving(amount)
        "package" -> Measurement.Package(amount)
        else -> throw McpToolError("invalid_unit")
    }
}

internal fun JsonObjectBuilder.portion(value: Measurement?) {
    if (value == null) return
    put("quantity", value.rawValue)
    put("unit", when (value) {
        is Measurement.Gram -> "g"
        is Measurement.Milliliter -> "ml"
        is Measurement.Ounce -> "oz"
        is Measurement.FluidOunce -> "flOz"
        is Measurement.Serving -> "serving"
        is Measurement.Package -> "package"
    })
}

internal suspend fun McpTools.snapshot(args: JsonObject): NutritionalItemSnapshot {
    require(("productId" in args) xor ("recipeId" in args))
    val key = if ("productId" in args) "productId" else "recipeId"
    require(!args.getValue(key).jsonPrimitive.isString)
    val id = if (key == "productId") NutritionalItemId.Product(args.id(key))
        else NutritionalItemId.Recipe(args.id(key))
    return koin.get<ObserveNutritionalItemUseCase>().observe(id).first()?.toDiaryFood()
        ?: throw McpToolError("food_not_found")
}

internal fun DiaryEntry.output() = buildJsonObject {
    put("slotId", diarySlotId)
    put("date", date.toString())
    put("name", name)
    put("nutrition", nutritionFacts.toMcp())
    when (val entry = this@output) {
        is NutritionalItemDiaryEntry -> {
            put("kind", "food")
            put("id", entry.id.value)
            portion(entry.measurement)
        }
        is ManualDiaryEntry -> {
            put("kind", "manual")
            put("id", entry.id.value)
            put("placeholder", entry.isPlaceholder)
            entry.description?.let { put("description", it) }
            entry.servingCount?.let { put("servingCount", it) }
            entry.weightGrams?.let { put("weightGrams", it) }
            portion(entry.capturedPortion)
        }
    }
}
