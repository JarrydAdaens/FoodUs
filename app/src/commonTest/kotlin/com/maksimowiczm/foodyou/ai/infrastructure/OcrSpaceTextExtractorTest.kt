package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineCapability
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.plugins.HttpTimeoutCapability
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.io.readByteArray

/** All requests use an in-process HTTP engine; no provider credential/network/image is needed. */
class OcrSpaceTextExtractorTest {
    @Test fun multipartHeaderPolicyAndUsableResponseArePreserved() = runBlocking {
        val engine = FixtureEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals(CONFIG.endpoint, request.url.toString())
            assertEquals(KEY, request.headers["apikey"])
            assertNull(request.headers[HttpHeaders.Authorization])
            assertFalse(request.url.toString().contains(KEY))
            val body = ByteChannel()
            val writing = launch {
                (request.body as OutgoingContent.WriteChannelContent).writeTo(body)
                body.flushAndClose()
            }
            val multipart = body.readRemaining().readByteArray().decodeToString()
            writing.join()
            assertTrue(Regex("name=\"?file\"?").containsMatchIn(multipart))
            assertTrue(multipart.contains("filename=\"label.jpg\""))
            assertTrue(multipart.contains("image/jpeg"))
            for ((name, value) in listOf("OCREngine" to "2", "language" to "auto",
                "isOverlayRequired" to "false", "isCreateSearchablePdf" to "false")) {
                val field = Regex("name=\"?$name\"?[^\\r\\n]*\\r\\n(?:[^\\r\\n]+\\r\\n)*\\r\\n([^\\r\\n]*)").find(multipart)
                assertEquals(value, assertNotNull(field).groupValues[1])
            }
            assertFalse(multipart.contains(KEY))
            FixtureResponse(body = success("Protein 0 g\nEnergy 100 kJ", processing = "321"))
        }
        withAdapter(engine) { adapter ->
            val result = assertIs<OcrResult.Success>(adapter.extract(JPEG, CONFIG))
            assertEquals("Protein 0 g\nEnergy 100 kJ", result.content.text)
            assertEquals(321L, result.processingMilliseconds)
            val trace = assertNotNull(result.trace)
            assertEquals(CaptureStage.OCR, trace.stage)
            assertEquals(CaptureCallStatus.SUCCESS, trace.status)
            assertEquals(JPEG.size.toLong(), trace.imageBytes)
            assertEquals(321L, trace.providerProcessingMilliseconds)
            assertNull(trace.usage)
            assertNull(trace.model)
            assertNull(trace.estimatedCost)
            assertFalse(result.toString().contains("Protein"))
            assertEquals(1, engine.calls)
        }
    }

    @Test fun missingConfigurationAndUnsafeEndpointsNeverMakeARequest() = runBlocking {
        val engine = FixtureEngine { error("Unexpected HTTP request") }
        withAdapter(engine) { adapter ->
            assertFailure(CaptureError.NOT_CONFIGURED, adapter.extract(JPEG, CONFIG.copy(apiKey = "")))
            for (endpoint in listOf("http://example.test/ocr", "https://user:pass@example.test/ocr",
                "https://example.test/ocr?apikey=secret", "https://example.test/ocr?",
                "https://example.test/ocr#fragment", "https://example.test/ocr#",
                "https://example.test/ocr\n", "https:///", "not a url")) {
                val result = adapter.extract(JPEG, CONFIG.copy(endpoint = endpoint))
                assertFailure(CaptureError.INVALID_INPUT, result)
                assertNull((result as OcrResult.Failure).trace)
            }
            assertFailure(CaptureError.INVALID_INPUT, adapter.extract(JPEG, CONFIG.copy(apiKey = "key\r\nheader")))
            assertEquals(0, engine.calls)
        }
    }

    @Test fun invalidAndOversizedImagesNeverReachTheProvider() = runBlocking {
        val engine = FixtureEngine { error("Unexpected HTTP request") }
        withAdapter(engine) { adapter ->
            for (bytes in listOf(byteArrayOf(), byteArrayOf(1, 2, 3, 4, 5),
                JPEG.copyOf(JPEG.size - 1), ByteArray(OcrSpacePolicy.MAX_IMAGE_BYTES + 1))) {
                assertFailure(CaptureError.INVALID_INPUT, adapter.extract(bytes, CONFIG))
            }
            assertEquals(0, engine.calls)
        }
    }

    @Test fun explicitConfigurationTestCanExtractWhileAutomaticOcrIsDisabled() = runBlocking {
        val engine = FixtureEngine { FixtureResponse(body = success("Fat 0 g")) }
        withAdapter(engine) { adapter ->
            assertIs<OcrResult.Success>(adapter.extract(JPEG, CONFIG.copy(enabled = false)))
            assertEquals(1, engine.calls)
        }
    }

    @Test fun redirectIsRejectedWithoutForwardingTheKey() = runBlocking {
        val engine = FixtureEngine {
            FixtureResponse(HttpStatusCode.TemporaryRedirect, "", headers = headersOf(HttpHeaders.Location, "https://other.test/ocr"))
        }
        withAdapter(engine) { adapter ->
            assertFailure(CaptureError.PROVIDER, adapter.extract(JPEG, CONFIG))
            assertEquals(1, engine.calls)
        }
    }

    @Test fun providerAndPerFileFailuresDiscardAllPartialText() = runBlocking {
        val bodies = listOf(
            success("Protein 10 g").replace("\"OCRExitCode\":1", "\"OCRExitCode\":2"),
            success("Protein 10 g").replace("\"IsErroredOnProcessing\":false", "\"IsErroredOnProcessing\":true"),
            success("Protein 10 g").replace("\"FileParseExitCode\":1", "\"FileParseExitCode\":-10"),
            success("Protein 10 g").replace("\"ErrorMessage\":null", "\"ErrorMessage\":\"$KEY\""),
            """{"OCRExitCode":1,"IsErroredOnProcessing":false,"ParsedResults":[{"FileParseExitCode":1,"ParsedText":"Protein 1 g"},{"FileParseExitCode":-20,"ParsedText":"Fat 2 g"}]}""",
        )
        for (body in bodies) {
            val engine = FixtureEngine { FixtureResponse(body = body) }
            withAdapter(engine) { adapter ->
                val failure = adapter.extract(JPEG, CONFIG)
                assertFailure(CaptureError.PROVIDER, failure)
                assertFalse(failure.toString().contains(KEY))
                assertFalse(failure.toString().contains("Protein"))
                assertEquals(1, engine.calls)
            }
        }
    }

    @Test fun malformedResponsesAndInvalidTextTypesFailSafely() = runBlocking {
        for (body in listOf("not json $KEY", "[]", "{}",
            """{"OCRExitCode":1,"IsErroredOnProcessing":false,"ParsedResults":[]}""",
            success("Protein 1 g").replace("\"ParsedText\":\"Protein 1 g\"", "\"ParsedText\":123"))) {
            val engine = FixtureEngine { FixtureResponse(body = body) }
            withAdapter(engine) { adapter ->
                val failure = assertIs<OcrResult.Failure>(adapter.extract(JPEG, CONFIG))
                assertTrue(failure.failure.error in setOf(CaptureError.RESPONSE_PARSE, CaptureError.PROVIDER))
                assertFalse(failure.toString().contains(KEY))
            }
        }
    }

    @Test fun emptyBrandOnlyAndNonNutritionTextCannotReachAParser() = runBlocking {
        for (text in listOf("", "  ", "Synthetic Brand", "Synthetic Brand 100 g", "Fat free 100g")) {
            val engine = FixtureEngine { FixtureResponse(body = success(text)) }
            withAdapter(engine) { adapter ->
                assertFailure(CaptureError.UNUSABLE_TEXT, adapter.extract(JPEG, CONFIG))
            }
        }
    }

    @Test fun extractedTextAndChunkedResponseHaveIndependentBounds() = runBlocking {
        for (body in listOf(success("Protein 1 g\n" + "x".repeat(OcrSpacePolicy.MAX_TEXT_CHARACTERS)),
            "x".repeat(OcrSpacePolicy.MAX_RESPONSE_BYTES + 1))) {
            val engine = FixtureEngine { FixtureResponse(body = body) }
            withAdapter(engine) { adapter ->
                assertFailure(CaptureError.RESPONSE_PARSE, adapter.extract(JPEG, CONFIG))
            }
        }
        val engine = FixtureEngine {
            FixtureResponse(body = success("Protein 1 g"), headers = headersOf(HttpHeaders.ContentLength,
                (OcrSpacePolicy.MAX_RESPONSE_BYTES + 1).toString()))
        }
        withAdapter(engine) { adapter ->
            assertFailure(CaptureError.RESPONSE_PARSE, adapter.extract(JPEG, CONFIG))
        }
    }

    @Test fun incrementalOversizedResponseIsCancelledBeforeItCanBeBufferedInFull() = runBlocking {
        val channel = ByteChannel()
        val finished = CompletableDeferred<Unit>()
        var produced = 0
        val writing = launch {
            try {
                val chunk = ByteArray(4096) { 120 }
                repeat(OcrSpacePolicy.MAX_RESPONSE_BYTES * 8 / chunk.size) {
                    channel.writeFully(chunk)
                    channel.flush()
                    produced += chunk.size
                }
                channel.flushAndClose()
            } catch (_: Exception) {
                // The bounded reader must cancel this still-producing response.
            } finally {
                finished.complete(Unit)
            }
        }
        val engine = FixtureEngine { FixtureResponse(stream = channel) }
        try {
            withAdapter(engine) { adapter ->
                assertFailure(CaptureError.RESPONSE_PARSE, withTimeout(3_000) { adapter.extract(JPEG, CONFIG) })
                withTimeout(3_000) { finished.await() }
                assertTrue(channel.isClosedForRead)
                assertTrue(produced < OcrSpacePolicy.MAX_RESPONSE_BYTES * 4,
                    "Reader must stop the incremental producer before consuming its eight-MiB response")
                assertEquals(1, engine.calls)
            }
        } finally {
            channel.cancel()
            writing.cancelAndJoin()
        }
    }

    @Test fun httpAndTransportErrorsCannotEchoCredentialsAndAreNotRetried() = runBlocking {
        val rejected = FixtureEngine { FixtureResponse(HttpStatusCode.Unauthorized, "Rejected $KEY") }
        withAdapter(rejected) { adapter ->
            val failure = adapter.extract(JPEG, CONFIG)
            assertFailure(CaptureError.PROVIDER, failure)
            assertFalse(failure.toString().contains(KEY))
            assertEquals(1, rejected.calls)
        }
        val thrown = FixtureEngine { throw IllegalStateException("Transport rejected $KEY ${CONFIG.endpoint}") }
        withAdapter(thrown) { adapter ->
            val failure = adapter.extract(JPEG, CONFIG)
            assertFailure(CaptureError.TRANSPORT, failure)
            assertFalse(failure.toString().contains(KEY))
            assertFalse(failure.toString().contains(CONFIG.endpoint))
            assertEquals(1, thrown.calls)
        }
    }

    @Test fun echoedKeyInOtherwiseSuccessfulTextIsNeverForwarded() = runBlocking {
        val engine = FixtureEngine { FixtureResponse(body = success("Protein 1 g\n$KEY")) }
        withAdapter(engine) { adapter ->
            val failure = adapter.extract(JPEG, CONFIG)
            assertFailure(CaptureError.RESPONSE_PARSE, failure)
            assertFalse(failure.toString().contains(KEY))
        }
    }

    @Test fun cancellationPropagatesWithoutRetry() = runBlocking {
        val engine = FixtureEngine { throw CancellationException("Synthetic cancellation") }
        withAdapter(engine) { adapter ->
            assertFailsWith<CancellationException> { adapter.extract(JPEG, CONFIG) }
            assertEquals(1, engine.calls)
        }
    }

    @Test fun requestTimeoutIsTransportFailureRatherThanAProviderRetry() = runBlocking {
        val engine = FixtureEngine { delay(5_000); FixtureResponse(body = success("Protein 1 g")) }
        val adapter = OcrSpaceTextExtractor(engine, requestTimeoutMilliseconds = 100)
        try {
            assertFailure(CaptureError.TRANSPORT, adapter.extract(JPEG, CONFIG))
            assertEquals(1, engine.calls)
        } finally {
            adapter.close()
        }
    }

    @Test fun numericAndQuotedProviderCodesWorkButUnknownProcessingTimeStaysNull() = runBlocking {
        val engine = FixtureEngine {
            FixtureResponse(body = success("Fat 0 g", processing = "not supplied")
                .replace("\"OCRExitCode\":1", "\"OCRExitCode\":\"1\"")
                .replace("\"FileParseExitCode\":1", "\"FileParseExitCode\":\"1\""))
        }
        withAdapter(engine) { adapter ->
            val result = assertIs<OcrResult.Success>(adapter.extract(JPEG, CONFIG))
            assertNull(result.processingMilliseconds)
            assertNull(result.trace?.providerProcessingMilliseconds)
        }
    }

    private suspend fun withAdapter(engine: FixtureEngine, block: suspend (OcrSpaceTextExtractor) -> Unit) {
        val adapter = OcrSpaceTextExtractor(engine)
        try { block(adapter) } finally { adapter.close() }
    }

    private fun assertFailure(error: CaptureError, result: OcrResult) {
        val failure = assertIs<OcrResult.Failure>(result)
        assertEquals(CaptureStage.OCR, failure.failure.stage)
        assertEquals(error, failure.failure.error)
        failure.trace?.let { assertEquals(CaptureCallStatus.FAILURE, it.status) }
    }

    private companion object {
        const val KEY = "synthetic-ocr-fixture-key"
        val CONFIG = OcrRuntimeConfig(KEY, OcrSpacePolicy.DEFAULT_ENDPOINT, enabled = true)
        val JPEG = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 1, 0xff.toByte(), 0xd9.toByte())
        fun success(text: String, processing: String = "42"): String =
            """{"OCRExitCode":1,"IsErroredOnProcessing":false,"ErrorMessage":null,"ParsedResults":[{"FileParseExitCode":1,"ParsedText":${kotlinx.serialization.json.JsonPrimitive(text)}}],"ProcessingTimeInMilliseconds":"$processing"}"""
    }
}

private data class FixtureResponse(
    val status: HttpStatusCode = HttpStatusCode.OK,
    val body: String = "",
    val stream: ByteReadChannel? = null,
    val headers: Headers = headersOf(HttpHeaders.ContentType, "application/json"),
)

/** Minimal Ktor engine fixture avoids adding a new test dependency to production configuration. */
@OptIn(InternalAPI::class)
private class FixtureEngine(private val respond: suspend (HttpRequestData) -> FixtureResponse) :
    HttpClientEngineBase("ocr-space-fixture") {
    override val config = HttpClientEngineConfig()
    override val supportedCapabilities: Set<HttpClientEngineCapability<out Any>> = setOf(HttpTimeoutCapability)
    var calls: Int = 0
        private set

    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        calls++
        val response = respond(data)
        return HttpResponseData(response.status, GMTDate(), response.headers, HttpProtocolVersion.HTTP_1_1,
            response.stream ?: ByteReadChannel(response.body), callContext())
    }
}
