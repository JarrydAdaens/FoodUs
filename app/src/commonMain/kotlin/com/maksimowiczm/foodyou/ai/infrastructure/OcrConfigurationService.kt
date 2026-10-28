package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/** Reuses the candidate adapter's endpoint/key policy; UI and capture agree on local readiness. */
internal class DefaultOcrConfigurationValidator : OcrConfigurationValidator {
    override val defaultEndpoint: String get() = OcrSpacePolicy.DEFAULT_ENDPOINT

    override fun problem(settings: OcrSettings): OcrConfigurationProblem? = when {
        settings.provider != OcrProvider.OCR_SPACE -> OcrConfigurationProblem.UNSUPPORTED_PROVIDER
        !OcrSpacePolicy.isValidEndpoint(endpoint(settings)) -> OcrConfigurationProblem.INVALID_ENDPOINT
        settings.apiKey.isNullOrBlank() -> OcrConfigurationProblem.MISSING_KEY
        !validKey(settings.apiKey.trim()) -> OcrConfigurationProblem.INVALID_KEY
        else -> null
    }

    override fun resolve(settings: OcrSettings): OcrRuntimeConfig? =
        if (problem(settings) != null) null else OcrRuntimeConfig(
            apiKey = settings.apiKey.orEmpty().trim(), endpoint = endpoint(settings),
            provider = OcrProvider.OCR_SPACE, enabled = settings.enabled,
        )

    private fun endpoint(settings: OcrSettings): String =
        settings.endpoint?.trim()?.takeIf { it.isNotEmpty() } ?: defaultEndpoint
    private fun validKey(key: String): Boolean = key.length in 1..2048 && key.all { it.code in 33..126 }
}

/** Explicit synthetic probe, independent of scan orchestration and user images. */
internal class DefaultOcrConfigurationTester(
    private val validator: OcrConfigurationValidator,
    private val extractor: OcrTextExtractor,
) : OcrConfigurationTester {
    override suspend fun test(settings: OcrSettings): OcrConfigurationTestResult {
        validator.problem(settings)?.let { return OcrConfigurationTestResult.Invalid(it) }
        val config = validator.resolve(settings)
            ?: return OcrConfigurationTestResult.Invalid(OcrConfigurationProblem.INVALID_ENDPOINT)
        return try {
            when (val result = extractor.extract(OcrConfigurationProbe.jpeg(), config)) {
                is OcrResult.Success -> OcrConfigurationTestResult.Accepted
                is OcrResult.Failure -> if (result.failure.error == CaptureError.UNUSABLE_TEXT)
                    OcrConfigurationTestResult.Accepted
                else OcrConfigurationTestResult.Failed(result.failure.error)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { OcrConfigurationTestResult.Failed(CaptureError.TRANSPORT) }
    }
}

/** Project-owned pixel lettering: ENERGY 100 KCAL, white background, 192x26 JPEG (2970 bytes).
 * The tiny probe checks request acceptance only, never recognition quality or a diary value.
 */
@OptIn(ExperimentalEncodingApi::class)
internal object OcrConfigurationProbe {
    fun jpeg(): ByteArray = Base64.decode(IMAGE)
    private const val IMAGE = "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"
}
