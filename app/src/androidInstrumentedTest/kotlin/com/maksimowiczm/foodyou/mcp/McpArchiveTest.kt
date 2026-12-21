package com.maksimowiczm.foodyou.mcp

import androidx.datastore.preferences.core.*
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.goals.domain.entity.WeeklyGoals
import com.maksimowiczm.foodyou.goals.infrastructure.DataStoreGoalsRepository
import java.io.*
import java.util.UUID
import java.util.zip.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okio.Path.Companion.toPath
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class McpArchiveTest {
    private val energy = intPreferencesKey("settings:energyFormat")
    private val secureScreen = booleanPreferencesKey("settings:secureScreen")
    private val unrelated = stringPreferencesKey("synthetic:local")

    @Test fun roundTripAndRejectMalformedBackups() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName.endsWith(".mcptest"))
        runBlocking {
            val dir = File(context.cacheDir, "archive-${UUID.randomUUID()}")
            check(dir.mkdir())
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.IO + job)) {
                File(dir, "isolated.preferences_pb").absolutePath.toPath()
            }
            try {
                val service = McpArchive(store)
                val source = File(dir, "source")
                val output = File(dir, "output")
                val zip = File(dir, "archive")
                source.writeBytes(ByteArray(160000) { it.toByte() })
                val goals = DataStoreGoalsRepository(store)
                goals.updateWeeklyGoals(WeeklyGoals.defaultGoals)
                store.edit {
                    it[energy] = 1
                    it[secureScreen] = false
                    it[unrelated] = "synthetic value"
                }
                service.write(source, zip)
                val values = service.extract(zip, output)
                assertArrayEquals(source.readBytes(), output.readBytes())
                assertEquals(setOf(energy.name, "fooddiary:weekly_goals_2"), values.asMap().keys.map { it.name }.toSet())
                store.edit {
                    it.clear()
                    it[energy] = 0
                    it[secureScreen] = true
                    it[unrelated] = "preserve"
                    it[booleanPreferencesKey("theme:amoled")] = true
                }
                service.applyPreferences(values)
                val applied = store.data.first()
                assertEquals(1, applied[energy])
                assertEquals(true, applied[secureScreen])
                assertEquals("preserve", applied[unrelated])
                assertNull(applied[booleanPreferencesKey("theme:amoled")])
                assertEquals(WeeklyGoals.defaultGoals.monday.macronutrientGoal,
                    goals.observeWeeklyGoals().first().monday.macronutrientGoal)

                // Reject a private key, invalid ordinal, invalid goal, duplicate, oversized entry,
                // unknown entry name and unsupported version without modifying the destination.
                output.delete()
                fun payload(vararg pairs: Pair<String, String>): ByteArray {
                    val bytes = ByteArrayOutputStream()
                    DataOutputStream(bytes).use { stream ->
                        stream.writeInt(pairs.size)
                        for ((key, value) in pairs) {
                            stream.writeUTF(key)
                            val data = value.encodeToByteArray()
                            stream.writeInt(data.size)
                            stream.write(data)
                        }
                    }
                    return bytes.toByteArray()
                }
                suspend fun reject(data: ByteArray, version: String = "FoodUs/1", name: String = "database.sqlite") {
                    ZipOutputStream(zip.outputStream()).use { stream ->
                        for ((key, value) in listOf("format" to version.encodeToByteArray(),
                            "preferences.bin" to data, name to byteArrayOf(1))) {
                            stream.putNextEntry(ZipEntry(key))
                            stream.write(value)
                            stream.closeEntry()
                        }
                    }
                    try {
                        service.extract(zip, output)
                        fail("Unexpected restore")
                    } catch (_: IllegalArgumentException) {
                        // Invalid archive.
                    }
                    assertFalse(output.exists())
                    assertEquals(applied, store.data.first())
                }
                reject(payload(secureScreen.name to "false"))
                reject(payload(energy.name to "9999"))
                reject(payload("fooddiary:weekly_goals_2" to "{}"))
                reject(payload(energy.name to "1", energy.name to "0"))
                reject(ByteArray(4 * 1024 * 1024 + 1))
                reject(payload(), name = "other.sqlite")
                reject(payload(), version = "FoodUs/2")
                RandomAccessFile(source, "rw").use { it.setLength(512L * 1024 * 1024 + 1) }
                zip.delete()
                try {
                    service.write(source, zip)
                    fail("Oversized snapshot")
                } catch (_: IllegalArgumentException) {
                    assertFalse(zip.exists())
                }
            } finally {
                job.cancelAndJoin()
                dir.deleteRecursively()
            }
        }
    }
}
