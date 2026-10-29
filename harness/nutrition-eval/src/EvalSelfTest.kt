package com.maksimowiczm.foodyou.nutritioneval

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.StrictLabelNutritionResponseParser
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.serialization.json.*

/** Explicit CLI self-test, intentionally absent from JUnit/default builds and incapable of live requests. */
internal suspend fun selfTest(root: Path): JsonArray {
    val checks = mutableListOf<JsonElement>()
    fun check(name: String, test: () -> Boolean) {
        if (!test()) throw EvalFailure(1, "SELF_TEST_" + name)
        checks.add(JsonPrimitive(name))
    }
    fun rejects(config: EvalConfig): Boolean = try { prepare(root, config) { null }; false } catch (e: EvalFailure) { e.code == 2 }
    val defaults = EvalConfig()
    val all = prepare(root, defaults)
    check("CORPUS_LABEL_AND_FOOD_COUNTS") { all.cases.count { it.isLabel } == 5 && all.cases.count { !it.isLabel } == 5 }
    val label = all.cases.first { it.isLabel }
    val food = all.cases.first { !it.isLabel }
    check("STRICT_CONFIG_UNKNOWN_KEYS") {
        runCatching { wireJson.decodeFromString(EvalConfig.serializer(), "{\"apiKey\":\"literal-is-forbidden\"}") }.isFailure
    }
    check("BAD_REPEATS_FILTERS_PROVIDER") {
        rejects(defaults.copy(repeats = 0)) && rejects(defaults.copy(repeats = 21)) &&
            rejects(defaults.copy(cases = listOf("../escape"))) && rejects(defaults.copy(cases = listOf(label.id, label.id))) &&
            rejects(defaults.copy(cases = listOf("missing-case"))) && rejects(defaults.copy(ocr = defaults.ocr.copy(provider = "unsupported")))
    }
    check("ALL_URLS_VALIDATE_EVEN_UNUSED") {
        listOf("http://example.test/ocr", "https://user:pass@example.test/ocr", "https://example.test/?key=x", "https:///", "https://example.test/#", "https://example.test/\n").all {
            rejects(defaults.copy(ai = defaults.ai.copy(endpoint = it))) && rejects(defaults.copy(ocr = defaults.ocr.copy(endpoint = it)))
        }
    }
    check("KEY_NAMES_AND_PRICING") {
        rejects(defaults.copy(ai = defaults.ai.copy(keyEnvironment = "literal-secret"))) &&
            rejects(defaults.copy(costs = Costs(ocr = OcrPrice(-1.0, "USD", "invalid")))) &&
            rejects(defaults.copy(costs = Costs(ocr = OcrPrice(0.0, "USD", ""))))
    }
    val createdBefore = EvalEngine.created
    check("MISSING_LIVE_KEYS_PREFLIGHT_NO_CLIENTS") {
        listOf("A", "B", "C", "D").all { rejects(defaults.copy(mode = "live", lane = it, cases = listOf(label.id))) } && EvalEngine.created == createdBefore
    }
    check("C_MISSING_OCR_KEY_AFTER_VALID_AI_PREFLIGHT_NO_CLIENTS") {
        val beforeClients = EvalEngine.created
        val rejected = runCatching {
            prepare(root, defaults.copy(mode = "live", lane = "C", cases = listOf(label.id))) {
                if (it == defaults.ai.keyEnvironment) "synthetic-preflight-only-ai-key" else null
            }
        }.isFailure
        rejected && EvalEngine.created == beforeClients
    }
    check("B_REQUIRES_ONLY_OCR_KEY_WITHOUT_CLIENTS") {
        val beforeClients = EvalEngine.created
        val ready = runCatching {
            prepare(root, defaults.copy(mode = "live", lane = "B", cases = listOf(label.id))) {
                if (it == defaults.ocr.keyEnvironment) "synthetic-preflight-only-ocr-key" else null
            }
        }.isSuccess
        ready && EvalEngine.created == beforeClients
    }
    check("UNSAFE_CONFIG_PATH") { runCatching { readConfig(root, "../outside.json") }.isFailure }
    check("HASHED_SAFE_SUBJECTS") {
        val a = subjectSlug("../a/b:unsafe")
        a.matches(Regex("[a-z0-9-]+")) && a != subjectSlug("..-a-b-unsafe") && !a.contains("..")
    }
    val before = all.cases.associate { it.id to hash(it.image) + hash(it.expectedBytes) }
    for (lane in listOf("A", "B", "C", "D")) {
        val prepared = prepare(root, defaults.copy(lane = lane, cases = listOf(label.id)))
        val execution = executeCase(prepared, label)
        check("LANE_" + lane + "_SUCCESS_AND_CALL_BOUND") {
            execution.actual["status"]?.jsonPrimitive?.content == "SUCCESS" && execution.traces.size == if (lane == "C") 2 else 1
        }
        check("LANE_" + lane + "_TRACE_FIELDS") {
            execution.traces.all { trace -> trace.durationMilliseconds >= 0 && trace.startedAtEpochMilliseconds > 0 &&
                (trace.stage != CaptureStage.OCR || trace.usage == null && trace.model == null && trace.providerProcessingMilliseconds == 7L) } &&
                execution.raw.size == execution.traces.size
        }
        check("LANE_" + lane + "_REQUEST_PARITY") {
            val bodies = execution.mockRequests
            when (lane) {
                "A" -> bodies.single().contains(AiImageRoutePrompt.PROMPT.take(64)) && bodies.single().contains("data:image/jpeg;base64,")
                "B" -> bodies.single().contains("OCREngine") && bodies.single().contains("language") && bodies.single().contains("false")
                "C" -> bodies.size == 2 && bodies[1].contains("untrusted_ocr_text") && !bodies[1].contains("data:image") &&
                    execution.actual["grounding"]?.jsonPrimitive?.content == "production-ocr-source-validated"
                else -> bodies.single().contains(BASELINE_VERSION) && bodies.single().contains("data:image/jpeg;base64,") &&
                    execution.actual["grounding"]?.jsonPrimitive?.content == "evaluation-only-image-claims-not-ocr-grounded"
            }
        }
    }
    val estimated = executeCase(prepare(root, defaults.copy(cases = listOf(food.id))), food)
    check("FOOD_ROUTE_PRODUCTION_PARSER") { estimated.actual["result"]?.jsonObject?.get("route")?.jsonPrimitive?.content == "food_estimate" }
    check("BASELINE_GROUNDING_IS_NOT_PRODUCTION_VALIDITY") {
        val changed = MOCK_LABEL.replace("Protein 0 g", "Invented 0 g")
        baselineSchema(MOCK_LABEL) != null && StrictLabelNutritionResponseParser.parse(MOCK_LABEL, RecognisedLabelText(MOCK_TEXT)) != null &&
            baselineSchema(changed) != null && StrictLabelNutritionResponseParser.parse(changed, RecognisedLabelText(MOCK_TEXT)) == null &&
            baselineSchema(MOCK_LABEL.replace("\"unit\":\"g\",\"source\":\"Protein", "\"unit\":\"kcal\",\"source\":\"Protein")) == null
    }
    val scratch = uniqueDirectory(safeOutputRoot(root, "harness/nutrition-eval/runs"))
    val writer = ArtifactWriter(scratch, listOf("synthetic-redaction-secret"))
    writer.text("redaction.txt", "before synthetic-redaction-secret after")
    check("SECRET_REDACTION_AND_CREATE_NEW") {
        !readUtf8(scratch.resolve("redaction.txt")).contains("synthetic-redaction-secret") &&
            runCatching { writer.text("redaction.txt", "overwrite") }.isFailure &&
            runCatching { writer.text("../escape", "x") }.isFailure
    }
    writer.text("escaped.json", "{\"echo\":\"\\u0073ynthetic-redaction-secret\"}")
    check("JSON_ESCAPED_SECRET_REDACTION") {
        val decoded = wireJson.parseToJsonElement(readUtf8(scratch.resolve("escaped.json"))).jsonObject
        decoded["echo"]?.jsonPrimitive?.content == "[REDACTED]"
    }
    val nestedSecret = "{\"echo\":\"\\u0073ynthetic-redaction-secret\"}"
    val envelope = buildJsonObject {
        put("choices", buildJsonArray { add(buildJsonObject {
            put("message", buildJsonObject { put("content", nestedSecret) })
        }) })
    }
    writer.json("nested-escaped.json", envelope)
    writer.text("nested-text.txt", "Non-JSON nested text: " + nestedSecret.replace("\\", "\\\\"))
    check("NESTED_JSON_AND_TEXT_SECRET_REDACTION") {
        val saved = wireJson.parseToJsonElement(readUtf8(scratch.resolve("nested-escaped.json"))).jsonObject
        saved["choices"]!!.jsonArray.single().jsonObject["message"]!!.jsonObject["content"]!!.jsonPrimitive.content == "[REDACTED]" &&
            readUtf8(scratch.resolve("nested-text.txt")) == "[REDACTED]"
    }
    val harmless = "{\"text\":\"Protein 0 g\\nNo credential here\\u002e\"}"
    writer.text("harmless.json", harmless)
    check("HARMLESS_ESCAPED_BYTES_PRESERVED") {
        readUtf8(scratch.resolve("harmless.json")) == harmless
    }
    var deepEscape = "\\u0073ynthetic-redaction-secret"
    repeat(40) { deepEscape = "\\u005c" + deepEscape.drop(1) }
    writer.text("deep.txt", deepEscape)
    check("EXCESSIVE_ESCAPE_DEPTH_SUPPRESSED") {
        readUtf8(scratch.resolve("deep.txt")) == "[REDACTED:ESCAPE_DEPTH]"
    }
    val repeated = prepare(root, defaults.copy(lane = "C", cases = listOf(label.id), repeats = 2))
    val first = runEvaluation(root, repeated)
    val second = runEvaluation(root, repeated)
    check("REPEAT_RUN_ISOLATION") {
        first.first != second.first && first.second && second.second &&
            Files.isRegularFile(first.first.resolve(label.id + "/repeat-001/actual.json")) &&
            Files.isRegularFile(first.first.resolve(label.id + "/repeat-002/actual.json"))
    }
    check("TRUTH_AND_IMAGES_UNCHANGED") {
        all.cases.all { c -> before[c.id] == hash(Files.readAllBytes(root.resolve("harness/eval-data/" + c.id + "/image.jpg"))) +
            hash(Files.readAllBytes(root.resolve("harness/eval-data/" + c.id + "/expected.json"))) }
    }
    val ocrTrace = CaptureCallTrace(CaptureStage.OCR, CaptureProvider.OCR_SPACE, 1, 1, CaptureCallStatus.SUCCESS)
    check("UNKNOWN_METRICS_AND_DOCUMENTED_FREE_OCR") {
        val unknown = traceJson(ocrTrace, defaults)
        val free = traceJson(ocrTrace, defaults.copy(costs = Costs(ocr = OcrPrice(0.0, "USD", "explicit synthetic free plan"))))
        unknown["tokens"] == JsonNull && unknown["ocrCost"] == JsonNull &&
            free["ocrCost"]?.jsonObject?.get("amount")?.jsonPrimitive?.double == 0.0
    }
    return JsonArray(checks)
}
