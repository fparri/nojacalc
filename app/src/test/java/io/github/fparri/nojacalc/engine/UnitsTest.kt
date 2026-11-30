package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class UnitsTest {
    private fun convert(q: Quantity, value: String, from: String, to: String): String =
        when (val c = Units.convert(q, BigDecimal(value), Units.find(q, from)!!, Units.find(q, to)!!)) {
            is Conversion.Value -> ResultFormatter.toInternal(c.value)
            Conversion.BelowAbsoluteZero -> "below"
        }

    @Test
    fun schoolUnits() {
        assertEquals("2500", convert(Quantity.LENGTH, "2.5", "km", "m"))
        assertEquals("1", convert(Quantity.VOLUME, "1", "dm3", "l"))
        assertEquals("1", convert(Quantity.VOLUME, "1", "cm3", "ml"))
        assertEquals("1000", convert(Quantity.VOLUME, "1", "m3", "l"))
        assertEquals("3", convert(Quantity.AREA, "3", "ha", "hm2"))
        assertEquals("150", convert(Quantity.AREA, "1.5", "ha", "a"))
        assertEquals("1E18", convert(Quantity.VOLUME, "1", "km3", "mm3"))
        assertEquals("0.25", convert(Quantity.MASS, "25", "kg", "q"))
        assertEquals("1.5", convert(Quantity.MASS, "1500", "kg", "t"))
        assertEquals("36", convert(Quantity.SPEED, "10", "ms", "kmh"))
        assertEquals("2", convert(Quantity.TIME, "2", "wk", "wk"))
        assertEquals("14", convert(Quantity.TIME, "2", "wk", "d"))
        assertEquals("1000", convert(Quantity.PREFIX, "1", "mega", "kilo"))
        assertEquals("1", convert(Quantity.DENSITY, "1", "gcm3", "kgl"))
        assertEquals("101325", convert(Quantity.PRESSURE, "1", "atm", "pa"))
        assertEquals("3600000", convert(Quantity.ENERGY, "1", "kwh", "j"))
        assertEquals("30.48", convert(Quantity.LENGTH, "1", "ft", "cm"))
        assertEquals("0.45359237", convert(Quantity.MASS, "1", "lb", "kg"))
        assertEquals("180", convert(Quantity.ANGLE, "3.141592653589793238462643383279503", "rad", "deg"))
    }

    @Test
    fun temperatures() {
        assertEquals("273.15", convert(Quantity.TEMPERATURE, "0", "c", "k"))
        assertEquals("212", convert(Quantity.TEMPERATURE, "100", "c", "f"))
        assertEquals("-40", convert(Quantity.TEMPERATURE, "-40", "f", "c"))
        assertEquals("0", convert(Quantity.TEMPERATURE, "-273.15", "c", "k"))
        assertEquals("below", convert(Quantity.TEMPERATURE, "-300", "c", "k"))
        assertEquals("below", convert(Quantity.TEMPERATURE, "-1", "k", "c"))
        assertEquals("below", convert(Quantity.TEMPERATURE, "-500", "f", "f"))
    }

    @Test
    fun clockForm() {
        assertEquals(Triple(BigInteger.ONE, 2, BigDecimal(5)), Units.hoursMinutesSeconds(BigDecimal(3725)))
        assertEquals(Triple(BigInteger.ZERO, 6, BigDecimal.ZERO), Units.hoursMinutesSeconds(BigDecimal(360)))
        assertEquals(Triple(BigInteger.valueOf(12), 30, BigDecimal(15)), Units.degreesMinutesSeconds(BigDecimal(45015)))
        assertEquals(Triple(BigInteger.ZERO, 0, BigDecimal("1.5")), Units.hoursMinutesSeconds(BigDecimal("1.5")))
    }

    @Test
    fun everyQuantityHasDistinctIds() {
        for (q in Quantity.entries) {
            val ids = Units.of(q).map { it.id }
            assertEquals(ids.size, ids.toSet().size)
            assertTrue(Units.default(q) in Units.of(q))
        }
    }
}
