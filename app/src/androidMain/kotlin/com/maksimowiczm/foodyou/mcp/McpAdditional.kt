package com.maksimowiczm.foodyou.mcp

import com.maksimowiczm.foodyou.changelog.domain.ChangelogRepository
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.food.domain.repository.ProductRepository
import com.maksimowiczm.foodyou.importexport.australianfoodcompositiondatabase.domain.ImportAustralianFoodCompositionDatabaseUseCase
import com.maksimowiczm.foodyou.importexport.providermetadata.domain.ProviderMetadataRepository
import com.maksimowiczm.foodyou.importexport.swissfoodcompositiondatabase.domain.ImportSwissFoodCompositionDatabaseUseCase
import com.maksimowiczm.foodyou.importexport.swissfoodcompositiondatabase.domain.SwissFoodCompositionDatabaseRepository.Language
import com.maksimowiczm.foodyou.notification.domain.AppNotificationRepository
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

internal class ReplyAction : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ReplyAction>
    var afterSend: (() -> Unit)? = null
}

internal fun McpTools.serverTools(server: McpController) = listOf(
    tool("server_get_status", "Read current listener status and endpoint.") {
        val state = server.state.value
        buildJsonObject {
            put("status", state.status)
            put("endpoint", state.endpoint)
            put("background", server.background)
            put("port", server.port)
        }
    },
    tool("server_stop", "Stop this listener after acknowledging. Restart locally in Settings.") {
        val action = currentCoroutineContext()[ReplyAction] ?: throw McpToolError("http_required")
        action.afterSend = { server.remoteStop(this) }
        buildJsonObject { put("accepted", true) }
    },
)

internal fun McpTools.additionalTools(): List<McpTool> = listOf(
    tool("notifications_list", "Recent local notification types and read state.", "includeDismissed?" to "boolean", *paging) { args ->
        val rows = koin.get<AppNotificationRepository>().observe(args["includeDismissed"] == JsonPrimitive(true)).first()
        buildJsonObject { putJsonArray("items") {
            rows.page(args).forEach { row -> addJsonObject {
                put("id", row.id)
                put("type", row.typeKey)
                put("epochSeconds", row.occurredAtEpochSeconds)
                put("dismissed", row.isDismissed)
            } }
        } }
    },
    mutation("notifications_dismiss", "Dismiss one local notification.", "id" to "integer") {
        koin.get<AppNotificationRepository>().dismiss(it.id())
        buildJsonObject { put("id", it.id()) }
    },
    tool("changelog_get", "Read the in-app changelog.", *paging) { args ->
        val versions = koin.get<ChangelogRepository>().observe().first().versions.page(args)
        buildJsonObject { putJsonArray("items") {
            versions.forEach { version -> addJsonObject {
                put("version", version.version)
                put("date", version.date.toString())
                putJsonArray("highlights") {
                    (version.newFeatures + version.changes + version.bugFixes).forEach { add(it) }
                }
            } }
        } }
    },
    tool("providers_status", "Read local Australian food database version and last successful import.") {
        val data = koin.get<ProviderMetadataRepository>().observe(ProductSource.Type.AustralianFoodCompositionDatabase).first()
        buildJsonObject {
            put("installed", data?.installed == true)
            put("version", data?.installedVersion)
            put("importedAt", data?.importedAtEpochSeconds)
        }
    },
    mutation("providers_import", "Import the bundled Swiss database. Language ENGLISH, GERMAN, FRENCH or ITALIAN.",
        "language" to "string") { args ->
        val language = Language.valueOf(args.text("language"))
        val rows = koin.get<ImportSwissFoodCompositionDatabaseUseCase>().import(setOf(language)).count()
        buildJsonObject { put("rows", rows); put("language", language.name) }
    },
    tool("providers_refresh_afcd", "Download and transactionally replace AFCD. Requires on-device provider consent.",
        "confirm" to "boolean") { args ->
        require(args["confirm"] == JsonPrimitive(true))
        checkProviderAccess()
        tasks.start {
            koin.get<ImportAustralianFoodCompositionDatabaseUseCase>().import().last()
            buildJsonObject { put("provider", "AFCD") }
        }
    },
    tool("products_download", "Preview an Open Food Facts barcode using on-device provider consent. Does not save.",
        "barcode" to "string") { args ->
        checkProviderAccess()
        val barcode = args.text("barcode", 14)
        require(barcode.matches(Regex("[0-9]{8,14}")))
        val product = koin.get<com.maksimowiczm.foodyou.food.domain.usecase.DownloadProductUseCase>()
            .download("https://world.openfoodfacts.org/product/$barcode").committed()
        buildJsonObject {
            put("name", product.name)
            put("brand", product.brand)
            put("barcode", product.barcode)
            put("nutrition", Json.encodeToJsonElement(product.nutritionFacts))
            put("isLiquid", product.isLiquid)
            put("packageWeight", product.packageWeight)
            put("servingWeight", product.servingWeight)
        }
    },
    tool("food_search", "Search locally stored products by barcode, brand or name, including imported sources.",
        "query" to "string", *paging) { args ->
        val repo = koin.get<ProductRepository>()
        val query = args.text("query")
        val requested = args["limit"]?.jsonPrimitive?.int ?: 25
        val offset = args["offset"]?.jsonPrimitive?.int ?: 0
        require(requested in 1..100 && offset in 0..1_000_000)
        val hits = mutableListOf<JsonObject>()
        var scanned = 0
        var matched = 0
        do {
            currentCoroutineContext().ensureActive()
            val batch = repo.observeProducts(250, scanned).first()
            for (product in batch) {
                if (product.barcode != query && !product.name.contains(query, true) &&
                    product.brand?.contains(query, true) != true) continue
                if (matched++ < offset) continue
                hits.add(buildJsonObject {
                    put("productId", product.id.id)
                    put("name", product.name)
                    put("brand", product.brand)
                    put("barcode", product.barcode)
                    put("source", product.source.type.name)
                })
                if (hits.size == requested) break
            }
            scanned += batch.size
        } while (batch.size == 250 && hits.size < requested)
        buildJsonObject { put("items", JsonArray(hits)) }
    },
)
