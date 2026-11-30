package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

/** Numeri periodici e fattori primi. */
class SchoolNumbersTest {
    private fun n(text: String) = (evaluate(text) as EvalResult.Success).value
    private val o = ExpressionText.PERIOD
    private val bar = DisplayFormatter.OVERLINE

    @Test
    fun periodicResults() {
        assertEquals("0.${o}3", ResultFormatter.periodic(n("1/3")))
        assertEquals("0.1${o}6", ResultFormatter.periodic(n("1/6")))
        assertEquals("0.${o}142857", ResultFormatter.periodic(n("1/7")))
        assertEquals("-2.${o}3", ResultFormatter.periodic(n("-7/3")))
        assertEquals("0.08${o}3", ResultFormatter.periodic(n("1/12")))
        assertNull(ResultFormatter.periodic(n("1/4"))) // decimale limitato
        assertNull(ResultFormatter.periodic(n("1/17"))) // periodo di 16 cifre: troppo lungo
        assertNull(ResultFormatter.periodic(n("√2")))
        assertNull(ResultFormatter.periodic(n("5")))
    }

    @Test
    fun periodicInputIsExact() {
        assertEquals(0, n("0.${o}3").compareTo(n("1/3")))
        assertEquals(0, n("0.1${o}6").compareTo(n("1/6")))
        assertEquals(0, n("2.${o}9").compareTo(BigDecimal(3)))
        assertEquals(0, n("1.2${o}").compareTo(BigDecimal("1.2"))) // periodo vuoto: niente
        assertEquals("1", ResultFormatter.toInternal(n("3*0.${o}3")))
    }

    @Test
    fun periodKey() {
        fun type(vararg keys: CalcKey): String {
            var state = CalculatorState()
            for (k in keys) state = CalculatorEditor.onKey(state, k, AngleUnit.DEGREES).state
            return state.expression
        }
        val d = { c: Char -> CalcKey.Digit(c) }
        assertEquals("0.1${o}6", type(d('0'), CalcKey.Decimal, d('1'), CalcKey.Period, d('6')))
        assertEquals("2.${o}3", type(d('2'), CalcKey.Period, d('3')))
        assertEquals("0.${o}3", type(CalcKey.Period, d('3')))
        // Una volta sola, e niente virgola né ×10ⁿ dentro il periodo.
        assertEquals("0.${o}33", type(CalcKey.Period, d('3'), CalcKey.Period, CalcKey.Decimal, CalcKey.Exponent, d('3')))
        assertEquals("0.${o}3+1", type(CalcKey.Period, d('3'), CalcKey.Operator('+'), d('1')))
    }

    @Test
    fun periodicDisplay() {
        val it = DisplayFormatter(',', '.')
        assertEquals("0,16$bar", it.format("0.1${o}6"))
        assertEquals("1.234,5$bar", it.format("1234.${o}5"))
    }

    @Test
    fun primeFactors() {
        fun f(x: String) = PrimeFactors.of(n(x))?.let { PrimeFactors.text(it) }
        assertEquals("2³ × 3² × 5", f("360"))
        assertEquals("7", f("7"))
        assertEquals("2¹⁰", f("1024"))
        assertEquals("999983 × 1000003", f("999983*1000003"))
        assertNull(f("1"))
        assertNull(f("2.5"))
        assertNull(f("-12"))
        assertNull(f("1E16"))
    }
}
