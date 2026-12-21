package com.maksimowiczm.foodyou.mcp

import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.common.domain.edit.EditAvailability
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItemId
import com.maksimowiczm.foodyou.food.domain.repository.ProductRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotRepository
import com.maksimowiczm.foodyou.fooddiary.domain.repository.ManualDiaryEntryRepository
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.koin.core.context.GlobalContext

class McpFoodTest {
    @Test fun productMealAndDiaryRoundTrip() {
        assumeTrue(InstrumentationRegistry.getInstrumentation().targetContext.packageName.endsWith(".mcptest"))
        runBlocking {
            withTimeout(45000) {
                val koin = GlobalContext.get()
                val tools = McpTools(koin)
                val protocol = tools.protocol()
                suspend fun call(name: String, fields: String, op: String = UUID.randomUUID().toString()): JsonObject {
                    val args = Json.parseToJsonElement(fields).jsonObject
                    val definition = protocol.tools.single { it.name == name }
                    val input = if ("operationId" in definition.schema.getValue("properties").jsonObject)
                        JsonObject(args + ("operationId" to JsonPrimitive(op))) else args
                    val response = protocol.handle("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"$name","arguments":$input}}""")
                    val result = Json.parseToJsonElement(requireNotNull(response)).jsonObject.getValue("result").jsonObject
                    val data = result.getValue("structuredContent").jsonObject
                    check("error" !in data) { "$name failed: ${data["error"]}" }
                    return data
                }
                val slot = koin.get<DiarySlotRepository>().observeDiarySlots().first().first().id
                val day = LocalDate.parse("2038-08-18")
                val entries = koin.get<ManualDiaryEntryRepository>().observeAll(slot, day)
                val before = entries.first().size
                val token = UUID.randomUUID().toString()
                val create = """{"name":"Synthetic $token","nutrition":{"energy":200,"proteins":5}}"""
                val session = koin.get<EditSession>()
                session.close()
                val product = call("products_create", create, token).id()
                assertEquals(product, call("products_create", create, token).id())
                assertNotNull(koin.get<ProductRepository>().observeProduct(NutritionalItemId.Product(product)).first())
                val items = """[{"productId":$product,"quantity":50,"unit":"g"}]"""
                val recipe = call("recipes_create", """{"name":"Synthetic recipe","servings":2,"ingredients":$items}""").id()
                val meal = call("meals_create", """{"name":"Synthetic meal","items":$items}""").id()
                assertEquals(before, entries.first().size)
                val observer = async(start = CoroutineStart.UNDISPATCHED) { entries.first { it.size > before } }
                val logged = call("diary_add_meal", """{"mealId":$meal,"date":"$day","slotId":$slot}""")
                val entry = logged.getValue("entries").jsonArray.single().jsonObject.id()
                assertEquals(100.0, observer.await().single { it.id.value == entry }.nutritionFacts.energy.value!!, 0.01)
                val key = """"kind":"manual","id":$entry"""
                val edited = call("diary_update", """{$key,"nutrition":{"energy":80},"weightGrams":80}""")
                assertEquals(80.0, edited.number("weightGrams"), 0.01)
                assertFalse("quantity" in edited || "unit" in edited)
                assertNull(entries.first().single { it.id.value == entry }.capturedPortion)
                assertEquals(80.0, call("diary_get", """{$key}""").getValue("nutrition").jsonObject.number("energy"), 0.01)
                call("diary_delete", """{$key}""")
                assertEquals(before, entries.first().size)
                val food = call("diary_add", """{"recipeId":$recipe,"date":"$day","slotId":$slot,"quantity":1,"unit":"serving"}""").id()
                call("products_update", """{"id":$product,"nutrition":{"energy":350}}""")
                assertEquals(50.0, call("diary_get", """{"kind":"food","id":$food}""").getValue("nutrition").jsonObject.number("energy"), 0.01)
                call("diary_delete", """{"kind":"food","id":$food}""")
                call("meals_delete", """{"id":$meal}""")
                call("recipes_delete", """{"id":$recipe}""")
                call("products_delete", """{"id":$product}""")
                // Twelve distinct mutations. Reads and the repeated operationId must add no steps.
                val products = koin.get<ProductRepository>()
                repeat(12) { index ->
                    assertTrue("Undo step $index", session.undo())
                    if (index == 0) assertNotNull(products.observeProduct(NutritionalItemId.Product(product)).first())
                }
                assertEquals(EditAvailability(false, true), session.availability.first())
                assertNull(products.observeProduct(NutritionalItemId.Product(product)).first())
                assertEquals(before, entries.first().size)
                repeat(12) { index -> assertTrue("Redo step $index", session.redo()) }
                assertEquals(EditAvailability(true, false), session.availability.first())
                assertNull(products.observeProduct(NutritionalItemId.Product(product)).first())
                assertEquals(before, entries.first().size)
                session.close()
                tools.tasks.close()
            }
        }
    }
}
