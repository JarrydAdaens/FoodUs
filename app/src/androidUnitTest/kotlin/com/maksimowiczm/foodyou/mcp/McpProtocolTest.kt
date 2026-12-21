package com.maksimowiczm.foodyou.mcp

import kotlin.test.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class McpProtocolTest {
    private val protocol = McpProtocol()

    private fun request(method: String, params: String = "{}") =
        """{"jsonrpc":"2.0","id":"client-1","method":"$method","params":$params}"""

    private suspend fun McpProtocol.response(body: String) =
        Json.parseToJsonElement(assertNotNull(handle(body))).jsonObject

    @Test
    fun discoverAndInvokeProbe() = runBlocking {
        val init = protocol.response(request("initialize", """{"protocolVersion":"2025-06-18"}"""))
        assertEquals(JsonPrimitive("client-1"), init["id"])
        assertEquals(JsonPrimitive("2025-06-18"), init.getValue("result").jsonObject["protocolVersion"])
        assertNull(protocol.handle("""{"jsonrpc":"2.0","method":"notifications/initialized"}"""))
        assertEquals(JsonObject(emptyMap()), protocol.response(request("ping"))["result"])
        val tools = protocol.response(request("tools/list")).getValue("result").jsonObject.getValue("tools")
        assertEquals(JsonPrimitive("foodus_probe"), tools.jsonArray.single().jsonObject["name"])
        val call = protocol.response(request("tools/call", """{"name":"foodus_probe"}"""))
        val result = call.getValue("result").jsonObject
        val data = result.getValue("structuredContent").jsonObject
        assertEquals(JsonPrimitive(true), data["ok"])
        assertEquals(JsonPrimitive(data.toString()), result.getValue("content").jsonArray.single().jsonObject["text"])
    }

    @Test
    fun rejectMalformedAndAmbiguousRequests() = runBlocking {
        for (body in listOf(
            "{", "[", "[".repeat(60) + "]".repeat(60),
            """{"id":1,"\u0069d":2,"method":"ping","jsonrpc":"2.0"}""",
            request("ping", """{"x":NaN}"""),
            request("ping", "null"),
            request("tools/call", """{"name":"missing"}"""),
            request("tools/call", """{"name":"foodus_probe","arguments":[]}"""),
            request("unknown"),
        )) {
            assertTrue("error" in protocol.response(body))
        }
    }

    @Test
    fun noSideEffectsFromNotificationsOrExtraArguments() = runBlocking {
        var calls = 0
        val tool = protocol.tools.single().copy(call = { calls++; it })
        val server = McpProtocol(listOf(tool))
        assertNull(server.handle("""{"jsonrpc":"2.0","method":"tools/call","params":{"name":"foodus_probe"}}"""))
        val body = request("tools/call", """{"name":"foodus_probe","arguments":{"extra":1}}""")
        assertEquals(JsonPrimitive(true), server.response(body).getValue("result").jsonObject["isError"])
        assertEquals(0, calls)
    }

    @Test
    fun hideExceptionDetailsAndPropagateCancellation() {
        runBlocking {
            val body = request("tools/call", """{"name":"foodus_probe"}""")
            val tool = protocol.tools.single().copy(call = { error("private detail") })
            val reply = McpProtocol(listOf(tool)).response(body)
            assertFalse(reply.toString().contains("private detail"))
            assertEquals(JsonPrimitive(true), reply.getValue("result").jsonObject["isError"])
            val cancelled = tool.copy(call = { throw CancellationException() })
            assertFailsWith<CancellationException> { McpProtocol(listOf(cancelled)).handle(body) }
        }
    }
}
