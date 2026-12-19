package com.maksimowiczm.foodyou.mcp

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.*
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import java.util.concurrent.atomic.AtomicBoolean

private const val BODY_LIMIT = 2 * 1024 * 1024

/** One listener per binding. Stop revokes new calls before waiting for in-flight work. */
internal class McpListener(
    host: String,
    port: Int,
    private val protocol: McpProtocol,
    private val exports: McpExports? = null,
    private val authorized: (String?) -> Boolean,
) {
    private val accepting = AtomicBoolean(true)
    private val capacity = Semaphore(4)
    private val authority = "$host:$port"
    // CIO rethrows a failed bind from its root job in addition to failing startSuspend.
    private val scope = CoroutineScope(Dispatchers.IO + CoroutineExceptionHandler { _, _ -> revoke() })
    private val engine = scope.embeddedServer(CIO, host = host, port = port) {
        routing {
            post("/mcp") {
                if (!admit(call)) return@post
                if (!capacity.tryAcquire()) {
                    call.respond(HttpStatusCode.TooManyRequests)
                    return@post
                }
                try {
                    serve(call)
                } finally {
                    capacity.release()
                }
            }
            get("/exports/{id}") {
                if (!admit(call)) return@get
                val store = exports ?: return@get call.respond(HttpStatusCode.NotFound)
                if (!capacity.tryAcquire()) return@get call.respond(HttpStatusCode.TooManyRequests)
                try {
                    val id = call.parameters["id"].orEmpty()
                    val file = store.acquire(id) ?: return@get call.respond(HttpStatusCode.Gone)
                    try {
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.response.header(HttpHeaders.ContentDisposition, "attachment; filename=" + file.name)
                        call.respondOutputStream(ContentType.Application.OctetStream, contentLength = file.length()) {
                            withContext(Dispatchers.IO) { file.inputStream().use { it.copyTo(this@respondOutputStream) } }
                        }
                    } finally {
                        store.release(id)
                    }
                } finally {
                    capacity.release()
                }
            }
            get("/mcp") { call.respond(HttpStatusCode.MethodNotAllowed) }
        }
    }

    private suspend fun admit(call: ApplicationCall): Boolean {
        val headers = call.request.headers
        val rejection = when {
            !accepting.get() -> HttpStatusCode.ServiceUnavailable
            headers[HttpHeaders.Origin] != null ||
                headers.getAll(HttpHeaders.Host) != listOf(authority) -> HttpStatusCode.Forbidden
            !authorized(headers.getAll(HttpHeaders.Authorization)?.singleOrNull()) -> HttpStatusCode.Unauthorized
            else -> return true
        }
        call.respond(rejection)
        return false
    }

    private suspend fun serve(call: ApplicationCall) {
        if (call.request.headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim()
                ?.equals("application/json", ignoreCase = true) != true) {
            return call.respond(HttpStatusCode.UnsupportedMediaType)
        }
        val bytes = withTimeoutOrNull(15_000) {
            call.receiveChannel().readRemaining(BODY_LIMIT + 1L).readByteArray()
        } ?: return call.respond(HttpStatusCode.RequestTimeout)
        if (bytes.size > BODY_LIMIT) return call.respond(HttpStatusCode.PayloadTooLarge)
        val body = try {
            bytes.decodeToString(throwOnInvalidSequence = true)
        } catch (_: java.nio.charset.CharacterCodingException) {
            return call.respond(HttpStatusCode.BadRequest)
        }
        if (!accepting.get()) return call.respond(HttpStatusCode.ServiceUnavailable)
        val action = ReplyAction()
        val reply = withContext(Dispatchers.IO + action) { protocol.handle(body) }
        call.response.header(HttpHeaders.CacheControl, "no-store")
        try {
            if (reply == null) call.respond(HttpStatusCode.Accepted)
            else call.respondText(reply, ContentType.Application.Json)
        } finally {
            action.afterSend?.invoke()
        }
    }

    suspend fun start() {
        engine.startSuspend(wait = false)
        engine.engine.resolvedConnectors()
    }

    fun revoke() = accepting.set(false)

    suspend fun stop() {
        revoke()
        try {
            engine.stopSuspend(500, 3000)
        } finally {
            scope.cancel()
        }
    }
}
