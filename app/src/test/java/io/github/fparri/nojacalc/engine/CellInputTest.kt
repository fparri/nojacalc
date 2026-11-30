package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CellInputTest {
    private fun EquationSheet.type(text: String) = text.forEach { c ->
        onKey(
            when (c) {
                in "0123456789" -> CalcKey.Digit(c)
                '.' -> CalcKey.Decimal
                '<' -> CalcKey.Backspace
                else -> CalcKey.Operator(c)
            },
        )
    }

    @Test
    fun firstValueReplacesTheSelectedCell() {
        val sheet = EquationSheet(EquationMode.QUADRATIC)
        sheet.type("12")
        assertEquals("12", sheet.expressions()[0])
        assertFalse(sheet.fresh)
        // Selezionata di nuovo: il primo numero prende il posto del vecchio.
        sheet.select(0)
        assertTrue(sheet.fresh)
        sheet.type("5")
        assertEquals("5", sheet.expressions()[0])
        // Un operatore invece continua il valore: 5 → 5*2.
        sheet.select(0)
        sheet.type("*2")
        assertEquals("5*2", sheet.expressions()[0])
        // Il meno inizia un numero negativo.
        sheet.next()
        sheet.type("3")
        sheet.previous()
        sheet.type("-1")
        assertEquals("-1", sheet.expressions()[0])
        // ⌫ corregge senza cancellare tutto.
        sheet.next()
        sheet.type("<")
        assertEquals("", sheet.expressions()[1])
        sheet.onKey(CalcKey.Equals)
        assertTrue(sheet.fresh)
    }

    @Test
    fun functionCells() {
        val sheet = FunctionSheet()
        sheet.select(FunctionCell.EXPRESSION)
        sheet.onKey(CalcKey.Digit('7'))
        assertEquals("7", sheet.expression)
        sheet.onKey(CalcKey.Operator('+'))
        sheet.onKey(CalcKey.Variable('X'))
        assertEquals("7+X", sheet.expression)
        sheet.next()
        sheet.previous()
        sheet.onKey(CalcKey.Function("sin"))
        assertTrue(sheet.expression.startsWith("sin"))
    }

    @Test
    fun keysThatContinue() {
        assertEquals("2^", CellInput.apply("2", CalcKey.Operator('^'), fresh = true))
        assertEquals("9", CellInput.apply("2", CalcKey.Digit('9'), fresh = true))
        assertEquals("29", CellInput.apply("2", CalcKey.Digit('9'), fresh = false))
    }
}
