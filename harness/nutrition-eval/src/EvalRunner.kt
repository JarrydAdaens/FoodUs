package com.maksimowiczm.foodyou.nutritioneval

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.*
import com.maksimowiczm.foodyou.ai.infrastructure.model.*
import com.maksimowiczm.foodyou.common.domain.food.*
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.time.Instant
import java.util.UUID
import kotlin.io.encoding.Base64
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.*

internal fun readUtf8(path: Path): String = Files.newBufferedReader(path, Charsets.UTF_8).use { it.readText() }

internal fun uniqueDirectory(parent: Path): Path {
    Files.createDirectories(parent)
    return Files.createDirectory(parent.resolve(Instant.now().toString().replace(":", "-") + "-" + UUID.randomUUID()))
}
internal class ArtifactWriter(val directory: Path, private val secrets: List<String>) {
    fun text(name: String, value: String) {
        ensure(name.matches(Regex("[a-z0-9][a-z0-9.-]{0,100}")))
        fun redact(text: String): String {
            var safe = text
            for (secret in secrets) safe = safe.replace(secret, "[REDACTED]")
            // AI envelopes carry JSON inside message.content. Inspect successively decoded
            // JSON escapes without rewriting harmless provider text or trusting nested syntax.
            val escape = Regex("\\\\(?:u([0-9a-fA-F]{4})|([\"\\\\/bfnrt]))")
            var decoded = safe
            repeat(32) {
                val next = escape.replace(decoded) { match ->
                    val unicode = match.groupValues[1]
                    if (unicode.isNotEmpty()) unicode.toInt(16).toChar().toString()
                    else when (match.groupValues[2]) {
                        "b" -> "\b"
                        "f" -> "\u000c"
                        "n" -> "\n"
                        "r" -> "\r"
                        "t" -> "\t"
                        else -> match.groupValues[2]
                    }
                }
                if (secrets.any { it.isNotEmpty() && next.contains(it) }) return "[REDACTED]"
                if (next == decoded) return safe
                decoded = next
            }
            // Do not preserve a body whose remaining encoding exceeds the inspection bound.
            return "[REDACTED:ESCAPE_DEPTH]"
        }
        fun redactJson(element: JsonElement): JsonElement = when (element) {
            is JsonObject -> JsonObject(element.entries.associate { redact(it.key) to redactJson(it.value) })
            is JsonArray -> JsonArray(element.map(::redactJson))
            is JsonPrimitive -> if (element.isString) JsonPrimitive(redact(element.content)) else element
        }
        // Parse valid JSON before checking echoes so Unicode/backslash escaped credentials cannot leak.
        val parsed = runCatching { wireJson.parseToJsonElement(value) }.getOrNull()
        val redacted = parsed?.let(::redactJson)
        val safe = if (parsed != null && parsed != redacted) wireJson.encodeToString(JsonElement.serializer(), redacted!!) else redact(value)
        Files.newBufferedWriter(directory.resolve(name), Charsets.UTF_8, CREATE_NEW).use { it.write(safe) }
    }
    fun json(name: String, value: JsonElement) = text(name, wireJson.encodeToString(JsonElement.serializer(), value) + "\n")
}
internal data class CaseExecution(val actual: JsonObject, val traces: List<CaptureCallTrace>, val ocrText: String?, val raw: List<RawCall>, val mockRequests: List<String>)
internal fun nullable(value: String?): JsonElement = value?.let(::JsonPrimitive) ?: JsonNull
internal fun nullable(value: Long?): JsonElement = value?.let(::JsonPrimitive) ?: JsonNull
internal fun costJson(cost: EstimatedCallCost?): JsonElement = cost?.let { buildJsonObject {
    put("amount", it.amount); put("currency", it.currency); put("provenance", it.priceSource)
} } ?: JsonNull
internal fun traceJson(trace: CaptureCallTrace, config: EvalConfig): JsonObject = buildJsonObject {
    put("step", trace.stage.name); put("provider", trace.provider.name); put("model", nullable(trace.model))
    put("startedAtEpochMilliseconds", trace.startedAtEpochMilliseconds); put("durationMilliseconds", trace.durationMilliseconds)
    put("status", trace.status.name); put("imageBytes", nullable(trace.imageBytes))
    put("providerProcessingMilliseconds", nullable(trace.providerProcessingMilliseconds))
    put("schemaVersion", trace.schemaVersion)
    put("tokens", trace.usage?.let { buildJsonObject { put("input", nullable(it.input)); put("output", nullable(it.output)); put("total", nullable(it.total)) } } ?: JsonNull)
    val configuredCost = if (trace.stage == CaptureStage.OCR) config.costs.ocr?.let {
        EstimatedCallCost(it.perImage, it.currency, it.provenance + "; per attempted image")
    } else config.costs.ai?.let { price ->
        val input = trace.usage?.input; val output = trace.usage?.output
        val amount = if (input == null || output == null) null else
            (input / 1_000_000.0) * price.inputPerMillion + (output / 1_000_000.0) * price.outputPerMillion
        if (amount == null || !amount.isFinite()) null else
            EstimatedCallCost(amount, price.currency, price.provenance + "; input/output tokens per million")
    }
    val cost = trace.estimatedCost ?: configuredCost
    put("aiCost", if (trace.stage == CaptureStage.OCR) JsonNull else costJson(cost))
    put("ocrCost", if (trace.stage == CaptureStage.OCR) costJson(cost) else JsonNull)
    put("pricingBasis", if (trace.estimatedCost != null) "provider-reported" else if (cost != null) "configured-estimate" else "unavailable")
    put("synthetic", config.mode == "offline")
}
internal fun normalizedReview(review: LabelNutritionReview) = buildJsonObject {
    put("name", nullable(review.name)); put("referenceKind", review.referenceKind.name)
    put("reported", wireJson.encodeToJsonElement(ReportedNutrition.serializer(), review.reported))
}

/** Same production adapters and request builders as the app; no separate HTTP implementation. */
internal suspend fun executeCase(prepared: Prepared, case: EvalCase): CaseExecution {
    val cfg = prepared.config
    val aiEngine = EvalEngine(cfg.mode == "offline", case.isLabel, false)
    val ocrEngine = EvalEngine(cfg.mode == "offline", case.isLabel, true)
    val transport = NutritionAiTransport(aiEngine)
    val extractor = OcrSpaceTextExtractor(ocrEngine)
    val submission = ScanSubmissionConfig(AiRuntimeConfig(prepared.aiKey, cfg.ai.endpoint, cfg.ai.model))
    val ocrConfig = OcrRuntimeConfig(prepared.ocrKey, cfg.ocr.endpoint, enabled = true)
    val traces = mutableListOf<CaptureCallTrace>()
    var recognised: String? = null
    var result: JsonElement = JsonNull
    var failure: CaptureFailure? = null
    var grounding: String? = null
    try {
        when (cfg.lane) {
            "A" -> when (val response = OpenRouterAiImageRouteScanner(transport).scan(case.image, submission)) {
                is AiImageRouteResult.Failure -> { failure = response.failure; response.trace?.let(traces::add) }
                is AiImageRouteResult.Success -> {
                    traces.add(response.trace)
                    result = when (val route = response.route) {
                        AiImageRoute.NutritionLabel -> buildJsonObject { put("route", "nutrition_label") }
                        is AiImageRoute.FoodEstimate -> buildJsonObject {
                            put("route", "food_estimate")
                            put("foods", wireJson.encodeToJsonElement(ListSerializer(AiFoodEstimate.serializer()), route.result.estimates))
                            put("rejectedCount", route.result.rejectedCount)
                        }
                    }
                }
            }
            "B", "C" -> when (val extracted = extractor.extract(case.image, ocrConfig)) {
                is OcrResult.Failure -> { failure = extracted.failure; extracted.trace?.let(traces::add) }
                is OcrResult.Success -> {
                    recognised = extracted.content.text
                    extracted.trace?.let(traces::add)
                    if (cfg.lane == "B") result = buildJsonObject { put("route", "nutrition_label"); put("ocrTextFile", "ocr.txt") }
                    else when (val parsed = OpenRouterLabelNutritionParser(transport).parse(extracted.content, submission)) {
                        is LabelParseResult.Failure -> { failure = parsed.failure; parsed.trace?.let(traces::add) }
                        is LabelParseResult.Success -> {
                            parsed.trace?.let(traces::add)
                            grounding = "production-ocr-source-validated"
                            result = buildJsonObject {
                                put("route", "nutrition_label"); put("label", rawCompletion(aiEngine.calls) ?: JsonNull)
                                put("review", normalizedReview(parsed.review))
                            }
                        }
                    }
                }
            }
            "D" -> {
                grounding = "evaluation-only-image-claims-not-ocr-grounded"
                when (val response = transport.complete(directLabelRequest(case.image, submission), submission.ai,
                    CaptureStage.VISION, case.image.size.toLong())) {
                    is NutritionAiResponse.Failure -> { failure = response.failure; response.trace?.let(traces::add) }
                    is NutritionAiResponse.Success -> {
                        val label = baselineSchema(response.content)
                        traces.add(response.trace.copy(status = if (label == null) CaptureCallStatus.FAILURE else CaptureCallStatus.SUCCESS))
                        if (label == null) failure = CaptureFailure(CaptureStage.VISION, CaptureError.AI_PARSING)
                        else result = buildJsonObject { put("route", "nutrition_label"); put("label", label) }
                    }
                }
            }
        }
    } finally { transport.close(); extractor.close() }
    val actual = buildJsonObject {
        put("artifactVersion", 1); put("caseId", case.id); put("lane", cfg.lane)
        put("mode", cfg.mode); put("status", if (failure == null) "SUCCESS" else "FAILURE")
        put("grounding", nullable(grounding)); put("result", result)
        put("failure", failure?.let { buildJsonObject { put("stage", it.stage.name); put("category", it.error.name) } } ?: JsonNull)
    }
    // Lane C's fixed order is OCR followed by parser, rather than engine construction order.
    val raw = if (cfg.lane in setOf("B", "C")) ocrEngine.calls + aiEngine.calls else aiEngine.calls
    return CaseExecution(actual, traces, recognised, raw, ocrEngine.requestBodies + aiEngine.requestBodies)
}
internal const val BASELINE_VERSION = "evaluation-vision-label-1"
internal val BASELINE_INSTRUCTION = """
    Evaluation-only image input override, version evaluation-vision-label-1.
    Read the supplied image directly instead of supplied OCR. Keep the shared label JSON schema,
    fields, units, unknown-value rules and printed reference rules below. In source properties quote
    visible printed lines. These are model claims; no OCR source validation is available for this lane.
""".trimIndent()
@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
internal fun directLabelRequest(image: ByteArray, config: ScanSubmissionConfig) = ChatCompletionRequest(
    config.ai.model, listOf(
        ChatMessage("system", listOf(TextContent(LabelNutritionPrompt.PROMPT + "\n" + BASELINE_INSTRUCTION))),
        ChatMessage("user", listOf(ImageContent(ImageUrl("data:image/jpeg;base64," + Base64.encode(image))))),
    ))
/** Schema/bounds only. NEVER build fake recognised text from these claims to pass the production validator. */
internal fun baselineSchema(content: String): JsonObject? = runCatching {
    val obj = wireJson.parseToJsonElement(content).jsonObject
    require(obj.keys == setOf("schema", "name", "basis", "facts"))
    require(obj["schema"]?.jsonPrimitive?.content == NutritionCaptureVersions.SCHEMA)
    require(obj["name"] == JsonNull || obj["name"]?.jsonPrimitive?.isString == true && obj["name"]!!.jsonPrimitive.content.length in 1..256)
    val basis = obj["basis"]
    if (basis != JsonNull) {
        val b = basis!!.jsonObject
        require(b.keys == setOf("kind", "amount", "unit", "source", "column", "servingMetric"))
        val kind = b["kind"]!!.jsonPrimitive.content
        val amount = b["amount"]!!.jsonPrimitive.double
        val unit = b["unit"]!!.jsonPrimitive.content
        require(amount.isFinite() && amount > 0 && !b["amount"]!!.jsonPrimitive.isString)
        require(kind == "metric" && unit.lowercase() in setOf("g", "ml") || kind == "serving" && unit == "serving" && amount == 1.0 || kind == "whole_item" && unit == "item" && amount == 1.0)
        require(b["column"]!!.jsonPrimitive.int in 0..7 && !b["column"]!!.jsonPrimitive.isString)
        require(b["source"]!!.jsonPrimitive.isString && b["source"]!!.jsonPrimitive.content.length in 1..4096)
        if (b["servingMetric"] != JsonNull) {
            val m = b["servingMetric"]!!.jsonObject
            require(kind == "serving" && m.keys == setOf("value", "unit", "source"))
            require(!m["value"]!!.jsonPrimitive.isString && m["value"]!!.jsonPrimitive.double.let { it.isFinite() && it > 0 })
            require(m["unit"]!!.jsonPrimitive.content.lowercase() in setOf("g", "ml"))
            require(m["source"]!!.jsonPrimitive.isString && m["source"]!!.jsonPrimitive.content.length in 1..4096)
        }
    }
    val facts = obj["facts"]!!.jsonArray
    require(facts.size <= NutritionFactsField.entries.size)
    val seen = mutableSetOf<String>()
    for (element in facts) {
        val f = element.jsonObject
        require(f.keys == setOf("field", "value", "unit", "source"))
        val field = f["field"]!!.jsonPrimitive.content
        require(NutritionFactsField.entries.any { it.name == field } && seen.add(field))
        if (f["value"] == JsonNull) require(f["unit"] == JsonNull && f["source"] == JsonNull)
        else {
            val value = f["value"]!!.jsonPrimitive
            require(!value.isString && value.double.let { it.isFinite() && it >= 0 })
            val unit = f["unit"]!!.jsonPrimitive.content.lowercase()
            require(unit in if (field == "Energy") setOf("kcal", "kj") else setOf("g", "mg", "ug", "mcg", "µg", "μg"))
            require(f["source"]!!.jsonPrimitive.isString && f["source"]!!.jsonPrimitive.content.length in 1..4096)
        }
    }
    obj
}.getOrNull()

internal suspend fun runEvaluation(root: Path, prepared: Prepared): Pair<Path, Boolean> {
    val cfg = prepared.config
    val sources = productionHashes(root) // Validate all version-source paths before any paid call.
    val runnerSources = runnerHashes(root)
    val group = when (cfg.lane) { "B" -> "ocr"; "C" -> "pipelines"; else -> "models" }
    val subject = cfg.lane + "-" + (if (cfg.lane == "B") cfg.ocr.provider else cfg.ai.model + if (cfg.lane == "C") "-" + cfg.ocr.provider else "")
    val run = uniqueDirectory(safeOutputRoot(root, "harness/eval-results/" + group + "/" + subjectSlug(subject)))
    val writer = ArtifactWriter(run, prepared.secrets)
    val configJson = wireJson.encodeToJsonElement(EvalConfig.serializer(), cfg)
    writer.json("effective-config.json", configJson)
    val started = System.currentTimeMillis()
    val casesJson = mutableListOf<JsonElement>()
    var passed = true
    for (case in prepared.cases) for (repeatIndex in 1..cfg.repeats) {
        val caseDir = Files.createDirectories(run.resolve(case.id))
        val destination = Files.createDirectory(caseDir.resolve("repeat-" + repeatIndex.toString().padStart(3, '0')))
        val caseWriter = ArtifactWriter(destination, prepared.secrets)
        val caseStarted = System.currentTimeMillis()
        val nanoStarted = System.nanoTime()
        val execution = executeCase(prepared, case)
        val duration = (System.nanoTime() - nanoStarted) / 1_000_000
        caseWriter.json("actual.json", execution.actual)
        caseWriter.json("trace.json", buildJsonObject {
            put("artifactVersion", 1); put("startedAtEpochMilliseconds", caseStarted); put("durationMilliseconds", duration)
            put("calls", JsonArray(execution.traces.map { traceJson(it, cfg) }))
            put("requests", JsonArray(execution.raw.mapIndexed { index, raw -> buildJsonObject {
                put("index", index); put("sha256", raw.requestSha256); put("httpStatus", raw.status?.let(::JsonPrimitive) ?: JsonNull)
                put("responseFile", if (raw.responseBody == null) JsonNull else JsonPrimitive("response-" + index + ".json"))
            } }))
        })
        execution.ocrText?.let { caseWriter.text("ocr.txt", it) }
        execution.raw.forEachIndexed { index, raw -> raw.responseBody?.let { caseWriter.text("response-" + index + ".json", it) } }
        // Immutable snapshot is for offline grading; source truth is never updated by a run.
        caseWriter.text("expected.snapshot.json", case.expectedBytes.toString(Charsets.UTF_8))
        val ok = execution.actual["status"]?.jsonPrimitive?.content == "SUCCESS"
        passed = passed && ok
        casesJson.add(buildJsonObject {
            put("caseId", case.id); put("repeat", repeatIndex); put("path", case.id + "/repeat-" + repeatIndex.toString().padStart(3, '0'))
            put("imageSha256", hash(case.image)); put("expectedSha256", hash(case.expectedBytes)); put("status", if (ok) "SUCCESS" else "FAILURE")
        })
    }
    writer.json("run.json", buildJsonObject {
        put("artifactVersion", 1); put("runnerVersion", "nutrition-eval-1"); put("schemaVersion", NutritionCaptureVersions.SCHEMA)
        put("visionPromptVersion", NutritionCaptureVersions.VISION_PROMPT); put("labelPromptVersion", NutritionCaptureVersions.LABEL_PROMPT)
        put("visionPromptSha256", hash(AiImageRoutePrompt.PROMPT)); put("labelPromptSha256", hash(LabelNutritionPrompt.PROMPT))
        put("baselinePromptVersion", BASELINE_VERSION); put("baselinePromptSha256", hash(LabelNutritionPrompt.PROMPT + "\n" + BASELINE_INSTRUCTION))
        put("configSha256", hash(wireJson.encodeToString(EvalConfig.serializer(), cfg)))
        put("lane", cfg.lane); put("mode", cfg.mode); put("synthetic", cfg.mode == "offline")
        put("javaVersion", System.getProperty("java.version")); put("kotlinVersion", KotlinVersion.CURRENT.toString())
        put("startedAtEpochMilliseconds", started); put("durationMilliseconds", System.currentTimeMillis() - started)
        put("maximumCallCount", prepared.cases.size * cfg.repeats * if (cfg.lane == "C") 2 else 1)
        put("classifierIncluded", cfg.lane == "A"); put("gradingPerformed", false)
        put("timingBoundary", "case execution includes production adapters, validation and client lifecycle; excludes preflight, image preparation, output writes, Gradle build and launcher")
        put("cases", JsonArray(casesJson)); put("status", if (passed) "SUCCESS" else "FAILURE")
        put("productionSources", sources); put("runnerSources", runnerSources)
    })
    return run to passed
}
internal fun productionHashes(root: Path): JsonObject = buildJsonObject {
    val base = "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/ai/"
    put("gradle/libs.versions.toml", hash(Files.readAllBytes(safeExisting(root, "gradle/libs.versions.toml"))))
    for (name in listOf("domain/NutritionCaptureContracts.kt", "domain/AiImageRoutePrompt.kt", "domain/LabelNutritionPrompt.kt",
        "infrastructure/model/ChatCompletion.kt", "domain/AiFoodEstimateCollectionParser.kt", "domain/AiFoodEstimateParser.kt", "domain/LabelNutritionReview.kt", "domain/AiImageRouteParser.kt", "domain/AiScanPrompt.kt", "domain/AiFoodEstimate.kt", "domain/CaptureCallTrace.kt", "infrastructure/NutritionAiTransport.kt", "infrastructure/OcrSpaceTextExtractor.kt",
        "infrastructure/OpenRouterAiImageRouteScanner.kt", "infrastructure/OpenRouterLabelNutritionParser.kt", "infrastructure/StrictLabelNutritionResponseParser.kt")) {
        put(base + name, hash(Files.readAllBytes(safeExisting(root, base + name))))
    }
}

internal fun runnerHashes(root: Path): JsonObject = buildJsonObject {
    for (relative in listOf("app/build.gradle.kts", "harness/nutrition-eval/run.ps1", "harness/nutrition-eval/launcher.ps1",
        "harness/nutrition-eval/src/EvalConfig.kt", "harness/nutrition-eval/src/EvalEngine.kt", "harness/nutrition-eval/src/EvalRunner.kt",
        "harness/nutrition-eval/src/EvalSelfTest.kt", "harness/nutrition-eval/src/NutritionEvalMain.kt")) {
        put(relative, hash(Files.readAllBytes(safeExisting(root, relative))))
    }
}
