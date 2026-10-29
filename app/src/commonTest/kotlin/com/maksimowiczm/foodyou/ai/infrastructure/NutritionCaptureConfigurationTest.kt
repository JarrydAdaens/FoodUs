package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.config.AppConfig
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferences
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.*
import kotlin.test.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

@OptIn(InternalAPI::class)
class NutritionCaptureConfigurationTest {
    @Test fun snapshotCapturesBothServicesAndPersonalContextOnce(): Unit = runBlocking {
        val ai = Preferences(AiSettings("synthetic-ai", "https://first.test/chat", "first/model", "context"))
        val ocr = Preferences(OcrSettings(true, endpoint = "https://ocr.test/parse", apiKey = "synthetic-ocr"))
        val source = DefaultNutritionCaptureConfigSource(ai, ocr, APP, DefaultOcrConfigurationValidator())
        val first = source.snapshot()
        ai.value.value = AiSettings("changed-ai", "https://second.test/chat", "second/model", "changed")
        ocr.value.value = OcrSettings()
        assertEquals("first/model", first.ai.model)
        assertEquals("context", first.userSystemPrompt)
        assertEquals("https://ocr.test/parse", first.ocr!!.endpoint)
        assertTrue(first.usesOcr)
        assertEquals("second/model", source.snapshot().ai.model)
        assertFalse(source.snapshot().usesOcr)
        assertFalse(first.toString().contains("synthetic-ai"))
        assertFalse(first.toString().contains("synthetic-ocr"))
    }

    @Test fun incompleteInvalidAndDisabledOcrKeepExistingAiAvailable(): Unit = runBlocking {
        val ai = Preferences(AiSettings("synthetic-ai", null, null, null))
        for (settings in listOf(OcrSettings(), OcrSettings(enabled = true),
            OcrSettings(enabled = true, endpoint = "https:///", apiKey = "synthetic-ocr"))) {
            val source = DefaultNutritionCaptureConfigSource(ai, Preferences(settings), APP, DefaultOcrConfigurationValidator())
            assertTrue(source.snapshot().ai.isConfigured)
            assertFalse(source.snapshot().usesOcr)
            assertFalse(source.ocrAvailable.first())
        }
    }

    @Test fun readinessReflectsSettingsWithoutSendingAnyProviderRequest(): Unit = runBlocking {
        val ocr = Preferences(OcrSettings())
        val source = DefaultNutritionCaptureConfigSource(Preferences(AiSettings(null, null, null, null)), ocr, APP, DefaultOcrConfigurationValidator())
        assertFalse(source.ocrAvailable.first())
        ocr.value.value = OcrSettings(enabled = true, apiKey = "synthetic-ocr")
        assertTrue(source.ocrAvailable.first())
        ocr.value.value = ocr.value.value.copy(apiKey = null)
        assertFalse(source.ocrAvailable.first())
    }

    @Test fun legacyCapturedOverloadUsesSnapshotWithoutReadingChangedPreferences(): Unit = runBlocking {
        var calls = 0
        val engine = object : HttpClientEngineBase("frozen-legacy-fixture") {
            override val config = HttpClientEngineConfig()
            override suspend fun execute(data: HttpRequestData): HttpResponseData {
                calls++
                assertEquals("https://captured.test/chat", data.url.toString())
                assertEquals("Bearer synthetic-captured-key", data.headers[HttpHeaders.Authorization])
                val body = (data.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                assertTrue(body.contains("captured/model"))
                assertTrue(body.contains("captured context"))
                assertTrue(body.contains("synthetic description"))
                assertFalse(body.contains("image_url"))
                val food = """{"name":"synthetic food","protein":0}"""
                val response = buildJsonObject { put("choices", buildJsonArray { add(buildJsonObject {
                    put("message", buildJsonObject { put("content", JsonPrimitive(food)) })
                }) }) }.toString()
                return HttpResponseData(HttpStatusCode.OK, GMTDate(), headersOf(HttpHeaders.ContentType, "application/json"),
                    HttpProtocolVersion.HTTP_1_1, ByteReadChannel(response), callContext())
            }
        }
        val client = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; explicitNulls = false }) } }
        val neverRead = object : UserPreferencesRepository<AiSettings> {
            override fun observe(): Flow<AiSettings> = error("Captured overload must not read current preferences")
            override suspend fun update(transform: AiSettings.() -> AiSettings) = error("No settings writes")
        }
        try {
            val scanner = OpenRouterAiFoodScanner(client, APP, neverRead)
            val config = ScanSubmissionConfig(AiRuntimeConfig("synthetic-captured-key", "https://captured.test/chat", "captured/model"),
                userSystemPrompt = "captured context")
            val result = assertIs<AiScanResult.Success>(scanner.scan(AiFoodScanRequest(description = "synthetic description"), config))
            assertEquals(0.0, result.estimates.single().protein)
            assertEquals(1, calls)
        } finally { client.close() }
    }

    private class Preferences<T : UserPreferences>(initial: T) : UserPreferencesRepository<T> {
        val value = MutableStateFlow(initial)
        override fun observe(): Flow<T> = value
        override suspend fun update(transform: T.() -> T) { value.value = transform(value.value) }
    }

    private companion object {
        val APP = object : AppConfig {
        override val versionName = ""
        override val forkVersionName = ""
        override val contactEmailUri = ""
        override val translationUri = ""
        override val sourceCodeUri = ""
        override val issueTrackerUri = ""
        override val upstreamAuthorUri = ""
        override val privacyPolicyUri = ""
        override val openFoodFactsTermsOfUseUri = ""
        override val openFoodFactsPrivacyPolicyUri = ""
        override val foodDataCentralPrivacyPolicyUri = ""
        override val openFoodFactsWebsiteUri = ""
        override val foodDataCentralWebsiteUri = ""
        override val swissFoodCompositionDatabaseWebsiteUri = ""
        override val australianFoodCompositionDatabaseWebsiteUri = ""
        override val aiApiKey = ""
        override val aiEndpoint = ""
        override val aiModel = ""
        }
    }
}
