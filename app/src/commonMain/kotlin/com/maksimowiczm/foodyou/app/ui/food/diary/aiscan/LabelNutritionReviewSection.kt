package com.maksimowiczm.foodyou.app.ui.food.diary.aiscan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maksimowiczm.foodyou.ai.domain.LabelNutritionReview
import com.maksimowiczm.foodyou.ai.domain.LabelReferenceKind
import com.maksimowiczm.foodyou.ai.domain.labelReferenceDescription
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.app.ui.food.shared.component.KnownNutrientList
import com.maksimowiczm.foodyou.common.domain.food.MetricUnit
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LabelNutritionReviewSection(
    review: LabelNutritionReview,
    name: TextFieldState,
    amount: TextFieldState,
    canContinue: Boolean,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val missingMetric = review.referenceKind == LabelReferenceKind.METRIC &&
        (review.reported.reference?.metricUnit == null || review.reported.reference?.metricAmount == null)
    val unresolved = review.referenceKind == LabelReferenceKind.UNRESOLVED || review.reported.needsReview || missingMetric
    val amountLabel = when (review.referenceKind) {
        LabelReferenceKind.METRIC -> when (review.reported.reference?.metricUnit) {
            MetricUnit.MILLILITER -> Res.string.ocr_capture_amount_ml
            MetricUnit.GRAM -> Res.string.ocr_capture_amount_g
            null -> Res.string.ocr_capture_amount_unknown
        }
        LabelReferenceKind.SERVING -> Res.string.ocr_capture_amount_servings
        LabelReferenceKind.WHOLE_ITEM -> Res.string.ocr_capture_amount_items
        LabelReferenceKind.UNRESOLVED -> Res.string.ocr_capture_amount_unknown
    }
    Column(modifier = modifier.uiName("LabelNutritionReviewSection.Root", "androidx.compose.foundation.layout.Column", source, "LabelNutritionReviewSection"),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.ocr_capture_label_title), style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.uiName("LabelNutritionReviewSection.Title", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection"))
        Text(stringResource(Res.string.ocr_capture_printed_reference, labelReferenceDescription(review)),
            modifier = Modifier.uiName("LabelNutritionReviewSection.Reference", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection"))
        Text(stringResource(Res.string.ocr_capture_review_explanation),
            modifier = Modifier.uiName("LabelNutritionReviewSection.Explanation", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection"))
        KnownNutrientList(facts = review.reported.facts,
            modifier = Modifier.uiName("LabelNutritionReviewSection.Facts", "com.maksimowiczm.foodyou.app.ui.food.shared.component.KnownNutrientList", source, "LabelNutritionReviewSection"))
        if (unresolved) Text(stringResource(Res.string.ocr_capture_unresolved), color = MaterialTheme.colorScheme.error,
            modifier = Modifier.uiName("LabelNutritionReviewSection.Unresolved", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection"))
        OutlinedTextField(state = name, lineLimits = TextFieldLineLimits.SingleLine,
            label = { Text(stringResource(Res.string.ocr_capture_name), modifier = Modifier.uiName("LabelNutritionReviewSection.NameLabel", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection")) },
            supportingText = { Text(stringResource(Res.string.ocr_capture_name_required), modifier = Modifier.uiName("LabelNutritionReviewSection.NameHelp", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection")) },
            modifier = Modifier.fillMaxWidth().uiName("LabelNutritionReviewSection.Name", "androidx.compose.material3.OutlinedTextField", source, "LabelNutritionReviewSection"))
        OutlinedTextField(state = amount, enabled = !unresolved, lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            label = { Text(stringResource(amountLabel), modifier = Modifier.uiName("LabelNutritionReviewSection.AmountLabel", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection")) },
            supportingText = { Text(stringResource(Res.string.ocr_capture_amount_required), modifier = Modifier.uiName("LabelNutritionReviewSection.AmountHelp", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection")) },
            modifier = Modifier.fillMaxWidth().uiName("LabelNutritionReviewSection.Amount", "androidx.compose.material3.OutlinedTextField", source, "LabelNutritionReviewSection"))
        Button(onClick = onContinue, enabled = canContinue, modifier = Modifier.fillMaxWidth().uiName("LabelNutritionReviewSection.Continue", "androidx.compose.material3.Button", source, "LabelNutritionReviewSection")) {
            Text(stringResource(Res.string.ocr_capture_continue), modifier = Modifier.uiName("LabelNutritionReviewSection.ContinueLabel", "androidx.compose.material3.Text", source, "LabelNutritionReviewSection"))
        }
    }
}

private val source = UiSourceFile("com.maksimowiczm.foodyou.app.ui.food.diary.aiscan",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/food/diary/aiscan/LabelNutritionReviewSection.kt")
