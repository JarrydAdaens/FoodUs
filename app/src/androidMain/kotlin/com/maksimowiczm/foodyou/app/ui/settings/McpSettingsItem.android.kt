package com.maksimowiczm.foodyou.app.ui.settings

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.maksimowiczm.foodyou.app.ui.common.component.SettingsListItem
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.mcp.McpActivity

private val source = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.settings",
    "app/src/androidMain/kotlin/com/maksimowiczm/foodyou/app/ui/settings/McpSettingsItem.android.kt",
)

@Composable
internal actual fun McpSettingsItem(modifier: Modifier) {
    val context = LocalContext.current
    SettingsListItem(
        icon = {
            Icon(
                imageVector = Icons.Outlined.Hub,
                contentDescription = null,
                modifier = Modifier.uiName("mcp.settings.icon", "androidx.compose.material3.Icon", source, "McpSettingsItem"),
            )
        },
        label = { Text("MCP Server", modifier = Modifier.uiName("mcp.settings.label", "androidx.compose.material3.Text", source, "McpSettingsItem")) },
        supportingContent = { Text("Experimental. No client permissions or encryption.", modifier = Modifier.uiName("mcp.settings.summary", "androidx.compose.material3.Text", source, "McpSettingsItem")) },
        onClick = { context.startActivity(Intent(context, McpActivity::class.java)) },
        modifier = modifier.uiName("mcp.settings", "com.maksimowiczm.foodyou.app.ui.common.component.SettingsListItem", source, "McpSettingsItem"),
    )
}
