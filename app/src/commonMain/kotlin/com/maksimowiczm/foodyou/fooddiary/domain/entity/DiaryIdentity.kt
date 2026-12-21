package com.maksimowiczm.foodyou.fooddiary.domain.entity

import com.maksimowiczm.foodyou.common.domain.food.DefinitionKind
import com.maksimowiczm.foodyou.common.domain.food.DefinitionProvenance
import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.food.domain.entity.NutritionalItem
import com.maksimowiczm.foodyou.food.domain.entity.Product
import com.maksimowiczm.foodyou.food.domain.entity.Recipe
import kotlin.uuid.Uuid
import kotlinx.datetime.LocalDate

private val usdaRecord = Regex("""https://fdc\.nal\.usda\.gov/food-details/([1-9][0-9]{0,18})/nutrients""")
private val openFoodRecord = Regex("""https://(?:[a-z-]+\.)?openfoodfacts\.org/product/([0-9]{4,18})(?:/[^?#]*)?""")

internal fun ProductSource.recordKey(): String? {
    val link = url ?: return null
    return when (type) {
        ProductSource.Type.USDA -> usdaRecord.matchEntire(link)?.let { "usda:${it.groupValues[1]}" }
        ProductSource.Type.OpenFoodFacts -> openFoodRecord.matchEntire(link)?.let { "off:${it.groupValues[1]}" }
        else -> null
    }
}

/** Local to this database. Never compare names, quantities or snapshot table IDs to library IDs. */
val NutritionalItem.identityKey: String?
    get() = when (this) {
        is Product -> source.recordKey() ?: when {
            source.type == ProductSource.Type.AustralianFoodCompositionDatabase &&
                !sourceRecordId.isNullOrBlank() -> "afcd:$sourceRecordId"
            id.id > 0 -> "product:${id.id}"
            else -> null
        }
        is Recipe -> id.id.takeIf { it > 0 }?.let { "recipe:$it" }
    }

internal fun DefinitionProvenance.identityKey(): String? {
    val id = localId?.takeIf { it > 0 } ?: return null
    return when (kind) {
        DefinitionKind.PRODUCT -> "product:$id"
        DefinitionKind.RECIPE -> "recipe:$id"
        DefinitionKind.MEAL -> null
    }
}

/** Standalone captures have their own identity until explicitly reused. */
val MealItem.identityKey: String?
    get() = foodKey ?: id?.value?.takeIf { it > 0 }?.let { "item:$it" }

val DiaryEntry.identityKey: String?
    get() = when (this) {
        is ManualDiaryEntry -> if (isPlaceholder) null else foodKey
            ?: id.value.takeIf { it > 0 }?.let { "manual:$it" }
        is NutritionalItemDiaryEntry -> food.foodKey ?: id.value.takeIf { it > 0 }?.let { "measurement:$it" }
    }

@OptIn(kotlin.uuid.ExperimentalUuidApi::class)
internal fun newMealOccurrence(): String = Uuid.random().toString()

/** A split group cannot affect its siblings in a different slot or day. */
data class MealAddress(val date: LocalDate, val slotId: Long, val occurrence: String)

val DiaryEntry.mealAddress: MealAddress
    get() = MealAddress(date, diarySlotId, when (this) {
        is ManualDiaryEntry -> mealOccurrence ?: "manual:${id.value}"
        is NutritionalItemDiaryEntry -> "measurement:${id.value}"
    })
