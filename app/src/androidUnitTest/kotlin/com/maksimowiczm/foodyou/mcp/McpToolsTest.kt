package com.maksimowiczm.foodyou.mcp

import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

class McpToolsTest {
    @Test fun strictSchemaAndBounds() = runBlocking {
        val protocol = McpProtocol(listOf(tool("read", "test", "id" to "integer", *paging) {
            it.id()
            buildJsonObject { put("count", (1..200).toList().page(it).size) }
        }))
        suspend fun call(args: String) = Json.parseToJsonElement(requireNotNull(protocol.handle(
            """{"jsonrpc":"2.0","method":"tools/call","id":1,"params":{"name":"read","arguments":$args}}"""
        ))).jsonObject.getValue("result").jsonObject
        assertEquals(JsonPrimitive(false), call("""{"id":1,"limit":100}""")["isError"])
        for (args in listOf("""{"id":0}""", """{"id":"1"}""", """{"id":1,"limit":101}""", """{"id":1,"offset":-2}""")) {
            assertEquals(JsonPrimitive(true), call(args)["isError"])
        }
    }

    @Test fun cancelAndStopLongTasks() = runBlocking {
        val tasks = McpTasks()
        val ticket = tasks.start { awaitCancellation() }
        val second = tasks.start { awaitCancellation() }
        assertFailsWith<McpToolError> { tasks.start { awaitCancellation() } }
        assertEquals("cancelled", tasks.tools().last().call(ticket).text("status"))
        tasks.close()
        assertEquals("cancelled", tasks.tools().first().call(second).text("status"))
    }
}
