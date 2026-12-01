package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals

class InsertCopiedTest {
    @org.junit.Test
    fun insertsNumbersAndFormulas() {
        val session = CalculatorSession()
        session.insertCopied("3*(2+1)")
        assertEquals("3*(2+1)", session.calc.expression)
        assertEquals("9", session.preview?.toPlainString())
        session.onKey(CalcKey.Operator('-'))
        session.insertCopied("2+1")
        assertEquals("3*(2+1)-(2+1)", session.calc.expression)
        session.onKey(CalcKey.Clear)
        session.insertCopied("1234.5")
        session.onKey(CalcKey.Operator('*'))
        session.onKey(CalcKey.Digit('2'))
        session.onKey(CalcKey.Equals)
        assertEquals("2469", session.calc.ans?.stripTrailingZeros()?.toPlainString())
    }
}
