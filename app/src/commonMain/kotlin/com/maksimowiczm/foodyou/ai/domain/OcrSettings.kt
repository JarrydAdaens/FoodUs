package com.maksimowiczm.foodyou.ai.domain

import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferences
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** On-device opt-in configuration. No build credential fallback; blank clears a persisted field. */
data class OcrSettings(
    val enabled: Boolean = false,
    val provider: OcrProvider? = OcrProvider.OCR_SPACE,
    val endpoint: String? = null,
    val apiKey: String? = null,
) : UserPreferences {
    override fun toString(): String = "OcrSettings(redacted)"
}

enum class OcrConfigurationProblem { MISSING_KEY, INVALID_KEY, INVALID_ENDPOINT, UNSUPPORTED_PROVIDER }
enum class OcrReadiness { DISABLED, INCOMPLETE, INVALID, READY }

/** Local validation only; safe to call while displaying or observing settings. */
interface OcrConfigurationValidator {
    val defaultEndpoint: String
    fun problem(settings: OcrSettings): OcrConfigurationProblem?
    fun resolve(settings: OcrSettings): OcrRuntimeConfig?
}

fun OcrConfigurationValidator.readiness(settings: OcrSettings): OcrReadiness = when {
    !settings.enabled -> OcrReadiness.DISABLED
    problem(settings) == OcrConfigurationProblem.MISSING_KEY -> OcrReadiness.INCOMPLETE
    problem(settings) != null -> OcrReadiness.INVALID
    else -> OcrReadiness.READY
}

class ObserveOcrConfigured(
    private val repository: UserPreferencesRepository<OcrSettings>,
    private val validator: OcrConfigurationValidator,
) {
    operator fun invoke(): Flow<Boolean> = repository.observe()
        .map { validator.resolve(it)?.enabled == true }.distinctUntilChanged()
}

sealed interface OcrConfigurationTestResult {
    /** A provider accepted the synthetic request. This says nothing about real label accuracy. */
    data object Accepted : OcrConfigurationTestResult
    data class Invalid(val problem: OcrConfigurationProblem) : OcrConfigurationTestResult
    data class Failed(val error: CaptureError) : OcrConfigurationTestResult
}

interface OcrConfigurationTester {
    /** Explicit action only. Never accepts or uploads the user's current photograph. */
    suspend fun test(settings: OcrSettings): OcrConfigurationTestResult
}
