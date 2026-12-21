package com.maksimowiczm.foodyou.app.ui.food.search

import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.maksimowiczm.foodyou.app.ui.food.component.Icon
import com.maksimowiczm.foodyou.app.ui.food.component.stringResource
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource

import com.maksimowiczm.foodyou.food.search.domain.FoodSearchSource
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme

@Composable
internal fun FoodSearchSource.Icon(modifier: Modifier = Modifier) {
    when (this) {
        FoodSearchSource.Recent, FoodSearchSource.YourFood ->
            androidx.compose.material3.Icon(
                imageVector = if (this == FoodSearchSource.Recent) Icons.Filled.History else Icons.Filled.Person,
                contentDescription = null,
                modifier = modifier.uiName("FoodSearchSource.Icon.Local", "androidx.compose.material3.Icon", uiInspectionSource, "FoodSearchSource.Icon"),
            )
        FoodSearchSource.OpenFoodFacts, FoodSearchSource.USDA ->
            requireNotNull(type).Icon(modifier.uiName("FoodSearchSource.Icon.Logo", "com.maksimowiczm.foodyou.app.ui.food.component.Icon", uiInspectionSource, "FoodSearchSource.Icon"))
        FoodSearchSource.SwissFoodCompositionDatabase, FoodSearchSource.AustralianFoodCompositionDatabase ->
            Text(
                text = if (this == FoodSearchSource.SwissFoodCompositionDatabase) "\uD83C\uDDE8\uD83C\uDDED" else "\uD83C\uDDE6\uD83C\uDDFA",
                style = MaterialTheme.typography.bodyMedium,
                modifier = modifier.uiName("FoodSearchSource.Icon.Flag", "androidx.compose.material3.Text", uiInspectionSource, "FoodSearchSource.Icon"),
            )
    }
}

@Composable
internal fun FoodSearchSource.fullName(): String = when (this) {
    FoodSearchSource.Recent -> stringResource(Res.string.headline_recent)
    FoodSearchSource.YourFood -> stringResource(Res.string.headline_your_food)
    else -> requireNotNull(type).stringResource()
}

@Composable
internal fun FoodSearchSource.shortName(): String = when (this) {
    FoodSearchSource.Recent -> fullName()
    FoodSearchSource.YourFood -> stringResource(Res.string.search_source_mine)
    FoodSearchSource.OpenFoodFacts -> "OFF"
    FoodSearchSource.USDA -> "USDA"
    FoodSearchSource.SwissFoodCompositionDatabase -> stringResource(Res.string.search_source_swiss)
    FoodSearchSource.AustralianFoodCompositionDatabase -> "AFCD"
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.food.search",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/search/FoodFilter.kt",
)
