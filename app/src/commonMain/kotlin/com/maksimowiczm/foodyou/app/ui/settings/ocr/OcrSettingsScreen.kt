package com.maksimowiczm.foodyou.app.ui.settings.ocr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maksimowiczm.foodyou.ai.domain.*
import com.maksimowiczm.foodyou.app.ui.common.component.ArrowBackIconButton
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.common.compose.extension.add
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun OcrSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: OcrSettingsViewModel = koinViewModel()
    val test by viewModel.test.collectAsStateWithLifecycle()
    var keyVisible by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) keyVisible = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val uriHandler = LocalUriHandler.current
    val enableLabel = stringResource(Res.string.ocr_enable)
    Scaffold(
        modifier = modifier.uiName("OcrSettingsScreen.Scaffold", "androidx.compose.material3.Scaffold", uiInspectionSource, "OcrSettingsScreen"),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(Res.string.headline_ocr_settings), modifier = Modifier.uiName("OcrSettingsScreen.Title", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                navigationIcon = { ArrowBackIconButton(onBack, modifier = Modifier.uiName("OcrSettingsScreen.Back", "com.maksimowiczm.foodyou.app.ui.common.component.ArrowBackIconButton", uiInspectionSource, "OcrSettingsScreen")) },
                actions = {
                    TextButton(onClick = { keyVisible = false; viewModel.save() }, enabled = viewModel.loaded,
                        modifier = Modifier.uiName("OcrSettingsScreen.Save", "androidx.compose.material3.TextButton", uiInspectionSource, "OcrSettingsScreen")) {
                        Text(stringResource(Res.string.action_save), modifier = Modifier.uiName("OcrSettingsScreen.SaveLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
                    }
                },
                scrollBehavior = scrollBehavior,
                modifier = Modifier.uiName("OcrSettingsScreen.TopBar", "androidx.compose.material3.LargeFlexibleTopAppBar", uiInspectionSource, "OcrSettingsScreen"),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .uiName("OcrSettingsScreen.Content", "androidx.compose.foundation.lazy.LazyColumn", uiInspectionSource, "OcrSettingsScreen"),
            contentPadding = padding.add(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(stringResource(Res.string.ocr_privacy_explanation), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.uiName("OcrSettingsScreen.PrivacyExplanation", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                Row(modifier = Modifier.fillMaxWidth().uiName("OcrSettingsScreen.EnableRow", "androidx.compose.foundation.layout.Row", uiInspectionSource, "OcrSettingsScreen"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(enableLabel, modifier = Modifier.weight(1f).uiName("OcrSettingsScreen.EnableLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
                    Switch(checked = viewModel.enabled, onCheckedChange = { viewModel.enabled = it }, enabled = viewModel.loaded,
                        modifier = Modifier.semantics { contentDescription = enableLabel }
                            .uiName("OcrSettingsScreen.EnableSwitch", "androidx.compose.material3.Switch", uiInspectionSource, "OcrSettingsScreen"))
                }
            }
            item {
                Text(stringResource(when (viewModel.readiness) {
                    OcrReadiness.DISABLED -> Res.string.ocr_status_disabled
                    OcrReadiness.INCOMPLETE -> Res.string.ocr_status_incomplete
                    OcrReadiness.INVALID -> Res.string.ocr_status_invalid
                    OcrReadiness.READY -> Res.string.ocr_status_ready
                }), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.uiName("OcrSettingsScreen.Readiness", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                Text(stringResource(Res.string.ocr_provider_candidate), modifier = Modifier.uiName("OcrSettingsScreen.Provider", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
            }
            if (viewModel.provider == null) item {
                OutlinedButton(onClick = { viewModel.provider = OcrProvider.OCR_SPACE }, modifier = Modifier.uiName("OcrSettingsScreen.SelectProvider", "androidx.compose.material3.OutlinedButton", uiInspectionSource, "OcrSettingsScreen")) {
                    Text(stringResource(Res.string.ocr_use_candidate), modifier = Modifier.uiName("OcrSettingsScreen.SelectProviderLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
                }
            }
            item {
                OutlinedTextField(state = viewModel.endpoint, enabled = viewModel.loaded,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    label = { Text(stringResource(Res.string.ocr_endpoint), modifier = Modifier.uiName("OcrSettingsScreen.EndpointLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                    placeholder = { Text(viewModel.endpointPlaceholder, modifier = Modifier.uiName("OcrSettingsScreen.EndpointPlaceholder", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                    supportingText = { Text(stringResource(Res.string.ocr_endpoint_help), modifier = Modifier.uiName("OcrSettingsScreen.EndpointHelp", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                    modifier = Modifier.fillMaxWidth().uiName("OcrSettingsScreen.Endpoint", "androidx.compose.material3.OutlinedTextField", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                OutlinedSecureTextField(state = viewModel.apiKey, enabled = viewModel.loaded,
                    textObfuscationMode = if (keyVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                    label = { Text(stringResource(Res.string.headline_api_key), modifier = Modifier.uiName("OcrSettingsScreen.KeyLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                    supportingText = { Text(stringResource(Res.string.ocr_key_storage), modifier = Modifier.uiName("OcrSettingsScreen.KeyHelp", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen")) },
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.uiName("OcrSettingsScreen.KeyReveal", "androidx.compose.material3.IconButton", uiInspectionSource, "OcrSettingsScreen")) {
                            Icon(if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                stringResource(if (keyVisible) Res.string.action_hide_password else Res.string.action_show_password),
                                modifier = Modifier.uiName("OcrSettingsScreen.KeyRevealIcon", "androidx.compose.material3.Icon", uiInspectionSource, "OcrSettingsScreen"))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().uiName("OcrSettingsScreen.Key", "androidx.compose.material3.OutlinedSecureTextField", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                Text(stringResource(Res.string.ocr_test_disclosure), style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.uiName("OcrSettingsScreen.TestDisclosure", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                OutlinedButton(onClick = viewModel::test, enabled = viewModel.loaded && test != OcrTestUiState.Testing,
                    modifier = Modifier.uiName("OcrSettingsScreen.Test", "androidx.compose.material3.OutlinedButton", uiInspectionSource, "OcrSettingsScreen")) {
                    Text(stringResource(Res.string.ocr_test_action), modifier = Modifier.uiName("OcrSettingsScreen.TestLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
                }
            }
            item {
                Text(when (val state = test) {
                    OcrTestUiState.Idle -> stringResource(Res.string.ocr_test_idle)
                    OcrTestUiState.Testing -> stringResource(Res.string.ocr_test_running)
                    is OcrTestUiState.Result -> stringResource(when (val result = state.result) {
                        OcrConfigurationTestResult.Accepted -> Res.string.ocr_test_accepted
                        is OcrConfigurationTestResult.Invalid -> when (result.problem) {
                            OcrConfigurationProblem.MISSING_KEY -> Res.string.ocr_test_missing_key
                            OcrConfigurationProblem.INVALID_KEY -> Res.string.ocr_test_invalid_key
                            OcrConfigurationProblem.INVALID_ENDPOINT -> Res.string.ocr_test_invalid_endpoint
                            OcrConfigurationProblem.UNSUPPORTED_PROVIDER -> Res.string.ocr_test_unsupported_provider
                        }
                        is OcrConfigurationTestResult.Failed -> Res.string.ocr_test_failed
                    })
                }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.uiName("OcrSettingsScreen.TestResult", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
            }
            item {
                TextButton(onClick = { uriHandler.openUri("https://ocr.space/privacypolicy") }, modifier = Modifier.uiName("OcrSettingsScreen.ProviderPrivacy", "androidx.compose.material3.TextButton", uiInspectionSource, "OcrSettingsScreen")) {
                    Text(stringResource(Res.string.ocr_privacy_link), modifier = Modifier.uiName("OcrSettingsScreen.ProviderPrivacyLabel", "androidx.compose.material3.Text", uiInspectionSource, "OcrSettingsScreen"))
                }
            }
        }
    }
}

private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.settings.ocr",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/settings/ocr/OcrSettingsScreen.kt",
)
