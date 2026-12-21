package com.maksimowiczm.foodyou.app.ui.home.master

import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.maksimowiczm.foodyou.common.domain.edit.EditAvailability
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maksimowiczm.foodyou.app.ui.home.calendar.CalendarCard
import com.maksimowiczm.foodyou.app.ui.home.goals.GoalsCard
import com.maksimowiczm.foodyou.app.ui.home.meals.card.DiarySlotsCards
import com.maksimowiczm.foodyou.app.ui.home.poll.PollsCard
import com.maksimowiczm.foodyou.app.ui.home.shared.rememberHomeState
import com.maksimowiczm.foodyou.settings.domain.entity.HomeCard
import foodyou.app.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    onSettings: () -> Unit,
    onTitle: () -> Unit,
    onDiarySlotCardLongClick: (diarySlotId: Long) -> Unit,
    onDiarySlotCardAddClick: (epochDay: Long, diarySlotId: Long) -> Unit,
    onDiarySlotCardQuickAddClick: (epochDay: Long, diarySlotId: Long) -> Unit,
    onDiarySlotCardAiScanClick: (epochDay: Long, diarySlotId: Long) -> Unit,
    onDiarySlotCardFastTextClick: (epochDay: Long, diarySlotId: Long) -> Unit,
    onGoalsCardLongClick: () -> Unit,
    onGoalsCardClick: (epochDay: Long) -> Unit,
    onEditDiaryEntryClick: (foodEntryId: Long?, manualEntryId: Long?, isPlaceholder: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: HomeViewModel = koinViewModel()
    val order by viewModel.homeOrder.collectAsStateWithLifecycle()
    val homeState = rememberHomeState()

    val edits: EditSession = koinInject()
    val available by edits.availability.collectAsStateWithLifecycle(EditAvailability(false, false))
    val scope = rememberCoroutineScope()
    val messages = remember { SnackbarHostState() }
    val failure = stringResource(Res.string.error_history_edit)
    Scaffold(
        snackbarHost = { SnackbarHost(messages, modifier = Modifier.uiName("HomeScreen.SnackbarHost.1", "androidx.compose.material3.SnackbarHost", uiInspectionSource, "HomeScreen")) },
        modifier = (modifier).uiName("HomeScreen.Scaffold.1", "androidx.compose.material3.Scaffold", uiInspectionSource, "HomeScreen"),
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    Row(modifier = Modifier.uiName("HomeScreen.Row.History", "androidx.compose.foundation.layout.Row", uiInspectionSource, "HomeScreen")) {
                        IconButton(
                            enabled = available.canUndo,
                            onClick = { scope.launch { if (!edits.undo()) messages.showSnackbar(failure) } },
                            modifier = Modifier.uiName("HomeScreen.IconButton.Undo", "androidx.compose.material3.IconButton", uiInspectionSource, "HomeScreen"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                stringResource(Res.string.action_history_undo),
                                modifier = Modifier.uiName("HomeScreen.Icon.Undo", "androidx.compose.material3.Icon", uiInspectionSource, "HomeScreen"),
                            )
                        }
                        IconButton(
                            enabled = available.canRedo,
                            onClick = { scope.launch { if (!edits.redo()) messages.showSnackbar(failure) } },
                            modifier = Modifier.uiName("HomeScreen.IconButton.Redo", "androidx.compose.material3.IconButton", uiInspectionSource, "HomeScreen"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                stringResource(Res.string.action_history_redo),
                                modifier = Modifier.uiName("HomeScreen.Icon.Redo", "androidx.compose.material3.Icon", uiInspectionSource, "HomeScreen"),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSettings, modifier = Modifier.uiName("HomeScreen.IconButton.1", "androidx.compose.material3.IconButton", uiInspectionSource, "HomeScreen")) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(Res.string.action_go_to_settings), modifier = Modifier.uiName("HomeScreen.Icon.1", "androidx.compose.material3.Icon", uiInspectionSource, "HomeScreen")
                        )
                    }
                },
                expandedHeight = 48.dp,
                modifier = Modifier.uiName("HomeScreen.TopAppBar.1", "androidx.compose.material3.TopAppBar", uiInspectionSource, "HomeScreen")
            )
        },
    ) { paddingValues ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().padding(paddingValues)
                .uiName("HomeScreen.viewport", "androidx.compose.foundation.layout.BoxWithConstraints", uiInspectionSource, "HomeScreen"),
        ) {
            val compact = maxHeight < 480.dp
            Column(modifier = Modifier.fillMaxSize()
                .uiName("HomeScreen.header", "androidx.compose.foundation.layout.Column", uiInspectionSource, "HomeScreen")) {
                order.forEach {
                    when (it) {
                        HomeCard.Calendar ->
                            CalendarCard(
                                homeState = homeState,
                                modifier = (Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp)).uiName("HomeScreen.CalendarCard.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.CalendarCard", uiInspectionSource, "HomeScreen"),
                            )

                        HomeCard.Goals ->
                            GoalsCard(
                                homeState = homeState,
                                compact = compact,
                                onClick = onGoalsCardClick,
                                onLongClick = onGoalsCardLongClick,
                                modifier = (Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp)).uiName("HomeScreen.GoalsCard.1", "com.maksimowiczm.foodyou.app.ui.home.goals.GoalsCard", uiInspectionSource, "HomeScreen"),
                            )

                        HomeCard.DiarySlots -> Unit
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxSize()
                        .uiName("HomeScreen.LazyColumn.1", "androidx.compose.foundation.lazy.LazyColumn", uiInspectionSource, "HomeScreen"),
                ) {
                    item {
                        PollsCard(modifier = (Modifier.padding(horizontal = 8.dp).padding(bottom = 8.dp)).uiName("HomeScreen.PollsCard.1", "com.maksimowiczm.foodyou.app.ui.home.poll.PollsCard", uiInspectionSource, "HomeScreen"))
                    }
                    if (HomeCard.DiarySlots in order) {
                        item {
                            DiarySlotsCards(
                                homeState = homeState,
                                onAdd = onDiarySlotCardAddClick,
                                onQuickAdd = onDiarySlotCardQuickAddClick,
                                onAiScan = onDiarySlotCardAiScanClick,
                                onFastText = onDiarySlotCardFastTextClick,
                                onEditEntry = onEditDiaryEntryClick,
                                onLongClick = onDiarySlotCardLongClick,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = (Modifier.padding(bottom = 8.dp)).uiName("HomeScreen.DiarySlotsCards.1", "com.maksimowiczm.foodyou.app.ui.home.meals.card.DiarySlotsCards", uiInspectionSource, "HomeScreen"),
                            )
                        }
                    }
                }
            }
        }
    }
}


private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.home.master",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/home/master/HomeScreen.kt",
)
