package com.maksimowiczm.foodyou.app.ui.home.calendar

import kotlin.test.*
import kotlinx.datetime.LocalDate

class DiaryMonthTest {
    @Test
    fun oneMissingDayBreaksAWeekEvenWithOtherEntriesNearby() {
        val january = DiaryMonth(LocalDate(1970, 1, 1))
        val week = january.weeks[2]
        assertEquals(LocalDate(1970, 1, 12), week.first())
        assertEquals(LocalDate(1970, 1, 18), week.last())
        val logged = (week + LocalDate(1970, 1, 19)).toSet()
        assertTrue(week.fullyLogged(logged))
        week.forEach { assertFalse(week.fullyLogged(logged - it)) }
        assertFalse(week.fullyLogged(emptySet()))
    }

    @Test
    fun splitWeekIncludesBothYearsButOnlyDisplaysCurrentMonthDates() {
        val december = DiaryMonth(LocalDate(2026, 12, 1))
        val january = DiaryMonth(LocalDate(2027, 1, 1))
        val week = january.weeks.first()
        assertEquals(december.weeks.last(), week)
        assertEquals(LocalDate(2026, 12, 28), january.start)
        assertEquals(LocalDate(2027, 1, 3), december.end)
        assertFalse(week.fullyLogged(week.filter(january::containsDay).toSet()))
        assertTrue(week.fullyLogged(week.toSet()))
        assertEquals(3, week.count(january::containsDay))
    }

    @Test
    fun includesLeapDayAndSixthRowWhenNeeded() {
        val february = DiaryMonth(LocalDate(2024, 2, 1))
        assertEquals(29, february.weeks.flatten().count(february::containsDay))
        val august = DiaryMonth(LocalDate(2026, 8, 1))
        assertEquals(6, august.weeks.size)
        assertEquals(LocalDate(2026, 8, 31), august.weeks.last().first())
        assertEquals(LocalDate(2026, 9, 6), august.end)
    }
}
