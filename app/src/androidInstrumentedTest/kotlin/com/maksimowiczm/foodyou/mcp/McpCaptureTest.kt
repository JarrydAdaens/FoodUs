package com.maksimowiczm.foodyou.mcp

import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.domain.food.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module

class McpCaptureTest {
    @Test fun providerFixtureReviewAndCancellation() {
        assumeTrue(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".mcptest"))
        val entered = CompletableDeferred<Unit>()
        val provider = object : NutritionCapture {
            override val ocrAvailable = flowOf(true)
            override suspend fun capture(request: AiFoodScanRequest): NutritionCaptureResult {
                val food = AiFoodEstimate("Synthetic", calories = 90.0, weightGrams = 50.0)
                return when (request.description) {
                    "wait" -> { entered.complete(Unit); awaitCancellation() }
                    "label" -> NutritionCaptureResult.Label(LabelNutritionReview(
                        "Synthetic",
                        ReportedNutrition(food.toNutritionFacts(), ReportedBasis.REFERENCE_SERVING,
                            PortionDescription(metricAmount = 50.0, metricUnit = MetricUnit.GRAM)),
                        LabelReferenceKind.METRIC,
                    ))
                    else -> NutritionCaptureResult.Foods(AiScanResult.Success(listOf(food, food)))
                }
            }
        }
        val app = koinApplication { modules(module { single<NutritionCapture> { provider } }) }
        val tools = McpTools(app.koin, true)
        val handlers = (tools.fileTools() + tools.tasks.tools()).associateBy { it.name }
        runBlocking {
            try {
                withTimeout(10000) {
                    suspend fun preview(description: String): JsonObject {
                        val task = handlers.getValue("scan_preview").call(buildJsonObject {
                            put("allowExternal", true)
                            put("description", description)
                        })
                        val args = buildJsonObject { put("taskId", task.text("taskId")) }
                        if (description == "wait") {
                            entered.await()
                            return handlers.getValue("task_cancel").call(args)
                        }
                        var current = task
                        while (current.text("status") == "running") {
                            delay(10)
                            current = handlers.getValue("task_status").call(args)
                        }
                        return current.getValue("result").jsonObject
                    }
                    assertEquals(2, preview("foods").getValue("estimates").jsonArray.size)
                    val label = preview("label")
                    assertEquals("METRIC", label.text("referenceKind"))
                    assertEquals(50.0, label.getValue("reference").jsonObject.number("metricAmount"), 0.0)
                    assertEquals("cancelled", preview("wait").text("status"))
                }
            } finally {
                tools.tasks.close()
                tools.tasks.join()
                app.close()
            }
        }
    }
}
