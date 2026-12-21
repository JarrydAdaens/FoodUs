package com.maksimowiczm.foodyou.mcp

import android.Manifest
import android.app.NotificationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maksimowiczm.foodyou.app.infrastructure.android.FoodYouAbstractActivity
import com.maksimowiczm.foodyou.app.ui.common.component.ArrowBackIconButton
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.app.ui.theme.FoodYouTheme
import com.maksimowiczm.foodyou.common.compose.utility.LocalClipboardManager

private val source = UiSourceFile(
    "com.maksimowiczm.foodyou.mcp",
    "app/src/androidMain/kotlin/com/maksimowiczm/foodyou/mcp/McpActivity.kt",
)

class McpActivity : FoodYouAbstractActivity() {
    private var notifications by mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val manager = requireNotNull(getSystemService(NotificationManager::class.java))
        notifications = manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(MCP_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FoodYouTheme { McpScreen() } }
    }

    @Composable
    internal fun McpScreen() {
        val server = mcpController
        val state by server.state.collectAsState()
        val pending by server.restore.pending.collectAsState()
        var port by rememberSaveable { mutableStateOf(server.port.toString()) }
        var external by remember { mutableStateOf(server.externalAllowed) }
        var background by rememberSaveable { mutableStateOf(server.background) }
        val editable = !state.enabled && state.status !in setOf("Stopping", "Shutdown incomplete", "Restoring")
        val valid = (port.toIntOrNull() ?: 0) in 1024..65535
        val clipboard = LocalClipboardManager.current
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshNotifications()
            server.start(external)
        }
        Scaffold(
            modifier = Modifier.uiName("mcp.screen", "androidx.compose.material3.Scaffold", source, "McpScreen"),
            topBar = {
                TopAppBar(
                    title = { Text("MCP Server", modifier = Modifier.uiName("mcp.title", "androidx.compose.material3.Text", source, "McpScreen")) },
                    navigationIcon = { ArrowBackIconButton({ finish() }, modifier = Modifier.uiName("mcp.back", "com.maksimowiczm.foodyou.app.ui.common.component.ArrowBackIconButton", source, "McpScreen")) },
                    modifier = Modifier.uiName("mcp.top", "androidx.compose.material3.TopAppBar", source, "McpScreen"),
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(20.dp)
                    .uiName("mcp.controls", "androidx.compose.foundation.layout.Column", source, "McpScreen"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(state.status, style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.uiName("mcp.status", "androidx.compose.material3.Text", source, "McpScreen"))
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.uiName("mcp.error", "androidx.compose.material3.Text", source, "McpScreen"))
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth().uiName("mcp.warning", "androidx.compose.material3.Card", source, "McpScreen"),
                ) {
                    Text(
                        "Experimental server. Use at your own risk.",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp)
                            .uiName("mcp.warning.title", "androidx.compose.material3.Text", source, "McpScreen"),
                    )
                    Text(
                        "No sign-in, client permission checks or encryption. Anyone who can reach the server " +
                            "can read, change or delete your diary and library, change settings and download " +
                            "full backups and database copies. Others on the network may see the data. " +
                            "Use only test data on a trusted private network. Stop the server when done.",
                        modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 12.dp)
                            .uiName("mcp.scope", "androidx.compose.material3.Text", source, "McpScreen"),
                    )
                }
                OutlinedTextField(
                    value = port, enabled = editable, singleLine = true, isError = !valid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text("Port (1024–65535)", modifier = Modifier.uiName("mcp.port.label", "androidx.compose.material3.Text", source, "McpScreen")) },
                    onValueChange = {
                        if (it.length <= 5 && it.all { ch -> ch in '0'..'9' }) {
                            port = it
                            it.toIntOrNull()?.takeIf { value -> value in 1024..65535 }?.let { value ->
                                server.configure(value, background)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().uiName("mcp.port", "androidx.compose.material3.OutlinedTextField", source, "McpScreen"),
                )
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().uiName("mcp.mode", "androidx.compose.foundation.layout.Row", source, "McpScreen")) {
                    Text("Keep running in background", modifier = Modifier.weight(1f).uiName("mcp.mode.label", "androidx.compose.material3.Text", source, "McpScreen"))
                    Switch(checked = background, enabled = editable, onCheckedChange = {
                        background = it
                        server.configure(server.port, it)
                    }, modifier = Modifier.uiName("mcp.background", "androidx.compose.material3.Switch", source, "McpScreen"))
                }
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().uiName("mcp.external", "androidx.compose.foundation.layout.Row", source, "McpScreen")) {
                    Text("Allow network clients to use configured AI, OCR and online food providers this session. Inputs may leave your phone and incur charges.",
                        modifier = Modifier.weight(1f).uiName("mcp.external.label", "androidx.compose.material3.Text", source, "McpScreen"))
                    Switch(checked = external, enabled = editable, onCheckedChange = { external = it },
                        modifier = Modifier.uiName("mcp.external.switch", "androidx.compose.material3.Switch", source, "McpScreen"))
                }
                LaunchedEffect(state.enabled) {
                    if (!state.enabled) external = false
                }
                if (background && !notifications) {
                    Text("Notifications are disabled. You can still stop the server here.",
                        modifier = Modifier.uiName("mcp.permissions", "androidx.compose.material3.Text", source, "McpScreen"))
                }
                Button(
                    enabled = state.enabled || (editable && valid),
                    onClick = {
                        if (state.enabled) server.stop()
                        else if (background && !notifications && Build.VERSION.SDK_INT >= 33) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else server.start(external)
                    },
                    modifier = Modifier.fillMaxWidth().uiName("mcp.toggle", "androidx.compose.material3.Button", source, "McpScreen"),
                ) {
                    Text(if (state.enabled) "Stop MCP Server" else "Start MCP Server", modifier = Modifier.uiName("mcp.toggle.label", "androidx.compose.material3.Text", source, "McpScreen"))
                }
                pending?.takeIf { state.enabled }?.let { hash ->
                    Text("Replace your database and portable preferences with this uploaded backup? Verify SHA-256 before restoring. FoodUs will close. Stop to discard.\n$hash",
                        modifier = Modifier.uiName("mcp.restore.warning", "androidx.compose.material3.Text", source, "McpScreen"))
                    OutlinedButton(
                        onClick = { server.stop(restoreHash = hash) },
                        modifier = Modifier.fillMaxWidth().uiName("mcp.restore", "androidx.compose.material3.OutlinedButton", source, "McpScreen"),
                    ) {
                        Text("Replace diary and close FoodUs", modifier = Modifier.uiName("mcp.restore.label", "androidx.compose.material3.Text", source, "McpScreen"))
                    }
                }
                state.endpoint?.let { url ->
                    Text(url, modifier = Modifier.uiName("mcp.url", "androidx.compose.material3.Text", source, "McpScreen"))
                    OutlinedButton(
                        onClick = { server.state.value.endpoint?.let { clipboard.copy("MCP endpoint", it) } },
                        modifier = Modifier.fillMaxWidth().uiName("mcp.copy", "androidx.compose.material3.OutlinedButton", source, "McpScreen"),
                    ) { Text("Copy endpoint", modifier = Modifier.uiName("mcp.copy.label", "androidx.compose.material3.Text", source, "McpScreen")) }
                    OutlinedButton(
                        onClick = { server.state.value.endpoint?.let { clipboard.copy("Codex command", "codex mcp add foodus --url $it") } },
                        modifier = Modifier.fillMaxWidth().uiName("mcp.codex", "androidx.compose.material3.OutlinedButton", source, "McpScreen"),
                    ) { Text("Copy Codex command", modifier = Modifier.uiName("mcp.codex.label", "androidx.compose.material3.Text", source, "McpScreen")) }
                }
            }
        }
    }
}
