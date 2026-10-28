package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.model.ChatCompletionRequest
import com.maksimowiczm.foodyou.ai.infrastructure.model.ChatCompletionResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.TimeSource
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*

/** Shared opt-in vision/text transport. Its private client inherits no logging, retries or redirects. */
internal class NutritionAiTransport(
    engine: HttpClientEngine? = null,
    requestTimeoutMilliseconds: Long = 60_000,
) {
    init { require(requestTimeoutMilliseconds in 1..60_000) }
    private val configure: io.ktor.client.HttpClientConfig<*>.() -> Unit = {
        followRedirects = false
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = requestTimeoutMilliseconds
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 60_000
        }
    }
    private val client = if (engine == null) HttpClient(configure) else HttpClient(engine, configure)
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun close() = client.close()

    suspend fun complete(
        request: ChatCompletionRequest,
        config: AiRuntimeConfig,
        stage: CaptureStage,
        imageBytes: Long? = null,
    ): NutritionAiResponse {
        currentCoroutineContext().ensureActive()
        if (!config.isConfigured) return failure(stage, CaptureError.NOT_CONFIGURED)
        if (!NutritionAiPolicy.isValidConfig(config) || request.model != config.model ||
            stage == CaptureStage.OCR || imageBytes?.let { it < 0 } == true) {
            return failure(stage, CaptureError.INVALID_INPUT)
        }
        val started = Clock.System.now().toEpochMilliseconds()
        val elapsed = TimeSource.Monotonic.markNow()
        fun trace(status: CaptureCallStatus, response: ChatCompletionResponse? = null) = CaptureCallTrace(
            stage = stage,
            provider = CaptureProvider.CONFIGURED_AI,
            startedAtEpochMilliseconds = started,
            durationMilliseconds = elapsed.elapsedNow().inWholeMilliseconds.coerceAtLeast(0),
            status = status,
            model = config.model,
            usage = response?.usage?.let(NutritionAiUsage::tokens),
            estimatedCost = response?.usage?.let { NutritionAiUsage.cost(it, config.endpoint) },
            imageBytes = imageBytes,
        )
        return try {
            val encoded = json.encodeToString(request).encodeToByteArray()
            client.preparePost(config.endpoint) {
                bearerAuth(config.apiKey)
                contentType(ContentType.Application.Json)
                // Streaming request content is one-shot on the Android OkHttp engine; it cannot
                // replay a paid POST after the body has started transmitting.
                setBody(object : OutgoingContent.ReadChannelContent() {
                    override val contentType = ContentType.Application.Json
                    override val contentLength = encoded.size.toLong()
                    override fun readFrom(): ByteReadChannel = ByteReadChannel(encoded)
                })
            }.execute { response ->
                if (!response.status.isSuccess()) {
                    response.bodyAsChannel().cancel()
                    return@execute failure(stage, CaptureError.PROVIDER, trace(CaptureCallStatus.FAILURE))
                }
                val body = boundedBody(response)
                    ?: return@execute failure(stage, CaptureError.RESPONSE_PARSE, trace(CaptureCallStatus.FAILURE))
                currentCoroutineContext().ensureActive()
                val completion = try { json.decodeFromString<ChatCompletionResponse>(body) } catch (_: Exception) { null }
                    ?: return@execute failure(stage, CaptureError.RESPONSE_PARSE, trace(CaptureCallStatus.FAILURE))
                val content = completion.choices.firstOrNull()?.message?.content?.takeIf { it.isNotBlank() }
                    ?: return@execute failure(stage, CaptureError.RESPONSE_PARSE, trace(CaptureCallStatus.FAILURE, completion))
                // A malicious endpoint may echo its Authorization header into an otherwise valid result.
                if (content.contains(config.apiKey)) {
                    return@execute failure(stage, CaptureError.RESPONSE_PARSE, trace(CaptureCallStatus.FAILURE, completion))
                }
                currentCoroutineContext().ensureActive()
                NutritionAiResponse.Success(content, trace(CaptureCallStatus.SUCCESS, completion))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failure(stage, CaptureError.TRANSPORT, trace(CaptureCallStatus.FAILURE))
        }
    }

    private suspend fun boundedBody(response: HttpResponse): String? {
        val channel = response.bodyAsChannel()
        try {
            val declared = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            if (declared != null && (declared < 0 || declared > NutritionAiPolicy.MAX_RESPONSE_BYTES)) return null
            val bytes = ByteArray(NutritionAiPolicy.MAX_RESPONSE_BYTES + 1)
            var count = 0
            while (count < bytes.size) {
                val read = channel.readAvailable(bytes, count, bytes.size - count)
                if (read < 0) break
                count += read
            }
            if (count > NutritionAiPolicy.MAX_RESPONSE_BYTES) return null
            return try { bytes.decodeToString(0, count, throwOnInvalidSequence = true) } catch (_: Exception) { null }
        } finally {
            channel.cancel()
        }
    }

    private fun failure(stage: CaptureStage, error: CaptureError, trace: CaptureCallTrace? = null) =
        NutritionAiResponse.Failure(CaptureFailure(stage, error), trace)
}

internal sealed interface NutritionAiResponse {
    data class Success(val content: String, val trace: CaptureCallTrace) : NutritionAiResponse {
        override fun toString(): String = "NutritionAiResponse.Success(redacted)"
    }
    data class Failure(val failure: CaptureFailure, val trace: CaptureCallTrace? = null) : NutritionAiResponse
}

internal object NutritionAiPolicy {
    const val MAX_IMAGE_BYTES = 5_242_880
    const val MAX_RESPONSE_BYTES = 1_048_576
    const val MAX_CONTEXT_CHARACTERS = 32_768
    const val MAX_HINT_CHARACTERS = 8_192
    private val modelName = Regex("[A-Za-z0-9][A-Za-z0-9_./:@+-]{0,199}")

    fun isValidConfig(config: AiRuntimeConfig): Boolean =
        config.apiKey.length in 1..4096 && config.apiKey.all { it.code in 33..126 } &&
            modelName.matches(config.model) && !config.model.contains(config.apiKey) &&
            isValidEndpoint(config.endpoint)

    fun isValidEndpoint(endpoint: String): Boolean {
        if (endpoint.length > 2048 || !endpoint.startsWith("https://", ignoreCase = true) ||
            endpoint.any { it.isWhitespace() || it.isISOControl() } || '?' in endpoint || '#' in endpoint ||
            '\\' in endpoint) return false
        val authority = endpoint.substringAfter("://").substringBefore('/')
        if (authority.isBlank() || '@' in authority) return false
        return try {
            val url = Url(endpoint)
            url.protocol.name == "https" && url.host.isNotBlank() && url.user.isNullOrEmpty() &&
                url.password.isNullOrEmpty() && url.parameters.isEmpty() && url.fragment.isEmpty() &&
                url.port in 1..65535
        } catch (_: Exception) { false }
    }

    fun isValidImage(jpeg: ByteArray): Boolean = jpeg.size in 5..MAX_IMAGE_BYTES &&
        jpeg[0] == 0xff.toByte() && jpeg[1] == 0xd8.toByte() && jpeg[2] == 0xff.toByte() &&
        jpeg[jpeg.lastIndex - 1] == 0xff.toByte() && jpeg.last() == 0xd9.toByte()
}

/** Unknown or invalid metrics remain unavailable; totals are never manufactured from partial counts. */
internal object NutritionAiUsage {
    fun tokens(value: JsonElement): AiTokenUsage? {
        val usage = value as? JsonObject ?: return null
        val input = usage.nonNegativeLong("prompt_tokens")
        val output = usage.nonNegativeLong("completion_tokens")
        val total = usage.nonNegativeLong("total_tokens")?.takeUnless { candidate ->
            input?.let { candidate < it } == true || output?.let { candidate < it } == true ||
                (input != null && output != null &&
                    (input > Long.MAX_VALUE - output || candidate < input + output))
        }
        return if (input == null && output == null && total == null) null else AiTokenUsage(input, output, total)
    }

    fun cost(value: JsonElement, endpoint: String): EstimatedCallCost? {
        val usage = value as? JsonObject ?: return null
        // OpenRouter's usage.cost is a reported account charge in USD credits, not a guessed model price.
        // Arbitrary compatible endpoints do not inherit that currency/plan assumption.
        val url = runCatching { Url(endpoint) }.getOrNull() ?: return null
        if (url.protocol.name != "https" || url.port != 443 ||
            url.host != "openrouter.ai" || url.encodedPath != "/api/v1/chat/completions") return null
        val raw = usage["cost"] as? JsonPrimitive ?: return null
        if (raw.isString) return null
        val amount = raw.doubleOrNull?.takeIf { it.isFinite() && it >= 0 } ?: return null
        return EstimatedCallCost(amount, "USD", "OpenRouter response usage.cost (account charge; plan-specific); usage-accounting docs checked 2026-10-29")
    }

    private fun JsonObject.nonNegativeLong(name: String): Long? = (this[name] as? JsonPrimitive)
        ?.takeUnless { it.isString }?.longOrNull?.takeIf { it >= 0 }
}
