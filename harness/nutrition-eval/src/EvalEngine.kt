package com.maksimowiczm.foodyou.nutritioneval

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.*
import io.ktor.client.engine.*
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.io.readByteArray
import kotlinx.serialization.json.*

internal data class RawCall(val requestSha256: String, val responseBody: String?, val status: Int?)

/** Capture only controlled fixture outputs. Never persist headers or unbounded/error bodies. */
@OptIn(InternalAPI::class)
internal class EvalEngine(private val offline: Boolean, private val label: Boolean, private val ocr: Boolean) :
    HttpClientEngineBase("nutrition-evaluation") {
    init { created++ }
    companion object { var created: Int = 0; private set }
    override val config = HttpClientEngineConfig()
    override val supportedCapabilities: Set<HttpClientEngineCapability<out Any>> = setOf(HttpTimeoutCapability)
    private val delegate: HttpClientEngine? = if (offline) null else OkHttp.create()
    val calls = mutableListOf<RawCall>()
    val requestBodies = mutableListOf<String>()
    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        val bytes = bodyBytes(data.body)
        if (offline) requestBodies.add(bytes.decodeToString())
        val requestHash = hash(bytes)
        val response = if (offline) HttpResponseData(HttpStatusCode.OK, GMTDate(),
            headersOf(HttpHeaders.ContentType, "application/json"), HttpProtocolVersion.HTTP_1_1,
            ByteReadChannel(mockBody(bytes.decodeToString())), callContext()) else try { delegate!!.execute(data) } catch (e: Throwable) {
            calls.add(RawCall(requestHash, null, null))
            throw e
        }
        val channel = response.body as? ByteReadChannel ?: throw EvalFailure(4, "UNSUPPORTED_ENGINE_BODY")
        val body = ByteArray(1_048_577)
        var count = 0
        try {
            while (count < body.size) {
                val n = channel.readAvailable(body, count, body.size - count)
                if (n < 0) break
                count += n
            }
        } finally { channel.cancel() }
        val raw = if (count <= 1_048_576 && response.statusCode.isSuccess())
            runCatching { body.decodeToString(0, count, throwOnInvalidSequence = true) }.getOrNull()?.takeIf { runCatching { wireJson.parseToJsonElement(it) }.isSuccess } else null
        calls.add(RawCall(requestHash, raw, response.statusCode.value))
        return HttpResponseData(response.statusCode, response.requestTime, response.headers,
            response.version, ByteReadChannel(body.copyOf(count)), callContext())
    }
    override fun close() { delegate?.close(); super.close() }
    private fun mockBody(request: String): String {
        if (ocr) return buildJsonObject {
            put("OCRExitCode", 1); put("IsErroredOnProcessing", false); put("ProcessingTimeInMilliseconds", "7")
            put("ParsedResults", buildJsonArray { add(buildJsonObject { put("FileParseExitCode", 1); put("ParsedText", MOCK_TEXT) }) })
        }.toString()
        val content = when {
            request.contains("untrusted_ocr_text") || request.contains("evaluation-vision-label-1") -> MOCK_LABEL
            label -> "{\"mode\":\"nutrition_label\"}"
            else -> "{\"mode\":\"food_estimate\",\"foods\":[{\"name\":\"Fixture food\",\"calories\":100,\"protein\":2}]}"
        }
        return buildJsonObject {
            put("choices", buildJsonArray { add(buildJsonObject { put("message", buildJsonObject { put("content", content) }) }) })
            put("usage", buildJsonObject { put("prompt_tokens", 100); put("completion_tokens", 20); put("total_tokens", 120) })
        }.toString()
    }
}
internal const val MOCK_TEXT = "Per 100 g\nProtein 0 g\nEnergy 100 kcal"
internal const val MOCK_LABEL = "{\"schema\":\"nutrition-capture-1\",\"name\":null,\"basis\":{\"kind\":\"metric\",\"amount\":100,\"unit\":\"g\",\"source\":\"Per 100 g\",\"column\":0,\"servingMetric\":null},\"facts\":[{\"field\":\"Proteins\",\"value\":0,\"unit\":\"g\",\"source\":\"Protein 0 g\"},{\"field\":\"Energy\",\"value\":100,\"unit\":\"kcal\",\"source\":\"Energy 100 kcal\"}]}"
internal suspend fun bodyBytes(body: OutgoingContent): ByteArray = when (body) {
    is OutgoingContent.ReadChannelContent -> body.readFrom().readRemaining().readByteArray()
    is OutgoingContent.ByteArrayContent -> body.bytes()
    is OutgoingContent.WriteChannelContent -> coroutineScope {
        val channel = ByteChannel()
        val job = launch { try { body.writeTo(channel); channel.flushAndClose() } catch (e: Throwable) { channel.cancel(e); throw e } }
        val result = channel.readRemaining().readByteArray()
        job.join()
        result
    }
    else -> throw EvalFailure(4, "UNSUPPORTED_REQUEST_BODY")
}
internal fun rawCompletion(calls: List<RawCall>): JsonElement? = calls.lastOrNull()?.responseBody?.let {
    runCatching {
        val body = wireJson.parseToJsonElement(it).jsonObject
        wireJson.parseToJsonElement(body.getValue("choices").jsonArray.first().jsonObject.getValue("message")
            .jsonObject.getValue("content").jsonPrimitive.content)
    }.getOrNull()
}
