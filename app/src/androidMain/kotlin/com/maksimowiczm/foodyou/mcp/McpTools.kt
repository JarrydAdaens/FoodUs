package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.app.BuildConfig
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.koin.core.Koin

internal typealias Handler = suspend (JsonObject) -> JsonObject

/** A trailing ? on a field name denotes optional input. */
internal fun schema(vararg fields: Pair<String, String>) = buildJsonObject {
    put("type", "object")
    put("additionalProperties", false)
    putJsonObject("properties") {
        fields.forEach { (key, type) ->
            putJsonObject(key.removeSuffix("?")) {
                put("type", type)
                if (type == "array") putJsonObject("items") { put("type", "object") }
                if (key == "operationId") put("description", "Unique UUID. Keep unchanged on retries.")
            }
        }
    }
    putJsonArray("required") {
        fields.filterNot { it.first.endsWith('?') }.forEach { add(it.first) }
    }
}

internal fun JsonObject.text(key: String, max: Int = 256): String =
    requireNotNull((get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content)
        .also { require(it.isNotBlank() && it.length <= max && '\u0000' !in it) }

internal fun JsonObject.id(key: String = "id"): Long =
    getValue(key).jsonPrimitive.long.also { require(it > 0) }

internal fun JsonObject.number(key: String): Double =
    getValue(key).jsonPrimitive.double.also { require(it.isFinite()) }

internal fun JsonObject.date(key: String = "date") =
    kotlinx.datetime.LocalDate.parse(text(key, 10)).also { require(it.year in 1..9999) }

internal fun <T> List<T>.page(args: JsonObject): List<T> {
    val offset = args["offset"]?.jsonPrimitive?.int ?: 0
    val limit = args["limit"]?.jsonPrimitive?.int ?: 25
    require(offset in 0..1_000_000 && limit in 1..100)
    return drop(offset).take(limit)
}

internal val paging = arrayOf("offset?" to "integer", "limit?" to "integer")

internal fun tool(name: String, description: String, vararg fields: Pair<String, String>, call: Handler) =
    McpTool(name, description, schema(*fields), call)

internal class McpTools(val koin: Koin, private val externalAllowed: Boolean = false) {
    fun checkProviderAccess() {
        if (!externalAllowed) throw McpToolError("enable_providers_on_phone")
    }
    private val ledger by lazy { McpLedger(koin.get()) }
    val tasks = McpTasks()

    fun mutation(name: String, description: String, vararg fields: Pair<String, String>, call: Handler) =
        tool(name, description, "operationId" to "string", *fields) { args ->
            ledger.execute(name, args) { call(args) }
        }

    fun protocol(server: McpController? = null): McpProtocol {
        val context = tool("foodus_get_context", "Local calendar, versions and measurement conventions.") {
            buildJsonObject {
                put("version", BuildConfig.FORK_VERSION_NAME)
                put("serverVersion", "1.0")
                put("date", LocalDate.now().toString())
                put("timeZone", ZoneId.systemDefault().id)
                put("measurements", "g, ml or servings as declared by each tool")
                put("nutrition", "kcal and grams. Product facts per 100 g/ml or reference serving.")
            }
        }
        return McpProtocol(
            McpProtocol().tools + context + tasks.tools() + libraryTools() + diaryTools() +
                mealTools() + searchTools() + promotionTools() + appearanceTools() + settingsTools() + additionalTools() + fileTools() +
                (server?.let { serverTools(it) + it.exports.tools(tasks) } ?: emptyList())
        )
    }
}

/** Long reads/exports run outside HTTP request lifetimes, with bounded in-memory results. */
internal class McpTasks {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private class Task(val job: Job, @Volatile var result: JsonObject? = null)
    private val entries = linkedMapOf<String, Task>()

    @Synchronized fun start(block: suspend () -> JsonObject): JsonObject {
        if (!scope.isActive || entries.values.count { !it.job.isCompleted } >= 2) throw McpToolError("busy")
        if (entries.size >= 16) entries.remove(entries.entries.first { it.value.job.isCompleted }.key)
        val id = UUID.randomUUID().toString()
        lateinit var task: Task
        val job = scope.launch(start = CoroutineStart.LAZY) {
            task.result = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                buildJsonObject { put("error", (e as? McpToolError)?.code ?: "operation_failed") }
            }
        }
        task = Task(job)
        entries[id] = task
        job.start()
        return status(id, false)
    }

    @Synchronized private fun status(id: String, cancel: Boolean): JsonObject {
        val task = entries[id] ?: throw McpToolError("unknown_task")
        if (cancel) task.job.cancel()
        return buildJsonObject {
            put("taskId", id)
            when {
                task.job.isCancelled -> put("status", "cancelled")
                !task.job.isCompleted -> put("status", "running")
                else -> {
                    val result = requireNotNull(task.result)
                    put("status", if ("error" in result) "failed" else "complete")
                    put("result", result)
                }
            }
        }
    }

    fun tools() = listOf(
        tool("task_status", "Fetch a long task result before Stop.", "taskId" to "string") { status(it.text("taskId"), false) },
        tool("task_cancel", "Cancel a long task.", "taskId" to "string") { status(it.text("taskId"), true) },
    )

    fun close() = scope.cancel()
    suspend fun join() = scope.coroutineContext.job.join()
}
