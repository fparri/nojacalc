package io.github.fparri.nojacalc.engine

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class RationalEvaluationTest {
    private fun result(text: String) = evaluateDetailed(text) as EvalResult.Success
    private fun equal(text: String, expected: String) {
        assertEquals(text, 0, expected.toBigDecimal().compareTo(result(text).value))
    }
    private fun fraction(text: String, expected: String) {
        assertEquals(text, expected, RationalMath.encode(result(text).exact))
    }

    @Test fun cancellations() {
        equal("1/3*3-1", "0")
        equal("1/3+1/3+1/3-1", "0")
        equal("1E-40", "1E-40")
        equal("(1E40+1)-1E40", "1")
        assertEquals(CalcError.DIVISION_BY_ZERO, (evaluateDetailed("1/(1/3*3-1)") as EvalResult.Failure).error)
    }

    @Test fun schoolArithmetic() {
        fraction("2/3+1/6", "5/6")
        fraction("{2~3}+{1~6}", "5/6")
        fraction("0._3", "1/3")
        fraction("0.1_6", "1/6")
        fraction("0._9", "1/1")
        fraction("200-15%", "170/1")
        fraction("(2/3)^-2", "9/4")
        fraction("√(4/9)", "2/3")
        fraction("abs(-4/3)", "4/3")
        fraction("(-1)^(1E40+1)", "-1/1")
        fraction("0.3333333333333333333*3", "9999999999999999999/10000000000000000000")
    }

    @Test fun preserveThroughSession() {
        val session = CalculatorSession()
        session.editExpression("1/17")
        session.onKey(CalcKey.Equals)
        val entry = session.history.first()
        assertEquals("1/17", RationalMath.encode(session.calc.ansExact))
        session.store('A')
        session.onKey(CalcKey.Clear)
        session.editExpression("A*17-1")
        session.onKey(CalcKey.Equals)
        assertEquals(BigDecimal.ZERO, session.calc.ans)
        session.useHistoryValue(entry)
        session.editExpression("@*17-1")
        session.onKey(CalcKey.Equals)
        assertEquals(BigDecimal.ZERO, session.calc.ans)
        val restored = RationalMath.restore(RationalMath.encode(entry.exact), entry.raw!!.toBigDecimal())
        assertEquals(entry.exact, restored)
        assertEquals("1/17", RationalMath.encode(session.variableExact['A']))
        assertNull(RationalMath.restore("1/17", BigDecimal.ONE))
        assertNull(RationalMath.decode("1/0"))
        assertNull(RationalMath.decode("9".repeat(3000)+"/1"))
    }

    @Test fun historyInsertionInsideExpressionAndLegacyData() {
        val session = CalculatorSession()
        session.editExpression("1/17")
        session.onKey(CalcKey.Equals)
        val entry = session.history.first()
        session.editExpression("17*")
        session.useHistoryValue(entry)
        session.onKey(CalcKey.Equals)
        assertEquals(BigDecimal.ONE, session.calc.ans)
        assertEquals("1/1", RationalMath.encode(session.calc.ansExact))
        val legacy = HistoryEntry("1/17", "0.0588235294117647")
        session.useHistoryValue(legacy)
        assertNull(session.calc.ansExact)
        session.setVariables(mapOf('A' to BigDecimal("0.5")), mapOf('A' to RationalMath.decode("1/2")!!))
        session.setVariables(mapOf('A' to BigDecimal("0.5")))
        assertNull(session.variableExact['A'])
        val hugeInteger = BigDecimal("1"+"0".repeat(90))
        val f = RationalMath.decimal(hugeInteger)!!
        assertEquals(f, RationalMath.restore(RationalMath.encode(f), hugeInteger))
    }

    @Test fun sourceOffsetsAndRemainder() {
        val oneSeventeenth = RationalMath.decode("1/17")!!
        val text = "@/(2-2)"
        val ans = RationalMath.value(oneSeventeenth)
        val expanded = ExpressionText.expandAns(text, ans, oneSeventeenth)
        val offsets = ExpressionText.expandedOffsets(text, ans, oneSeventeenth)
        assertEquals("{1~17}/(2-2)", expanded)
        val error = evaluateDetailed(text, ans = ans, ansExact = oneSeventeenth) as EvalResult.Failure
        val range = error.range!!
        assertEquals("(2-2)", expanded.substring(offsets[range.first], offsets[range.last+1]))
        assertEquals(IntegerDivision.Result.Failure(CalcError.REMAINDER), IntegerDivision.evaluate("(1+1E-25)R1"))
        assertEquals(IntegerDivision.Result.Success(java.math.BigInteger.ONE, java.math.BigInteger.ZERO),
            IntegerDivision.evaluate("(@*17)R1", ans = ans, ansExact = oneSeventeenth))
    }

    @Test fun exactDisplay() {
        val f = SolutionFormatter(DisplayFormatter())
        assertEquals(true, f.calculator(result("1/3"), true).second)
        assertEquals(true, f.calculator(result("1/3"), false).second)
        assertEquals(false, f.calculator(result("1/17"), false).second)
        assertEquals(false, f.calculator(result("π"), false).second)
        assertEquals(true, f.calculator(result("√8"), true).second)
        assertEquals(false, f.calculator(result("√8"), false).second)
        fraction("5!", "120/1")
        fraction("gcd(12;18)", "6/1")
        fraction("ncr(10;3)", "120/1")
        assertEquals(false, f.calculator(result("0.3333333333333333333*3"), false).second)
        assertEquals(true, f.calculator(result("1E-40"), false).second)
        assertEquals(false, SolutionFormatter(DisplayFormatter(), NumberFormat.Fix(2)).calculator(result("1/3"), false).second)
    }

    @Test fun localizedErrors() {
        assertEquals(EvalResult.Failure(CalcError.DIVISION_BY_ZERO, 5..9), evaluateDetailed("12+5/(3-3)"))
        assertEquals(EvalResult.Failure(CalcError.UNDEFINED, 2..6), evaluateDetailed("7+√(-9)"))
        assertEquals(EvalResult.Failure(CalcError.UNDEFINED, 2..7), evaluateDetailed("3*log(0)"))
        assertEquals(EvalResult.Failure(CalcError.DIVISION_BY_ZERO, 3..5), evaluateDetailed("{5~2-2}"))
    }

    @Test fun budgetsAndStaleResults() {
        var clock = 0L
        val budget = EvaluationBudget(100, 10) { clock++ * 10 }
        assertEquals(EvalResult.Failure(CalcError.TOO_COMPLEX), evaluateDetailed("1+1", budget = budget))
        assertEquals(EvalResult.Failure(CalcError.TOO_COMPLEX), evaluateDetailed("1+1", budget = EvaluationBudget(1)))
        assertNull(result("2^5000").exact)
        assertEquals(CalcError.OVERFLOW, (evaluateDetailed("1E2147483647") as EvalResult.Failure).error)
        assertEquals(CalcError.TOO_COMPLEX, (evaluateDetailed("ncr(2000;1000)", budget = EvaluationBudget(50)) as EvalResult.Failure).error)
        val session = CalculatorSession()
        session.deferredPreview = true
        session.editExpression("2+3")
        val old = session.previewRequest()
        session.editExpression("3+4")
        assertFalse(session.acceptPreview(old, old.compute()))
        val current = session.previewRequest()
        assertTrue(session.acceptPreview(current, current.compute()))
        assertEquals(BigDecimal("7"), session.preview)
    }
}
