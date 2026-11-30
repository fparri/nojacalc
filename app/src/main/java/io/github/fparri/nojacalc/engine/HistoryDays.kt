package io.github.fparri.nojacalc.engine

import java.util.TimeZone

/** Giorni di calendario tra un calcolo della cronologia e oggi: 0 = oggi, 1 = ieri… null se l'ora non è nota. */
object HistoryDays {
    fun ago(time: Long, now: Long, zone: TimeZone = TimeZone.getDefault()): Int? {
        if (time <= 0) return null
        return ((dayNumber(now, zone) - dayNumber(time, zone)).coerceAtLeast(0)).toInt()
    }

    /** Numero del giorno di calendario (nel fuso [zone]), che tiene conto dell'ora legale. */
    private fun dayNumber(time: Long, zone: TimeZone): Long = Math.floorDiv(time + zone.getOffset(time), DAY)

    private const val DAY = 24L * 60 * 60 * 1000
}
