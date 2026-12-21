package com.maksimowiczm.foodyou.mcp

import androidx.datastore.core.DataStore
import com.maksimowiczm.foodyou.common.infrastructure.datastore.HistoryPreferences
import androidx.datastore.preferences.core.*
import com.maksimowiczm.foodyou.common.domain.food.NutritionFactsField
import com.maksimowiczm.foodyou.fooddiary.domain.entity.DiarySlotsCardsLayout
import com.maksimowiczm.foodyou.settings.domain.entity.*
import com.maksimowiczm.foodyou.theme.ThemeContrast
import com.maksimowiczm.foodyou.theme.ThemeOption
import com.maksimowiczm.foodyou.theme.ThemeStyle
import java.io.*
import java.util.zip.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Only operates on caller-owned private scratch files. The database must be a completed snapshot. */
internal class McpArchive(private val store: DataStore<Preferences>) {
    suspend fun write(database: File, archive: File) = withContext(Dispatchers.IO) {
        require(database.isFile && database.length() in 1..DATABASE_LIMIT)
        val snapshot = store.data.first()
        val preferences = ByteArrayOutputStream()
        DataOutputStream(preferences).use { output ->
            val present = allowed.values.filter { it.key in snapshot.asMap() }
            output.writeInt(present.size)
            present.forEach { field ->
                output.writeUTF(field.key.name)
                val value = field.encode(snapshot).encodeToByteArray()
                output.writeInt(value.size)
                output.write(value)
            }
        }
        require(preferences.size() <= PREFERENCES_LIMIT)
        scratch(archive) {
            ZipOutputStream(archive.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("format"))
                zip.write(FORMAT)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("preferences.bin"))
                preferences.writeTo(zip)
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("database.sqlite"))
                database.inputStream().use { stream ->
                    require(stream.copyBounded(zip, DATABASE_LIMIT) == database.length())
                }
                zip.closeEntry()
            }
        }
    }

    suspend fun extract(archive: File, database: File): Preferences = withContext(Dispatchers.IO) {
        ZipFile(archive).use { zip ->
            require(zip.size() == 3)
            require(zip.bytes("format", FORMAT.size).contentEquals(FORMAT))
            val preferences = decodePreferences(zip.bytes("preferences.bin", PREFERENCES_LIMIT))
            scratch(database) {
                database.outputStream().buffered().use { zip.extractEntry("database.sqlite", it, DATABASE_LIMIT) }
            }
            preferences
        }
    }

    suspend fun readPreferences(archive: File): Preferences = withContext(Dispatchers.IO) {
        ZipFile(archive).use { decodePreferences(it.bytes("preferences.bin", PREFERENCES_LIMIT)) }
    }

    suspend fun applyPreferences(values: Preferences) {
        // Ignore unlisted keys even if a caller passes a complete local preference snapshot.
        val storage = (store as? HistoryPreferences)?.storage ?: store
        storage.edit { target ->
            allowed.values.forEach { it.replace(values, target) }
        }
    }
}

private const val DATABASE_LIMIT = 512L * 1024 * 1024
private const val PREFERENCES_LIMIT = 4 * 1024 * 1024
private val FORMAT = "FoodUs/1".encodeToByteArray()

private inline fun scratch(file: File, write: () -> Unit) {
    require(!file.exists() || (file.isFile && file.length() == 0L))
    var complete = false
    try {
        write()
        complete = true
    } finally {
        if (!complete) file.delete()
    }
}

private suspend fun InputStream.copyBounded(output: OutputStream, limit: Long): Long {
    val buffer = ByteArray(64 * 1024)
    var count = 0L
    while (true) {
        currentCoroutineContext().ensureActive()
        val read = read(buffer)
        if (read < 0) return count
        count += read
        require(count <= limit)
        output.write(buffer, 0, read)
    }
}

private suspend fun ZipFile.extractEntry(name: String, output: OutputStream, limit: Long) {
    val entry = requireNotNull(getEntry(name))
    require(entry.name == name && entry.size in 1..limit)
    val checksum = CRC32()
    getInputStream(entry).use { source ->
        val bytes = source.copyBounded(CheckedOutputStream(output, checksum), entry.size)
        require(bytes == entry.size && checksum.value == entry.crc)
    }
}

private suspend fun ZipFile.bytes(name: String, limit: Int): ByteArray {
    val result = ByteArrayOutputStream()
    extractEntry(name, result, limit.toLong())
    return result.toByteArray()
}

private fun decodePreferences(bytes: ByteArray): Preferences {
    val target = mutablePreferencesOf()
    DataInputStream(bytes.inputStream()).use { input ->
        val count = input.readInt()
        require(count in 0..allowed.size)
        val seen = mutableSetOf<String>()
        repeat(count) {
            val key = input.readUTF()
            require(seen.add(key))
            val field = requireNotNull(allowed[key])
            val length = input.readInt()
            require(length in 1..input.available())
            val data = ByteArray(length)
            input.readFully(data)
            field.decode(data.decodeToString(throwOnInvalidSequence = true), target)
        }
        require(input.read() == -1)
    }
    return target.toPreferences()
}

private class Field<T : Any>(val key: Preferences.Key<T>, val parse: (String) -> T) {
    fun encode(source: Preferences): String {
        val text = requireNotNull(source[key]).toString()
        require(parse(text) == source[key])
        return text
    }

    fun decode(text: String, target: MutablePreferences) {
        target[key] = parse(text)
    }

    fun replace(source: Preferences, target: MutablePreferences) {
        if (source[key] == null) target.remove(key) else decode(encode(source), target)
    }
}

private inline fun <reified T : Enum<T>> ordinal(name: String) =
    Field(intPreferencesKey(name)) { value -> value.toInt().also { require(it in enumValues<T>().indices) } }

private inline fun <reified T : Enum<T>> order(name: String) =
    Field(stringPreferencesKey(name)) { value ->
        require(value.length <= 128)
        require(value.split(',').map { it.toInt() }.sorted() == enumValues<T>().indices.toList())
        value
    }

// No wildcard, namespace or raw DataStore export. Network, access, device and developer keys stay local.
private val allowed = buildList<Field<*>> {
    listOf(
        "settings:expandGoalCard", "settings:showTranslationWarning",
        "theme:random", "theme:default", "theme:dynamicColor", "theme:amoled",
        "fooddiary:meals_preferences:use_time_based_sorting",
        "fooddiary:meals_preferences:ignore_all_day_meals",
    ).forEach { add(Field(booleanPreferencesKey(it), String::toBooleanStrict)) }
    listOf("proteins", "carbohydrates", "fats").forEach {
        add(Field(longPreferencesKey("nutrientsColors:$it"), String::toLong))
    }
    add(ordinal<EnergyFormat>("settings:energyFormat"))
    add(ordinal<GraphStyle>("settings:graphStyle"))
    add(ordinal<WeekLayout>("settings:weekLayout"))
    add(ordinal<DiarySlotsCardsLayout>("fooddiary:meals_preferences:layout"))
    add(ordinal<ThemeOption>("theme:option"))
    add(ordinal<ThemeStyle>("theme:style"))
    add(ordinal<ThemeContrast>("theme:contrast"))
    add(order<NutrientsOrder>("settings:nutrientsOrder"))
    add(order<HomeCard>("settings:homeCardOrder"))
    add(Field(stringPreferencesKey("settings:librarySortOrder")) { LibrarySortOrder.valueOf(it).name })
    add(Field(stringPreferencesKey("theme:keyColor")) {
        require(it.length in 1..16 && it.toULongOrNull(16) != null)
        it
    })
    add(Field(stringPreferencesKey("fooddiary:weekly_goals_2"), ::validatedGoals))
}.associateBy { it.key.name }

@Serializable
private data class ArchiveDay(val map: Map<NutritionFactsField, Double>, val isDistribution: Boolean)

@Serializable
private data class ArchiveWeek(
    val useSeparateGoals: Boolean,
    val monday: ArchiveDay, val tuesday: ArchiveDay, val wednesday: ArchiveDay,
    val thursday: ArchiveDay, val friday: ArchiveDay, val saturday: ArchiveDay, val sunday: ArchiveDay,
)

private fun validatedGoals(value: String): String {
    require(value.length <= 128 * 1024)
    val week = Json.decodeFromString<ArchiveWeek>(value)
    with(week) {
        for (day in listOf(monday, tuesday, wednesday, thursday, friday, saturday, sunday)) {
            require(day.map.values.all { it.isFinite() && it >= 0 })
            require(day.map.keys.containsAll(NutritionFactsField.entries))
            if (day.isDistribution) {
                require(day.map.getValue(NutritionFactsField.Proteins) <= 1)
                require(day.map.getValue(NutritionFactsField.Carbohydrates) <= 1)
                require(day.map.getValue(NutritionFactsField.Fats) <= 1)
            }
        }
    }
    return value
}
