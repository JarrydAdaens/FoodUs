package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.CaptureCallStatus
import com.maksimowiczm.foodyou.ai.domain.CaptureCallTrace
import com.maksimowiczm.foodyou.ai.domain.CaptureError
import com.maksimowiczm.foodyou.ai.domain.CaptureFailure
import com.maksimowiczm.foodyou.ai.domain.CaptureProvider
import com.maksimowiczm.foodyou.ai.domain.CaptureStage
import com.maksimowiczm.foodyou.ai.domain.LabelTextUsability
import com.maksimowiczm.foodyou.ai.domain.OcrProvider
import com.maksimowiczm.foodyou.ai.domain.OcrResult
import com.maksimowiczm.foodyou.ai.domain.OcrRuntimeConfig
import com.maksimowiczm.foodyou.ai.domain.OcrTextExtractor
import com.maksimowiczm.foodyou.ai.domain.RecognisedLabelText
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.utils.io.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.TimeSource
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.*

/** Candidate OCR.space adapter. It owns its client so no logging/retry/redirect plugin is inherited. */
internal class OcrSpaceTextExtractor(
    engine: HttpClientEngine? = null,
    requestTimeoutMilliseconds: Long = 60_000,
) : OcrTextExtractor {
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

    /** Bind this lifecycle to the owning DI singleton; it does not close another component's client. */
    fun close() = client.close()

    override suspend fun extract(jpeg: ByteArray, config: OcrRuntimeConfig): OcrResult {
        currentCoroutineContext().ensureActive()
        if (!config.isConfigured) return failure(CaptureError.NOT_CONFIGURED)
        if (!OcrSpacePolicy.validInput(jpeg, config)) return failure(CaptureError.INVALID_INPUT)

        val started = Clock.System.now().toEpochMilliseconds()
        val elapsed = TimeSource.Monotonic.markNow()
        fun trace(status: CaptureCallStatus, processing: Long? = null) = CaptureCallTrace(
            stage = CaptureStage.OCR,
            provider = CaptureProvider.OCR_SPACE,
            startedAtEpochMilliseconds = started,
            durationMilliseconds = elapsed.elapsedNow().inWholeMilliseconds.coerceAtLeast(0),
            status = status,
            providerProcessingMilliseconds = processing,
            imageBytes = jpeg.size.toLong(),
        )

        return try {
            client.preparePost(config.endpoint) {
                header("apikey", config.apiKey)
                accept(ContentType.Application.Json)
                setBody(MultiPartFormDataContent(formData {
                    append("file", jpeg, Headers.build {
                        append(HttpHeaders.ContentType, ContentType.Image.JPEG.toString())
                        append(HttpHeaders.ContentDisposition, "filename=\"label.jpg\"")
                    })
                    append("OCREngine", "2")
                    append("language", "auto")
                    append("isOverlayRequired", "false")
                    append("isCreateSearchablePdf", "false")
                }))
            }.execute { response ->
                // Includes every redirect. Never send this credential to a Location destination.
                if (!response.status.isSuccess()) {
                    response.bodyAsChannel().cancel()
                    return@execute failure(CaptureError.PROVIDER, trace(CaptureCallStatus.FAILURE))
                }
                val body = readBoundedBody(response)
                    ?: return@execute failure(CaptureError.RESPONSE_PARSE, trace(CaptureCallStatus.FAILURE))
                currentCoroutineContext().ensureActive()
                val parsed = OcrSpaceResponseParser.parse(body, config.apiKey)
                currentCoroutineContext().ensureActive()
                when (parsed) {
                    is ParsedOcrSpace.Success -> OcrResult.Success(
                        RecognisedLabelText(parsed.text), parsed.processingMilliseconds,
                        trace(CaptureCallStatus.SUCCESS, parsed.processingMilliseconds),
                    )
                    is ParsedOcrSpace.Failure -> failure(parsed.error, trace(CaptureCallStatus.FAILURE))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Never return exception messages, URLs or provider bodies (which may echo the key).
            failure(CaptureError.TRANSPORT, trace(CaptureCallStatus.FAILURE))
        }
    }

    private suspend fun readBoundedBody(response: HttpResponse): String? {
        val channel = response.bodyAsChannel()
        try {
            val declared = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            if (declared != null && (declared < 0 || declared > OcrSpacePolicy.MAX_RESPONSE_BYTES)) return null
            // One sentinel byte distinguishes the allowed boundary from an oversized chunked body.
            val bytes = ByteArray(OcrSpacePolicy.MAX_RESPONSE_BYTES + 1)
            var count = 0
            while (count < bytes.size) {
                val read = channel.readAvailable(bytes, count, bytes.size - count)
                if (read == -1) break
                count += read
            }
            if (count > OcrSpacePolicy.MAX_RESPONSE_BYTES) return null
            return try {
                bytes.decodeToString(0, count, throwOnInvalidSequence = true)
            } catch (_: Exception) {
                null
            }
        } finally {
            channel.cancel()
        }
    }

    private fun failure(error: CaptureError, trace: CaptureCallTrace? = null) =
        OcrResult.Failure(CaptureFailure(CaptureStage.OCR, error), trace)
}

/** Adapter-local safety bounds, not a domain assertion about every subscription tier. */
internal object OcrSpacePolicy {
    const val DEFAULT_ENDPOINT = "https://api.ocr.space/parse/image"
    const val MAX_IMAGE_BYTES = 1_000_000
    const val MAX_RESPONSE_BYTES = 1_048_576
    const val MAX_TEXT_CHARACTERS = 65_536

    fun isValidEndpoint(endpoint: String): Boolean {
        if (endpoint.length > 2048 || !endpoint.startsWith("https://", ignoreCase = true) ||
            endpoint.any { it.isWhitespace() || it.isISOControl() } || '?' in endpoint || '#' in endpoint ||
            '\\' in endpoint) return false
        // Ktor supplies a default host for an empty authority; reject it before URL normalisation.
        val authority = endpoint.substringAfter("://").substringBefore('/')
        if (authority.isBlank() || '@' in authority) return false
        return try {
            val url = Url(endpoint)
            url.protocol.name == "https" && url.host.isNotBlank() &&
                url.user.isNullOrEmpty() && url.password.isNullOrEmpty() && url.parameters.isEmpty() &&
                url.fragment.isEmpty() && url.port in 1..65535
        } catch (_: Exception) {
            false
        }
    }

    fun validInput(jpeg: ByteArray, config: OcrRuntimeConfig): Boolean =
        config.provider == OcrProvider.OCR_SPACE && isValidEndpoint(config.endpoint) &&
            config.apiKey.length in 1..2048 && config.apiKey.all { it.code in 33..126 } &&
            jpeg.size in 5..MAX_IMAGE_BYTES && jpeg[0] == 0xff.toByte() && jpeg[1] == 0xd8.toByte() &&
            jpeg[2] == 0xff.toByte() && jpeg[jpeg.lastIndex - 1] == 0xff.toByte() && jpeg.last() == 0xd9.toByte()
}

/** Provider DTOs and raw errors never escape this adapter. */
internal sealed interface ParsedOcrSpace {
    data class Success(val text: String, val processingMilliseconds: Long?) : ParsedOcrSpace {
        override fun toString(): String = "ParsedOcrSpace.Success(redacted)"
    }
    data class Failure(val error: CaptureError) : ParsedOcrSpace
}

internal object OcrSpaceResponseParser {
    fun parse(body: String, apiKey: String): ParsedOcrSpace {
        if (body.length > OcrSpacePolicy.MAX_RESPONSE_BYTES) return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        return try {
            parseObject(Json.parseToJsonElement(body) as? JsonObject
                ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE), apiKey)
        } catch (_: Exception) {
            ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        }
    }

    private fun parseObject(root: JsonObject, apiKey: String): ParsedOcrSpace {
        val providerCode = root["OCRExitCode"].integer()
            ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        val errored = root["IsErroredOnProcessing"].booleanValue()
            ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        if (providerCode != 1 || errored || root.hasError())
            return ParsedOcrSpace.Failure(CaptureError.PROVIDER)
        val files = root["ParsedResults"] as? JsonArray
            ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        if (files.isEmpty() || files.size > 8) return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        val texts = mutableListOf<String>()
        for (element in files) {
            val file = element as? JsonObject ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
            val fileCode = file["FileParseExitCode"].integer()
                ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
            if (fileCode != 1 || file.hasError()) return ParsedOcrSpace.Failure(CaptureError.PROVIDER)
            val text = (file["ParsedText"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                ?: return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
            if (text.isBlank()) return ParsedOcrSpace.Failure(CaptureError.UNUSABLE_TEXT)
            texts.add(text)
        }
        val text = texts.joinToString("\n").trim()
        if (text.length > OcrSpacePolicy.MAX_TEXT_CHARACTERS ||
            apiKey.isNotEmpty() && text.contains(apiKey)) return ParsedOcrSpace.Failure(CaptureError.RESPONSE_PARSE)
        if (!LabelTextUsability.isUsable(text)) return ParsedOcrSpace.Failure(CaptureError.UNUSABLE_TEXT)
        val processing = (root["ProcessingTimeInMilliseconds"] as? JsonPrimitive)?.content?.toLongOrNull()
            ?.takeIf { it >= 0 }
        return ParsedOcrSpace.Success(text, processing)
    }

    private fun JsonElement?.integer(): Int? = (this as? JsonPrimitive)?.content?.toIntOrNull()
    private fun JsonElement?.booleanValue(): Boolean? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull
    private fun JsonObject.hasError(): Boolean = listOf("ErrorMessage", "ErrorDetails").any { name ->
        when (val value = this[name]) {
            null, JsonNull -> false
            is JsonPrimitive -> value.content.isNotBlank()
            is JsonArray -> value.any { it != JsonNull && (it !is JsonPrimitive || it.content.isNotBlank()) }
            else -> true
        }
    }
}
