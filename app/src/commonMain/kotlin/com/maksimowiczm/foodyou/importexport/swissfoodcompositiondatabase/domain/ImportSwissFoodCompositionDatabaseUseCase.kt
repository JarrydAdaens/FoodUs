package com.maksimowiczm.foodyou.importexport.swissfoodcompositiondatabase.domain

import com.maksimowiczm.foodyou.common.domain.food.ProductSource
import com.maksimowiczm.foodyou.importexport.domain.entity.ProductField
import com.maksimowiczm.foodyou.importexport.domain.usecase.ImportCsvProductUseCase
import kotlinx.coroutines.flow.Flow
import com.maksimowiczm.foodyou.common.domain.database.TransactionProvider
import kotlinx.coroutines.flow.channelFlow

fun interface ImportSwissFoodCompositionDatabaseUseCase {
    suspend fun import(languages: Set<SwissFoodCompositionDatabaseRepository.Language>): Flow<Int>
}

internal class ImportSwissFoodCompositionDatabaseUseCaseImpl(
    private val swissFoodCompositionDatabaseRepository: SwissFoodCompositionDatabaseRepository,
    private val importCsvProductUseCase: ImportCsvProductUseCase,
    private val transactions: TransactionProvider,
) : ImportSwissFoodCompositionDatabaseUseCase {
    override suspend fun import(
        languages: Set<SwissFoodCompositionDatabaseRepository.Language>
    ): Flow<Int> = channelFlow {
        var count = 0
        transactions.withTransaction {
            for (language in languages) {
                val lines = swissFoodCompositionDatabaseRepository.readCsvFile(language)
                importCsvProductUseCase.import(
                    mapper = order,
                    stream = lines,
                    source = ProductSource.Type.SwissFoodCompositionDatabase,
                    skipHeader = true,
                ).collect { send(count++) }
            }
        }
    }

    private val order =
        listOf(
            ProductField.Name,
            ProductField.Brand,
            ProductField.Barcode,
            ProductField.Proteins,
            ProductField.Carbohydrates,
            ProductField.Fats,
            ProductField.Energy,
            ProductField.SaturatedFats,
            ProductField.MonounsaturatedFats,
            ProductField.PolyunsaturatedFats,
            ProductField.Omega3,
            ProductField.Omega6,
            ProductField.Sugars,
            ProductField.Salt,
            ProductField.DietaryFiber,
            ProductField.Cholesterol,
            ProductField.Caffeine,
            ProductField.VitaminA,
            ProductField.VitaminB1,
            ProductField.VitaminB2,
            ProductField.VitaminB3,
            ProductField.VitaminB5,
            ProductField.VitaminB6,
            ProductField.VitaminB7,
            ProductField.VitaminB9,
            ProductField.VitaminB12,
            ProductField.VitaminC,
            ProductField.VitaminD,
            ProductField.VitaminE,
            ProductField.VitaminK,
            ProductField.Manganese,
            ProductField.Magnesium,
            ProductField.Potassium,
            ProductField.Calcium,
            ProductField.Copper,
            ProductField.Zinc,
            ProductField.Sodium,
            ProductField.Iron,
            ProductField.Phosphorus,
            ProductField.Selenium,
            ProductField.Iodine,
            ProductField.PackageWeight,
            ProductField.ServingWeight,
        )
}
