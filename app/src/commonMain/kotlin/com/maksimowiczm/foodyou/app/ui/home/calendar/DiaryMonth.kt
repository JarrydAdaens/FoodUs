package com.maksimowiczm.foodyou.app.ui.home.calendar

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** Include adjacent months in the query so a split week has the same status on both pages. */
internal class DiaryMonth(val first: LocalDate) {
    private val last = first.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    val start = mondayOf(first)
    val end = mondayOf(last).plus(6, DateTimeUnit.DAY)
    val weeks = List(weeksBetween(start, mondayOf(last)) + 1) { row ->
        List(7) { column -> start.plus(row * 7 + column, DateTimeUnit.DAY) }
    }

    fun containsDay(day: LocalDate) = day in first..last
}

internal fun List<LocalDate>.fullyLogged(logged: Set<LocalDate>) =
    size == 7 && all { it in logged }
