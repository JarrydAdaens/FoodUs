package com.maksimowiczm.foodyou.common.infrastructure.room

import androidx.room.PooledConnection
import androidx.room.RoomDatabase
import androidx.room.TransactionScope
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteStatement
import com.maksimowiczm.foodyou.common.domain.edit.EditDraft
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.domain.edit.ReversibleEdit
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** The outer transaction owns changes from every nested repository and cascade. */
internal class RoomEditHistory(private val db: RoomDatabase, private val session: EditSession) {
    private class Recording(val owner: RoomEditHistory) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<Recording>
    }

    private var tables: List<Table>? = null

    suspend fun <T> write(block: suspend TransactionScope<T>.() -> T): T {
        if (coroutineContext[Recording]?.owner === this) {
            return db.useWriterConnection { it.immediateTransaction(block) }
        }
        val phase = coroutineContext[EditDraft.Phase]
        return session.record { publish ->
            withContext(Recording(this)) {
                db.useWriterConnection { connection ->
                    connection.immediateTransaction {
                        val schema = start()
                        val result = block()
                        val changes = finish(schema)
                        if (changes.isNotEmpty()) {
                            when (phase?.step) {
                                EditDraft.Step.Prepare -> phase.draft.prepared = Committed(changes)
                                EditDraft.Step.Discard -> phase.draft.prepared = null
                                EditDraft.Step.Save -> {
                                    val staged = (phase.draft.prepared as? Committed)?.changes.orEmpty()
                                    // Restore the backing product and its history in the same transaction.
                                    val combined = (staged + changes).sortedWith(
                                        compareBy<Change> { schema.indexOf(it.table) }.thenBy { it.key }
                                    )
                                    publish(Committed(combined))
                                }
                                null -> publish(Committed(changes))
                            }
                        }
                        coroutineContext.ensureActive()
                        result
                    }
                }
            }
        }
    }

    private inner class Committed(val changes: List<Change>) : ReversibleEdit {
        override suspend fun undo() = apply(changes.map { it.copy(before = it.after, after = it.before) })
        override suspend fun redo() = apply(changes)

        private suspend fun apply(expected: List<Change>) {
            db.useWriterConnection { connection ->
                connection.immediateTransaction {
                    val schema = start()
                    // Parents precede children in the schema. Insert parents before moving children,
                    // then remove dependents before their parents. Never use REPLACE on a parent.
                    for (change in expected) if (change.before == null) change.insert(this)
                    for (change in expected) if (change.before != null && change.after != null) change.update(this)
                    for (change in expected.asReversed()) if (change.after == null) change.delete(this)
                    // Includes every incidental cascade. A stale source or extra change rolls it all back.
                    check(finish(schema) == expected)
                }
            }
        }
    }

    private suspend fun PooledConnection.start(): List<Table> {
        val schema = tables ?: tableNames.map { name ->
            usePrepared("SELECT * FROM `$name` LIMIT 0") { query ->
                query.step()
                Table(name, List(query.getColumnCount()) { query.getColumnName(it) })
            }
        }.also { tables = it }
        if (!usePrepared("SELECT 1 FROM sqlite_temp_master WHERE name='foodus_recording'") { it.step() }) {
            // Room configures memory-backed temporary storage. Never write history to the main file.
            check(usePrepared("PRAGMA temp_store") { it.step() && it.getLong(0) == 2L })
            check(usePrepared("PRAGMA recursive_triggers") { it.step() && it.getLong(0) == 1L })
            exec("CREATE TEMP TABLE foodus_recording(active INTEGER)")
            schema.forEach { it.install(this) }
        }
        exec("INSERT INTO foodus_recording VALUES(1)")
        return schema
    }

    private suspend fun PooledConnection.finish(schema: List<Table>): List<Change> {
        exec("DELETE FROM foodus_recording")
        return buildList { for (table in schema) table.collect(this@finish, this) }
    }

    private companion object {
        // Explicit allowlist. FTS is maintained by SQLite. Never rewind replay receipts, paging,
        // account secrets or unrelated launch state.
        val tableNames = listOf(
            "Meal", "Product", "Recipe", "DiaryProduct", "DiaryRecipe", "MealTemplate",
            "RecipeIngredient", "ReportedRecipeComponent", "DiaryRecipeIngredient",
            "DiaryReportedRecipeComponent", "Measurement", "ManualDiaryEntry", "MealTemplateItem",
            "FoodEvent", "MeasurementSuggestion", "ProviderMetadata", "LibraryImportIdentity",
            "Notification", "Profile",
        )
    }
}

private suspend fun PooledConnection.exec(sql: String) = usePrepared(sql) { it.step(); Unit }

private typealias Row = List<Any?>

/** Identifiers come only from the schema. Values always use SQLite bindings. */
private class Table(val name: String, columns: List<String>) {
    // A check or failed refresh owns these diagnostics independently of the installed dataset.
    private val tracked = if (name == "ProviderMetadata") {
        columns - setOf("lastSuccessfulCheckEpochSeconds", "lastError")
    } else columns
    val fields = tracked.map { "\"" + it.replace("\"", "\"\"") + "\"" }
    private val buffer = "foodus_before_$name"
    private val size = fields.size

    suspend fun install(db: PooledConnection) {
        val cells = fields.indices.joinToString { "c$it" }
        db.exec("CREATE TEMP TABLE $buffer(k INTEGER PRIMARY KEY, present INTEGER, $cells)")
        // Remember only the first image of a row, even across delete/reinsert or repeated updates.
        for (operation in listOf("INSERT", "UPDATE", "DELETE")) {
            val insert = operation == "INSERT"
            val timing = if (insert) "AFTER" else "BEFORE"
            val key = if (insert) "NEW.rowid" else "OLD.rowid"
            val values = if (insert) "$key,0" else "$key,1," + fields.joinToString { "OLD.$it" }
            val target = if (insert) "k,present" else "k,present,$cells"
            db.exec(
                """CREATE TEMP TRIGGER ${buffer}_$operation $timing $operation ON main.`$name`
                   WHEN EXISTS(SELECT 1 FROM foodus_recording)
                   AND NOT EXISTS(SELECT 1 FROM $buffer WHERE k=$key)
                   BEGIN INSERT INTO $buffer($target) VALUES($values); END"""
            )
        }
    }

    suspend fun collect(db: PooledConnection, output: MutableList<Change>) {
        val current = fields.joinToString { "t.$it" }
        val sql = "SELECT b.*, t.rowid, $current FROM $buffer b LEFT JOIN `$name` t ON t.rowid=b.k ORDER BY b.k"
        val touched = db.usePrepared(sql) { rows ->
            var found = false
            while (rows.step()) {
                found = true
                val before = if (rows.getLong(1) == 0L) null else rows.row(2)
                val after = if (rows.isNull(size + 2)) null else rows.row(size + 3)
                if (before != after) output.add(Change(this, rows.getLong(0), before, after))
            }
            found
        }
        if (touched) db.exec("DELETE FROM $buffer")
    }

    private fun SQLiteStatement.row(offset: Int): Row = List(size) { index ->
        val col = index + offset
        when (getColumnType(col)) {
            1 -> getLong(col)
            2 -> getDouble(col)
            3 -> getText(col)
            5 -> null
            else -> error("Unsupported history field")
        }
    }
}

private data class Change(val table: Table, val key: Long, val before: Row?, val after: Row?) {
    suspend fun insert(db: PooledConnection) {
        val fields = table.fields.joinToString()
        val placeholders = table.fields.joinToString { "?" }
        write(db, "INSERT INTO `${table.name}`(rowid,$fields) VALUES(?,$placeholders)", 2)
    }

    suspend fun update(db: PooledConnection) {
        val assignments = table.fields.joinToString { "$it=?" }
        write(db, "UPDATE `${table.name}` SET $assignments WHERE rowid=?", 1)
    }

    suspend fun delete(db: PooledConnection) {
        db.usePrepared("DELETE FROM `${table.name}` WHERE rowid=?") {
            it.bindLong(1, key)
            it.step()
        }
    }

    private suspend fun write(db: PooledConnection, sql: String, offset: Int) {
        db.usePrepared(sql) { statement ->
            statement.bindLong(if (offset == 2) 1 else table.fields.size + 1, key)
            requireNotNull(after).forEachIndexed { index, value ->
                val i = index + offset
                when (value) {
                    null -> statement.bindNull(i)
                    is Long -> statement.bindLong(i, value)
                    is Double -> statement.bindDouble(i, value)
                    is String -> statement.bindText(i, value)
                    else -> error("Unsupported history field")
                }
            }
            statement.step()
        }
    }
}
