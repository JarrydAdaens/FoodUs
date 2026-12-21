package com.maksimowiczm.foodyou.mcp

import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

class McpFilesTest {
    @Test fun boundedInputsAndCsvRoundTrip() {
        assumeTrue(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".mcptest"))
        runBlocking {
            withTimeout(30000) {
                val tools = McpTools(GlobalContext.get())
                val protocol = tools.protocol()
                suspend fun call(name: String, args: JsonObject = JsonObject(emptyMap())): JsonObject {
                    val request = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$args}}"""
                    val response = requireNotNull(protocol.handle(request))
                    return Json.parseToJsonElement(response).jsonObject.getValue("result").jsonObject.getValue("structuredContent").jsonObject
                }
                fun file(value: String, mutation: Boolean = false) = buildJsonObject {
                    put("data", Base64.getEncoder().encodeToString(value.encodeToByteArray()))
                    if (mutation) put("operationId", UUID.randomUUID().toString())
                }
                try {
                    assertTrue("error" in call("library_preview", file("{}")))
                    val empty = """{"format":"foodus-library","formatVersion":1,"namespace":"synthetic"}"""
                    assertEquals(JsonPrimitive(0), call("library_preview", file(empty))["products"])
                    assertTrue("error" in call("scan_preview", buildJsonObject {
                        put("allowExternal", true); put("jpeg", "YWJj")
                    }))
                    val jpeg = ByteArrayOutputStream()
                    Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                        compress(Bitmap.CompressFormat.JPEG, 90, jpeg)
                        recycle()
                    }
                    assertTrue("error" in call("scan_preview", buildJsonObject {
                        put("allowExternal", false); put("jpeg", Base64.getEncoder().encodeToString(jpeg.toByteArray()))
                    }))
                    assertTrue("error" in call("csv_import", file("Name,Energy (kcal)\nInvalid,-1\n", true)))
                    assertEquals("enable_providers_on_phone", call("scan_preview", buildJsonObject {
                        put("allowExternal", true); put("jpeg", Base64.getEncoder().encodeToString(jpeg.toByteArray()))
                    }).text("error"))
                    val unique = UUID.randomUUID().toString()
                    val csv = file("Name,Energy (kcal)\n$unique,123\n", true)
                    val saved = call("csv_import", csv)
                    assertEquals(JsonPrimitive(1), saved["rows"])
                    assertEquals(saved, call("csv_import", csv))
                    assertTrue(call("csv_export").text("csv", 1048576).contains(unique))
                    assertEquals("enable_providers_on_phone", call("diary_search", buildJsonObject {
                        put("source", "USDA")
                    }).text("error"))
                    val search = call("diary_search", buildJsonObject { put("source", "YourFood") })
                    assertTrue(search.toString().contains(unique))
                    val hit = call("food_search", buildJsonObject { put("query", unique) })
                        .getValue("items").jsonArray.single().jsonObject
                    assertFalse("error" in call("products_delete", buildJsonObject {
                        put("id", hit.id("productId")); put("operationId", UUID.randomUUID().toString())
                    }))
                    for (name in listOf("polls_list", "profile_get", "notifications_list", "changelog_get", "providers_status")) {
                        assertFalse(name, "error" in call(name))
                    }
                } finally {
                    tools.tasks.close()
                }
            }
        }
    }
}
