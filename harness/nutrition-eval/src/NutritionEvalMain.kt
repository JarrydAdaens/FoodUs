package com.maksimowiczm.foodyou.nutritioneval

import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    var code = 4
    var category = "INFRASTRUCTURE_FAILURE"
    var result: Path? = null
    var report: Path? = null
    var details: JsonElement = JsonNull
    try {
        ensure(args.size == 3 && args[2] in setOf("true", "false"))
        val root = Path.of(args[0]).toRealPath()
        val reportDirectory = uniqueDirectory(safeOutputRoot(root, "harness/nutrition-eval/runs"))
        report = reportDirectory.resolve("report.json")
        if (args[2] == "true") {
            details = runBlocking { selfTest(root) }
            code = 0; category = "OFFLINE_SELF_TEST_PASSED"
        } else {
            val prepared = prepare(root, readConfig(root, args[1]))
            val execution = runBlocking { runEvaluation(root, prepared) }
            result = execution.first
            code = if (execution.second) 0 else 1
            category = if (execution.second) "EXECUTION_PASSED_NO_GRADING" else "CASE_EXECUTION_FAILED"
        }
    } catch (e: EvalFailure) { code = e.code; category = e.category }
    catch (_: Exception) { code = 4; category = "INFRASTRUCTURE_FAILURE" }
    val reportJson = buildJsonObject {
        put("artifactVersion", 1); put("exitCode", code); put("status", if (code == 0) "PASS" else "FAIL")
        put("reason", category); put("resultDirectory", nullable(result?.toString())); put("checks", details)
    }
    try { report?.let { ArtifactWriter(it.parent, emptyList()).json("report.json", reportJson) } }
    catch (_: Exception) { code = 4; category = "REPORT_WRITE_FAILURE" }
    println((if (code == 0) "PASS" else "FAIL") + " nutrition-eval code=" + code + " reason=" + category + " report=" + (report ?: "unavailable"))
    exitProcess(code)
}
