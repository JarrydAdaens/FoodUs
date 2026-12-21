package com.maksimowiczm.foodyou.mcp

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotRepository
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class McpExportTest {
    @Test fun snapshotDuringWritesRestoreExpiryAndFailureCleanup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName.endsWith(".mcptest"))
        runBlocking {
            val prefix = "mcp-export-${UUID.randomUUID()}"
            val dir = File(context.cacheDir, prefix)
            val downloads = File(dir, "exports")
            check(downloads.mkdirs())
            val sourceName = "$prefix-source.sqlite"
            val snapshotName = "$prefix-snapshot.sqlite"
            val restoredName = "$prefix-restored.sqlite"
            val db = Room.databaseBuilder(context, FoodYouDatabase::class.java, sourceName).build()
            val slots = RoomDiarySlotRepository(db.diarySlotDao)
            val job = SupervisorJob()
            fun preferences(name: String) =
                PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + job)) {
                    File(dir, "$name.preferences_pb").absolutePath.toPath()
                }
            val store = preferences("source")
            val archive = McpArchive(store)
            val energy = intPreferencesKey("settings:energyFormat")
            var endpoint = "http://192.0.2.1:8080/mcp"
            var timestamp = System.currentTimeMillis()
            val exports = McpExports(downloads, db, archive, { endpoint }, { timestamp })
            suspend fun insert(name: String) =
                slots.insertDiarySlotWithLastRank(name, LocalTime(7, 0), LocalTime(8, 0))
            suspend fun readFresh(name: String): List<String> {
                val copy = Room.databaseBuilder(context, FoodYouDatabase::class.java, name).build()
                return try {
                    RoomDiarySlotRepository(copy.diarySlotDao).observeDiarySlots().first().map { it.name }
                } finally {
                    copy.close()
                }
            }

            try {
                withTimeout(60000) {
                    store.edit { it[energy] = 1 }
                    insert("Committed")
                    val started = CompletableDeferred<Unit>()
                    val writer = async(Dispatchers.IO) {
                        repeat(12) { index ->
                            db.withTransaction {
                                insert("A$index")
                                insert("B$index")
                            }
                            if (index == 0) started.complete(Unit)
                            delay(5)
                        }
                    }
                    started.await()
                    val metadata = exports.create(false)
                    val id = metadata.text("exportId")
                    writer.await()
                    val expected = listOf("Committed") + (0 until 12).flatMap { listOf("A$it", "B$it") }
                    assertEquals(expected, slots.observeDiarySlots().first().map { it.name })

                    val firstUrl = metadata.text("downloadUrl")
                    endpoint = "http://192.0.2.2:8090/mcp"
                    val rebound = exports.metadata(id).text("downloadUrl")
                    assertNotEquals(firstUrl, rebound)
                    assertTrue(rebound.startsWith("http://192.0.2.2:8090/"))
                    val active = requireNotNull(exports.acquire(id))
                    try {
                        assertEquals(active.length(), metadata.getValue("size").jsonPrimitive.long)
                        val hash = MessageDigest.getInstance("SHA-256").digest(active.readBytes())
                            .joinToString("") { "%02x".format(it) }
                        assertEquals(hash, metadata.text("sha256"))
                        active.copyTo(context.getDatabasePath(snapshotName))
                        val snapshot = readFresh(snapshotName)
                        assertTrue(snapshot.size >= 3 && snapshot.size % 2 == 1)
                        assertEquals(expected.take(snapshot.size), snapshot)
                        timestamp += 16 * 60 * 1000L
                        try {
                            exports.metadata(id)
                            fail("Expired metadata visible to new clients")
                        } catch (error: McpToolError) {
                            assertEquals("expired_or_unknown_export", error.code)
                        }
                        exports.prune()
                        assertNull(exports.acquire(id))
                        assertTrue(active.isFile)
                    } finally {
                        exports.release(id)
                    }
                    assertFalse(active.exists())
                    assertNull(exports.acquire(id))
                    try {
                        exports.metadata(id)
                        fail("Expired export visible")
                    } catch (error: McpToolError) {
                        assertEquals("expired_or_unknown_export", error.code)
                    }

                    val backupId = exports.create(true).text("exportId")
                    val backup = requireNotNull(exports.acquire(backupId))
                    val destination = preferences("restored")
                    val restore = McpArchive(destination)
                    try {
                        val values = restore.extract(backup, context.getDatabasePath(restoredName))
                        assertEquals(expected, readFresh(restoredName))
                        restore.applyPreferences(values)
                        assertEquals(1, destination.data.first()[energy])
                        val victim = Room.databaseBuilder(context, FoodYouDatabase::class.java, restoredName).build()
                        val receiver = McpRestore(context, restore, victim, restoredName)
                        try {
                            val oldSlots = RoomDiarySlotRepository(victim.diarySlotDao)
                            oldSlots.insertDiarySlotWithLastRank("After backup", LocalTime(7, 0), LocalTime(8, 0))
                            destination.edit { it[energy] = 0 }
                            McpLedger(victim).execute("fixture", kotlinx.serialization.json.buildJsonObject {
                                put("operationId", kotlinx.serialization.json.JsonPrimitive("fixture"))
                            }) { kotlinx.serialization.json.buildJsonObject {} }
                            val bytes = backup.readBytes()
                            val invalid = File(dir, "incompatible.sqlite")
                            val invalidZip = File(dir, "incompatible.zip")
                            archive.extract(backup, invalid)
                            android.database.sqlite.SQLiteDatabase.openDatabase(invalid.path, null, 0).use {
                                it.execSQL("CREATE TABLE incompatible(id INTEGER)")
                            }
                            archive.write(invalid, invalidZip)
                            val bad = invalidZip.readBytes()
                            assertTrue(runCatching {
                                receiver.receive(io.ktor.utils.io.ByteReadChannel(bad), bad.size.toLong())
                            }.isFailure)
                            val hash = receiver.receive(io.ktor.utils.io.ByteReadChannel(bytes), bytes.size.toLong())
                            assertTrue(runCatching { receiver.request("wrong") }.isFailure)
                            assertNull(receiver.pending.value)
                            receiver.request(hash)
                            assertEquals(expected.size + 1, oldSlots.observeDiarySlots().first().size)
                            val interruption = IllegalStateException("simulated process death")
                            assertSame(interruption, runCatching { receiver.replace(hash) { throw interruption } }.exceptionOrNull())
                            assertEquals(0, destination.data.first()[energy])
                            McpRestore.recover(context, restore, restoredName)
                            McpRestore.recover(context, restore, restoredName)
                            assertEquals(expected, readFresh(restoredName))
                            assertEquals(expected.size + 1, readFresh("$restoredName.bak").size)
                            assertEquals(1, destination.data.first()[energy])
                        } finally {
                            receiver.clear()
                            victim.close()
                            context.deleteDatabase("$restoredName.bak")
                        }
                    } finally {
                        exports.release(backupId)
                    }
                    exports.clear()
                    assertNull(exports.acquire(backupId))
                    assertFalse(backup.exists())

                    val lowDir = File(dir, "low").also { check(it.mkdir()) }
                    val low = McpExports(lowDir, db, archive, { endpoint }, space = { 0L })
                    try {
                        low.create(true)
                        fail("Published a backup without available storage")
                    } catch (error: McpToolError) {
                        assertEquals("insufficient_storage", error.code)
                    }
                    assertFalse(lowDir.walkTopDown().any { it.isFile })

                    // Cancel deterministically after entering export, before publication.
                    val cancelDir = File(dir, "cancel").also { check(it.mkdir()) }
                    val entered = CompletableDeferred<Unit>()
                    val resume = CountDownLatch(1)
                    val interrupted = McpExports(cancelDir, db, archive, { endpoint }, space = {
                        entered.complete(Unit)
                        check(resume.await(10, TimeUnit.SECONDS))
                        cancelDir.usableSpace
                    })
                    val pending = async(Dispatchers.IO) { interrupted.create(true) }
                    try {
                        entered.await()
                        pending.cancel()
                    } finally {
                        resume.countDown()
                    }
                    pending.join()
                    assertTrue(pending.isCancelled)
                    assertFalse(cancelDir.walkTopDown().any { it.isFile })
                    assertEquals(expected, slots.observeDiarySlots().first().map { it.name })
                    assertEquals(1, store.data.first()[energy])
                }
            } finally {
                exports.clear()
                job.cancelAndJoin()
                db.close()
                listOf(sourceName, snapshotName, restoredName).forEach { context.deleteDatabase(it) }
                dir.deleteRecursively()
            }
        }
    }
}
