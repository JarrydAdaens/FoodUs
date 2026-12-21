package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.common.domain.food.NutritionFactsField
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import com.maksimowiczm.foodyou.goals.domain.entity.*
import com.maksimowiczm.foodyou.goals.domain.repository.GoalsRepository
import com.maksimowiczm.foodyou.profile.domain.ProfileRepository
import com.maksimowiczm.foodyou.profile.domain.RenameProfileUseCase
import com.maksimowiczm.foodyou.settings.domain.entity.*
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.*
import org.koin.core.qualifier.named

internal fun McpTools.settingsTools(): List<McpTool> {
    val settings by lazy {
        koin.get<UserPreferencesRepository<Settings>>(named(Settings::class.qualifiedName!!))
    }
    val goals by lazy { koin.get<GoalsRepository>() }
    val profiles by lazy { koin.get<ProfileRepository>() }
    return listOf(
        tool("settings_get", "Read display preferences only.") { settings.observe().first().display() },
        tool(
            "settings_update",
            "Set display preferences. Energy Kilocalories/Kilojoules, graph Bar/Pie, week Fixed/Scrolling. Orders use complete arrays of {name} objects as in settings_get.",
            "energyFormat?" to "string", "graphStyle?" to "string", "weekLayout?" to "string",
            "librarySortOrder?" to "string", "expandGoalCard?" to "boolean",
            "homeCardOrder?" to "array", "nutrientsOrder?" to "array",
        ) { args ->
            require(args.isNotEmpty())
            settings.update {
                copy(
                    energyFormat = args["energyFormat"]?.let { EnergyFormat.valueOf(args.text("energyFormat")) } ?: energyFormat,
                    graphStyle = args["graphStyle"]?.let { GraphStyle.valueOf(args.text("graphStyle")) } ?: graphStyle,
                    weekLayout = args["weekLayout"]?.let { WeekLayout.valueOf(args.text("weekLayout")) } ?: weekLayout,
                    librarySortOrder = args["librarySortOrder"]?.let { LibrarySortOrder.valueOf(args.text("librarySortOrder")) } ?: librarySortOrder,
                    expandGoalCard = args["expandGoalCard"]?.jsonPrimitive?.boolean ?: expandGoalCard,
                    homeCardOrder = args["homeCardOrder"]?.order<HomeCard>() ?: homeCardOrder,
                    nutrientsOrder = args["nutrientsOrder"]?.order<NutrientsOrder>() ?: nutrientsOrder,
                )
            }
            settings.observe().first().display()
        },
        tool("goals_get", "Weekly goals in kcal and grams, or macro fractions when distribution is true.") {
            goals.observeWeeklyGoals().first().output()
        },
        tool(
            "goals_update",
            "Set absolute targets using the names in goals_get. Supply one allDays object or weekday objects. A change to distribution requires proteins, fats and carbohydrates. Fractions must sum to 1.",
            "allDays?" to "object", *weekdays.map { "$it?" to "object" }.toTypedArray(),
        ) { args ->
            goalWrites.withLock {
                val updated = goals.observeWeeklyGoals().first().patched(args)
                goals.updateWeeklyGoals(updated)
                updated.output()
            }
        },
        tool("profile_get", "Read the local display name only.") {
            buildJsonObject { put("username", profiles.get()?.username) }
        },
        mutation("profile_rename", "Rename the existing local display name.", "username" to "string") {
            val username = it.text("username").trim()
            if (profiles.get() == null) throw McpToolError("profile_missing")
            koin.get<RenameProfileUseCase>().invoke(username)
            buildJsonObject { put("username", username) }
        },
    ) + slotTools()
}

private fun Settings.display() = buildJsonObject {
    put("energyFormat", energyFormat.name)
    put("graphStyle", graphStyle.name)
    put("weekLayout", weekLayout.name)
    put("librarySortOrder", librarySortOrder.name)
    put("expandGoalCard", expandGoalCard)
    putJsonArray("homeCardOrder") { homeCardOrder.forEach { addJsonObject { put("name", it.name) } } }
    putJsonArray("nutrientsOrder") { nutrientsOrder.forEach { addJsonObject { put("name", it.name) } } }
}

private inline fun <reified T : Enum<T>> JsonElement.order(): List<T> {
    val values = jsonArray.map {
        require(it.jsonObject.keys == setOf("name"))
        enumValueOf<T>(it.jsonObject.text("name"))
    }
    require(values.size == enumValues<T>().size && values.distinct().size == values.size)
    return values
}

// DataStore owns these absolute settings. Never claim atomic replay across DataStore and Room.
private val goalWrites = Mutex()
private val weekdays = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
private val fields = NutritionFactsField.entries.associateBy { it.name.replaceFirstChar(Char::lowercase) }
private val macros = setOf("proteins", "fats", "carbohydrates")
private fun WeeklyGoals.days() = listOf(monday, tuesday, wednesday, thursday, friday, saturday, sunday)

private fun WeeklyGoals.output() = buildJsonObject {
    put("useSeparateGoals", useSeparateGoals)
    days().forEachIndexed { index, day -> put(weekdays[index], day.targets()) }
}

private fun DailyGoal.targets() = buildJsonObject {
    put("distribution", isDistribution)
    val goal = macronutrientGoal
    put("energy", goal.energyKcal)
    if (goal is MacronutrientGoal.Distribution) {
        put("proteins", goal.proteinsPercentage)
        put("fats", goal.fatsPercentage)
        put("carbohydrates", goal.carbohydratesPercentage)
    } else {
        put("proteins", goal.proteinsGrams)
        put("fats", goal.fatsGrams)
        put("carbohydrates", goal.carbohydratesGrams)
    }
    fields.forEach { (key, field) ->
        if (key !in macros && key != "energy") this@targets.map[field]?.let { put(key, it) }
    }
}

private fun WeeklyGoals.patched(args: JsonObject): WeeklyGoals {
    require(args.isNotEmpty())
    val common = args["allDays"]?.jsonObject
    val updated = if (common != null) {
        require(args.size == 1)
        // A partial change must not erase unrelated weekday-specific targets.
        days().map { it.patch(common) }
    } else {
        days().mapIndexed { i, old -> args[weekdays[i]]?.let { old.patch(it.jsonObject) } ?: old }
    }
    return WeeklyGoals(updated.map { it.targets() }.distinct().size > 1,
        updated[0], updated[1], updated[2], updated[3], updated[4], updated[5], updated[6])
}

private fun DailyGoal.patch(changes: JsonObject): DailyGoal {
    require(changes.isNotEmpty())
    changes.forEach { (key, value) ->
        require(value is JsonPrimitive && !value.isString)
        if (key == "distribution") require(value.booleanOrNull != null)
        else require(key in fields && changes.number(key) in 0.0..Int.MAX_VALUE.toDouble())
    }
    val next = JsonObject(targets() + changes)
    val distribution = next.getValue("distribution").jsonPrimitive.boolean
    if (distribution != isDistribution) require(changes.keys.containsAll(macros))
    val energy = next.number("energy").also { require(it > 0) }
    val proteins = next.number("proteins")
    val fats = next.number("fats")
    val carbohydrates = next.number("carbohydrates")
    val goal = if (distribution) {
        require(abs(proteins + fats + carbohydrates - 1) < 0.000001)
        MacronutrientGoal.Distribution(energy, proteins, fats, carbohydrates)
    } else MacronutrientGoal.Manual(energy, proteins, fats, carbohydrates)
    val targets = map.toMutableMap()
    changes.keys.filter { it != "distribution" }.forEach { targets[fields.getValue(it)] = changes.number(it) }
    return DailyGoal(goal, targets)
}

private fun McpTools.slotTools(): List<McpTool> {
    val slots by lazy { koin.get<DiarySlotRepository>() }
    val fields = arrayOf("name" to "string", "from" to "string", "to" to "string")
    return listOf(
        mutation("slots_create", "Add a diary slot. Local HH:mm times, equal for all day.", *fields) { args ->
            val before = slots.observeDiarySlots().first().map { it.id }.toSet()
            slots.insertDiarySlotWithLastRank(args.text("name"), args.time("from"), args.time("to"))
            val created = slots.observeDiarySlots().first().single { it.id !in before }
            buildJsonObject { put("id", created.id) }
        },
        mutation("slots_update", "Set slot name and local HH:mm times.", "id" to "integer", *fields) { args ->
            val id = args.id()
            if (slots.observeDiarySlot(id).first() == null) throw McpToolError("slot_not_found")
            slots.updateDiarySlot(id, args.text("name"), args.time("from"), args.time("to"))
            buildJsonObject { put("id", id) }
        },
        mutation("slots_delete", "Delete a diary slot and its associated entries.", "id" to "integer") {
            val id = it.id()
            if (slots.observeDiarySlot(id).first() == null) throw McpToolError("slot_not_found")
            slots.deleteDiarySlot(id)
            buildJsonObject { put("id", id) }
        },
        mutation("slots_reorder", "Supply every current slot once as an {id} object.", "items" to "array") { args ->
            val ids = args.getValue("items").jsonArray.map {
                require(it.jsonObject.keys == setOf("id") && !it.jsonObject.getValue("id").jsonPrimitive.isString)
                it.jsonObject.id()
            }
            val existing = slots.observeDiarySlots().first().map { it.id }
            require(ids.sorted() == existing.sorted())
            slots.reorderDiarySlots(ids)
            buildJsonObject { put("count", ids.size) }
        },
    )
}

private fun JsonObject.time(key: String) = LocalTime.parse(text(key, 5).also { require(it.length == 5) })
