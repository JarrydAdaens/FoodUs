package com.maksimowiczm.foodyou.nutritioneval

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.ai.infrastructure.*
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

internal val wireJson = Json { prettyPrint = true; encodeDefaults = true; explicitNulls = true }
@Serializable internal data class EvalConfig(
    val schemaVersion: Int = 1, val mode: String = "offline", val lane: String = "A",
    val cases: List<String> = emptyList(), val repeats: Int = 1,
    val ai: AiConfig = AiConfig(), val ocr: OcrConfig = OcrConfig(),
    val costs: Costs = Costs(), val passThreshold: Int = 80,
)
@Serializable internal data class AiConfig(
    val endpoint: String = AiRuntimeConfig.DEFAULT_ENDPOINT,
    val model: String = AiRuntimeConfig.DEFAULT_MODEL,
    val keyEnvironment: String = "FOODUS_EVAL_AI_KEY",
)
@Serializable internal data class OcrConfig(
    val provider: String = "ocr-space", val endpoint: String = OcrSpacePolicy.DEFAULT_ENDPOINT,
    val keyEnvironment: String = "FOODUS_EVAL_OCR_KEY",
)
@Serializable internal data class Costs(val ai: AiPrice? = null, val ocr: OcrPrice? = null)
@Serializable internal data class AiPrice(
    val inputPerMillion: Double, val outputPerMillion: Double, val currency: String, val provenance: String,
)
@Serializable internal data class OcrPrice(val perImage: Double, val currency: String, val provenance: String)
internal class EvalFailure(val code: Int, val category: String) : Exception(category)
internal fun invalid(reason: String = "INVALID_CONFIG_OR_FIXTURE"): Nothing = throw EvalFailure(2, reason)
internal fun ensure(value: Boolean, reason: String = "INVALID_CONFIG_OR_FIXTURE") { if (!value) invalid(reason) }
internal fun hash(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }
internal fun hash(text: String) = hash(text.toByteArray(Charsets.UTF_8))
internal val casePattern = Regex("[a-z0-9][a-z0-9-]{0,63}")
internal fun subjectSlug(text: String): String {
    val readable = text.lowercase().replace(Regex("[^a-z0-9-]"), "-").trim('-').take(64).ifEmpty { "subject" }
    return readable + "-" + hash(text).take(12)
}
internal data class EvalCase(val id: String, val image: ByteArray, val expected: JsonObject, val expectedBytes: ByteArray) {
    val isLabel: Boolean get() = expected["route"]?.jsonPrimitive?.content == "nutrition_label"
}
internal class Prepared(
    val config: EvalConfig, val cases: List<EvalCase>, val aiKey: String, val ocrKey: String,
) {
    override fun toString() = "Prepared(redacted)"
    val secrets: List<String> get() = listOf(aiKey, ocrKey).filter { it.isNotEmpty() }
}

/** Strict allowlisted config and complete corpus/key preflight precede any client construction. */
internal fun prepare(root: Path, config: EvalConfig, environment: (String) -> String? = System::getenv): Prepared {
    ensure(config.schemaVersion == 1 && config.mode in setOf("offline", "live") && config.lane in setOf("A", "B", "C", "D"), "INVALID_SCHEMA_MODE_OR_LANE")
    ensure(config.repeats in 1..20 && config.passThreshold in 0..100, "INVALID_REPEAT_OR_THRESHOLD")
    ensure(config.cases.size <= 100 && config.cases.distinct().size == config.cases.size && config.cases.all(casePattern::matches), "INVALID_CASE_FILTER")
    ensure(NutritionAiPolicy.isValidEndpoint(config.ai.endpoint) && OcrSpacePolicy.isValidEndpoint(config.ocr.endpoint), "INVALID_ENDPOINT")
    ensure(config.ocr.provider == "ocr-space", "UNSUPPORTED_OCR_PROVIDER")
    ensure(Regex("[A-Z_][A-Z0-9_]{0,127}").matches(config.ai.keyEnvironment))
    ensure(Regex("[A-Z_][A-Z0-9_]{0,127}").matches(config.ocr.keyEnvironment))
    ensure(NutritionAiPolicy.isValidConfig(AiRuntimeConfig("validation-only-key", config.ai.endpoint, config.ai.model)))
    fun validPrice(amount: Double, currency: String, provenance: String) =
        amount.isFinite() && amount >= 0 && Regex("[A-Z]{3}").matches(currency) &&
            provenance.length in 1..1024 && provenance.none { it.isISOControl() }
    config.costs.ai?.let { ensure(validPrice(it.inputPerMillion, it.currency, it.provenance) && validPrice(it.outputPerMillion, it.currency, it.provenance)) }
    config.costs.ocr?.let { ensure(validPrice(it.perImage, it.currency, it.provenance)) }
    val data = safeExisting(root, "harness/eval-data")
    val names = if (config.cases.isEmpty()) Files.list(data).use { stream ->
        stream.filter { Files.isDirectory(it, NOFOLLOW_LINKS) && it.fileName.toString() != "licenses" }.map { it.fileName.toString() }.sorted().toList()
    } else config.cases.sorted()
    ensure(names.isNotEmpty() && names.size <= 100 && names.all(casePattern::matches))
    val cases = names.map { name ->
        val imagePath = safeExisting(root, "harness/eval-data/" + name + "/image.jpg")
        val expectedPath = safeExisting(root, "harness/eval-data/" + name + "/expected.json")
        val provenancePath = safeExisting(root, "harness/eval-data/" + name + "/provenance.json")
        ensure(Files.size(provenancePath) in 2..65536)
        ensure(Files.size(imagePath) <= OcrSpacePolicy.MAX_IMAGE_BYTES && Files.size(expectedPath) <= 262144)
        val image = Files.readAllBytes(imagePath)
        val expectedBytes = Files.readAllBytes(expectedPath)
        ensure(NutritionAiPolicy.isValidImage(image))
        val expected = try { wireJson.parseToJsonElement(expectedBytes.toString(Charsets.UTF_8)).jsonObject } catch (_: Exception) { invalid() }
        ensure(expected["schemaVersion"]?.jsonPrimitive?.intOrNull == 1 && expected["caseId"]?.jsonPrimitive?.content == name)
        ensure(expected["route"]?.jsonPrimitive?.content in setOf("food_estimate", "nutrition_label"))
        ensure(expected["imageSha256"]?.jsonPrimitive?.content == hash(image), "FIXTURE_IMAGE_HASH_MISMATCH")
        ensure(expected["manualReview"]?.jsonPrimitive?.booleanOrNull == true, "FIXTURE_MANUAL_REVIEW_REQUIRED")
        val provenance = try { wireJson.parseToJsonElement(readUtf8(provenancePath)).jsonObject } catch (_: Exception) { invalid() }
        ensure(provenance["imageSha256"]?.jsonPrimitive?.content == hash(image))
        ensure(provenance["license"]?.jsonPrimitive?.content in setOf("Public domain", "CC0", "CC BY-SA 3.0", "CC BY-SA 4.0"))
        EvalCase(name, image, expected, expectedBytes)
    }.filter { config.cases.isNotEmpty() || config.lane == "A" || it.isLabel }
    ensure(cases.isNotEmpty() && (config.lane == "A" || cases.all { it.isLabel }), "NO_CASES_OR_WRONG_LANE_ROUTE")
    val maxCalls = cases.size.toLong() * config.repeats * (if (config.lane == "C") 2 else 1)
    ensure(maxCalls <= 400, "CALL_COUNT_LIMIT_EXCEEDED")
    val aiKey = if (config.mode == "offline") "offline-ai-fixture-secret" else if (config.lane != "B") environment(config.ai.keyEnvironment).orEmpty() else ""
    val ocrKey = if (config.mode == "offline") "offline-ocr-fixture-secret" else if (config.lane in setOf("B", "C")) environment(config.ocr.keyEnvironment).orEmpty() else ""
    if (config.mode == "live") {
        if (config.lane != "B") ensure(NutritionAiPolicy.isValidConfig(AiRuntimeConfig(aiKey, config.ai.endpoint, config.ai.model)), "AI_KEY_MISSING_OR_INVALID")
        if (config.lane in setOf("B", "C")) ensure(ocrKey.length in 1..2048 && ocrKey.all { it.code in 33..126 }, "OCR_KEY_MISSING_OR_INVALID")
        // A provider echo cannot turn metadata/model/cost provenance into a secret-bearing artifact.
        val encoded = wireJson.encodeToString(EvalConfig.serializer(), config)
        val staticArtifacts = encoded + cases.joinToString { it.expectedBytes.toString(Charsets.UTF_8) } + productionHashes(root).toString() + runnerHashes(root).toString()
        ensure(listOf(aiKey, ocrKey).filter { it.isNotEmpty() }.none(staticArtifacts::contains), "SECRET_ECHO_IN_STATIC_ARTIFACT")
    }
    safeOutputRoot(root, "harness/eval-results")
    safeOutputRoot(root, "harness/nutrition-eval/runs")
    return Prepared(config, cases, aiKey, ocrKey)
}
internal fun readConfig(root: Path, relative: String): EvalConfig {
    ensure(relative.length in 1..512 && !Path.of(relative).isAbsolute)
    val file = safeExisting(root, relative)
    ensure(Files.size(file) in 2..65536)
    return try { wireJson.decodeFromString(EvalConfig.serializer(), readUtf8(file).removePrefix("\uFEFF")) } catch (_: Exception) { invalid("INVALID_CONFIG_SCHEMA_OR_JSON") }
}
internal fun safeExisting(root: Path, relative: String): Path {
    val path = root.resolve(relative).normalize()
    ensure(path.startsWith(root) && !relative.split('/', 92.toChar()).contains(".."), "INPUT_PATH_ESCAPE")
    var current = root
    for (part in root.relativize(path)) {
        current = current.resolve(part)
        ensure(!Files.isSymbolicLink(current) && Files.exists(current, NOFOLLOW_LINKS), "INPUT_MISSING_OR_LINKED")
    }
    ensure(path.toRealPath().startsWith(root))
    return path
}
internal fun safeOutputRoot(root: Path, relative: String): Path {
    val target = root.resolve(relative).normalize()
    ensure(target.startsWith(root))
    var current = root
    for (part in root.relativize(target)) {
        current = current.resolve(part)
        ensure(!Files.isSymbolicLink(current))
        if (Files.exists(current, NOFOLLOW_LINKS)) {
            ensure(Files.isDirectory(current, NOFOLLOW_LINKS) && current.toRealPath().startsWith(root))
        }
    }
    return target
}
