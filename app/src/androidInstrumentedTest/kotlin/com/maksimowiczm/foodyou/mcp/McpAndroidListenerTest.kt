package com.maksimowiczm.foodyou.mcp

import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercise Ktor's Android startup path after shrinking, without exposing diary tools or the LAN. */
class McpAndroidListenerTest {
    @Test fun loopbackPing() = runBlocking {
        val host = "127.0.0.1"
        val port = ServerSocket(0, 1, java.net.InetAddress.getByName(host)).use { it.localPort }
        val listener = McpListener(host, port, McpProtocol()) { true }
        try {
            listener.start()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 3000)
                socket.soTimeout = 5000
                val body = """{"jsonrpc":"2.0","id":1,"method":"ping"}"""
                val request = "POST /mcp HTTP/1.1\r\nHost: $host:$port\r\n" +
                    "Content-Type: application/json\r\nContent-Length: ${body.length}\r\n" +
                    "Connection: close\r\n\r\n$body"
                socket.getOutputStream().write(request.encodeToByteArray())
                val response = socket.getInputStream().bufferedReader().readText()
                assertTrue(response.startsWith("HTTP/1.1 200 "))
                assertTrue(response.contains("\"result\""))
            }
        } finally {
            listener.stop()
        }
    }
}
