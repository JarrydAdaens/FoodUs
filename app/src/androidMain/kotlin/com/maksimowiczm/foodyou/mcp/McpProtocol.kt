package com.maksimowiczm.foodyou.mcp

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.*

data class McpTool(
    val name: String,
    val description: String,
    val schema: JsonObject,
    val call: suspend (JsonObject) -> JsonObject,
)

/** Only constant public error codes belong here. Never pass exception messages or input. */
class McpToolError(val code: String) : Exception() {
    init { require(code.matches(Regex("[a-zA-Z_][a-zA-Z_0-9]{0,63}"))) }
}

private val emptyObject = JsonObject(emptyMap())
private val probe = McpTool(
    "foodus_probe",
    "Check connectivity without reading or changing any app data.",
    buildJsonObject {
        put("type", "object")
        put("properties", emptyObject)
        put("additionalProperties", false)
    },
) {
    require(it.isEmpty())
    buildJsonObject { put("ok", true) }
}

/** Stateless MCP. Transport owns access checks, request size, cancellation and HTTP status. */
class McpProtocol(val tools: List<McpTool> = listOf(probe)) {
    private val byName = tools.associateBy { it.name }.also { require(it.size == tools.size) }

    suspend fun handle(body: String): String? {
        val value = try {
            validateTokens(body)
            Json.parseToJsonElement(body)
        } catch (_: IllegalArgumentException) {
            return error(JsonNull, -32700, "Parse error")
        }
        val request = value as? JsonObject
        val method = request?.string("method")
        if (request == null || method == null || request.string("jsonrpc") != "2.0") {
            return error(JsonNull, -32600, "Invalid request")
        }
        // Notifications must never execute tools, even when their method is tools/call.
        val id = request["id"] ?: return null
        if (id !is JsonPrimitive || (!id.isString && id.longOrNull == null)) {
            return error(JsonNull, -32600, "Invalid request")
        }
        val params = (request["params"] ?: emptyObject) as? JsonObject
            ?: return invalidParams(id)
        val result = when (method) {
            "initialize" -> initialize(params.string("protocolVersion") ?: return invalidParams(id))
            "ping" -> emptyObject
            "tools/list" -> buildJsonObject {
                putJsonArray("tools") {
                    byName.values.forEach {
                        addJsonObject {
                            put("name", it.name)
                            put("description", it.description)
                            put("inputSchema", it.schema)
                        }
                    }
                }
            }
            "tools/call" -> {
                val tool = byName[params.string("name")] ?: return invalidParams(id)
                val args = (params["arguments"] ?: emptyObject) as? JsonObject
                    ?: return invalidParams(id)
                invoke(tool, args)
            }
            else -> return error(id, -32601, "Method not found")
        }
        return reply(id, "result", result)
    }

    private fun initialize(version: String) = buildJsonObject {
        val supported = setOf("2025-03-26", "2025-06-18", "2025-11-25")
        put("protocolVersion", if (version in supported) version else "2025-11-25")
        putJsonObject("capabilities") { put("tools", emptyObject) }
        putJsonObject("serverInfo") {
            put("name", "FoodUs")
            put("version", "1.0")
        }
    }

    private suspend fun invoke(tool: McpTool, args: JsonObject): JsonObject = try {
        val properties = tool.schema["properties"] as? JsonObject
        if (tool.schema["additionalProperties"] == JsonPrimitive(false)) {
            require(args.keys.all { properties?.containsKey(it) == true })
        }
        (tool.schema["required"] as? JsonArray)?.forEach { require(it.jsonPrimitive.content in args) }
        args.forEach { (key, value) ->
            val type = properties?.get(key)?.jsonObject?.get("type")?.jsonPrimitive?.content
            val literal = (value as? JsonPrimitive)?.takeUnless { it.isString }
            require(when (type) {
                "integer" -> literal?.longOrNull != null
                "number" -> literal?.doubleOrNull?.isFinite() == true
                "boolean" -> literal?.booleanOrNull != null
                "string" -> value is JsonPrimitive && value.isString
                "array" -> value is JsonArray && value.size <= 500 && value.all { it is JsonObject }
                "object" -> value is JsonObject
                else -> type == null
            })
        }
        toolResult(tool.call(args), false)
    } catch (e: CancellationException) {
        throw e
    } catch (e: McpToolError) {
        failure(e.code)
    } catch (_: IllegalArgumentException) {
        failure("invalid_arguments")
    } catch (_: Exception) {
        failure("operation_failed")
    }

    private fun failure(code: String) = toolResult(buildJsonObject { put("error", code) }, true)

    private fun toolResult(data: JsonObject, failed: Boolean) = buildJsonObject {
        put("isError", failed)
        put("structuredContent", data)
        putJsonArray("content") {
            addJsonObject {
                put("type", "text")
                put("text", data.toString())
            }
        }
    }

    private fun invalidParams(id: JsonPrimitive) = error(id, -32602, "Invalid params")

    private fun error(id: JsonPrimitive, code: Int, message: String) =
        reply(id, "error", buildJsonObject {
            put("code", code)
            put("message", message)
        })

    private fun reply(id: JsonPrimitive, field: String, data: JsonObject) =
        buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            put(field, data)
        }.toString()

    private fun JsonObject.string(key: String) =
        (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content
}

// JsonElement can retain unquoted literals and coalesce duplicate keys. Reject ambiguous
// input before materializing the tree, and limit recursion regardless of the HTTP byte limit.
private val number = Regex("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?")
private const val spaces = " \t\r\n"

private fun validateTokens(text: String) {
    var tokens = 0
    var index = 0
    val keys = ArrayDeque<MutableSet<String>>()
    while (index < text.length) {
        if (text[index] !in spaces) require(++tokens <= 50000)
        val start = index
        when (text[index++]) {
            in spaces, ',', ':' -> Unit
            '{', '[' -> {
                require(keys.size < 48)
                keys.addLast(mutableSetOf())
            }
            '}', ']' -> require(keys.removeLastOrNull() != null)
            '"' -> {
                while (index < text.length && text[index] != '"') {
                    require(text[index].code >= 32)
                    if (text[index++] == '\\') index++
                }
                require(index < text.length)
                val end = ++index
                while (index < text.length && text[index] in spaces) index++
                if (text.getOrNull(index) == ':') {
                    val key = Json.decodeFromString<String>(text.substring(start, end))
                    require(keys.lastOrNull()?.add(key) == true)
                }
            }
            else -> {
                while (index < text.length && text[index] !in " \t\r\n,]}") index++
                val token = text.substring(start, index)
                require(token == "true" || token == "false" || token == "null" || number.matches(token))
            }
        }
    }
    require(keys.isEmpty())
}
