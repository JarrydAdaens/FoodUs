package com.maksimowiczm.foodyou.mcp

import android.database.sqlite.SQLiteDatabase
import androidx.room.useWriterConnection
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.json.*

internal val File.exportMime get() = if (extension == "zip") "application/zip" else "application/vnd.sqlite3"

private const val MAX_DATABASE = 512L * 1024 * 1024
private const val TTL = 15 * 60_000L

/** Private, process-local handles survive listener rebinding. One generator at a time. */
internal class McpExports(
    private val dir: File,
    private val db: FoodYouDatabase,
    private val archive: McpArchive,
    private val endpoint: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
    private val space: () -> Long = { dir.usableSpace },
) {
    private val generator = Mutex()
    private class Entry(val file: File, val created: Long, val hash: String, var readers: Int = 0)
    private val files = mutableMapOf<String, Entry>()

    fun tools(tasks: McpTasks) = listOf(
        tool("database_export", "Snapshot the entire SQLite database. Poll task_status and download before expiry.") {
            tasks.start { create(false) }
        },
        tool("backup_create", "Native FoodUs backup of SQLite and portable preferences. Poll task_status.") {
            tasks.start { create(true) }
        },
        tool("export_get", "Refresh download details after a network change.", "exportId" to "string") {
            metadata(it.text("exportId"))
        },
    )

    @Synchronized fun prune() {
        files.entries.removeAll { (_, item) ->
            item.readers == 0 && now() >= item.created + TTL && (item.file.delete() || !item.file.exists())
        }
    }

    @Synchronized fun clear() {
        files.clear()
        dir.listFiles()?.forEach { it.delete() }
    }

    @Synchronized fun acquire(id: String): File? {
        val entry = files[id] ?: return null
        if (now() >= entry.created + TTL) return null
        entry.readers++
        return entry.file
    }

    @Synchronized fun release(id: String) {
        files[id]?.let { it.readers-- }
        prune()
    }

    @Synchronized fun metadata(id: String): JsonObject {
        val entry = files[id]?.takeIf { now() < it.created + TTL }
            ?: throw McpToolError("expired_or_unknown_export")
        val base = endpoint()?.removeSuffix("/mcp") ?: throw McpToolError("offline")
        val backup = entry.file.extension == "zip"
        return buildJsonObject {
            put("exportId", id)
            put("filename", entry.file.name)
            put("mimeType", entry.file.exportMime)
            put("type", if (backup) "backup" else "database")
            put("includes", if (backup) "FoodUs/1 SQLite and portable preferences" else "Entire SQLite database")
            put("size", entry.file.length())
            put("sha256", entry.hash)
            put("createdAt", Instant.ofEpochMilli(entry.created).toString())
            put("expiresAt", Instant.ofEpochMilli(entry.created + TTL).toString())
            put("downloadUrl", "$base/exports/$id")
        }
    }

    suspend fun create(backup: Boolean): JsonObject = withContext(Dispatchers.IO) {
        if (!generator.tryLock()) throw McpToolError("busy")
        val id = UUID.randomUUID().toString()
        val snapshot = File(dir, "foodus-$id.sqlite")
        val output = if (backup) File(dir, "foodus-$id.zip") else snapshot
        var published = false
        try {
            synchronized(this@McpExports) {
                prune()
                if (files.size >= 4) throw McpToolError("export_limit")
            }
            dir.mkdirs()
            db.useWriterConnection { connection ->
                fun checkRoom(bytes: Long) {
                    if (bytes > MAX_DATABASE) throw McpToolError("database_too_large")
                    if (space() < bytes * (if (backup) 3 else 2) + 16L * 1024 * 1024)
                        throw McpToolError("insufficient_storage")
                }
                val pages = connection.usePrepared("PRAGMA page_count") { it.step(); it.getLong(0) }
                val size = connection.usePrepared("PRAGMA page_size") { it.step(); it.getLong(0) }
                checkRoom(pages * size)
                ensureActive()
                connection.usePrepared("VACUUM INTO ?") {
                    it.bindText(1, snapshot.absolutePath)
                    it.step()
                }
            }
            ensureActive()
            check(snapshot.length() in 1..MAX_DATABASE)
            SQLiteDatabase.openDatabase(snapshot.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
                // Android FTS4 integrity verification requires a writable scratch connection.
                database.disableWriteAheadLogging()
                database.rawQuery("PRAGMA integrity_check", null).use { check(it.moveToFirst() && it.getString(0) == "ok") }
                database.rawQuery("PRAGMA foreign_key_check", null).use { check(!it.moveToFirst()) }
            }
            if (backup) archive.write(snapshot, output)
            val digest = MessageDigest.getInstance("SHA-256")
            output.inputStream().use { input ->
                val buffer = ByteArray(65536)
                while (true) {
                    ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            synchronized(this@McpExports) {
                ensureActive()
                files[id] = Entry(output, now(), hash)
                try {
                    metadata(id).also { published = true }
                } finally {
                    if (!published) files.remove(id)
                }
            }
        } catch (e: android.database.sqlite.SQLiteFullException) {
            throw McpToolError("insufficient_storage")
        } catch (e: java.io.IOException) {
            if (space() < 16L * 1024 * 1024) throw McpToolError("insufficient_storage")
            throw e
        } finally {
            if (backup) snapshot.delete()
            if (!published) output.delete()
            generator.unlock()
        }
    }
}
