package com.maksimowiczm.foodyou.app.ui.settings.ocr

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal sealed interface OcrTestUiState {
    data object Idle : OcrTestUiState
    data object Testing : OcrTestUiState
    data class Result(val result: OcrConfigurationTestResult) : OcrTestUiState
}

internal class OcrSettingsViewModel(
    private val repository: UserPreferencesRepository<OcrSettings>,
    private val validator: OcrConfigurationValidator,
    private val tester: OcrConfigurationTester,
) : ViewModel() {
    val apiKey = TextFieldState()
    val endpoint = TextFieldState()
    val endpointPlaceholder: String get() = validator.defaultEndpoint
    var enabled by mutableStateOf(false)
    var provider by mutableStateOf<OcrProvider?>(OcrProvider.OCR_SPACE)
    var loaded by mutableStateOf(false)
        private set
    private val _test = MutableStateFlow<OcrTestUiState>(OcrTestUiState.Idle)
    val test: StateFlow<OcrTestUiState> = _test.asStateFlow()
    private var probeJob: Job? = null
    val readiness: OcrReadiness get() = validator.readiness(draft())

    init {
        viewModelScope.launch {
            val initial = repository.observe().first()
            apiKey.setTextAndPlaceCursorAtEnd(initial.apiKey.orEmpty())
            endpoint.setTextAndPlaceCursorAtEnd(initial.endpoint.orEmpty())
            enabled = initial.enabled
            provider = initial.provider
            loaded = true
            snapshotFlow { draft() }.drop(1).collect {
                probeJob?.cancel()
                _test.value = OcrTestUiState.Idle
            }
        }
    }

    fun save() {
        if (!loaded) return
        val settings = draft()
        viewModelScope.launch { repository.update { settings } }
    }

    fun test() {
        if (!loaded || _test.value == OcrTestUiState.Testing) return
        val submitted = draft()
        _test.value = OcrTestUiState.Testing
        probeJob = viewModelScope.launch {
            val result = try { tester.test(submitted) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { OcrConfigurationTestResult.Failed(CaptureError.TRANSPORT) }
            if (draft() == submitted) _test.value = OcrTestUiState.Result(result)
        }
    }

    private fun draft(): OcrSettings = OcrSettings(
        enabled = enabled, provider = provider,
        endpoint = endpoint.text.toString().trim().takeIf { it.isNotEmpty() },
        apiKey = apiKey.text.toString().trim().takeIf { it.isNotEmpty() },
    )
}
