package com.maksimowiczm.foodyou.mcp

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class McpLedgerTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        FoodYouDatabase::class.java,
    ).build()
    private val slots = RoomDiarySlotRepository(db.diarySlotDao)
    private val args = Json.parseToJsonElement(
        """{"operationId":"request-1","slot":{"name":"Synthetic","rank":1}}"""
    ).jsonObject

    @After fun close() = db.close()

    private suspend fun insert(name: String = "Synthetic"): JsonObject {
        slots.insertDiarySlotWithLastRank(name, LocalTime(8, 0), LocalTime(9, 0))
        return buildJsonObject { put("name", name) }
    }

    @Test fun lostReplyReplaysAcrossInstancesAndRejectsConflicts() = runBlocking {
        val committed = McpLedger(db).execute("create", args) { insert() }
        val reordered = Json.parseToJsonElement(
            """{"slot":{"rank":1,"name":"Synthetic"},"operationId":"request-1"}"""
        ).jsonObject
        val retry = McpLedger(db).execute("create", reordered) { error("Repeated write") }
        assertEquals(committed, retry)
        val changed = JsonObject(args + ("slot" to JsonPrimitive("different")))
        for ((tool, input) in listOf("create" to changed, "delete" to args)) {
            try {
                McpLedger(db).execute(tool, input) { insert() }
                fail("Reused operation ID")
            } catch (error: McpToolError) {
                assertEquals("operation_conflict", error.code)
            }
        }
        assertEquals(1, slots.observeDiarySlots().first().size)
    }

    @Test fun failedCompoundWriteRollsBackAndCanRetry() = runBlocking {
        try {
            McpLedger(db).execute("create", args) {
                insert()
                insert("Second")
                throw McpToolError("synthetic_failure")
            }
            fail("Expected rollback")
        } catch (error: McpToolError) {
            assertEquals("synthetic_failure", error.code)
        }
        assertTrue(slots.observeDiarySlots().first().isEmpty())
        McpLedger(db).execute("create", args) { insert() }
        assertEquals(1, slots.observeDiarySlots().first().size)
    }

    @Test fun concurrentRetriesAndIndependentWriteCommitOnceEach() = runBlocking {
        val writes = List(4) {
            async(Dispatchers.IO) {
                McpLedger(db).execute("create", args) { insert() }
            }
        }
        val independent = async(Dispatchers.IO) { insert("Independent") }
        assertEquals(1, writes.awaitAll().distinct().size)
        independent.await()
        val names = slots.observeDiarySlots().first().map { it.name }.sorted()
        assertEquals(listOf("Independent", "Synthetic"), names)
    }
}
