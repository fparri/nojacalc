package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class CalculatorSessionTest {

    private fun CalculatorSession.type(text: String) = text.forEach { c ->
        onKey(
            when (c) {
                '.' -> CalcKey.Decimal
                '=' -> CalcKey.Equals
                in "+-*/^R" -> CalcKey.Operator(c)
                else -> CalcKey.Digit(c)
            },
        )
    }

    @Test
    fun historyAndLastExpression() {
        val session = CalculatorSession()
        session.type("2+3")
        assertEquals("5", session.preview?.toPlainString())
        session.type("=")
        assertEquals("2+3", session.lastExpression)
        assertEquals(listOf("2+3" to "5"), session.history.map { it.expression to it.result })
        assertNull(session.preview)

        session.type("*2=")
        assertEquals("5*2", session.lastExpression)
        assertEquals("5*2" to "10", session.history.first().let { it.expression to it.result })

        session.type("7")
        assertNull(session.lastExpression)
    }

    @Test
    fun angleUnitUpdatesPreview() {
        val session = CalculatorSession()
        session.onKey(CalcKey.Function("sin"))
        session.type("90")
        assertEquals("1", session.preview?.toPlainString())
        session.toggleAngleUnit()
        assertEquals(AngleUnit.RADIANS, session.angleUnit)
        assertEquals("0.893996663600558", session.preview?.let { ResultFormatter.toInternal(it) })
    }

    @Test
    fun reuseHistoryValue() {
        val session = CalculatorSession()
        session.type("6*7=")
        session.type("1+")
        session.useHistoryValue(session.history.first())
        assertEquals("1+42", session.calc.expression)
        session.clearHistory()
        assertEquals(emptyList<HistoryEntry>(), session.history)
    }

    @Test
    fun historyKeepsTimeAndEditsPastCalculations() {
        var now = 1_000L
        val session = CalculatorSession(clock = { now })
        session.type("2+3=")
        now = 2_000L
        session.type("*4=")
        assertEquals(listOf(2_000L, 1_000L), session.history.map { it.time })
        // Tocco sulla riga grigia o pressione lunga su =: l'ultimo calcolo torna modificabile.
        assertEquals(true, session.editLast())
        assertEquals("5*4", session.calc.expression)
        assertEquals(false, session.calc.justEvaluated)
        assertEquals("20", session.preview?.toPlainString())
        assertNull(session.lastExpression)
        assertEquals(false, session.editLast())
        // Una voce della cronologia: l'espressione torna in modifica.
        session.editExpression(session.history.last().expression)
        assertEquals("2+3", session.calc.expression)
        session.removeHistory(session.history.first())
        assertEquals(listOf("2+3"), session.history.map { it.expression })
    }

    @Test
    fun divisionWithRemainder() {
        val session = CalculatorSession()
        session.type("17R5=")
        assertEquals(BigDecimal(3), session.calc.ans)
        assertEquals(BigInteger.valueOf(2), session.calc.remainder)
        assertEquals("2", session.history.first().remainder)
        assertEquals("3", session.history.first().result)
        // Ans è il quoziente.
        session.type("+1=")
        assertEquals("4", session.calc.ans?.toPlainString())
        assertNull(session.calc.remainder)
        for ((text, q, r) in listOf(Triple("40R6", 6, 4), Triple("10R5", 2, 0), Triple("3R7", 0, 3))) {
            val result = IntegerDivision.evaluate(text) as IntegerDivision.Result.Success
            assertEquals(BigInteger.valueOf(q.toLong()) to BigInteger.valueOf(r.toLong()), result.quotient to result.remainder)
        }
        assertEquals(IntegerDivision.Result.Failure(CalcError.REMAINDER), IntegerDivision.evaluate("7.5R2"))
        assertEquals(IntegerDivision.Result.Failure(CalcError.REMAINDER), IntegerDivision.evaluate("-7R2"))
        assertEquals(IntegerDivision.Result.Failure(CalcError.REMAINDER), IntegerDivision.evaluate("7R-2"))
        assertEquals(IntegerDivision.Result.Failure(CalcError.DIVISION_BY_ZERO), IntegerDivision.evaluate("7R0"))
        assertEquals(IntegerDivision.Result.Failure(CalcError.SYNTAX), IntegerDivision.evaluate("7R2R1"))
        assertEquals(IntegerDivision.Result.Success(BigInteger.valueOf(4), BigInteger.ONE), IntegerDivision.evaluate("(2+7)R2"))
        val shown = DisplayFormatter(',', '.').format("17R5")
        assertEquals("17÷R5", shown)
    }

    @Test
    fun significantFigures() {
        fun sig(x: String, n: Int) = ResultFormatter.format(BigDecimal(x), NumberFormat.Sig(n))
        assertEquals("9.81", sig("9.8066", 3))
        assertEquals("0.00123", sig("0.0012345", 3))
        assertEquals("1230000", sig("1234567", 3))
        assertEquals("100", sig("100.4", 3))
        assertEquals(NumberFormat.Sig(5), NumberFormat.parse(NumberFormat.Sig(5).code))
    }
}
