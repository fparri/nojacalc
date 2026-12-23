package io.github.fparri.nojacalc.engine

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class EditorConsolidationTest {
    @Test fun radicalSurvivesCursorAndSquare() {
        val session = CalculatorSession()
        session.editExpression("√2")
        session.onKey(CalcKey.Equals)
        session.moveCursorTo(Int.MAX_VALUE)
        session.onKey(CalcKey.Square)
        session.onKey(CalcKey.Equals)
        assertEquals("2/1", RationalMath.encode(session.calc.ansExact))
    }
    @Test fun piSurvivesCursorAndHistory() {
        val session = CalculatorSession(angleUnit = AngleUnit.RADIANS)
        session.editExpression("π/6")
        session.onKey(CalcKey.Equals)
        session.moveCursorTo(Int.MAX_VALUE)
        assertTrue(session.calc.expression.contains('π'))
        session.editExpression("sin(${session.calc.expression})")
        session.onKey(CalcKey.Equals)
        assertEquals("1/2", RationalMath.encode(session.calc.ansExact))
    }
    @Test fun expansionAndOffsetsAgree() {
        val value = evaluateDetailed("-√2") as EvalResult.Success
        val text = "2+@^2"
        val expanded = ExpressionText.expandAns(text, value.value, rootOf = value.rootOf)
        val offsets = ExpressionText.expandedOffsets(text, value.value, null, value.rootOf)
        assertEquals(expanded.length, offsets.last())
        assertEquals("(-√(2))", expanded.substring(offsets[2], offsets[3]))
        assertEquals("4/1", RationalMath.encode((evaluateDetailed(expanded) as EvalResult.Success).exact))
    }
    @Test fun approximateExpansionDoesNotGuessPeriodic() {
        val value = BigDecimal("0.3333333333333333333333333333333334")
        assertEquals(value.toPlainString(), ExpressionText.expandAns("@", value))
    }
    @Test fun classroomPrecedence() {
        for ((text, expected) in listOf("-3^2" to "-9/1", "(-3)^2" to "9/1", "2/3+1/6" to "5/6", "√((-5)^2)" to "5/1", "2^-3" to "1/8")) {
            assertEquals(text, expected, RationalMath.encode((evaluateDetailed(text) as EvalResult.Success).exact))
        }
    }
}
