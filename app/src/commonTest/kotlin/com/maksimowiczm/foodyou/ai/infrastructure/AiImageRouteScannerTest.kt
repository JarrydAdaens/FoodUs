package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import io.ktor.client.engine.*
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import kotlinx.io.readByteArray

/** Actual HTTP request/response code against an in-process engine: no network or OCR calls. */
class AiImageRouteScannerTest {
    @Test fun promptDefinesBothRoutesAndReusesAbsoluteFoodFields() {
        val prompt = AiImageRoutePrompt.PROMPT
        assertEquals(NutritionCaptureVersions.VISION_PROMPT, AiImageRoutePrompt.VERSION)
        for (text in listOf("readable nutrition panel", "mixed image", "Branding, logos, incidental text",
            "nutrition_label", "food_estimate", "absolute totals", "never use zero to mean unknown")) {
            assertTrue(prompt.contains(text))
        }
        assertTrue(AiScanPrompt.PROMPT.contains("For each food use these keys: "))
        assertTrue(prompt.endsWith(AiScanPrompt.PROMPT.substringAfter("For each food use these keys: ")))
        assertFalse(prompt.contains(PERSONAL))
    }

    @Test fun foodUsesOneImageCallWithCapturedConfigAndSeparatePromptLayers() = runBlocking {
        val engine = VisionFixtureEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertEquals(CONFIG.ai.endpoint, request.url.toString())
            assertEquals("Bearer $KEY", request.headers[HttpHeaders.Authorization])
            assertNull(request.headers["apikey"])
            val wire = requestJson(request)
            assertEquals(CONFIG.ai.model, wire["model"]?.jsonPrimitive?.content)
            assertFalse(wire.toString().contains(KEY))
            assertFalse(wire.toString().contains(OCR_KEY))
            val messages = wire["messages"]!!.jsonArray
            assertEquals(listOf("system", "system", "user"), messages.map { it.jsonObject["role"]!!.jsonPrimitive.content })
            assertEquals(PERSONAL, text(messages[0]))
            assertEquals(AiImageRoutePrompt.PROMPT, text(messages[1]))
            val content = messages[2].jsonObject["content"]!!.jsonArray
            assertEquals("Synthetic dinner hint", content[0].jsonObject["text"]!!.jsonPrimitive.content)
            assertEquals(1, content.count { it.jsonObject["type"]?.jsonPrimitive?.content == "image_url" })
            assertTrue(content[1].jsonObject["image_url"]!!.jsonObject["url"]!!.jsonPrimitive.content.startsWith("data:image/jpeg;base64,"))
            VisionFixtureResponse(body = completion(FOOD))
        }
        withScanner(engine) { scanner ->
            val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG, " Synthetic dinner hint "))
            val food = assertIs<AiImageRoute.FoodEstimate>(result.route).result.estimates.single()
            assertEquals("Rice", food.name)
            assertEquals(0.0, food.protein)
            assertEquals(100.0, food.calories)
            assertEquals(1, engine.calls)
            assertEquals(CaptureStage.VISION, result.trace.stage)
            assertEquals(CONFIG.ai.model, result.trace.model)
            assertEquals(JPEG.size.toLong(), result.trace.imageBytes)
            assertTrue(result.trace.durationMilliseconds >= 0)
            assertNull(result.trace.usage)
            assertNull(result.trace.estimatedCost)
            assertFalse(result.toString().contains("Rice"))
        }
    }

    @Test fun labelReturnsOnlyItsRouteWithoutAnotherRequest() = runBlocking {
        val engine = VisionFixtureEngine { VisionFixtureResponse(body = completion("""{"mode":"nutrition_label"}""")) }
        withScanner(engine) { scanner ->
            val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG))
            assertEquals(AiImageRoute.NutritionLabel, result.route)
            assertEquals(CaptureCallStatus.SUCCESS, result.trace.status)
            assertEquals(1, engine.calls)
        }
    }

    @Test fun missingUnknownContradictoryAndUnusableModesFailAfterOneCall() = runBlocking {
        for (content in listOf("{}", "not json", """{"mode":1}""", """{"mode":"other"}""",
            """{"mode":"nutrition_label","foods":[]}""", """{"mode":"nutrition_label","calories":100}""",
            """{"mode":"food_estimate"}""", """{"mode":"food_estimate","foods":[]}""",
            """{"mode":"food_estimate","foods":[{"name":123}]}""",
            """{"mode":"food_estimate","foods":[{"name":"Rice","protein":"bad"}]}""")) {
            val engine = VisionFixtureEngine { VisionFixtureResponse(body = completion(content)) }
            withScanner(engine) { scanner ->
                val failure = scanner.scan(JPEG, CONFIG)
                assertFailure(CaptureError.AI_PARSING, failure)
                assertEquals(1, engine.calls)
            }
        }
    }

    @Test fun malformedSiblingsPreserveValidFoodsAndUnknownIsNotZero() = runBlocking {
        val route = """{"mode":"food_estimate","foods":[{"name":"Rice","protein":0,"fat":null},{"name":"","calories":20},{"name":17},{"name":"Beans","protein":-1}]}"""
        val engine = VisionFixtureEngine { VisionFixtureResponse(body = completion(route)) }
        withScanner(engine) { scanner ->
            val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG))
            val foods = assertIs<AiImageRoute.FoodEstimate>(result.route).result
            assertEquals(listOf("Rice", "Beans"), foods.estimates.map { it.name })
            assertEquals(2, foods.rejectedCount)
            assertEquals(0.0, foods.estimates[0].protein)
            assertNull(foods.estimates[0].fat)
            assertNull(foods.estimates[1].protein)
            assertEquals(1, engine.calls)
        }
    }

    @Test fun blankOptionalContextAndHintAddNoPlaceholderMessages() = runBlocking {
        val engine = VisionFixtureEngine { request ->
            val messages = requestJson(request)["messages"]!!.jsonArray
            assertEquals(2, messages.size)
            assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
            assertEquals(1, messages[1].jsonObject["content"]!!.jsonArray.size)
            VisionFixtureResponse(body = completion(FOOD))
        }
        withScanner(engine) { scanner ->
            assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG.copy(userSystemPrompt = " "), " "))
            assertEquals(1, engine.calls)
        }
    }

    @Test fun invalidConfigImageAndOversizedContextMakeNoRequest() = runBlocking {
        val engine = VisionFixtureEngine { error("Unexpected request") }
        withScanner(engine) { scanner ->
            assertFailure(CaptureError.NOT_CONFIGURED, scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(apiKey = ""))))
            for (endpoint in listOf("http://example.test/ai", "https:///", "https://user:pass@example.test/ai",
                "https://example.test/ai?key=x", "https://example.test/ai#x", "https://example.test/ai\\bad")) {
                assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(endpoint = endpoint))))
            }
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(apiKey = "key\r\nheader"))))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(model = "bad model"))))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(model = KEY))))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(byteArrayOf(), CONFIG))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(ByteArray(NutritionAiPolicy.MAX_IMAGE_BYTES + 1), CONFIG))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG, "x".repeat(NutritionAiPolicy.MAX_HINT_CHARACTERS + 1)))
            assertFailure(CaptureError.INVALID_INPUT, scanner.scan(JPEG, CONFIG.copy(userSystemPrompt = "x".repeat(NutritionAiPolicy.MAX_CONTEXT_CHARACTERS + 1))))
            assertEquals(0, engine.calls)
        }
    }

    @Test fun redirectsAndHttpErrorsAreNeverRetriedOrEchoed() = runBlocking {
        for (status in listOf(HttpStatusCode.TemporaryRedirect, HttpStatusCode.Unauthorized, HttpStatusCode.InternalServerError)) {
            val engine = VisionFixtureEngine { VisionFixtureResponse(status, "Rejected $KEY", headersOf(HttpHeaders.Location, "https://other.test/ai")) }
            withScanner(engine) { scanner ->
                val failure = scanner.scan(JPEG, CONFIG)
                assertFailure(CaptureError.PROVIDER, failure)
                assertFalse(failure.toString().contains(KEY))
                assertEquals(1, engine.calls)
            }
        }
    }

    @Test fun malformedOuterResponsesAndEchoedKeysStayOutsideDomainResults() = runBlocking {
        for (body in listOf("not json $KEY", "[]", "{}", """{"choices":[]}""", completion(""),
            completion("""{"mode":"food_estimate","foods":[{"name":"$KEY"}]}"""))) {
            val engine = VisionFixtureEngine { VisionFixtureResponse(body = body) }
            withScanner(engine) { scanner ->
                val failure = scanner.scan(JPEG, CONFIG)
                assertFailure(CaptureError.RESPONSE_PARSE, failure)
                assertFalse(failure.toString().contains(KEY))
                assertFalse(failure.toString().contains(CONFIG.ai.endpoint))
                assertEquals(1, engine.calls)
            }
        }
    }

    @Test fun transportErrorsAreSanitisedAndCancellationPropagates() = runBlocking {
        val failing = VisionFixtureEngine { throw IllegalStateException("Rejected $KEY " + CONFIG.ai.endpoint) }
        withScanner(failing) { scanner ->
            val failure = scanner.scan(JPEG, CONFIG)
            assertFailure(CaptureError.TRANSPORT, failure)
            assertFalse(failure.toString().contains(KEY))
            assertEquals(1, failing.calls)
        }
        val cancelled = VisionFixtureEngine { throw CancellationException("Synthetic cancellation") }
        withScanner(cancelled) { scanner ->
            assertFailsWith<CancellationException> { scanner.scan(JPEG, CONFIG) }
            assertEquals(1, cancelled.calls)
        }
    }

    @Test fun validUsageAndOpenRouterChargeRetainCurrencyAndProvenance() = runBlocking {
        val usage = Json.parseToJsonElement("""{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15,"cost":0.002}""")
        val engine = VisionFixtureEngine { VisionFixtureResponse(body = completion(FOOD, usage)) }
        withScanner(engine) { scanner ->
            val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG))
            assertEquals(AiTokenUsage(10, 5, 15), result.trace.usage)
            assertEquals(0.002, result.trace.estimatedCost?.amount)
            assertEquals("USD", result.trace.estimatedCost?.currency)
            assertTrue(result.trace.estimatedCost!!.priceSource.contains("response usage.cost"))
        }
        assertNull(NutritionAiUsage.cost(usage, "https://openrouter.ai:8443/api/v1/chat/completions"))
        assertNull(NutritionAiUsage.cost(usage, "http://openrouter.ai/api/v1/chat/completions"))
        val compatible = VisionFixtureEngine { VisionFixtureResponse(body = completion(FOOD, usage)) }
        withScanner(compatible) { scanner ->
            val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG.copy(ai = CONFIG.ai.copy(endpoint = "https://example.test/chat"))))
            assertEquals(AiTokenUsage(10, 5, 15), result.trace.usage)
            assertNull(result.trace.estimatedCost)
        }
    }

    @Test fun invalidOrMissingUsageNeverBecomesFabricatedZeroMetrics() = runBlocking {
        for (usage in listOf(JsonNull, JsonPrimitive("bad"), JsonPrimitive(true),
            Json.parseToJsonElement("""{"prompt_tokens":-1,"completion_tokens":"5","total_tokens":-2,"cost":-0.2}"""))) {
            val engine = VisionFixtureEngine { VisionFixtureResponse(body = completion(FOOD, usage)) }
            withScanner(engine) { scanner ->
                val result = assertIs<AiImageRouteResult.Success>(scanner.scan(JPEG, CONFIG))
                assertNull(result.trace.usage)
                assertNull(result.trace.estimatedCost)
            }
        }
        assertEquals(AiTokenUsage(input = 0), NutritionAiUsage.tokens(Json.parseToJsonElement("""{"prompt_tokens":0}""")))
        assertEquals(AiTokenUsage(input = 5, output = 2), NutritionAiUsage.tokens(Json.parseToJsonElement("""{"prompt_tokens":5,"completion_tokens":2,"total_tokens":1}""")))
        assertEquals(AiTokenUsage(input = 5, output = 2), NutritionAiUsage.tokens(Json.parseToJsonElement("""{"prompt_tokens":5,"completion_tokens":2,"total_tokens":6}""")))
        assertEquals(AiTokenUsage(input = Long.MAX_VALUE, output = 1), NutritionAiUsage.tokens(Json.parseToJsonElement("""{"prompt_tokens":9223372036854775807,"completion_tokens":1,"total_tokens":9223372036854775807}""")))
    }

    @Test fun incrementalResponseIsCancelledBeforeFullOverLimitConsumption() = runBlocking {
        val channel = ByteChannel()
        val finished = CompletableDeferred<Unit>()
        var produced = 0
        val writing = launch {
            try {
                val chunk = ByteArray(4096) { 120 }
                repeat(NutritionAiPolicy.MAX_RESPONSE_BYTES * 8 / chunk.size) {
                    channel.writeFully(chunk)
                    channel.flush()
                    produced += chunk.size
                }
                channel.flushAndClose()
            } catch (_: Exception) {
                // Bounded reader cancels the response while the channel is still producing.
            } finally { finished.complete(Unit) }
        }
        val engine = VisionFixtureEngine { VisionFixtureResponse(stream = channel) }
        try {
            withScanner(engine) { scanner ->
                assertFailure(CaptureError.RESPONSE_PARSE, withTimeout(3_000) { scanner.scan(JPEG, CONFIG) })
                withTimeout(3_000) { finished.await() }
                assertTrue(channel.isClosedForRead)
                assertTrue(produced < NutritionAiPolicy.MAX_RESPONSE_BYTES * 4)
                assertEquals(1, engine.calls)
            }
        } finally {
            channel.cancel()
            writing.cancelAndJoin()
        }
    }

    @Test fun declaredResponseLimitAndTimeoutFailSafely() = runBlocking {
        val oversized = VisionFixtureEngine { VisionFixtureResponse(body = completion(FOOD), headers = headersOf(HttpHeaders.ContentLength,
            (NutritionAiPolicy.MAX_RESPONSE_BYTES + 1).toString())) }
        withScanner(oversized) { scanner -> assertFailure(CaptureError.RESPONSE_PARSE, scanner.scan(JPEG, CONFIG)) }
        val slow = VisionFixtureEngine { delay(5_000); VisionFixtureResponse(body = completion(FOOD)) }
        val transport = NutritionAiTransport(slow, requestTimeoutMilliseconds = 100)
        try {
            val scanner = OpenRouterAiImageRouteScanner(transport)
            assertFailure(CaptureError.TRANSPORT, scanner.scan(JPEG, CONFIG))
            assertEquals(1, slow.calls)
        } finally { transport.close() }
    }

    private suspend fun withScanner(engine: VisionFixtureEngine, block: suspend (OpenRouterAiImageRouteScanner) -> Unit) {
        val transport = NutritionAiTransport(engine)
        try { block(OpenRouterAiImageRouteScanner(transport)) } finally { transport.close() }
    }
    private fun assertFailure(error: CaptureError, result: AiImageRouteResult) {
        val failure = assertIs<AiImageRouteResult.Failure>(result)
        assertEquals(CaptureStage.VISION, failure.failure.stage)
        assertEquals(error, failure.failure.error)
        failure.trace?.let { assertEquals(CaptureCallStatus.FAILURE, it.status) }
    }
    private suspend fun requestJson(request: HttpRequestData): JsonObject {
        val content = assertIs<OutgoingContent.ReadChannelContent>(request.body)
        return Json.parseToJsonElement(content.readFrom().readRemaining().readByteArray().decodeToString()).jsonObject
    }
    private fun text(message: JsonElement): String = message.jsonObject["content"]!!.jsonArray.single()
        .jsonObject["text"]!!.jsonPrimitive.content

    private companion object {
        const val KEY = "synthetic-vision-fixture-key"
        const val OCR_KEY = "synthetic-unrelated-ocr-key"
        const val PERSONAL = "Synthetic personal food preferences"
        val CONFIG = ScanSubmissionConfig(AiRuntimeConfig(KEY, AiRuntimeConfig.DEFAULT_ENDPOINT, "fixture/vision"),
            OcrRuntimeConfig(OCR_KEY, "https://ocr.example.test/parse", enabled = true), PERSONAL)
        val JPEG = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 1, 0xff.toByte(), 0xd9.toByte())
        const val FOOD = """{"mode":"food_estimate","foods":[{"name":"Rice","calories":100,"protein":0}]}"""
        fun completion(content: String, usage: JsonElement? = null): String = buildJsonObject {
            put("choices", buildJsonArray { add(buildJsonObject { put("message", buildJsonObject { put("content", content) }) }) })
            usage?.let { put("usage", it) }
        }.toString()
    }
}

private data class VisionFixtureResponse(
    val status: HttpStatusCode = HttpStatusCode.OK,
    val body: String = "",
    val headers: Headers = headersOf(HttpHeaders.ContentType, "application/json"),
    val stream: ByteReadChannel? = null,
)

@OptIn(InternalAPI::class)
private class VisionFixtureEngine(private val respond: suspend (HttpRequestData) -> VisionFixtureResponse) :
    HttpClientEngineBase("vision-route-fixture") {
    override val config = HttpClientEngineConfig()
    override val supportedCapabilities: Set<HttpClientEngineCapability<out Any>> = setOf(HttpTimeoutCapability)
    var calls = 0
        private set
    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        calls++
        val response = respond(data)
        return HttpResponseData(response.status, GMTDate(), response.headers, HttpProtocolVersion.HTTP_1_1,
            response.stream ?: ByteReadChannel(response.body), callContext())
    }
}
