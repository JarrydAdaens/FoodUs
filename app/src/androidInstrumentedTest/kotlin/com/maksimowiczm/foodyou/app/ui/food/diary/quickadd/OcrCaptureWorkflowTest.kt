package com.maksimowiczm.foodyou.app.ui.food.diary.quickadd

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.room.Room
import androidx.test.core.app.launchActivity
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.app.infrastructure.android.DeveloperActivity
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.app.navigation.FoodDiaryCreateQuickAdd
import com.maksimowiczm.foodyou.app.navigation.Home
import com.maksimowiczm.foodyou.app.navigation.ScanQuickAddHandoff
import com.maksimowiczm.foodyou.app.ui.common.utility.EnergyFormatter
import com.maksimowiczm.foodyou.app.ui.common.utility.LocalEnergyFormatter
import com.maksimowiczm.foodyou.app.ui.food.diary.aiscan.AiScanReviewSession
import com.maksimowiczm.foodyou.app.ui.food.diary.aiscan.AiScanScreen
import com.maksimowiczm.foodyou.app.ui.food.diary.aiscan.AiScanUiState
import com.maksimowiczm.foodyou.app.ui.food.diary.aiscan.AiScanViewModel
import com.maksimowiczm.foodyou.common.config.AppConfig
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.domain.food.*
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.MotionEvent
import android.view.WindowInsets
import android.graphics.Rect
import com.maksimowiczm.foodyou.app.ui.developer.inspection.*
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.food.search.domain.NutritionalItemSearchUseCase
import com.maksimowiczm.foodyou.fooddiary.domain.entity.ManualDiaryEntry
import com.maksimowiczm.foodyou.fooddiary.domain.entity.ManualDiaryEntryId
import com.maksimowiczm.foodyou.fooddiary.domain.repository.ManualDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomManualDiaryEntryRepository
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.DiarySlotEntity
import foodyou.app.generated.resources.*
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.*
import org.junit.Test
import org.koin.compose.KoinIsolatedContext
import org.koin.core.context.GlobalContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Complete production OCR orchestration/review, actual handoff and IN-MEMORY Room
 * database. Global settings and diary repositories are never resolved. The fake scanner returns
 * synthetic JSON, and the only image is a generated solid-color JPEG; no camera or endpoint runs.
 */
@SdkSuppress(minSdkVersion = 30)
class OcrCaptureWorkflowTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val date = LocalDate(2026, 1, 2)
    private var activityPackage = "not-created"
    @Volatile private var fixtureCrash: String? = null
    private lateinit var decor: View
    private lateinit var nav: NavHostController
    private lateinit var database: FoodYouDatabase
    private lateinit var repository: ManualDiaryEntryRepository
    private lateinit var model: AiScanViewModel
    private var scannerCalls = 0
    private var acceptedRoute: FoodDiaryCreateQuickAdd? = null

    @Volatile private var insertAttempts = 0
    private var repeatFirstOpen = false
    private var completionCount = 0

    private var routeIsLabel = true
    private var failOcr = false
    private var labelReview = syntheticLabel()
    private val events = mutableListOf<String>()
    private var parseGate: CompletableDeferred<Unit>? = null
    private var parseEntered = CompletableDeferred<Unit>()
    private var syntheticWindow: android.view.Window? = null
    private var inspectLabels = false
    private var inspector: UiInspectorState? = null

    @Test fun explicitNameAndAmountSaveUnknownsZeroAndPrintedContextWithoutDuplicates() {
        repeatFirstOpen = true
        withFlow {
            assertTrue(model.state.value is AiScanUiState.Label)
            assertFalse(driver.control(label(Res.string.ocr_capture_continue)).isEnabled)
            setField(Res.string.ocr_capture_amount_g, "40")
            assertFalse(driver.control(label(Res.string.ocr_capture_continue)).isEnabled)
            setField(Res.string.ocr_capture_name, "Synthetic label food")
            captureQueue("label-review")
            clickText(label(Res.string.ocr_capture_continue))
            assertQuickAddRoute()
            assertField(Res.string.unit_energy, "")
            assertField(Res.string.nutriment_proteins, "4")
            assertField(Res.string.nutriment_sugars, "0")
            assertField(Res.string.weight, "40")
            assertField(Res.string.label_number_of_servings, "")
            captureQueue("label-quick-add")
            clickSave()
            expectSavedCount(1)
            val saved = entries().single()
            assertNull(saved.nutritionFacts.energy.value)
            assertEquals(4.0, saved.nutritionFacts.proteins.value)
            assertEquals(0.0, saved.nutritionFacts.sugars.value)
            assertEquals(0.0004, saved.nutritionFacts.sodium.value!!, 0.0000001)
            assertNull(saved.nutritionFacts.carbohydrates.value)
            assertEquals(40.0, saved.weightGrams)
            assertNull(saved.servingCount)
            assertTrue(saved.description!!.contains("per 100.0 g"))
            assertTrue(saved.description!!.contains("consumed 40.0 g"))
            val snapshot = saved.nutritionFacts
            labelReview = labelReview.copy(reported = labelReview.reported.copy(facts = NutritionFacts()))
            assertEquals(snapshot, entries().single().nutritionFacts)
            assertEquals(1, insertAttempts)
            assertEquals(0, scannerCalls)
            assertEquals(listOf("vision", "ocr", "parser"), events)
            assertCompletedBackStack()
        }
    }

    @Test fun cancelUnsavedLabelEditsThenReopenAndSaveOnlyExplicitChanges() = withFlow {
        setField(Res.string.ocr_capture_name, "Synthetic label food")
        setField(Res.string.ocr_capture_amount_g, "40")
        clickText(label(Res.string.ocr_capture_continue))
        setField(Res.string.unit_energy, "90")
        clickText(label(Res.string.action_go_back))
        clickText(label(Res.string.action_discard))
        assertEquals(0, entries().size)
        assertTrue((model.state.value as AiScanUiState.Result).labelDerived)
        acceptSelected()
        assertField(Res.string.unit_energy, "")
        setField(Res.string.unit_energy, "95")
        clickSave()
        expectSavedCount(1)
        assertEquals(95.0, entries().single().nutritionFacts.energy.value)
        assertEquals(4.0, entries().single().nutritionFacts.proteins.value)
        assertEquals(0.0, entries().single().nutritionFacts.sugars.value)
        assertEquals(listOf("vision", "ocr", "parser"), events)
        assertCompletedBackStack()
    }

    @Test fun ocrFailureKeepsPhotoAndRetryRunsNoParserUntilExtractionSucceeds() {
        failOcr = true
        withFlow(expectResult = false) {
            val failed = model.state.value as AiScanUiState.Failed
            assertEquals(CaptureStage.OCR, failed.failure!!.stage)
            assertSame(syntheticJpeg, failed.jpeg)
            assertEquals(listOf("vision", "ocr"), events)
            failOcr = false
            clickText(label(Res.string.action_submit))
            await("label review after explicit retry") { model.state.value is AiScanUiState.Label }
            assertEquals(listOf("vision", "ocr", "vision", "ocr", "parser"), events)
            assertEquals(0, entries().size)
        }
    }

    @Test fun normalFoodUsesOneVisionCallAndUnresolvedLabelCannotContinue() {
        routeIsLabel = false
        withFlow {
            assertTrue(model.state.value is AiScanUiState.Result)
            assertEquals(listOf("vision"), events)
            assertEquals(0, scannerCalls)
            assertEquals(0, entries().size)
        }
        routeIsLabel = true
        labelReview = syntheticLabel().copy(referenceKind = LabelReferenceKind.UNRESOLVED,
            reported = syntheticLabel().reported.copy(basis = ReportedBasis.UNSPECIFIED, reference = null, needsReview = true))
        withFlow {
            findText(label(Res.string.ocr_capture_unresolved))
            assertFalse(driver.control(label(Res.string.ocr_capture_continue)).isEnabled)
            setField(Res.string.ocr_capture_name, "Unresolved synthetic")
            onMain { model.labelAmount.edit { replace(0, length, "40") } }
            onMain { assertNull(model.resolvedLabel()) }
            assertFalse(driver.control(label(Res.string.ocr_capture_continue)).isEnabled)
            assertEquals(0, entries().size)
        }
    }

    @Test fun lateParserCannotReplaceAReplacementPhotoOrCreateAnyEntry() {
        parseGate = CompletableDeferred()
        withFlow(waitForResponse = false) {
            await("synthetic parser entered") { parseEntered.isCompleted }
            val replacement = syntheticJpeg.copyOf().also { it[10] = (it[10].toInt() xor 1).toByte() }
            clickText(label(Res.string.ocr_capture_cancel))
            assertTrue(model.state.value is AiScanUiState.Captured)
            assertSame(syntheticJpeg, model.state.value.jpeg)
            onMain { model.onPhotoCaptured(replacement) }
            parseGate!!.complete(Unit)
            SystemClock.sleep(300)
            val state = model.state.value
            assertTrue(state is AiScanUiState.Captured)
            assertSame(replacement, state.jpeg)
            assertEquals(0, entries().size)
        }
    }

    @Test fun heldLabelFieldExportsStructuralSourceWithoutTypedFoodContent() {
        inspectLabels = true
        withFlow {
            setField(Res.string.ocr_capture_name, "PRIVATE-SYNTHETIC-NAME")
            onMain { syntheticWindow?.insetsController?.hide(WindowInsets.Type.ime()) }
            SystemClock.sleep(250)
            var field: AccessibilityNodeInfo? = findText(label(Res.string.ocr_capture_name))
            var editable: AccessibilityNodeInfo? = null
            while (field != null && editable == null) {
                editable = descendants(field).firstOrNull { it.isEditable }
                field = field.parent
            }
            val bounds = Rect().also(requireNotNull(editable)::getBoundsInScreen)
            val local = onMain {
                val origin = IntArray(2).also(decor::getLocationOnScreen)
                bounds.exactCenterX() - origin[0] to bounds.exactCenterY() - origin[1]
            }
            val down = SystemClock.uptimeMillis()
            fun touch(action: Int) = onMain {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, local.first, local.second, 0)
                decor.dispatchTouchEvent(event)
                event.recycle()
            }
            touch(MotionEvent.ACTION_DOWN)
            SystemClock.sleep(UiInspectorState.HOLD_MILLIS + 250)
            touch(MotionEvent.ACTION_UP)
            await("actual label field source selection") { inspector?.snapshot != null }
            val selected = onMain { requireNotNull(inspector?.snapshot) }
            assertEquals("LabelNutritionReviewSection.Name", selected.copyText(false))
            val exported = selected.copyText(true)
            assertTrue(exported.contains("LabelNutritionReviewSection.kt"))
            assertFalse(exported.contains("PRIVATE-SYNTHETIC-NAME"))
            java.io.File(instrumentation.targetContext.cacheDir, "foodus-story35-label-source.txt").writeText(exported)
        }
    }

    private fun withFlow(json: String = PIE, expectResult: Boolean = true, waitForResponse: Boolean = true, checkFlow: () -> Unit) {
        val applicationKoin = GlobalContext.get()
        database = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, FoodYouDatabase::class.java).build()
        val roomRepository = RoomManualDiaryEntryRepository(database.manualDiaryEntryDao)
        repository = object : ManualDiaryEntryRepository by roomRepository {
            override suspend fun insert(name: String, diarySlotId: Long, date: LocalDate,
                nutritionFacts: NutritionFacts, createdAt: LocalDateTime, description: String?,
                isPlaceholder: Boolean, servingCount: Double?, weightGrams: Double?,
                capturedPortion: com.maksimowiczm.foodyou.common.domain.measurement.Measurement?): ManualDiaryEntryId {
                insertAttempts++
                return roomRepository.insert(name, diarySlotId, date, nutritionFacts, createdAt,
                    description, isPlaceholder, servingCount, weightGrams, capturedPortion)
            }
        }
        insertAttempts = 0
        runBlocking {
            database.diarySlotDao.insertWithLastRank(DiarySlotEntity(1, "Synthetic meal", 0, 0, 23, 59))
        }
        events.clear()
        parseEntered = CompletableDeferred()
        scannerCalls = 0
        completionCount = 0
        acceptedRoute = null
        val config = object : AppConfig by applicationKoin.get<AppConfig>() {
            override val aiApiKey = ""
            override val aiEndpoint = ""
            override val aiModel = ""
        }
        val preferences = object : UserPreferencesRepository<AiSettings> {
            override fun observe() = flowOf(AiSettings("synthetic-dummy-key", null, null, null))
            override suspend fun update(transform: AiSettings.() -> AiSettings) = error("No settings writes")
        }
        val scanner = object : AiFoodScanner {
            override suspend fun scan(jpeg: ByteArray, hint: String?): AiScanResult {
                scannerCalls++
                check(jpeg.contentEquals(syntheticJpeg)) { "Only the generated image is permitted" }
                return AiFoodEstimateCollectionParser.parse(json)
                    ?: AiScanResult.Failure("Could not understand the AI response.")
            }
        }
        val submission = ScanSubmissionConfig(AiRuntimeConfig("synthetic-ai-key", "https://example.test/chat", "synthetic/model"),
            OcrRuntimeConfig("synthetic-ocr-key", "https://example.test/ocr", enabled = true))
        val source = object : NutritionCaptureConfigSource {
            override val ocrAvailable = MutableStateFlow(true)
            override suspend fun snapshot() = submission
        }
        val vision = object : AiImageRouteScanner {
            override suspend fun scan(jpeg: ByteArray, config: ScanSubmissionConfig, hint: String?): AiImageRouteResult {
                events.add("vision")
                assertEquals(submission.ai, config.ai)
                val route = if (routeIsLabel) AiImageRoute.NutritionLabel else
                    AiImageRoute.FoodEstimate(requireNotNull(AiFoodEstimateCollectionParser.parse(json)))
                return AiImageRouteResult.Success(route, syntheticTrace(CaptureStage.VISION))
            }
        }
        val extractor = object : OcrTextExtractor {
            override suspend fun extract(jpeg: ByteArray, config: OcrRuntimeConfig): OcrResult {
                events.add("ocr")
                return if (failOcr) OcrResult.Failure(CaptureFailure(CaptureStage.OCR, CaptureError.PROVIDER))
                else OcrResult.Success(RecognisedLabelText("Per 100 g\nProtein 10 g\nSugar 0 g"), trace = syntheticTrace(CaptureStage.OCR))
            }
        }
        val parser = object : LabelNutritionParser {
            override suspend fun parse(text: RecognisedLabelText, config: ScanSubmissionConfig): LabelParseResult {
                events.add("parser")
                assertEquals(submission.ai, config.ai)
                parseEntered.complete(Unit)
                parseGate?.let { gate -> withContext(NonCancellable) { gate.await() } }
                return LabelParseResult.Success(labelReview, syntheticTrace(CaptureStage.LABEL_PARSE))
            }
        }
        model = AiScanViewModel(scanner, applicationKoin.get<NutritionalItemSearchUseCase>(), ObserveAiConfigured(preferences, config),
            DefaultNutritionCapture(source, scanner, vision, extractor, parser))
        val clock = applicationKoin.get<DateProvider>()
        val isolated = koinApplication {
            modules(module {
                viewModel { model }
                viewModel { (entryDate: LocalDate, diarySlotId: Long) -> CreateQuickAddViewModel(diarySlotId, entryDate, repository, clock) }
            })
        }
        val automation = instrumentation.uiAutomation
        val originalServiceInfo = automation.serviceInfo
        val originalServiceFlags = originalServiceInfo.flags
        val originalExceptionHandler = Thread.getDefaultUncaughtExceptionHandler()
        fixtureCrash = null
        val fixtureExceptionHandler = Thread.UncaughtExceptionHandler { thread, exception ->
            // In-memory diagnostic only: deliberately omit exception messages and arguments.
            fixtureCrash = buildString {
                append(exception.javaClass.name)
                exception.stackTrace.take(12).forEach { frame ->
                    append("[${frame.className}.${frame.methodName}:${frame.lineNumber}]")
                }
            }
            originalExceptionHandler?.uncaughtException(thread, exception)
        }
        try {
            Thread.setDefaultUncaughtExceptionHandler(fixtureExceptionHandler)
            automation.serviceInfo = automation.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
            launchActivity<DeveloperActivity>().use { scenario ->
                scenario.onActivity { activity ->
                    syntheticWindow = activity.window
                    decor = activity.window.decorView
                    activityPackage = activity.packageName
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                    activity.setContent {
                        UiInspectionContent(enabled = inspectLabels, includeHierarchy = true, onIncludeHierarchy = {}) {
                            val currentInspector = LocalUiInspector.current
                            SideEffect { inspector = currentInspector }
                            KoinIsolatedContext(context = isolated) {
                            MaterialTheme {
                                CompositionLocalProvider(LocalEnergyFormatter provides EnergyFormatter.kilocalories) {
                                    FixtureHost()
                                }
                            }
                        }
                        }
                    }
                    model.onPhotoCaptured(syntheticJpeg)
                }
                run {
                    await("synthetic scanner configured") { model.aiConfigured.value }
                    onMain { model.submit() }
                    if (waitForResponse) await("synthetic scan result") {
                        if (expectResult) { if (routeIsLabel) model.state.value is AiScanUiState.Label else model.state.value is AiScanUiState.Result }
                        else model.state.value is AiScanUiState.Failed
                    }
                }
                instrumentation.waitForIdleSync()
                checkFlow()
            }
        } finally {
            parseGate?.complete(Unit)
            Thread.setDefaultUncaughtExceptionHandler(originalExceptionHandler)
            isolated.close()
            syntheticWindow = null
            database.close()
            automation.serviceInfo = originalServiceInfo.apply { flags = originalServiceFlags }
            assertSame("Global application Koin must survive", applicationKoin, GlobalContext.get())
        }
    }

    @Composable private fun FixtureHost() {
        nav = rememberNavController()
        LaunchedEffect(Unit) { nav.navigate(SCAN) }
        NavHost(nav, startDestination = Home) {
            composable<Home> {
                // Canonical production destination, with synthetic readback instead of owner Home data.
                val entries by repository.observeAll(1, date).collectAsState(initial = emptyList())
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    Text(HOME)
                    Text(text(Res.string.neutral_ai_saved_count, entries.size))
                    entries.forEach { Text(it.name) }
                }
            }
            composable(SCAN) { entry ->
                val savedId by entry.savedStateHandle.getStateFlow<String?>(ScanQuickAddHandoff.SAVED_ITEM_KEY, null)
                    .collectAsStateWithLifecycle()
                AiScanScreen(
                    onBack = { error("Not used") },
                    savedScanItemId = savedId,
                    onSavedScanItemConsumed = { entry.savedStateHandle[ScanQuickAddHandoff.SAVED_ITEM_KEY] = null },
                    onScanCompleted = {
                        // Prove persistence exists before navigation success is signalled.
                        assertEquals(review().savedIds.size, entries().size)
                        completionCount++
                        ScanQuickAddHandoff.complete(nav)
                    },
                    onSaveToQuickAdd = { estimate, itemId ->
                        val route = ScanQuickAddHandoff.route(date.toEpochDays().toLong(), 1, estimate, itemId, review().pageIndex, review().queueSize)
                        acceptedRoute = route
                        ScanQuickAddHandoff.open(nav, route)
                        // Reproduce two review callbacks before navigation renders, using production helper.
                        if (repeatFirstOpen) {
                            repeatFirstOpen = false
                            ScanQuickAddHandoff.open(nav, route)
                        }
                    },
                    onAlignPickFood = { error("No global food lookup") },
                    onCreateCustomFood = { error("No global product writes") },
                )
            }
            composable<FoodDiaryCreateQuickAdd> { entry ->
                val route = entry.toRoute<FoodDiaryCreateQuickAdd>()
                val estimate = route.scanEstimateJson?.let(AiFoodEstimateParser::parse)
                CreateQuickAddScreen(onBack = { nav.popBackStack() },
                    onSave = { ScanQuickAddHandoff.saved(nav, route) },
                    diarySlotId = route.diarySlotId, date = LocalDate.fromEpochDays(route.epochDay), scanEstimate = estimate,
                    prefillName = route.prefillName, prefillEnergyKcal = route.prefillEnergyKcal,
                    scanPageIndex = route.scanPageIndex, scanPageCount = route.scanPageCount)
            }
        }
    }

    private fun captureQueue(name: String) {
        val target = requireNotNull(syntheticWindow)
        val geometry = onMain { decor.width to decor.height }
        val bitmap = Bitmap.createBitmap(geometry.first, geometry.second, Bitmap.Config.ARGB_8888)
        try {
            val latch = CountDownLatch(1)
            var result = -1
            onMain { PixelCopy.request(target, bitmap, { result = it; latch.countDown() }, Handler(Looper.getMainLooper())) }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(PixelCopy.SUCCESS, result)
            val folder = java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "foodus-story35-synthetic").apply { mkdirs() }
            java.io.FileOutputStream(java.io.File(folder, name + ".png")).use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally { bitmap.recycle() }
    }

    private fun acceptSelected() {
        clickText(label(Res.string.action_save_selected_foods))
        findText(label(Res.string.headline_quick_add))
        assertNotNull(requireNotNull(acceptedRoute).scanEstimateJson)
        assertNotNull(requireNotNull(acceptedRoute).scanItemId)
    }

    private fun clickSave() = clickText(label(Res.string.action_save))

    private fun entries(): List<ManualDiaryEntry> = runBlocking {
        withTimeout(5_000) { repository.observeAll(1, date).first() }
    }

    private fun review(): AiScanReviewSession = (model.state.value as AiScanUiState.Result).review

    private fun assertQuickAddRoute() {
        assertTrue(onMain { nav.currentDestination?.hasRoute<FoodDiaryCreateQuickAdd>() == true })
    }

    private fun assertNoScanOrAddEntries() {
        assertTrue(onMain { runCatching { nav.getBackStackEntry(SCAN) }.isFailure })
        assertTrue(onMain { runCatching { nav.getBackStackEntry<FoodDiaryCreateQuickAdd>() }.isFailure })
    }

    private fun assertCompletedBackStack() {
        findText(HOME)
        assertEquals(1, completionCount)
        assertTrue(onMain { nav.currentDestination?.hasRoute<Home>() == true })
        assertTrue(onMain { nav.previousBackStackEntry == null })
        assertNoScanOrAddEntries()
        // This is the same pop operation used by Back. No completed workflow can be reopened.
        assertFalse(onMain { nav.popBackStack() })
        assertNoScanOrAddEntries()
    }

    private fun expectSavedCount(count: Int) {
        findText(text(Res.string.neutral_ai_saved_count, count))
        await("exact isolated diary count $count") { entries().size == count }
    }

    private fun text(resource: StringResource, count: Int) = runBlocking { getString(resource, count) }

    private val driver = ScanTestDriver(instrumentation,
        { if (::decor.isInitialized) decor else null }, { activityPackage }, { fixtureCrash })
    private fun assertField(resource: StringResource, expected: String) = driver.awaitField(resource, expected)
    private fun setField(resource: StringResource, value: String) = driver.setField(resource, value)
    private fun findText(text: String) = driver.findText(text)
    private fun clickText(text: String) = driver.clickText(text)
    private fun label(resource: StringResource) = driver.label(resource)
    private fun await(description: String, condition: () -> Boolean) = driver.await(description, condition)
    private fun descendants(node: AccessibilityNodeInfo) = driver.descendants(node)
    private fun <T> onMain(block: () -> T) = driver.onMain(block)

    private val syntheticJpeg by lazy {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.GREEN)
        ByteArrayOutputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 80, output))
            bitmap.recycle()
            output.toByteArray()
        }
    }

    private companion object {
        fun syntheticTrace(stage: CaptureStage) = CaptureCallTrace(stage,
            if (stage == CaptureStage.OCR) CaptureProvider.OCR_SPACE else CaptureProvider.CONFIGURED_AI, 0, 1, CaptureCallStatus.SUCCESS)
        fun syntheticLabel() = LabelNutritionReview(null, ReportedNutrition(NutritionFacts(
            proteins = NutrientValue.Complete(10.0), sugars = NutrientValue.Complete(0.0), sodium = NutrientValue.Complete(0.001)),
            ReportedBasis.REFERENCE_SERVING, PortionDescription(metricAmount = 100.0, metricUnit = MetricUnit.GRAM)), LabelReferenceKind.METRIC)
        const val SCAN = "synthetic-ocr-scan"
        const val HOME = "Synthetic Home Log"
        const val PIE = """{"foods":[{"name":"Synthetic pie","calories":780,"protein":35,"fat":38,"fibre":6,"sugar":12,"vitaminC":0.012,"servingCount":2.5,"weightGrams":250}]}"""
    }
}
