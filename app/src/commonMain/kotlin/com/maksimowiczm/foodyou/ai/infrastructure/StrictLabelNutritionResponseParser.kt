package com.maksimowiczm.foodyou.ai.infrastructure

import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.domain.food.*
import kotlinx.serialization.json.*

/**
 * Wire evidence is temporary. Only existing NutritionFacts/ReportedNutrition leave this boundary;
 * raw OCR excerpts and provider response bodies never enter the returned metadata or diagnostics.
 */
internal object StrictLabelNutritionResponseParser {
    const val MAX_TEXT_CHARACTERS = 65_536
    private const val MAX_RESPONSE_CHARACTERS = 262_144
    private val rootKeys = setOf("schema", "name", "basis", "facts")
    private val basisKeys = setOf("kind", "amount", "unit", "source", "column", "servingMetric")
    private val factKeys = setOf("field", "value", "unit", "source")
    private val metricKeys = setOf("value", "unit", "source")
    private val references = Regex(
        "\\b(?:per\\s+(?:([0-9]+(?:[.,][0-9]+)?)\\s*(g|ml)|(?:(1)\\s+)?(servings?|serves?)|(?:whole\\s+)?(packages?|items?|containers?))|whole\\s+(package|item|container))\\b",
        RegexOption.IGNORE_CASE,
    )
    private val numberUnit = Regex(
        "([<>≤≥~≈+−-]?\\s*)([0-9]+(?:[.,][0-9]+)?)\\s*(kcal|kj|mg|mcg|µg|μg|ug|g)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val dailyValue = Regex("[0-9]+(?:[.,][0-9]+)?\\s*%\\s*(?:dv|ri|daily\\s+value)?", RegexOption.IGNORE_CASE)
    private val separators = Regex("[\\s|:;,()\\[\\]{}*]*")

    fun parse(content: String, recognised: RecognisedLabelText): LabelNutritionReview? {
        if (recognised.text.length !in 1..MAX_TEXT_CHARACTERS || content.length !in 1..MAX_RESPONSE_CHARACTERS) return null
        return try { parseObject(Json.parseToJsonElement(content) as? JsonObject ?: return null, recognised.text) }
        catch (_: Exception) { null }
    }

    private fun parseObject(root: JsonObject, source: String): LabelNutritionReview? {
        if (root.keys != rootKeys || root["schema"]?.stringValue() != NutritionCaptureVersions.SCHEMA) return null
        val name = when (val raw = root["name"]) {
            JsonNull -> null
            else -> raw?.stringValue()?.trim()?.takeIf { it.length in 1..256 && exactBlock(it, source) &&
                '\n' !in it && '\r' !in it } ?: return null
        }
        val basis = when (val raw = root["basis"]) {
            JsonNull -> null
            else -> parseBasis(raw as? JsonObject ?: return null, source) ?: return null
        }
        val rows = root["facts"] as? JsonArray ?: return null
        if (rows.size > NutritionFactsField.entries.size) return null
        var facts = NutritionFacts()
        val fields = mutableSetOf<NutritionFactsField>()
        for (element in rows) {
            val row = element as? JsonObject ?: return null
            if (row.keys != factKeys) return null
            val field = NutritionFactsField.entries.firstOrNull { it.name == row["field"]?.stringValue() } ?: return null
            if (!fields.add(field)) return null
            if (row["value"] == JsonNull) {
                if (row["unit"] != JsonNull || row["source"] != JsonNull) return null
                continue
            }
            val value = row["value"]?.numberValue()?.takeIf { it >= 0.0 } ?: return null
            val unit = row["unit"]?.stringValue()?.let(::normalUnit) ?: return null
            val excerpt = row["source"]?.stringValue()?.takeIf { completeFactBlock(it, source) } ?: return null
            val token = printedFact(field, excerpt, basis?.column ?: 0, basis?.columns ?: 1) ?: return null
            if (!token.exact || token.unit != unit || !sameNumber(token.value, value)) return null
            val canonical = canonicalValue(field, value, unit) ?: return null
            facts = facts.withValue(field, NutrientValue.Complete(canonical))
        }
        val hasFacts = NutritionFactsField.entries.any { facts[it].value != null }
        return LabelNutritionReview(name, ReportedNutrition(
            facts = facts,
            basis = basis?.reportedBasis ?: ReportedBasis.UNSPECIFIED,
            reference = basis?.reference,
            needsReview = basis == null || !hasFacts,
        ), basis?.kind ?: LabelReferenceKind.UNRESOLVED)
    }

    private fun parseBasis(value: JsonObject, source: String): SelectedBasis? {
        if (value.keys != basisKeys) return null
        val kind = value["kind"]?.stringValue() ?: return null
        val amount = value["amount"]?.numberValue()?.takeIf { it > 0.0 } ?: return null
        val unit = value["unit"]?.stringValue()?.let(::normalUnit) ?: return null
        val excerpt = value["source"]?.stringValue()?.takeIf { completeFactBlock(it, source) } ?: return null
        val column = value["column"]?.integerValue()?.takeIf { it in 0..7 } ?: return null
        val headings = references.findAll(excerpt).toList()
        // A selected excerpt cannot hide another printed reference elsewhere in the label.
        // Disjoint tables/unclear header prose are rejected rather than joined by inference.
        if (headings.size != references.findAll(source).count() ||
            !cleanSeparators(references.replace(excerpt, ""))) return null
        if (headings.size !in 1..8 || column !in headings.indices) return null
        val heading = headings[column]
        val actual = when {
            heading.groupValues[1].isNotEmpty() -> Reference("metric", heading.groupValues[1].replace(',', '.').toDouble(), normalUnit(heading.groupValues[2]))
            heading.groupValues[4].isNotEmpty() -> Reference("serving", 1.0, "serving")
            else -> Reference("whole_item", 1.0, "item")
        }
        if (kind != actual.kind || unit != actual.unit || !sameNumber(amount, actual.amount)) return null
        val servingMetric = if (value["servingMetric"] == JsonNull) null else {
            if (kind != "serving") return null
            parseServingMetric(value["servingMetric"] as? JsonObject ?: return null, source) ?: return null
        }
        val reference = when (kind) {
            "metric" -> PortionDescription(amount = amount, unitText = unit,
                metricAmount = amount, metricUnit = metricUnit(unit) ?: return null)
            "serving" -> PortionDescription(amount = 1.0, unitText = "serving",
                metricAmount = servingMetric?.value, metricUnit = servingMetric?.unit?.let(::metricUnit))
            "whole_item" -> PortionDescription(amount = 1.0, unitText = "item")
            else -> return null
        }
        return SelectedBasis(when (kind) {
            "metric" -> LabelReferenceKind.METRIC
            "serving" -> LabelReferenceKind.SERVING
            else -> LabelReferenceKind.WHOLE_ITEM
        }, if (kind == "whole_item") ReportedBasis.WHOLE_ITEM else ReportedBasis.REFERENCE_SERVING,
            reference, column, headings.size)
    }

    private fun parseServingMetric(value: JsonObject, source: String): PrintedMetric? {
        if (value.keys != metricKeys) return null
        val amount = value["value"]?.numberValue()?.takeIf { it > 0.0 } ?: return null
        val unit = value["unit"]?.stringValue()?.let(::normalUnit)?.takeIf { metricUnit(it) != null } ?: return null
        val excerpt = value["source"]?.stringValue()?.takeIf { completeFactBlock(it, source) } ?: return null
        val prefix = Regex("^(?:serving|serve)\\s+size\\b", RegexOption.IGNORE_CASE).find(excerpt.trim()) ?: return null
        val after = excerpt.trim().substring(prefix.range.last + 1)
        val matches = Regex("([<>≤≥~≈+−-]?\\s*)([0-9]+(?:[.,][0-9]+)?)\\s*(g|ml)\\b", RegexOption.IGNORE_CASE).findAll(after).toList()
        if (matches.size != 1) return null
        val printed = matches.single()
        val before = after.substring(0, printed.range.first).trim()
        val descriptor = Regex("^[0-9]+(?:[.,][0-9]+)?\\s*[A-Za-z][A-Za-z\\s-]*\\(?$")
        if ((!cleanSeparators(before) && !descriptor.matches(before)) ||
            !cleanSeparators(after.substring(printed.range.last + 1))) return null
        if (printed.groupValues[1].isNotBlank() || normalUnit(printed.groupValues[3]) != unit ||
            !sameNumber(printed.groupValues[2].replace(',', '.').toDouble(), amount)) return null
        return PrintedMetric(amount, unit)
    }

    private fun printedFact(field: NutritionFactsField, excerpt: String, column: Int, columns: Int): PrintedToken? {
        val row = excerpt.trim()
        val prefix = nutrientPrefix(field).find(row) ?: return null
        val body = row.substring(prefix.range.last + 1)
        val matches = numberUnit.findAll(body).toList()
        if (matches.isEmpty()) return unitHeaderValues(body, column, columns)
        var previous = 0
        for (match in matches) {
            if (!cleanSeparators(body.substring(previous, match.range.first))) return null
            previous = match.range.last + 1
        }
        if (!cleanSeparators(body.substring(previous))) return null
        val tokens = matches.map { PrintedToken(it.groupValues[2].replace(',', '.').toDouble(),
            normalUnit(it.groupValues[3]), it.groupValues[1].isBlank()) }
        // Mixed kcal/kJ with multiple columns can also be one dual-unit cell with missing columns.
        if (field == NutritionFactsField.Energy && columns > 1 && tokens.size == columns &&
            tokens.map { it.unit }.distinct().size != 1) return null
        val selected = if (tokens.size == columns) tokens else {
            // A single energy cell may print both kcal and kJ. Prefer the actually printed kcal
            // vector; never let those equivalent unit representations become two table columns.
            if (field != NutritionFactsField.Energy || tokens.size != columns * 2 ||
                tokens.any { it.unit !in setOf("kcal", "kj") }) return null
            val kcal = tokens.filter { it.unit == "kcal" }
            val kj = tokens.filter { it.unit == "kj" }
            if (kcal.size != columns || kj.size != columns) return null
            kcal
        }
        return selected.getOrNull(column)
    }

    private fun unitHeaderValues(body: String, column: Int, columns: Int): PrintedToken? {
        val header = Regex("^\\s*\\(\\s*(kcal|kj|mg|mcg|µg|μg|ug|g)\\s*\\)\\s*", RegexOption.IGNORE_CASE).find(body) ?: return null
        val values = body.substring(header.range.last + 1)
        val matches = Regex("[0-9]+(?:[.,][0-9]+)?").findAll(values).toList()
        if (matches.size != columns) return null
        var previous = 0
        for (match in matches) {
            if (!cleanSeparators(values.substring(previous, match.range.first))) return null
            previous = match.range.last + 1
        }
        if (!cleanSeparators(values.substring(previous))) return null
        return matches.getOrNull(column)?.let { PrintedToken(it.value.replace(',', '.').toDouble(), normalUnit(header.groupValues[1]), true) }
    }

    private fun cleanSeparators(value: String): Boolean = separators.matches(dailyValue.replace(value, ""))

    private fun nutrientPrefix(field: NutritionFactsField): Regex {
        val words = field.name.replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace(Regex("([A-Za-z])([0-9])"), "$1 $2").split(' ').joinToString("\\s*") { Regex.escape(it) }
        val alias = when (field) {
            NutritionFactsField.Energy -> "energy|calories?"
            NutritionFactsField.Proteins -> "proteins?"
            NutritionFactsField.Fats -> "(?:total\\s+)?fats?"
            NutritionFactsField.Carbohydrates -> "(?:total\\s+)?carbohydrates?"
            NutritionFactsField.Sugars -> "(?:(?:total|of\\s+which)\\s+)?sugars?"
            NutritionFactsField.DietaryFiber -> "(?:dietary\\s+)?fib(?:re|er)"
            NutritionFactsField.SaturatedFats -> "(?:(?:of\\s+which\\s+)?saturates|saturated\\s+fats?)"
            else -> words
        }
        return Regex("^(?:" + alias + ")\\b", RegexOption.IGNORE_CASE)
    }

    private fun canonicalValue(field: NutritionFactsField, value: Double, unit: String): Double? {
        val converted = if (field == NutritionFactsField.Energy) when (unit) {
            "kcal" -> value
            "kj" -> value / NutrientsHelper.caloriesToKilojoules(1.0)
            else -> return null
        } else when (unit) {
            "g" -> value
            "mg" -> value / 1_000.0
            "ug" -> value / 1_000_000.0
            else -> return null
        }
        return converted.takeIf { it.isFinite() && it >= 0.0 }
    }

    /** Exact whole lines are insufficient if another numeric cell continues immediately below. */
    private fun completeFactBlock(block: String, source: String): Boolean {
        if (!exactBlock(block, source)) return false
        val wanted = block.lineSequence().map { it.trim() }.joinToString("\n").trim().split('\n')
        val lines = source.lineSequence().map { it.trim() }.joinToString("\n").trim().split('\n')
        val starts = lines.indices.filter { start ->
            start + wanted.size <= lines.size && lines.subList(start, start + wanted.size) == wanted
        }
        return starts.isNotEmpty() && starts.all { start ->
            val next = lines.drop(start + wanted.size).firstOrNull { it.isNotBlank() }
            next == null || !numericContinuation(next)
        }
    }

    private fun numericContinuation(line: String): Boolean {
        if (line.none { it.isDigit() }) return false
        val withoutUnits = numberUnit.replace(line, "")
        val withoutDailyValues = dailyValue.replace(withoutUnits, "")
        val withoutNumbers = Regex("[<>≤≥~≈+−-]?\\s*[0-9]+(?:[.,][0-9]+)?")
            .replace(withoutDailyValues, "")
        return cleanSeparators(withoutNumbers)
    }

    private fun exactBlock(block: String, source: String): Boolean {
        if (block.length !in 1..4096) return false
        fun normalise(value: String) = value.lineSequence().map { it.trim() }.joinToString("\n").trim()
        val wanted = normalise(block)
        if (wanted.isBlank()) return false
        val actual = "\n" + normalise(source) + "\n"
        return actual.contains("\n" + wanted + "\n")
    }
    private fun JsonElement.stringValue(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonElement.numberValue(): Double? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
    private fun JsonElement.integerValue(): Int? = (this as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
    private fun metricUnit(unit: String): MetricUnit? = when (unit) { "g" -> MetricUnit.GRAM; "ml" -> MetricUnit.MILLILITER; else -> null }
    private fun normalUnit(unit: String): String = when (val lower = unit.lowercase()) { "µg", "μg", "mcg" -> "ug"; else -> lower }
    private fun sameNumber(a: Double, b: Double): Boolean = a.isFinite() && b.isFinite() && a == b
    private data class Reference(val kind: String, val amount: Double, val unit: String)
    private data class PrintedMetric(val value: Double, val unit: String)
    private data class PrintedToken(val value: Double, val unit: String, val exact: Boolean)
    private data class SelectedBasis(val kind: LabelReferenceKind, val reportedBasis: ReportedBasis,
        val reference: PortionDescription, val column: Int, val columns: Int)

    private fun NutritionFacts.withValue(field: NutritionFactsField, value: NutrientValue): NutritionFacts = when (field) {
        NutritionFactsField.Energy -> copy(energy = value)
        NutritionFactsField.Proteins -> copy(proteins = value)
        NutritionFactsField.Fats -> copy(fats = value)
        NutritionFactsField.SaturatedFats -> copy(saturatedFats = value)
        NutritionFactsField.TransFats -> copy(transFats = value)
        NutritionFactsField.MonounsaturatedFats -> copy(monounsaturatedFats = value)
        NutritionFactsField.PolyunsaturatedFats -> copy(polyunsaturatedFats = value)
        NutritionFactsField.Omega3 -> copy(omega3 = value)
        NutritionFactsField.Omega6 -> copy(omega6 = value)
        NutritionFactsField.Carbohydrates -> copy(carbohydrates = value)
        NutritionFactsField.Sugars -> copy(sugars = value)
        NutritionFactsField.AddedSugars -> copy(addedSugars = value)
        NutritionFactsField.DietaryFiber -> copy(dietaryFiber = value)
        NutritionFactsField.SolubleFiber -> copy(solubleFiber = value)
        NutritionFactsField.InsolubleFiber -> copy(insolubleFiber = value)
        NutritionFactsField.Salt -> copy(salt = value)
        NutritionFactsField.Cholesterol -> copy(cholesterol = value)
        NutritionFactsField.Caffeine -> copy(caffeine = value)
        NutritionFactsField.VitaminA -> copy(vitaminA = value)
        NutritionFactsField.VitaminB1 -> copy(vitaminB1 = value)
        NutritionFactsField.VitaminB2 -> copy(vitaminB2 = value)
        NutritionFactsField.VitaminB3 -> copy(vitaminB3 = value)
        NutritionFactsField.VitaminB5 -> copy(vitaminB5 = value)
        NutritionFactsField.VitaminB6 -> copy(vitaminB6 = value)
        NutritionFactsField.VitaminB7 -> copy(vitaminB7 = value)
        NutritionFactsField.VitaminB9 -> copy(vitaminB9 = value)
        NutritionFactsField.VitaminB12 -> copy(vitaminB12 = value)
        NutritionFactsField.VitaminC -> copy(vitaminC = value)
        NutritionFactsField.VitaminD -> copy(vitaminD = value)
        NutritionFactsField.VitaminE -> copy(vitaminE = value)
        NutritionFactsField.VitaminK -> copy(vitaminK = value)
        NutritionFactsField.Manganese -> copy(manganese = value)
        NutritionFactsField.Magnesium -> copy(magnesium = value)
        NutritionFactsField.Potassium -> copy(potassium = value)
        NutritionFactsField.Calcium -> copy(calcium = value)
        NutritionFactsField.Copper -> copy(copper = value)
        NutritionFactsField.Zinc -> copy(zinc = value)
        NutritionFactsField.Sodium -> copy(sodium = value)
        NutritionFactsField.Iron -> copy(iron = value)
        NutritionFactsField.Phosphorus -> copy(phosphorus = value)
        NutritionFactsField.Selenium -> copy(selenium = value)
        NutritionFactsField.Iodine -> copy(iodine = value)
        NutritionFactsField.Chromium -> copy(chromium = value)
    }
}
