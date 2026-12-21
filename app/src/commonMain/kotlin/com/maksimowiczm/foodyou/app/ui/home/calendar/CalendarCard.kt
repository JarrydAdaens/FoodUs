package com.maksimowiczm.foodyou.app.ui.home.calendar


import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceFile
import com.maksimowiczm.foodyou.app.ui.developer.inspection.uiName
import com.maksimowiczm.foodyou.app.ui.developer.inspection.UiSourceScope

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maksimowiczm.foodyou.app.ui.common.utility.LocalWeekLayout
import com.maksimowiczm.foodyou.app.ui.home.shared.FoodYouHomeCard
import com.maksimowiczm.foodyou.app.ui.home.shared.HomeState
import com.maksimowiczm.foodyou.common.compose.utility.LocalDateFormatter
import com.maksimowiczm.foodyou.common.domain.date.DateProvider
import com.maksimowiczm.foodyou.common.extension.now
import com.maksimowiczm.foodyou.app.ui.home.goals.colorOn
import com.maksimowiczm.foodyou.goals.domain.entity.EnergyBand
import com.maksimowiczm.foodyou.goals.domain.entity.energyBand
import com.maksimowiczm.foodyou.goals.domain.repository.GoalsRepository
import kotlinx.coroutines.flow.combine
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiaryCalendarRepository
import com.maksimowiczm.foodyou.settings.domain.entity.WeekLayout
import foodyou.app.generated.resources.*
import kotlin.time.Instant
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun CalendarCard(homeState: HomeState, modifier: Modifier = Modifier) {
    val dateProvider = koinInject<DateProvider>()
    val today = dateProvider.observeDate().collectAsStateWithLifecycle(LocalDate.now()).value

    val dateFormatter = LocalDateFormatter.current

    val calendarState =
        rememberCalendarState(
            namesOfDayOfWeek = remember(dateFormatter) { dateFormatter.weekDayNamesShort },
            referenceDate = today,
            selectedDate = homeState.selectedDate,
        )

    LaunchedEffect(calendarState.selectedDate) {
        val date = calendarState.selectedDate

        if (date != homeState.selectedDate) {
            homeState.selectDate(date)
        }
    }

    CalendarCard(calendarState = calendarState, modifier = (modifier).uiName("CalendarCard.CalendarCard.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.CalendarCard", uiInspectionSource, "CalendarCard"))
}

@Composable
private fun CalendarCard(
    calendarState: CalendarState,
    modifier: Modifier = Modifier,
    colors: CalendarCardColors = CalendarCardDefaults.colors(),
) {
    val dateFormatter = LocalDateFormatter.current
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    if (showDatePicker) {
        CalendarCardDatePickerDialog(
            calendarState = calendarState,
            onDismissRequest = { showDatePicker = false },
        )
    }

    FoodYouHomeCard(onClick = { showDatePicker = true }, modifier = (modifier).uiName("CalendarCard.FoodYouHomeCard.1", "com.maksimowiczm.foodyou.app.ui.home.shared.FoodYouHomeCard", uiInspectionSource, "CalendarCard")) {
        Column(modifier = (Modifier.fillMaxWidth().padding(vertical = 4.dp)).uiName("CalendarCard.Column.1", "androidx.compose.foundation.layout.Column", uiInspectionSource, "CalendarCard")) {
            Row(
                modifier = (Modifier.fillMaxWidth().padding(horizontal = 16.dp)).uiName("CalendarCard.Row.1", "androidx.compose.foundation.layout.Row", uiInspectionSource, "CalendarCard"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text =
                        dateFormatter.formatMonthYear(
                            calendarState.firstVisibleDate ?: calendarState.selectedDate
                        ), modifier = Modifier.uiName("CalendarCard.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "CalendarCard")
                )

                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = stringResource(Res.string.action_show_calendar), modifier = Modifier.uiName("CalendarCard.Icon.1", "androidx.compose.material3.Icon", uiInspectionSource, "CalendarCard")
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(modifier = (Modifier.fillMaxWidth()).uiName("CalendarCard.Box.1", "androidx.compose.foundation.layout.Box", uiInspectionSource, "CalendarCard")) {
                CalendarCardDatePicker(calendarState = calendarState, colors = colors, modifier = Modifier.uiName("CalendarCard.CalendarCardDatePicker.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.CalendarCardDatePicker", uiInspectionSource, "CalendarCard"))
            }
        }
    }
}

@Composable
private fun CalendarCardDatePickerDialog(
    calendarState: CalendarState,
    onDismissRequest: () -> Unit,
) {
    val state = calendarState.rememberDatePickerState()

    UiSourceScope(uiInspectionSource.element("app.ui.home.calendar.CalendarCardDatePickerDialog.DatePickerDialog.1", "androidx.compose.material3.DatePickerDialog", "CalendarCardDatePickerDialog")) { DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        calendarState.onDateSelect(
                            date =
                                Instant.fromEpochMilliseconds(it)
                                    .toLocalDateTime(TimeZone.UTC)
                                    .date,
                            scroll = true,
                        )
                    }
                    onDismissRequest()
                }, modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.TextButton.1", "androidx.compose.material3.TextButton", uiInspectionSource, "CalendarCardDatePickerDialog")
            ) {
                Text(text = stringResource(Res.string.positive_ok), modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "CalendarCardDatePickerDialog"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest, modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.TextButton.2", "androidx.compose.material3.TextButton", uiInspectionSource, "CalendarCardDatePickerDialog")) {
                Text(text = stringResource(Res.string.action_cancel), modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.Text.2", "androidx.compose.material3.Text", uiInspectionSource, "CalendarCardDatePickerDialog"))
            }
        }, modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.DatePickerDialog.1.root", "androidx.compose.material3.DatePickerDialog", uiInspectionSource, "CalendarCardDatePickerDialog")
    ) {
        DiaryDatePicker(
            state = state,
            today = calendarState.referenceDate,
            title = {
                Row(
                    modifier =
                        (Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 16.dp)).uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.Row.1", "androidx.compose.foundation.layout.Row", uiInspectionSource, "CalendarCardDatePickerDialog"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DatePickerDefaults.DatePickerTitle(displayMode = state.displayMode,
                        modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.DatePickerTitle.1", "androidx.compose.material3.DatePickerDefaults.DatePickerTitle", uiInspectionSource, "CalendarCardDatePickerDialog"))

                    TextButton(
                        onClick = {
                            calendarState.onDateSelect(
                                date = calendarState.referenceDate,
                                scroll = true,
                            )
                            onDismissRequest()
                        }, modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.TextButton.3", "androidx.compose.material3.TextButton", uiInspectionSource, "CalendarCardDatePickerDialog")
                    ) {
                        Text(stringResource(Res.string.action_go_to_today), modifier = Modifier.uiName("app.ui.home.calendar.CalendarCardDatePickerDialog.Text.3", "androidx.compose.material3.Text", uiInspectionSource, "CalendarCardDatePickerDialog"))
                    }
                }
            },
            // It won't fit on small screens, so we need to scroll
            modifier = Modifier.verticalScroll(rememberScrollState()).uiName("CalendarCardDatePickerDialog.DiaryDatePicker.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.DiaryDatePicker", uiInspectionSource, "CalendarCardDatePickerDialog"),
        )
    } }
}

@Composable
private fun CalendarCardDatePicker(
    calendarState: CalendarState,
    colors: CalendarCardColors,
    modifier: Modifier = Modifier,
) {
    // Fork overlay (Story 2.11): the fixed layout pins a Monday-first week strip that swipes in
    // whole-week increments, as an additive alternative to the original day-by-day scroller.
    if (LocalWeekLayout.current == WeekLayout.Fixed) {
        FixedWeekStrip(calendarState = calendarState, colors = colors, modifier = (modifier).uiName("CalendarCardDatePicker.FixedWeekStrip.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.FixedWeekStrip", uiInspectionSource, "CalendarCardDatePicker"))
        return
    }

    val hapticFeedback = LocalHapticFeedback.current

    // Tick when user scrolls
    LaunchedEffect(calendarState) {
        combine(
                snapshotFlow { calendarState.lazyListState.isScrollInProgress },
                snapshotFlow { calendarState.lazyListState.firstVisibleItemIndex },
            ) { isScrollInProgress, _ ->
                isScrollInProgress
            }
            .filter { it }
            .collectLatest {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
    }

    // Observe whole weeks around the viewport so a swipe doesn't start a query for each day.
    val visibleWeeks by remember(calendarState) {
        derivedStateOf {
            val visible = calendarState.lazyListState.layoutInfo.visibleItemsInfo
            fun monday(index: Int?) = mondayOf(
                index?.let { calendarState.zeroDate.plus(it, DateTimeUnit.DAY) } ?: calendarState.selectedDate
            )
            monday(visible.firstOrNull()?.index) to monday(visible.lastOrNull()?.index)
        }
    }
    val logged = loggedDays(visibleWeeks.first, visibleWeeks.second.plus(6, DateTimeUnit.DAY))
    LazyRow(modifier = (modifier).uiName("CalendarCardDatePicker.LazyRow.1", "androidx.compose.foundation.lazy.LazyRow", uiInspectionSource, "CalendarCardDatePicker"), state = calendarState.lazyListState) {
        items(calendarState.lazyListCount) {
            val date = calendarState.zeroDate.plus(it.toLong(), DateTimeUnit.DAY)
            DatePickerRowItem(
                calendarState = calendarState,
                date = date,
                band = logged[date],
                colors = colors,
                onClick = {
                    calendarState.onDateSelect(date = date, scroll = false)
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                }, modifier = Modifier.uiName("CalendarCardDatePicker.DatePickerRowItem.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.DatePickerRowItem", uiInspectionSource, "CalendarCardDatePicker")
            )
        }
    }
}

// Large virtual page range so weeks can be swiped years in either direction from the anchor week.
private const val WEEK_PAGER_COUNT = 10_000
private const val WEEK_PAGER_ANCHOR = WEEK_PAGER_COUNT / 2

/**
 * Fixed week layout: a Monday-to-Sunday row for the selected week. Horizontal swipes move a whole
 * week at a time; tapping a day selects it. Reuses [DatePickerRowItem] so the selected/current-day
 * styling matches the scrolling layout.
 */
@Composable
private fun FixedWeekStrip(
    calendarState: CalendarState,
    colors: CalendarCardColors,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val anchorMonday = remember(calendarState.referenceDate) { mondayOf(calendarState.referenceDate) }

    val pageForSelected = WEEK_PAGER_ANCHOR + weeksBetween(anchorMonday, mondayOf(calendarState.selectedDate))
    val pagerState = rememberPagerState(initialPage = pageForSelected) { WEEK_PAGER_COUNT }

    // Follow programmatic date jumps (calendar picker, "go to today") back onto the right week.
    LaunchedEffect(calendarState.selectedDate) {
        val target = WEEK_PAGER_ANCHOR + weeksBetween(anchorMonday, mondayOf(calendarState.selectedDate))
        if (target != pagerState.currentPage) {
            pagerState.animateScrollToPage(target)
        }
    }

    HorizontalPager(state = pagerState, modifier = (modifier).uiName("FixedWeekStrip.HorizontalPager.1", "androidx.compose.foundation.pager.HorizontalPager", uiInspectionSource, "FixedWeekStrip")) { page ->
        val weekMonday = anchorMonday.plus((page - WEEK_PAGER_ANCHOR).toLong(), DateTimeUnit.WEEK)
        val logged = loggedDays(weekMonday, weekMonday.plus(6, DateTimeUnit.DAY))
        Row(modifier = (Modifier.fillMaxWidth()).uiName("FixedWeekStrip.Row.1", "androidx.compose.foundation.layout.Row", uiInspectionSource, "FixedWeekStrip")) {
            repeat(7) { dayOffset ->
                val date = weekMonday.plus(dayOffset.toLong(), DateTimeUnit.DAY)
                DatePickerRowItem(
                    calendarState = calendarState,
                    date = date,
                    band = logged[date],
                    colors = colors,
                    onClick = {
                        calendarState.onDateSelect(date = date, scroll = false)
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    },
                    modifier = (Modifier.weight(1f)).uiName("FixedWeekStrip.DatePickerRowItem.1", "com.maksimowiczm.foodyou.app.ui.home.calendar.DatePickerRowItem", uiInspectionSource, "FixedWeekStrip"),
                )
            }
        }
    }
}

@Composable
internal fun loggedDays(first: LocalDate, last: LocalDate): Map<LocalDate, EnergyBand> {
    val repository = koinInject<DiaryCalendarRepository>()
    val goals = koinInject<GoalsRepository>()
    val days by remember(repository, goals, first, last) {
        combine(repository.observeLoggedDays(first, last), goals.observeWeeklyGoals()) { days, week ->
            days.mapValues { (date, kcal) -> energyBand(kcal, week[date].macronutrientGoal.energyKcal) }
        }
    }.collectAsStateWithLifecycle(emptyMap())
    return days
}

@Composable
private fun DatePickerRowItem(
    calendarState: CalendarState,
    date: LocalDate,
    band: EnergyBand?,
    colors: CalendarCardColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val namesOfDayOfWeek = calendarState.namesOfDayOfWeek
    val referenceDate = calendarState.referenceDate
    val selectedDate = calendarState.selectedDate
    val dayOfWeek = (date.dayOfWeek.isoDayNumber - 1) % 7

    val label = LocalDateFormatter.current.formatDate(date)
    val status = if (band != null) stringResource(Res.string.calendar_logged) else null
    val backgroundColor by
        animateColorAsState(
            targetValue =
                when (date) {
                    selectedDate -> colors.selectedDateContainerColor
                    referenceDate -> colors.referenceDateContainerColor
                    else -> colors.containerColor
                },
            animationSpec = tween(500),
            label = "Date background color",
        )
    val color by
        animateColorAsState(
            targetValue =
                when (date) {
                    selectedDate -> colors.selectedDateContentColor
                    referenceDate -> colors.referenceDateContentColor
                    else -> colors.contentColor
                },
            animationSpec = tween(500),
            label = "Date text color",
        )

    val fallback = if (date == selectedDate || date == referenceDate) color else colors.selectedDateContainerColor
    val dot = band?.colorOn(backgroundColor, fallback) ?: fallback
    Box(
        modifier =
            (modifier
                .height(IntrinsicSize.Min)
                .padding(4.dp)
                .clip(MaterialTheme.shapes.medium)
                .semantics {
                    contentDescription = label
                    if (status != null) stateDescription = status
                }
                .clickable { onClick() }
                .drawBehind {
                    drawRect(backgroundColor)
                    if (band != null) drawCircle(dot, 2.5.dp.toPx(), Offset(center.x, size.height - 4.dp.toPx()))
                }
                .padding(start = 4.dp, end = 4.dp, bottom = 8.dp)).uiName("DatePickerRowItem.Box.1", "androidx.compose.foundation.layout.Box", uiInspectionSource, "DatePickerRowItem"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = (Modifier.aspectRatio(1f)).uiName("DatePickerRowItem.Column.1", "androidx.compose.foundation.layout.Column", uiInspectionSource, "DatePickerRowItem"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = namesOfDayOfWeek[dayOfWeek],
                color = color,
                textAlign = TextAlign.Center,
                autoSize =
                    TextAutoSize.StepBased(
                        minFontSize = 8.sp,
                        maxFontSize = MaterialTheme.typography.bodyMedium.fontSize,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.uiName("DatePickerRowItem.Text.1", "androidx.compose.material3.Text", uiInspectionSource, "DatePickerRowItem")
            )
            Text(
                text = date.day.toString(),
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                textAlign = TextAlign.Center, modifier = Modifier.uiName("DatePickerRowItem.Text.2", "androidx.compose.material3.Text", uiInspectionSource, "DatePickerRowItem")
            )
        }
    }
}

@Immutable
private data class CalendarCardColors(
    val containerColor: Color,
    val contentColor: Color,
    val selectedDateContainerColor: Color,
    val selectedDateContentColor: Color,
    val referenceDateContainerColor: Color,
    val referenceDateContentColor: Color,
)

private object CalendarCardDefaults {
    @Composable
    fun colors(
        containerColor: Color = CardDefaults.elevatedCardColors().containerColor,
        contentColor: Color = CardDefaults.elevatedCardColors().contentColor,
        selectedDateContainerColor: Color = MaterialTheme.colorScheme.primary,
        selectedDateContentColor: Color = MaterialTheme.colorScheme.onPrimary,
        referenceDateContainerColor: Color = MaterialTheme.colorScheme.secondary,
        referenceDateContentColor: Color = MaterialTheme.colorScheme.onSecondary,
    ) =
        CalendarCardColors(
            containerColor = containerColor,
            contentColor = contentColor,
            selectedDateContainerColor = selectedDateContainerColor,
            selectedDateContentColor = selectedDateContentColor,
            referenceDateContainerColor = referenceDateContainerColor,
            referenceDateContentColor = referenceDateContentColor,
        )
}


private val uiInspectionSource = UiSourceFile(
    "com.maksimowiczm.foodyou.app.ui.home.calendar",
    "app/src/commonMain/kotlin/com/maksimowiczm/foodyou/app/ui/home/calendar/CalendarCard.kt",
)
