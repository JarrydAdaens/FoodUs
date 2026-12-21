package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.food.*
import com.maksimowiczm.foodyou.fooddiary.domain.entity.*
import com.maksimowiczm.foodyou.fooddiary.domain.repository.*
import com.maksimowiczm.foodyou.fooddiary.domain.usecase.*
import kotlinx.coroutines.flow.first
import kotlinx.datetime.*
import kotlinx.serialization.json.*

private val entryKey = arrayOf("kind" to "string", "id" to "integer")
private val destination = arrayOf("date" to "string", "slotId" to "integer")
private val manualFields = arrayOf("name?" to "string", "description?" to "string",
    "nutrition?" to "object", "servingCount?" to "number", "weightGrams?" to "number")
private val amount = arrayOf("quantity?" to "number", "unit?" to "string")
private val McpTools.food get() = koin.get<NutritionalItemDiaryEntryRepository>()
private val McpTools.manual get() = koin.get<ManualDiaryEntryRepository>()

private suspend fun McpTools.entry(args: JsonObject): DiaryEntry = when (args.text("kind")) {
    "food" -> food.observe(NutritionalItemDiaryEntryId(args.id())).first()
    "manual" -> manual.observe(ManualDiaryEntryId(args.id())).first()
    else -> throw McpToolError("invalid_kind")
} ?: throw McpToolError("entry_not_found")

internal suspend fun McpTools.slot(args: JsonObject): Long = args.id("slotId").also {
    if (koin.get<DiarySlotRepository>().observeDiarySlot(it).first() == null) throw McpToolError("slot_not_found")
}

private fun JsonObject.positive(key: String) = get(key)?.let { number(key).also { require(it > 0) } }

private suspend fun McpTools.add(args: JsonObject): JsonObject = with(args) {
    val slotId = slot(args)
    val date = date()
    if ("productId" in args || "recipeId" in args) {
        require(manualFields.none { it.first.removeSuffix("?") in args } && "placeholder" !in args)
        val stored = koin.get<CreateNutritionalItemDiaryEntryUseCase>()
            .createDiaryEntry(measurement(), slotId, date, snapshot(args)).committed()
        requireNotNull(food.observe(stored).first()).output()
    } else {
        require("quantity" !in args && "unit" !in args)
        val placeholder = get("placeholder")?.jsonPrimitive?.boolean ?: false
        require(placeholder xor ("nutrition" in args))
        val stored = manual.insert(text("name"), slotId, date,
            get("nutrition")?.jsonObject?.facts() ?: NutritionFacts.Empty,
            koin.get<DateProvider>().now(), get("description")?.let { text("description", 4096) },
            placeholder, positive("servingCount"), positive("weightGrams"))
        requireNotNull(manual.observe(stored).first()).output()
    }
}

private suspend fun McpTools.update(args: JsonObject): JsonObject = with(args) {
    val current = entry(args)
    val target = if ("slotId" in args) slot(args) else current.diarySlotId
    val day = if ("date" in args) date() else current.date
    when (current) {
        is NutritionalItemDiaryEntry -> {
            require(manualFields.none { it.first.removeSuffix("?") in args })
            val quantity = if ("unit" in args || "quantity" in args) measurement() else current.measurement
            koin.get<UpdateNutritionalItemDiaryEntryUseCase>().update(current.id, quantity, target, day).committed()
        }
        is ManualDiaryEntry -> {
            require("unit" !in args && "quantity" !in args)
            val replacement = get("nutrition")?.jsonObject?.facts()
            val servings = positive("servingCount") ?: current.servingCount
            val grams = positive("weightGrams") ?: current.weightGrams
            manual.update(current.copy(
                name = get("name")?.let { text("name") } ?: current.name,
                description = get("description")?.let { text("description", 4096) } ?: current.description,
                nutritionFacts = replacement ?: current.nutritionFacts,
                isPlaceholder = current.isPlaceholder && replacement == null,
                nutritionMetadata = if (replacement == null) current.nutritionMetadata else null,
                servingCount = servings,
                weightGrams = grams,
                capturedPortion = current.capturedPortion.takeIf {
                    servings == current.servingCount && grams == current.weightGrams
                },
                date = day, diarySlotId = target, updatedAt = koin.get<DateProvider>().now(),
            ))
        }
    }
    entry(args).output()
}

private suspend fun McpTools.day(date: LocalDate): List<DiarySlotEntries> {
    if (koin.get<DiarySlotRepository>().observeDiarySlots().first().isEmpty()) return emptyList()
    return koin.get<ObserveDiarySlotEntriesUseCase>().observe(date).first()
}

private suspend fun McpTools.totals(from: LocalDate, to: LocalDate): JsonObject {
    val count = from.daysUntil(to)
    require(count in 0..365)
    val days = (0..count).map { index ->
        val date = from.plus(index, DateTimeUnit.DAY)
        date to day(date).map { it.nutritionFacts }.sum()
    }
    return buildJsonObject {
        put("nutrition", days.map { it.second }.sum().toMcp())
        putJsonArray("days") {
            days.forEach { (date, facts) -> addJsonObject {
                put("date", date.toString())
                put("nutrition", facts.toMcp())
            } }
        }
    }
}

internal fun McpTools.diaryTools() = listOf(
    tool("slots_list", "List diary slot identifiers, local times and ranks.") {
        val slots = koin.get<DiarySlotRepository>().observeDiarySlots().first()
        buildJsonObject {
            putJsonArray("items") { slots.forEach { addJsonObject {
                put("id", it.id); put("name", it.name); put("rank", it.rank)
                put("from", it.from.toString()); put("to", it.to.toString())
            } } }
        }
    },
    tool("diary_list", "Diary entries in UI order for YYYY-MM-DD. Use kind and id together.",
        "date" to "string", "slotId?" to "integer", *paging) { args ->
        val entries = day(args.date()).filter { "slotId" !in args || it.diarySlot.id == args.id("slotId") }
            .flatMap { it.entries }
        buildJsonObject {
            put("count", entries.size)
            put("items", JsonArray(entries.page(args).map { it.output() }))
        }
    },
    tool("diary_get", "Read one entry by kind (food or manual) and id.", *entryKey) { entry(it).output() },
    mutation("diary_add", "Log productId or recipeId with quantity and unit (g,ml,oz,flOz,serving,package). Or provide name and absolute nutrition (energy kcal, other fields grams) or placeholder=true.",
        *destination, "productId?" to "integer", "recipeId?" to "integer", *amount, *manualFields,
        "placeholder?" to "boolean") { add(it) },
    mutation("diary_update", "Change date or slot, food quantity and unit, or manual totals and details. Kind food or manual.",
        *entryKey, "date?" to "string", "slotId?" to "integer", *amount, *manualFields) { update(it) },
    mutation("diary_add_serving", "Increment by one reference serving.", *entryKey) { args ->
        val changed = when (val original = entry(args)) {
            is NutritionalItemDiaryEntry -> food.addServing(original.id)
            is ManualDiaryEntry -> manual.addServing(original.id)
        }
        if (!changed) throw McpToolError("serving_unavailable")
        entry(args).output()
    },
    mutation("diary_delete", "Remove one food or manual entry.", *entryKey) { args ->
        when (val original = entry(args)) {
            is NutritionalItemDiaryEntry -> food.delete(original.id)
            is ManualDiaryEntry -> manual.delete(original.id)
        }
        buildJsonObject { put("id", args.id()); put("kind", args.text("kind")) }
    },
    mutation("diary_unpack", "Replace a logged recipe with its component entries.", "id" to "integer") {
        val key = NutritionalItemDiaryEntryId(it.id())
        val old = food.observe(key).first() ?: throw McpToolError("entry_not_found")
        koin.get<UnpackNutritionalItemDiaryEntryUseCase>().unpack(key, old.measurement, old.diarySlotId, old.date).committed()
        buildJsonObject { put("unpacked", key.value) }
    },
    mutation("diary_bulk", "Copy, Move or Delete an entire slot. Copy and Move require targetDate and targetSlotId.",
        *destination, "action" to "string", "targetDate?" to "string", "targetSlotId?" to "integer") { args ->
        val repo = koin.get<DiaryBulkRepository>()
        val action = DiaryBulkAction.valueOf(args.text("action"))
        val preview = repo.prepare(DiaryEndpoint(args.date(), slot(args)))
        val target = if (action == DiaryBulkAction.Delete) null else DiaryEndpoint(args.date("targetDate"), args.id("targetSlotId"))
        repo.execute(action, preview, target)
        buildJsonObject { put("count", preview.count) }
    },
    tool("nutrition_get_day", "Daily totals. Energy kcal, other nutrients grams.", "date" to "string") {
        totals(it.date(), it.date())
    },
    tool("nutrition_get_range", "Inclusive daily and aggregate totals, up to 366 days.", "from" to "string", "to" to "string") {
        totals(it.date("from"), it.date("to"))
    },
)
