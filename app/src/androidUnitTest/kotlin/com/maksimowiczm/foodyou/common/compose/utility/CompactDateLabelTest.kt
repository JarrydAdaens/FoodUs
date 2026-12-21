package com.maksimowiczm.foodyou.common.compose.utility

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class CompactDateLabelTest {
    @Test
    fun headerUsesSelectedWeekdayUnpaddedDayShortMonthAndFullYear() {
        assertEquals("Wed 16 Dec 2026", LocalDate(2026, 12, 16).compactDateLabel(Locale.UK))
        assertEquals("Mon 4 Jan 2027", LocalDate(2027, 1, 4).compactDateLabel(Locale.UK))
    }
}
