package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

/** Esercizi ordinari, distinti dai test numerici avversi di ReliabilityAuditTest. */
class SchoolUsabilityTest {
    private fun n(s: String) = BigDecimal(s)
    private fun number(s: String, angle: AngleUnit = AngleUnit.DEGREES) = (evaluate(s, angle) as EvalResult.Success).value
    private fun equal(expected: String, actual: BigDecimal) = assertEquals(0, n(expected).compareTo(actual))
    private fun close(expected: String, actual: BigDecimal) = assertTrue(actual.subtract(n(expected)).abs() <= n("1E-12"))
    private val format = SolutionFormatter(DisplayFormatter(',', '.'))
    @Test fun ordinaryNumbersAndNotation() {
        assertEquals("11/12", format.exact(number("2/3+1/4")))
        assertEquals("6√2", format.exact(number("√72")))
        equal("204", number("240-15%"))
        equal("12", number("gcd(48;36)"))
        assertEquals("1/2", format.exact(number("sin(30)")))
    }
    @Test fun ordinaryEquationsAndInequality() {
        fun roots(left: String, right: String) = (FreeEquation.solve(left, right, AngleUnit.DEGREES) as FreeSolution.Roots).roots
        equal("3", roots("2X+5", "11").single())
        val q = roots("X^2-5X+6", "0")
        assertEquals(2, q.size); equal("2", q[0]); equal("3", q[1])
        val set = Inequalities.solve(n("1"), n("0"), n("-4"), Relation.GREATER).intervals
        assertEquals(2, set.size); assertNull(set[0].low); assertNull(set[1].high)
        equal("-2", set[0].high!!.value); equal("2", set[1].low!!.value)
        assertFalse(set[0].high!!.closed); assertFalse(set[1].low!!.closed)
    }
    @Test fun ordinaryUnitsAndStatistics() {
        val km = Units.find(Quantity.LENGTH, "km")!!; val m = Units.find(Quantity.LENGTH, "m")!!
        equal("2500", (Units.convert(Quantity.LENGTH, n("2.5"), km, m) as Conversion.Value).value)
        val r = Statistics.calculate(listOf(Statistics.Observation(n("5"), 1), Statistics.Observation(n("6"), 2), Statistics.Observation(n("7"), 1)))
        equal("6", r.mean); equal("6", r.median); equal("6", r.modes.single()); equal("0.5", r.variance)
        assertEquals(4L, r.count); assertEquals(4L, r.frequencies.last().cumulative)
    }
    @Test fun analysisUsesOnePointAndInterval() {
        val sheet = FunctionSheet(mapOf(FunctionCell.EXPRESSION to "X^2+2X", FunctionCell.POINT to "1", FunctionCell.FROM to "0", FunctionCell.TO to "3"), FunctionTab.ANALYSIS)
        val r = sheet.analyze().getOrThrow()
        equal("3", (r.value as AnalysisItem.Value).value)
        equal("4", (r.derivative as AnalysisItem.Value).value)
        close("18", (r.integral as AnalysisItem.Value).value)
        close("3", (r.limit as LimitResult.Value).value)
    }
    @Test fun explicitLimitChoices() {
        val sheet = FunctionSheet(mapOf(FunctionCell.EXPRESSION to "1/X", FunctionCell.POINT to "0", FunctionCell.FROM to "1", FunctionCell.TO to "2"), FunctionTab.ANALYSIS)
        sheet.limitSide = LimitSide.RIGHT
        assertEquals(1, (sheet.analyze().getOrThrow().limit as LimitResult.Infinite).sign)
        sheet.limitSide = LimitSide.LEFT
        assertEquals(-1, (sheet.analyze().getOrThrow().limit as LimitResult.Infinite).sign)
        sheet.limitSide = LimitSide.BOTH
        assertTrue(sheet.analyze().getOrThrow().limit is LimitResult.Different)
        assertEquals("0", sheet.cell(FunctionCell.POINT)); assertEquals("1", sheet.cell(FunctionCell.FROM))
    }
    @Test fun toolbarAndKeypadBudget() {
        // Esempio di 328 dp utili: 152 dp di chip, quattro icone da 48, gap 8.
        assertFalse(LayoutPolicy.toolbarFits(328, 152, 192, 8))
        assertTrue(LayoutPolicy.toolbarFits(352, 152, 192, 8))
        assertFalse(LayoutPolicy.toolbarFits(351, 152, 192, 8))
        assertEquals(371, LayoutPolicy.sheetKeyboardHeight(700, 380))
        assertEquals(380, LayoutPolicy.sheetKeyboardHeight(900, 380))
        assertEquals(0, LayoutPolicy.sheetKeyboardHeight(-1, 380))
        assertEquals(328, LayoutPolicy(360, 720).sheetWidth)
        assertEquals(426, LayoutPolicy(900, 600).sheetWidth)
        assertTrue(LayoutPolicy(900, 600).sheetSideBySide)
    }
}
