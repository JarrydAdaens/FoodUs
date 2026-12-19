package com.maksimowiczm.foodyou.mcp

import android.graphics.BitmapFactory
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.common.csv.CsvParser
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.importexport.domain.entity.*
import com.maksimowiczm.foodyou.importexport.domain.usecase.*
import com.maksimowiczm.foodyou.importexport.structuredlibrary.domain.*
import com.maksimowiczm.foodyou.importexport.structuredlibrary.infrastructure.StructuredLibraryParser
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

private fun JsonObject.bytes(key: String): ByteArray {
    val encoded = text(key, 1_500_000)
    return Base64.getDecoder().decode(encoded).also { require(it.isNotEmpty()) }
}

/** Bound decoded pixels and strip EXIF before crossing a provider boundary. */
private fun jpeg(bytes: ByteArray): ByteArray {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    require(options.outMimeType == "image/jpeg" && options.outWidth in 1..4096 &&
        options.outHeight in 1..4096 && options.outWidth * options.outHeight <= 8_000_000)
    options.inJustDecodeBounds = false
    while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize.coerceAtLeast(1) > 1600) {
        options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
    }
    val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options))
    return try {
        val output = ByteArrayOutputStream()
        require(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, output))
        output.toByteArray()
    } finally {
        bitmap.recycle()
    }
}

private suspend fun McpTools.previewScan(request: AiFoodScanRequest): JsonObject =
    when (val scan = koin.get<NutritionCapture>().capture(request)) {
        is NutritionCaptureResult.Foods -> buildJsonObject {
            putJsonArray("estimates") {
                scan.result.estimates.forEach { food -> addJsonObject {
                    put("name", food.name)
                    put("nutrition", food.toNutritionFacts().toMcp())
                    put("weightGrams", food.weightGrams)
                    put("servingCount", food.servingCount)
                } }
            }
        }
        is NutritionCaptureResult.Label -> buildJsonObject {
            put("name", scan.review.name)
            put("requiresReview", true)
            put("basis", scan.review.reported.basis.name)
            put("referenceKind", scan.review.referenceKind.name)
            put("needsReview", scan.review.reported.needsReview)
            put("reference", Json.encodeToJsonElement(scan.review.reported.reference))
            put("nutrition", scan.review.reported.facts.toMcp())
        }
        is NutritionCaptureResult.Failure -> throw McpToolError(scan.failure.error.name)
    }

private val columns = ProductField.entries.filterNot { it == ProductField.SourceUrl }
private suspend fun McpTools.importCsv(bytes: ByteArray): JsonObject {
    require('\u0000' !in bytes.decodeToString(throwOnInvalidSequence = true))
    val stream = flow { bytes.forEach { emit(it) } }
    var fields = emptyList<ProductField>()
    var rows = 0
    koin.get<CsvParser>().parse(stream).collect { row ->
        if (fields.isEmpty()) {
            fields = row.map { header -> requireNotNull(columns.singleOrNull { it.csvHeader() == header }) }
            require(ProductField.Name in fields && fields.distinct().size == fields.size)
        } else {
            require(row.size == fields.size && ++rows <= 5000)
            fields.zip(row).forEach { (field, value) ->
                require((value?.length ?: 0) <= 4096)
                when (field) {
                    ProductField.Name -> require(!value.isNullOrBlank())
                    ProductField.Brand, ProductField.Barcode, ProductField.Note -> Unit
                    ProductField.IsLiquid -> require(value in listOf(null, "true", "false", "1", "0"))
                    else -> if (value != null) {
                        val n = value.toDouble()
                        require(n.isFinite() && n >= 0)
                        if (field == ProductField.PackageWeight || field == ProductField.ServingWeight) require(n > 0)
                    }
                }
            }
        }
    }
    require(rows > 0)
    val count = koin.get<ImportCsvProductUseCase>().import(fields, stream, ProductSource.Type.User, true).last()
    return buildJsonObject { put("rows", count) }
}

internal fun McpTools.fileTools() = listOf(
    tool("scan_preview", "Only with explicit consent to send this input to configured AI/OCR providers. Supply text or base64 JPEG (up to 1.5M encoded characters). Review results before logging.",
        "description?" to "string", "jpeg?" to "string", "allowExternal" to "boolean") { args ->
        require(args["allowExternal"] == JsonPrimitive(true))
        val request = AiFoodScanRequest(args["jpeg"]?.let { jpeg(args.bytes("jpeg")) },
            args["description"]?.let { args.text("description", 8192) })
        require(request.isValid)
        checkProviderAccess()
        tasks.start { previewScan(request) }
    },
    tool("library_preview", "Validate a base64 FoodUs library v1 file before import (1.5M encoded characters max).",
        "data" to "string") {
        val library = koin.get<StructuredLibraryParser>().parse(it.bytes("data"))
        val preview = koin.get<LibraryImporter>().preview(library)
        buildJsonObject {
            put("products", preview.products); put("recipes", preview.recipes); put("meals", preview.meals)
            put("skipped", preview.skipped); put("conflicts", preview.conflicts)
            put("metricUnavailable", preview.metricUnavailable); put("nutritionUnavailable", preview.nutritionUnavailable)
        }
    },
    mutation("library_import", "Apply a base64 FoodUs library v1 file after preview.", "data" to "string") {
        val library = koin.get<StructuredLibraryParser>().parse(it.bytes("data"))
        val result = koin.get<LibraryImporter>().apply(library)
        buildJsonObject {
            put("products", result.products); put("recipes", result.recipes)
            put("meals", result.meals); put("skipped", result.skipped)
        }
    },
    mutation("csv_import", "Import base64 UTF-8 metric CSV with FoodUs headers, excluding Source URL. Up to 5000 rows.", "data" to "string") {
        importCsv(it.bytes("data"))
    },
    tool("csv_export", "Export metric products as UTF-8 CSV up to 1 MiB. Use a database export for larger libraries.") {
        val output = StringBuilder()
        koin.get<ExportCsvProductsUseCase>().export(columns).collect {
            if (output.length + it.length >= 1_048_576) throw McpToolError("use_database_export")
            output.appendLine(it)
        }
        if (output.toString().encodeToByteArray().size > 1_048_576) throw McpToolError("use_database_export")
        buildJsonObject { put("csv", output.toString()) }
    },
)
