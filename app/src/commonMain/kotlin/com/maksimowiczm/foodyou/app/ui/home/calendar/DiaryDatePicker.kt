package com.maksimowiczm.foodyou.app.ui.home.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.common.compose.utility.LocalDateFormatter
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryCalendarRepository
import foodyou.app.generated.resources.*
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val source = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.home.calendar",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/home/calendar/DiaryDatePicker.kt",
)

private fun LocalDate.utcMillis() = atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

@Composable
internal fun DiaryDatePicker(
    state: DatePickerState,
    today: LocalDate,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.displayMode == DisplayMode.Input) {
        DatePicker(state = state, title = title, modifier = modifier.uiName("DiaryDatePicker.DatePicker.1", "androidx.compose.material3.DatePicker", source, "DiaryDatePicker"))
        return
    }

    Column(modifier = modifier.uiName("DiaryDatePicker.Column.1", "androidx.compose.foundation.layout.Column", source, "DiaryDatePicker")) {
        title()
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 12.dp)
                .uiName("DiaryDatePicker.Row.1", "androidx.compose.foundation.layout.Row", source, "DiaryDatePicker"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DatePickerDefaults.DatePickerHeadline(
                selectedDateMillis = state.selectedDateMillis,
                displayMode = state.displayMode,
                dateFormatter = DatePickerDefaults.dateFormatter(),
                modifier = Modifier.weight(1f).uiName("DiaryDatePicker.DatePickerDefaults.DatePickerHeadline.1", "androidx.compose.material3.DatePickerDefaults.DatePickerHeadline", source, "DiaryDatePicker"),
            )
            IconButton(
                onClick = { state.displayMode = DisplayMode.Input },
                modifier = Modifier.uiName("DiaryDatePicker.IconButton.1", "androidx.compose.material3.IconButton", source, "DiaryDatePicker"),
            ) {
                Icon(Icons.Default.Edit, stringResource(Res.string.action_edit),
                    modifier = Modifier.uiName("DiaryDatePicker.Icon.1", "androidx.compose.material3.Icon", source, "DiaryDatePicker"))
            }
        }
        HorizontalDivider(modifier = Modifier.uiName("DiaryDatePicker.HorizontalDivider.1", "androidx.compose.material3.HorizontalDivider", source, "DiaryDatePicker"))
        DiaryMonths(state, today, modifier = Modifier.padding(horizontal = 12.dp).uiName("DiaryDatePicker.DiaryMonths.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.DiaryMonths", source, "DiaryDatePicker"))
    }
}

@Composable
private fun DiaryMonths(state: DatePickerState, today: LocalDate, modifier: Modifier) {
    val origin = LocalDate(state.yearRange.first, 1, 1)
    val initial = Instant.fromEpochMilliseconds(state.displayedMonthMillis).toLocalDateTime(TimeZone.UTC).date
    val pager = rememberPagerState(initialPage = origin.until(initial, DateTimeUnit.MONTH).toInt()) {
        state.yearRange.count() * 12
    }
    val month = origin.plus(pager.currentPage, DateTimeUnit.MONTH)
    LaunchedEffect(month) { state.displayedMonthMillis = month.utcMillis() }
    var showYears by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val repository = koinInject<DiaryCalendarRepository>()

    Column(modifier = modifier.uiName("DiaryMonths.Column.1", "androidx.compose.foundation.layout.Column", source, "DiaryMonths")) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).uiName("DiaryMonths.Row.1", "androidx.compose.foundation.layout.Row", source, "DiaryMonths"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { showYears = !showYears }, modifier = Modifier.uiName("DiaryMonths.TextButton.1", "androidx.compose.material3.TextButton", source, "DiaryMonths")) {
                Text(LocalDateFormatter.current.formatMonthYear(month),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.uiName("DiaryMonths.Text.1", "androidx.compose.material3.Text", source, "DiaryMonths"))
                Icon(Icons.Default.ArrowDropDown,
                    stringResource(if (showYears) Res.string.calendar_select_month else Res.string.calendar_select_year),
                    modifier = Modifier.rotate(if (showYears) 180f else 0f).uiName("DiaryMonths.Icon.1", "androidx.compose.material3.Icon", source, "DiaryMonths"))
            }
            Spacer(Modifier.weight(1f))
            if (!showYears) {
                IconButton(
                    enabled = pager.currentPage > 0,
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } },
                    modifier = Modifier.uiName("DiaryMonths.IconButton.1", "androidx.compose.material3.IconButton", source, "DiaryMonths"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        stringResource(Res.string.action_previous_month), modifier = Modifier.uiName("DiaryMonths.Icon.2", "androidx.compose.material3.Icon", source, "DiaryMonths"))
                }
                IconButton(
                    enabled = pager.currentPage < pager.pageCount - 1,
                    onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                    modifier = Modifier.uiName("DiaryMonths.IconButton.2", "androidx.compose.material3.IconButton", source, "DiaryMonths"),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        stringResource(Res.string.action_next_month), modifier = Modifier.uiName("DiaryMonths.Icon.3", "androidx.compose.material3.Icon", source, "DiaryMonths"))
                }
            }
        }
        if (showYears) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = rememberLazyGridState((month.year - origin.year - 6).coerceAtLeast(0)),
                modifier = Modifier.height(336.dp).uiName("DiaryMonths.LazyVerticalGrid.1", "androidx.compose.foundation.lazy.grid.LazyVerticalGrid", source, "DiaryMonths"),
            ) {
                items(state.yearRange.count()) { index ->
                    val year = origin.year + index
                    TextButton(
                        onClick = {
                            pager.requestScrollToPage(index * 12 + pager.currentPage % 12)
                            showYears = false
                        },
                        enabled = state.selectableDates.isSelectableYear(year),
                        colors = if (year == month.year) ButtonDefaults.buttonColors() else ButtonDefaults.textButtonColors(),
                        modifier = Modifier.padding(4.dp).uiName("DiaryMonths.TextButton.2", "androidx.compose.material3.TextButton", source, "DiaryMonths"),
                    ) {
                        Text(year.toString(), modifier = Modifier.uiName("DiaryMonths.Text.2", "androidx.compose.material3.Text", source, "DiaryMonths"))
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth().height(48.dp).uiName("DiaryMonths.Row.2", "androidx.compose.foundation.layout.Row", source, "DiaryMonths"),
                verticalAlignment = Alignment.CenterVertically) {
                LocalDateFormatter.current.weekDayNamesNarrow.forEach { name ->
                    Text(name, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).uiName("DiaryMonths.Text.3", "androidx.compose.material3.Text", source, "DiaryMonths"))
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.height(288.dp).uiName("DiaryMonths.HorizontalPager.1", "androidx.compose.foundation.pager.HorizontalPager", source, "DiaryMonths")) { page ->
                val grid = remember(origin, page) { DiaryMonth(origin.plus(page, DateTimeUnit.MONTH)) }
                val logged by remember(repository, grid) {
                    repository.observeLoggedDays(grid.start, grid.end)
                }.collectAsStateWithLifecycle(emptySet())
                Column(modifier = Modifier.fillMaxSize().uiName("DiaryMonths.Column.2", "androidx.compose.foundation.layout.Column", source, "DiaryMonths")) {
                    grid.weeks.forEach { week ->
                        val complete = week.fullyLogged(logged)
                        val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        Row(modifier = Modifier.fillMaxWidth().height(48.dp)
                            .then(if (complete) Modifier.background(tint, MaterialTheme.shapes.medium) else Modifier)
                            .uiName("DiaryMonths.Row.3", "androidx.compose.foundation.layout.Row", source, "DiaryMonths")) {
                            week.forEach { day ->
                                if (grid.containsDay(day)) {
                                    DiaryDay(day, state, day == today, day in logged, complete,
                                        modifier = Modifier.weight(1f).uiName("DiaryMonths.DiaryDay.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.DiaryDay", source, "DiaryMonths"))
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryDay(
    day: LocalDate,
    state: DatePickerState,
    today: Boolean,
    logged: Boolean,
    complete: Boolean,
    modifier: Modifier,
) {
    val millis = day.utcMillis()
    val isSelected = millis == state.selectedDateMillis
    val enabled = state.selectableDates.isSelectableDate(millis)
    val colors = MaterialTheme.colorScheme
    val dot = if (isSelected) colors.onPrimary else colors.primary
    val label = LocalDateFormatter.current.formatDate(day)
    val status = when {
        complete -> stringResource(Res.string.calendar_week_logged)
        logged -> stringResource(Res.string.calendar_logged)
        else -> null
    }
    Box(
        modifier = modifier.fillMaxHeight()
            .semantics {
                selected = isSelected
                contentDescription = label
                if (status != null) stateDescription = status
            }
            .clickable(enabled = enabled) { state.selectedDateMillis = millis }
            .uiName("DiaryDay.Box.1", "androidx.compose.foundation.layout.Box", source, "DiaryDay"),
        contentAlignment = Alignment.Center,
    ) {
        val decoration = when {
            isSelected -> Modifier.background(colors.primary, CircleShape)
            today -> Modifier.border(1.dp, colors.primary, CircleShape)
            else -> Modifier
        }
        Box(
            modifier = Modifier.size(40.dp).then(decoration).drawBehind {
                if (logged) drawCircle(dot, 2.5.dp.toPx(), Offset(center.x, center.y + 13.dp.toPx()))
            }.uiName("DiaryDay.Box.2", "androidx.compose.foundation.layout.Box", source, "DiaryDay"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = day.day.toString(),
                style = MaterialTheme.typography.bodyLarge,
                color = when {
                    !enabled -> colors.onSurface.copy(alpha = 0.38f)
                    isSelected -> colors.onPrimary
                    today -> colors.primary
                    else -> colors.onSurface
                },
                modifier = Modifier.offset(y = (-2).dp).clearAndSetSemantics {}.uiName("DiaryDay.Text.1", "androidx.compose.material3.Text", source, "DiaryDay"),
            )
        }
    }
}
