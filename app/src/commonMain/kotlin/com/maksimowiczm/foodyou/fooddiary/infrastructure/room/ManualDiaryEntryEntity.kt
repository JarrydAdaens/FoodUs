package com.maksimowiczm.foodyou.fooddiary.infrastructure.room

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.maksimowiczm.foodyou.common.infrastructure.room.Minerals
import com.maksimowiczm.foodyou.common.infrastructure.room.Nutrients
import com.maksimowiczm.foodyou.common.infrastructure.room.Vitamins

@Entity(
    tableName = "ManualDiaryEntry",
    foreignKeys =
        [
            ForeignKey(
                entity = DiarySlotEntity::class,
                parentColumns = ["id"],
                childColumns = ["mealId"],
                onDelete = ForeignKey.CASCADE,
            )
        ],
    indices = [Index(value = ["mealId"]), Index(value = ["dateEpochDay"])],
)
data class ManualDiaryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "mealId") val diarySlotId: Long,
    val dateEpochDay: Long,
    val name: String,
    @Embedded val nutrients: Nutrients,
    @Embedded val vitamins: Vitamins,
    @Embedded val minerals: Minerals,
    val createdEpochSeconds: Long,
    val updatedEpochSeconds: Long,
    // Fast-text placeholder support (Milestone 2, Story 8). A placeholder is a zero-nutrition manual
    // entry that only records what was eaten by name; [description] holds optional context and
    // [isPlaceholder] marks it so Story 9 can open its dedicated resolution editor instead of the
    // regular Quick Add editor. Both default to the non-placeholder values so existing manual /
    // Quick Add entries are unaffected.
    val description: String? = null,
    val isPlaceholder: Boolean = false,
    // Expanded Quick Add quantity context (Milestone 2, Story 18). Both are additive, nullable and
    // purely descriptive: the embedded nutrient columns above remain the entry's absolute total and
    // are never scaled by these values. Null on entries created before Story 18.
    val servingCount: Double? = null,
    val weightGrams: Double? = null,
    @ColumnInfo(defaultValue = "NULL") val capturedPortionType: com.maksimowiczm.foodyou.common.domain.measurement.MeasurementType? = null,
    @ColumnInfo(defaultValue = "NULL") val capturedPortionValue: Double? = null,
    @ColumnInfo(defaultValue = "NULL") val portionDescription: com.maksimowiczm.foodyou.common.domain.food.PortionDescription? = null,
    @ColumnInfo(defaultValue = "NULL") val nutritionMetadata: com.maksimowiczm.foodyou.common.domain.food.NutritionMetadata? = null,
    /** Null preserves legacy alphabetical order until this collection is explicitly ordered. */
    @ColumnInfo(defaultValue = "NULL") val sortOrder: Long? = null,
    @ColumnInfo(defaultValue = "NULL") val foodKey: String? = null,
    @ColumnInfo(defaultValue = "NULL") val eaten: Boolean? = null,
    @ColumnInfo(defaultValue = "NULL") val mealOccurrence: String? = null,
    @ColumnInfo(defaultValue = "NULL") val savedMealId: Long? = null,
)
