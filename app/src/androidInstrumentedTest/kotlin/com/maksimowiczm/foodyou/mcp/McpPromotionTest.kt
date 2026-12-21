package com.maksimowiczm.foodyou.mcp

import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

class McpPromotionTest {
    @Test fun promotionKeepsDiaryAndReplaysCompoundSave() {
        assumeTrue(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".mcptest"))
        runBlocking {
            val koin = GlobalContext.get()
            val tools = McpTools(koin)
            try {
                withTimeout(30000) {
                    val protocol = McpProtocol(tools.diaryTools() + tools.libraryTools() + tools.promotionTools())
                    suspend fun call(name: String, fields: String, op: String = UUID.randomUUID().toString()): JsonObject {
                        val definition = protocol.tools.single { it.name == name }
                        val args = Json.parseToJsonElement(fields).jsonObject
                        val input = if ("operationId" in definition.schema.getValue("properties").jsonObject)
                            JsonObject(args + ("operationId" to JsonPrimitive(op))) else args
                        return definition.call(input)
                    }
                    val slot = koin.get<DiarySlotRepository>().observeDiarySlots().first().first().id
                    val source = """{"date":"2038-04-18","slotId":$slot,"name":"Synthetic promotion","servingCount":2,"nutrition":{"energy":360,"dietaryFiber":6}}"""
                    val weighted = call("diary_add", source.dropLast(1) + ""","weightGrams":300}""")
                    val id = weighted.id()
                    val product = call("diary_promote", """{"id":$id,"target":"product"}""").id()
                    val details = call("products_get", """{"id":$product}""")
                    assertEquals("METRIC_100", details.text("factBasis"))
                    assertEquals(150.0, details.number("servingWeight"), 0.001)
                    assertEquals(120.0, details.getValue("nutrition").jsonObject.number("energy"), 0.001)

                    val request = """{"id":$id,"target":"recipe"}"""
                    val token = UUID.randomUUID().toString()
                    val recipe = call("diary_promote", request, token)
                    assertEquals(recipe, call("diary_promote", request, token))
                    val stored = call("recipes_get", """{"id":${recipe.id()}}""")
                    assertEquals(JsonPrimitive(2), stored["servings"])
                    assertEquals(360.0, stored.getValue("nutrition").jsonObject.number("energy"), 0.001)
                    assertEquals(6.0, stored.getValue("nutrition").jsonObject.number("dietaryFiber"), 0.001)
                    assertEquals(weighted, call("diary_get", """{"kind":"manual","id":$id}"""))

                    val unweighed = call("diary_add", source).id()
                    val single = call("diary_promote", """{"id":$unweighed,"target":"product"}""").id()
                    val serving = call("products_get", """{"id":$single}""")
                    assertEquals("REFERENCE_SERVING", serving.text("factBasis"))
                    assertEquals(180.0, serving.getValue("nutrition").jsonObject.number("energy"), 0.001)
                    call("recipes_delete", """{"id":${recipe.id()}}""")
                    for (key in listOf(product, single, recipe.id("ingredientProductId"))) {
                        call("products_delete", """{"id":$key}""")
                    }
                    for (key in listOf(id, unweighed)) call("diary_delete", """{"kind":"manual","id":$key}""")
                }
            } finally {
                tools.tasks.close()
            }
        }
    }
}
