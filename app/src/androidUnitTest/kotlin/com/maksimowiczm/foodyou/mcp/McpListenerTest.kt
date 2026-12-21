package com.maksimowiczm.foodyou.mcp

import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URI
import kotlin.test.*
import kotlinx.coroutines.*

class McpListenerTest {
    @Test fun occupiedPortFailsStart() = runBlocking {
        ServerSocket(0).use { socket ->
            val listener = McpListener("127.0.0.1", socket.localPort, McpProtocol()) { true }
            try {
                val failure = assertFails { withTimeout(5000) { listener.start() } }
                assertTrue(generateSequence(failure) { it.cause }.any { it is java.net.BindException })
            } finally {
                listener.stop()
            }
        }
        Unit
    }

    @Test fun httpBoundaryAndShutdown() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val listener = McpListener("127.0.0.1", port, McpProtocol()) { it == "test" }
        val url = URI("http://127.0.0.1:$port/mcp").toURL()
        fun request(body: String, auth: Boolean = true): Int {
            val conn = url.openConnection() as HttpURLConnection
            try {
                conn.readTimeout = 4000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                if (auth) conn.setRequestProperty("Authorization", "test")

                conn.outputStream.use { it.write(body.toByteArray()) }
                return conn.responseCode
            } finally {
                conn.disconnect()
            }
        }
        listener.start()
        try {
            assertEquals(401, request("{}", auth = false))
            assertEquals(202, request("""{"jsonrpc":"2.0","method":"notifications/initialized"}"""))
            val ping = """{"jsonrpc":"2.0","id":1,"method":"ping"}"""
            assertEquals(200, request(ping))
            assertEquals(413, request(" ".repeat(2 * 1024 * 1024 + 1)))
            listener.revoke()
            assertEquals(503, request(ping))
        } finally {
            listener.stop()
        }
        assertFailsWith<java.io.IOException> { request("{}") }
        Unit
    }
}
