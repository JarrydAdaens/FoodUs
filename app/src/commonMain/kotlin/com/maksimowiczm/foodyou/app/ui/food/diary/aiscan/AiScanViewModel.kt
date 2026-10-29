package com.maksimowiczm.foodyou.app.ui.food.diary.aiscan

import androidx.compose.foundation.text.input.TextFieldState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import com.maksimowiczm.foodyou.common.domain.measurement.Measurement
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.flowOf
import com.maksimowiczm.foodyou.ai.domain.AiFoodScanner
import com.maksimowiczm.foodyou.ai.domain.AiScanResult
import com.maksimowiczm.foodyou.ai.domain.ObserveAiConfigured
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearch
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearchUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal class AiScanViewModel(
    private val aiFoodScanner: AiFoodScanner,
    private val foodSearchUseCase: NutritionalItemSearchUseCase,
    observeAiConfigured: ObserveAiConfigured,
    private val nutritionCapture: NutritionCapture? = null,
) : ViewModel() {

    /**
     * Whether a usable AI configuration resolves (a non-blank key from user settings or the
     * developer fallback). Drives the "not configured" state; reactive so saving a key in AI
     * settings enables the Submit affordance without a restart.
     */
    val aiConfigured: StateFlow<Boolean> =
        observeAiConfigured()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Optional per-scan hint (layer 3): in-memory screen state only, never persisted. */
    val hint = TextFieldState()
    val labelName = TextFieldState()
    val labelAmount = TextFieldState()
    val ocrAvailable: StateFlow<Boolean> = (nutritionCapture?.ocrAvailable ?: flowOf(false))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _state = MutableStateFlow<AiScanUiState>(AiScanUiState.NoPhoto)
    val state: StateFlow<AiScanUiState> = _state.asStateFlow()

    private var scanJob: Job? = null
    private var requestGeneration = 0L

    fun onPhotoCaptured(jpeg: ByteArray) {
        requestGeneration++
        scanJob?.cancel()
        labelName.edit { replace(0, length, "") }
        labelAmount.edit { replace(0, length, "") }
        _state.value = AiScanUiState.Captured(jpeg)
    }

    fun editInput() {
        if (_state.value is AiScanUiState.Scanning) return
        requestGeneration++
        _state.value = _state.value.jpeg?.let { AiScanUiState.Captured(it) } ?: AiScanUiState.NoPhoto
    }

    @OptIn(ExperimentalUuidApi::class)
    fun submit() {
        if (_state.value is AiScanUiState.Scanning || _state.value is AiScanUiState.Result || _state.value is AiScanUiState.Label) return
        val jpeg = _state.value.jpeg
        val input = com.maksimowiczm.foodyou.ai.domain.AiFoodScanRequest(jpeg, hint.text.toString())
        if (!input.isValid || !aiConfigured.value) return
        _state.value = AiScanUiState.Scanning(jpeg)
        val generation = ++requestGeneration
        scanJob = viewModelScope.launch {
            try {
                val captured = nutritionCapture?.capture(input)
                if (generation != requestGeneration) return@launch
                if (captured != null) {
                    _state.value = when (captured) {
                        is NutritionCaptureResult.Foods -> foods(jpeg, captured.result, captured.traces)
                        is NutritionCaptureResult.Label -> {
                            labelName.edit { replace(0, length, captured.review.name.orEmpty()) }
                            labelAmount.edit { replace(0, length, "") }
                            AiScanUiState.Label(jpeg, captured.review, captured.traces)
                        }
                        is NutritionCaptureResult.Failure -> AiScanUiState.Failed(jpeg,
                            captureFailureMessage(captured.failure), captured.failure, captured.traces)
                    }
                } else {
                    // Existing custom/test scanner construction remains usable; production DI always
                    // supplies the complete capture service below.
                    val result = aiFoodScanner.scan(input)
                    if (generation != requestGeneration) return@launch
                    _state.value = when (result) {
                        is AiScanResult.Success -> foods(jpeg, result)
                        is AiScanResult.Failure -> AiScanUiState.Failed(jpeg, result.message)
                        AiScanResult.NotConfigured -> AiScanUiState.Failed(jpeg, NOT_CONFIGURED_MESSAGE)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (generation == requestGeneration) _state.value = AiScanUiState.Failed(jpeg,
                    "Analysis failed. Your input is retained; try again or retake the photo.")
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    private fun foods(jpeg: ByteArray?, result: AiScanResult.Success, traces: List<CaptureCallTrace> = emptyList()): AiScanUiState =
        if (result.estimates.isEmpty()) AiScanUiState.Failed(jpeg, "No usable foods were identified. Try another description or photo.")
        else AiScanUiState.Result(jpeg, AiScanReviewSession.create(Uuid.random().toString(), result.estimates),
            result.rejectedCount, traces = traces)

    fun cancelScan() {
        if (_state.value !is AiScanUiState.Scanning) return
        requestGeneration++
        scanJob?.cancel()
        _state.value = _state.value.jpeg?.let { AiScanUiState.Captured(it) } ?: AiScanUiState.NoPhoto
    }

    fun resolvedLabel(): ResolvedLabelPortion? {
        val label = (_state.value as? AiScanUiState.Label)?.review ?: return null
        val name = labelName.text.toString().trim().takeIf { it.length in 1..256 } ?: return null
        val raw = labelAmount.text.toString().trim()
        if (raw.length !in 1..32 || !raw.matches(Regex("(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)"))) return null
        val amount = raw.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 } ?: return null
        val quantity = when (label.referenceKind) {
            LabelReferenceKind.METRIC -> when (label.reported.reference?.metricUnit) {
                MetricUnit.MILLILITER -> Measurement.Milliliter(amount)
                MetricUnit.GRAM -> Measurement.Gram(amount)
                null -> return null
            }
            LabelReferenceKind.SERVING -> Measurement.Serving(amount)
            LabelReferenceKind.WHOLE_ITEM -> Measurement.Package(amount)
            LabelReferenceKind.UNRESOLVED -> return null
        }
        return label.resolve(quantity, name)
    }

    @OptIn(ExperimentalUuidApi::class)
    fun startLabelPortion(): ScanReviewItem? {
        val current = _state.value as? AiScanUiState.Label ?: return null
        val resolved = resolvedLabel() ?: return null
        val session = AiScanReviewSession.create(Uuid.random().toString(), listOf(resolved.toScanEstimate())).start()
        _state.value = AiScanUiState.Result(current.jpeg, session, labelDerived = true, traces = current.traces)
        return session.next
    }

    private fun captureFailureMessage(failure: CaptureFailure): String = when {
        failure.error == CaptureError.NOT_CONFIGURED -> NOT_CONFIGURED_MESSAGE
        failure.stage == CaptureStage.OCR -> "The label text could not be read. Your photo is retained; retry or retake it."
        failure.stage == CaptureStage.LABEL_PARSE -> "The label nutrition could not be validated. Your photo is retained; retry or retake it."
        else -> "The photo could not be analysed. Your input is retained; retry or retake it."
    }

    fun select(id: String, selected: Boolean) {
        val current = _state.value as? AiScanUiState.Result ?: return
        _state.value = current.copy(review = current.review.select(id, selected))
    }

    fun startSelected(): ScanReviewItem? {
        val current = _state.value as? AiScanUiState.Result ?: return null
        val updated = current.review.start()
        _state.value = current.copy(review = updated)
        return updated.next
    }

    /** Null means a stale/duplicate acknowledgement, rather than a completed queue. */
    fun acknowledgeSaved(id: String): AiScanReviewSession? {
        val current = _state.value as? AiScanUiState.Result ?: return null
        val updated = current.review.acknowledgeSaved(id)
        if (updated == current.review) return null
        _state.value = current.copy(review = updated)
        return updated
    }

    /** Searches locally saved custom foods (the user's own foods) by the AI-guessed name. */
    fun searchCustomFoods(query: String): Flow<PagingData<NutritionalItemSearch>> =
        foodSearchUseCase
            .search(query = query, source = ProductSource.Type.User, excludedRecipeId = null)
            .cachedIn(viewModelScope)

    private companion object {
        const val NOT_CONFIGURED_MESSAGE = "AI is not configured. Add a key in AI settings."
    }
}
