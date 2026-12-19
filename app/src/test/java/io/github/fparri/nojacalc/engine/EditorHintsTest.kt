package io.github.fparri.nojacalc.engine

import org.junit.Assert.*
import org.junit.Test

class EditorHintsTest {
    @Test fun matching() {
        assertEquals(2 to 10, EditorHints.parentheses("2*(3+(5-1))", 11))
        assertEquals(5 to 9, EditorHints.parentheses("2*(3+(5-1))", 10))
        assertEquals(3 to 5, EditorHints.parentheses("sin(1)", 4))
        assertNull(EditorHints.parentheses("(1+2", 1))
    }
    @Test fun fractionBoundaries() {
        assertNull(EditorHints.parentheses("{(1~2)}", 2))
        assertEquals(0 to 7, EditorHints.parentheses("({1~2}+)", 1))
        assertEquals(1 to 3, EditorHints.parentheses("{(1)~2}", 4))
    }
    @Test fun errorsOnlyWhereKnown() {
        assertEquals(EvalResult.Failure(CalcError.SYNTAX, 5..5), evaluate("5+(3*)"))
        assertEquals(EvalResult.Failure(CalcError.SYNTAX, 0..2), evaluate("1.."))
        assertEquals(EvalResult.Failure(CalcError.SYNTAX), evaluate("2+"))
        assertEquals(EvalResult.Failure(CalcError.DIVISION_BY_ZERO, 2..2), evaluate("2/0"))
        assertEquals(EvalResult.Failure(CalcError.TOO_COMPLEX), evaluate("√".repeat(500) + "1"))
    }
    @Test fun errorState() {
        val state = CalculatorEditor.onKey(CalculatorState(expression = "5+(3*)"), CalcKey.Equals, AngleUnit.DEGREES).state
        assertEquals(5..5, state.errorRange)
        assertNull(CalculatorEditor.onKey(state, CalcKey.Clear, AngleUnit.DEGREES).state.errorRange)
    }
}
