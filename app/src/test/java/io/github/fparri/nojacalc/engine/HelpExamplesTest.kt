package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

/** Gli esempi scritti nella guida (tools/help_content.py) devono dare davvero quei risultati. */
class HelpExamplesTest {
    private fun calc(text: String) = ResultFormatter.toInternal((evaluate(text) as EvalResult.Success).value)

    private fun roots(left: String, right: String): List<String> =
        (FreeEquation.solve(left, right, AngleUnit.DEGREES) as FreeSolution.Roots).roots.map(ResultFormatter::toInternal)

    private fun convert(q: Quantity, value: String, from: String, to: String): String =
        ResultFormatter.toInternal((Units.convert(q, BigDecimal(value), Units.find(q, from)!!, Units.find(q, to)!!) as Conversion.Value).value)

    @Test
    fun percentages() {
        assertEquals("28", calc("35-20%"))
        assertEquals("92", calc("80+15%"))
        assertEquals("75", calc("250*30%"))
        assertEquals("0.1", calc("10%"))
    }

    @Test
    fun proportionsAndProblems() {
        assertEquals(listOf("9"), roots("3/4", "X/12"))
        assertEquals(listOf("2"), roots("5/X", "15/6"))
        assertEquals(listOf("4"), roots("2X+3", "11"))
    }

    @Test
    fun throughThreePoints() {
        // Parabola per A(0; 3), B(1; 0), C(3; 0) con il sistema 3×3: y = x² − 4x + 3.
        val rows = listOf(listOf("0", "0", "1", "3"), listOf("1", "1", "1", "0"), listOf("9", "3", "1", "0")).map { r -> r.map(::BigDecimal) }
        val abc = (LinearSystem.solve(rows) as LinearSolution.Unique).values.map(ResultFormatter::toInternal)
        assertEquals(listOf("1", "-4", "3"), abc)
    }

    @Test
    fun conversions() {
        assertEquals("350", convert(Quantity.LENGTH, "3.5", "hm", "m"))
        assertEquals("2400", convert(Quantity.VOLUME, "2.4", "l", "cm3"))
        assertEquals("90", convert(Quantity.TIME, "1.5", "h", "min"))
    }
}
