package com.maksimowiczm.foodyou.ai.infrastructure

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*

class OcrSettingsTest {
    private val validator = DefaultOcrConfigurationValidator()
    private val configured = OcrSettings(enabled = true, apiKey = "synthetic-ocr-key")

    @Test fun defaultOffBlankKeyAndNoBuildFallback() {
        assertEquals(OcrReadiness.DISABLED, validator.readiness(OcrSettings()))
        assertEquals(OcrReadiness.INCOMPLETE, validator.readiness(OcrSettings(enabled = true)))
        assertNull(validator.resolve(OcrSettings(enabled = true)))
        assertEquals(OcrSpacePolicy.DEFAULT_ENDPOINT, validator.resolve(configured)?.endpoint)
        assertEquals(OcrReadiness.READY, validator.readiness(configured))
        assertFalse(validator.resolve(configured.copy(enabled = false))!!.enabled)
    }

    @Test fun unsafeEndpointKeyAndUnknownProviderFailLocally() {
        for (endpoint in listOf("http://example.org/ocr", "https://name:secret@example.org/ocr",
            "https://example.org/ocr?apikey=private", "https://example.org/ocr#private", "https://", "https:///example.org/ocr", "https://exa mple.org/ocr", "https://example.org\\evil")) {
            assertEquals(OcrConfigurationProblem.INVALID_ENDPOINT, validator.problem(configured.copy(endpoint = endpoint)))
        }
        assertEquals(OcrConfigurationProblem.INVALID_KEY, validator.problem(configured.copy(apiKey = "bad\r\nkey")))
        assertEquals(OcrConfigurationProblem.UNSUPPORTED_PROVIDER, validator.problem(configured.copy(provider = null)))
        assertEquals(OcrReadiness.INVALID, validator.readiness(configured.copy(provider = null)))
        assertEquals(OcrSpacePolicy.DEFAULT_ENDPOINT, validator.resolve(configured.copy(endpoint = "  "))?.endpoint)
    }

    @Test fun configurationDiagnosticsDoNotContainCredentials() {
        assertFalse(configured.toString().contains("synthetic-ocr-key"))
        assertFalse(validator.resolve(configured).toString().contains("synthetic-ocr-key"))
    }

    @Test fun dataStoreDefaultsRoundTripReopenAndClear() = runBlocking {
        val store = MemoryStore()
        val first = DataStoreOcrSettingsRepository(store)
        assertEquals(OcrSettings(), first.observe().first())
        first.update { configured.copy(endpoint = " https://example.org/ocr ", apiKey = " synthetic-ocr-key ") }
        val reopened = DataStoreOcrSettingsRepository(store)
        assertEquals(configured.copy(endpoint = "https://example.org/ocr"), reopened.observe().first())
        reopened.update { copy(enabled = false, endpoint = " ", apiKey = " ") }
        assertEquals(OcrSettings(), DataStoreOcrSettingsRepository(store).observe().first())
        assertNull(store.data.value[stringPreferencesKey("ocr:api_key")])
        assertNull(store.data.value[stringPreferencesKey("ocr:endpoint")])
    }

    @Test fun unsupportedPersistedProviderDoesNotSilentlySelectAnotherService() = runBlocking {
        val store = MemoryStore()
        store.updateData { it.toMutablePreferences().apply {
            this[stringPreferencesKey("ocr:provider")] = "unsupported-service"
        } }
        assertNull(DataStoreOcrSettingsRepository(store).observe().first().provider)
    }

    @Test fun readinessObservesEnabledKeyClearedAndDisabledChanges() = runBlocking {
        val state = MutableStateFlow(OcrSettings())
        val repository = object : UserPreferencesRepository<OcrSettings> {
            override fun observe() = state
            override suspend fun update(transform: OcrSettings.() -> OcrSettings) { state.value = transform(state.value) }
        }
        val channel = Channel<Boolean>()
        val observer = launch(start = CoroutineStart.UNDISPATCHED) {
            ObserveOcrConfigured(repository, validator)().collect { channel.send(it) }
        }
        try {
            assertFalse(channel.receive())
            repository.update { configured }
            assertTrue(channel.receive())
            repository.update { copy(apiKey = null) }
            assertFalse(channel.receive())
            repository.update { configured }
            assertTrue(channel.receive())
            repository.update { copy(enabled = false) }
            assertFalse(channel.receive())
        } finally { observer.cancel(); channel.cancel() }
    }

    @Test fun testRejectsBadConfigBeforeCallingProvider() = runBlocking {
        val fake = FakeExtractor()
        val tester = DefaultOcrConfigurationTester(validator, fake)
        assertEquals(OcrConfigurationTestResult.Invalid(OcrConfigurationProblem.MISSING_KEY), tester.test(OcrSettings()))
        assertEquals(OcrConfigurationTestResult.Invalid(OcrConfigurationProblem.INVALID_ENDPOINT), tester.test(configured.copy(endpoint = "http://example.org")))
        assertEquals(0, fake.calls)
    }

    @Test fun explicitTestUsesBundledSyntheticImageAndNeverNeedsAnOwnerPhoto() = runBlocking {
        val fake = FakeExtractor()
        val result = DefaultOcrConfigurationTester(validator, fake).test(configured.copy(enabled = false))
        assertEquals(OcrConfigurationTestResult.Accepted, result)
        assertEquals(1, fake.calls)
        assertContentEquals(OcrConfigurationProbe.jpeg(), fake.image)
        assertTrue(fake.image!!.size < 10_000)
        assertEquals("synthetic-ocr-key", fake.config?.apiKey)
        assertEquals(OcrSpacePolicy.DEFAULT_ENDPOINT, fake.config?.endpoint)
        assertTrue(OcrSpacePolicy.validInput(fake.image!!, fake.config!!))
    }

    @Test fun providerAcceptedButEmptySyntheticTextIsNotAnAccuracyFailure() = runBlocking {
        val fake = FakeExtractor().apply { result = OcrResult.Failure(CaptureFailure(CaptureStage.OCR, CaptureError.UNUSABLE_TEXT)) }
        assertEquals(OcrConfigurationTestResult.Accepted, DefaultOcrConfigurationTester(validator, fake).test(configured))
    }

    @Test fun providerAndTransportFailuresStaySanitised() = runBlocking {
        val fake = FakeExtractor().apply { result = OcrResult.Failure(CaptureFailure(CaptureStage.OCR, CaptureError.PROVIDER)) }
        assertEquals(OcrConfigurationTestResult.Failed(CaptureError.PROVIDER), DefaultOcrConfigurationTester(validator, fake).test(configured))
        fake.failure = IllegalStateException("synthetic-ocr-key echoed")
        val failed = DefaultOcrConfigurationTester(validator, fake).test(configured)
        assertEquals(OcrConfigurationTestResult.Failed(CaptureError.TRANSPORT), failed)
        assertFalse(failed.toString().contains("synthetic-ocr-key"))
    }

    @Test fun testPropagatesCancellation(): Unit = runBlocking {
        val fake = FakeExtractor().apply { failure = CancellationException("cancelled") }
        assertFailsWith<CancellationException> { DefaultOcrConfigurationTester(validator, fake).test(configured) }
    }

    private class MemoryStore : DataStore<Preferences> {
        override val data = MutableStateFlow<Preferences>(emptyPreferences())
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private class FakeExtractor : OcrTextExtractor {
        var calls = 0
        var image: ByteArray? = null
        var config: OcrRuntimeConfig? = null
        var result: OcrResult = OcrResult.Success(RecognisedLabelText("Energy 100 kcal"))
        var failure: Throwable? = null
        override suspend fun extract(jpeg: ByteArray, config: OcrRuntimeConfig): OcrResult {
            calls++; image = jpeg.copyOf(); this.config = config
            failure?.let { throw it }
            return result
        }
    }
}
