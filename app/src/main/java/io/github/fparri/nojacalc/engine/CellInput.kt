package io.github.fparri.nojacalc.engine

/**
 * Scrittura nelle caselle (equazioni, funzioni, convertitore), come in un foglio di calcolo:
 * appena selezionata, la casella è "nuova" e il primo tasto che inizia un valore (cifra, virgola, −, funzione,
 * costante, parentesi…) ne prende il posto. Un tasto che continua il valore (+, ×, ÷, potenze, %, !) lo
 * prolunga, e ⌫ cancella l'ultimo carattere: così si può correggere senza riscrivere tutto.
 */
object CellInput {
    fun startsNewValue(key: CalcKey): Boolean = when (key) {
        is CalcKey.Digit, CalcKey.Decimal, is CalcKey.Function, is CalcKey.Constant, is CalcKey.Variable,
        CalcKey.SquareRoot, CalcKey.Fraction, CalcKey.Parentheses, CalcKey.OpenParen -> true
        is CalcKey.Operator -> key.symbol == '-'
        else -> false
    }

    /** Il contenuto della casella dopo [key]; [fresh] = la casella è appena stata selezionata. */
    fun apply(current: String, key: CalcKey, fresh: Boolean, angleUnit: AngleUnit = AngleUnit.DEGREES): String {
        val start = if (fresh && startsNewValue(key)) "" else current
        return CalculatorEditor.onKey(CalculatorState(start), key, angleUnit).state.expression
    }
}
