package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class HistoryDaysTest {
    @org.junit.Test
    fun calendarDays() {
        val zone = java.util.TimeZone.getTimeZone("Europe/Rome")
        val now = java.util.Calendar.getInstance(zone).apply { set(2026, 10, 30, 8, 0, 0) }.timeInMillis
        fun at(day: Int, hour: Int) = java.util.Calendar.getInstance(zone).apply { set(2026, 10, day, hour, 0, 0) }.timeInMillis
        assertEquals(0, HistoryDays.ago(at(30, 0), now, zone))
        assertEquals(1, HistoryDays.ago(at(29, 23), now, zone))
        assertEquals(3, HistoryDays.ago(at(27, 9), now, zone))
        // Passaggio all'ora solare (25 ottobre): i giorni restano giusti.
        assertEquals(36, HistoryDays.ago(java.util.Calendar.getInstance(zone).apply { set(2026, 9, 25, 23, 30, 0) }.timeInMillis, now, zone))
        assertNull(HistoryDays.ago(0, now, zone))
    }
}
