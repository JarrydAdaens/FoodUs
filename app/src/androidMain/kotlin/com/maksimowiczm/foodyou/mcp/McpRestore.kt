package com.maksimowiczm.foodyou.mcp

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.system.Os
import androidx.datastore.preferences.core.Preferences
import androidx.room.useReaderConnection
import com.maksimowiczm.foodyou.app.infrastructure.room.DATABASE_NAME
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import io.ktor.utils.io.*
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock


/** A single staged native backup. A network request alone cannot replace an open Room store. */
internal class McpRestore(
    private val context: Context,
    private val archive: McpArchive,
    private val db: FoodYouDatabase,
    private val name: String = DATABASE_NAME,
) {
    private val gate = Mutex()
    private val target = context.getDatabasePath(name)
    private val staged = context.getDatabasePath("$name.incoming")
    private val upload = File(context.noBackupFilesDir, "$name.upload")
    private var values: Preferences? = null
    private var digest: String? = null
    val pending = MutableStateFlow<String?>(null)

    suspend fun clear() = gate.withLock { discard() }

    private fun discard() {
        pending.value = null
        digest = null
        values = null
        upload.delete()
        context.deleteDatabase(staged.name)
    }

    suspend fun receive(channel: ByteReadChannel, length: Long): String {
        require(length in 1..520L * 1024 * 1024)
        if (!gate.tryLock()) throw McpToolError("busy")
        try {
            if (pending.value != null) throw McpToolError("pending_restore")
            discard()
            try {
                if (upload.parentFile!!.usableSpace < length + 540L * 1024 * 1024)
                    throw McpToolError("insufficient_storage")
                val hash = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(65536)
                upload.outputStream().use { output ->
                    var remaining = length
                    while (remaining > 0) {
                        val count = channel.readAvailable(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                        require(count > 0)
                        output.write(buffer, 0, count)
                        hash.update(buffer, 0, count)
                        remaining -= count
                    }
                }
                val prefs = archive.extract(upload, staged)
                // Check for the current Room identity, not an arbitrary SQLite file.
                val expected = db.useReaderConnection { connection ->
                    connection.usePrepared("SELECT identity_hash FROM room_master_table WHERE id=42") {
                        check(it.step())
                        it.getText(0)
                    }
                }
                val schema = db.useReaderConnection { connection ->
                    connection.usePrepared(SCHEMA) {
                        buildList { while (it.step()) add(it.getText(0)) }
                    }
                }
                SQLiteDatabase.openDatabase(staged.path, null, SQLiteDatabase.OPEN_READWRITE).use { copy ->
                    copy.disableWriteAheadLogging()
                    require(copy.version == FoodYouDatabase.VERSION)
                    copy.rawQuery("SELECT identity_hash FROM room_master_table WHERE id=42", null).use {
                        require(it.moveToFirst() && it.getString(0) == expected)
                    }
                    copy.rawQuery(SCHEMA, null).use { cursor ->
                        val actual = buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
                        // The replay table is created lazily on first mutation. Allow only
                        // its exact known DDL to be absent on either side of recovery.
                        val replay = CREATE_REPLAY.trim().replace(" IF NOT EXISTS", "")
                        require(actual - replay == schema - replay)
                    }
                    copy.rawQuery("PRAGMA integrity_check", null).use { require(it.moveToFirst() && it.getString(0) == "ok") }
                    copy.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
                }
                values = prefs
                return hash.digest().joinToString("") { "%02x".format(it) }.also { digest = it }
            } finally {
                if (digest == null) discard()
            }
        } finally {
            gate.unlock()
        }
    }

    suspend fun request(hash: String) = gate.withLock {
        if (digest != hash) throw McpToolError("unknown_upload")
        pending.value = hash
    }

    /** Call only after listener shutdown. The process must exit once the singleton is closed. */
    suspend fun replace(hash: String, afterSwap: () -> Unit = {}) = gate.withLock {
        check(hash == pending.value && staged.isFile)
        val prefs = requireNotNull(values)
        db.close()
        // Android can retain WAL files after Room closes. Drain them before moving the main file.
        SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READWRITE).use { live ->
            live.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use {
                check(it.moveToFirst() && it.getInt(0) == 0)
            }
            live.disableWriteAheadLogging()
        }
        check(listOf("-wal", "-journal").none { File(target.path + it).length() > 0 })
        File(target.path + "-shm").delete()
        val previous = context.getDatabasePath("$name.bak")
        val link = context.getDatabasePath("$name.${UUID.randomUUID()}")
        try {
            link.outputStream().use { output ->
                target.inputStream().use { it.copyTo(output) }
                output.fd.sync()
            }
            Os.rename(link.path, previous.path)
        } finally {
            link.delete()
        }
        // Persist the validated archive before the atomic database swap. Startup can
        // finish the preference write even if Android kills this process at any point.
        val journal = File(context.noBackupFilesDir, "$name.restore")
        Os.rename(upload.path, journal.path)
        Os.rename(staged.path, target.path)
        afterSwap()
        try {
            archive.applyPreferences(prefs)
        } catch (failure: Exception) {
            Os.rename(previous.path, target.path)
            journal.delete()
            throw failure
        }
        journal.delete()
        discard()
    }

    companion object {
        private const val SCHEMA = "SELECT sql FROM sqlite_master WHERE sql IS NOT NULL " +
            "AND name NOT GLOB 'sqlite_*' ORDER BY type, name"

        suspend fun recover(context: Context, archive: McpArchive, name: String = DATABASE_NAME) {
            val journal = File(context.noBackupFilesDir, "$name.restore")
            if (!journal.exists()) return
            val previous = context.getDatabasePath("$name.bak")
            if (!context.getDatabasePath("$name.incoming").exists() && previous.exists()) {
                try {
                    archive.applyPreferences(archive.readPreferences(journal))
                } catch (_: Exception) {
                    Os.rename(previous.path, context.getDatabasePath(name).path)
                    context.getSharedPreferences("mcp", Context.MODE_PRIVATE).edit()
                        .putBoolean("restoreFailed", true).commit()
                }
            }
            check(journal.delete())
        }
    }
}
