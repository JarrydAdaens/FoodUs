package com.maksimowiczm.foodyou.app.ui.settings

import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.maksimowiczm.foodyou.app.ui.common.component.SettingsListItem
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OcrSettingsListItem(
    onClick: () -> Unit,
    shape: Shape,
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    SettingsListItem(
        icon = { Icon(Icons.Outlined.DocumentScanner, null, modifier = Modifier.uiName("OcrSettingsListItem.Icon.1", "androidx.compose.material3.Icon", uiInspectionSource, "OcrSettingsListItem")) },
        label = { Text(stringResource(Res.string.headline_ocr_settings), modifier = Modifier.uiName("OcrSettingsListItem.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsListItem")) },
        supportingContent = { Text(stringResource(Res.string.description_ocr_settings), modifier = Modifier.uiName("OcrSettingsListItem.Text.2", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsListItem")) },
        onClick = onClick,
        modifier = (modifier).uiName("OcrSettingsListItem.SettingsListItem.1", "com.maksimowiczm.foodyou.app.ui.common.component.SettingsListItem", uiInspectionSource, "OcrSettingsListItem"),
        shape = shape,
        color = color,
        contentColor = contentColor,
    )
}


private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.settings",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/settings/OcrSettingsListItem.kt",
)
