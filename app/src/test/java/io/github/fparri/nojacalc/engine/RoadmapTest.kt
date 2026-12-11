package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class RoadmapTest {
    @Test fun windowPolicy() {
        val portrait = LayoutPolicy(390, 750)
        assertFalse(portrait.sideBySide); assertFalse(portrait.historyPane); assertEquals(48, portrait.toolRowHeight)
        val landscape = LayoutPolicy(750, 360)
        assertTrue(landscape.sideBySide); assertFalse(landscape.historyPane); assertEquals(40, landscape.toolRowHeight)
        assertFalse(LayoutPolicy(500, 300).sideBySide)
        assertFalse(LayoutPolicy(900, 600).historyPane) // 504 dp residui: precedenza alla tastiera
        assertFalse(LayoutPolicy(980, 600).historyPane) // margini inclusi
        assertTrue(LayoutPolicy(1000, 600).historyPane)
        assertTrue(LayoutPolicy(1000, 600).calculatorWidth >= 600)
        assertEquals(600, LayoutPolicy(650, 950).contentWidth)
    }
    @Test fun tinyLimits() {
        fun limit(s: String) = FunctionLimits.limit(UserFunction(s, AngleUnit.RADIANS), BigDecimal.ZERO, LimitSide.BOTH)
        val constant = limit("1E-30") as LimitResult.Value
        assertEquals(0, constant.value.compareTo(BigDecimal("1E-30")))
        val jump = limit("1E-30*abs(X)/X") as LimitResult.Different
        assertEquals(-1, (jump.left as LimitResult.Value).value.signum())
        assertEquals(1, (jump.right as LimitResult.Value).value.signum())
    }
    @Test fun clipboardScientific() {
        assertEquals(listOf("2500"), ClipboardNumbers.extract("2,5 × 10³"))
        assertEquals(listOf("-0.0025"), ClipboardNumbers.extract("−2,5 × 10⁻³"))
        assertEquals(listOf("2500"), ClipboardNumbers.extract("2.5e+3", '.'))
        assertEquals(listOf("0.0025"), ClipboardNumbers.extract("2,5*10^-3"))
        assertEquals(emptyList<String>(), ClipboardNumbers.extract("1E99999"))
    }
    @Test fun parserBudgetAndEquationError() {
        assertEquals(EvalResult.Failure(CalcError.TOO_COMPLEX), evaluate((1..1000).joinToString("+") { "1" }))
        val sheet = EquationSheet(EquationMode.EQUATION, mapOf(EquationMode.EQUATION to listOf("2+)", "1")))
        val error = sheet.solve() as EquationOutcome.Error
        assertEquals(CalcError.SYNTAX, error.error); assertEquals(0, error.cell); assertEquals(2..2, error.range)
    }
}
