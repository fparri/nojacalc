package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Divisione con resto, come alle elementari: `17 ÷R 5` dà "3 resto 2".
 * Nel formato interno l'operatore è [OPERATOR] e può comparire una volta sola, fuori dalle parentesi:
 * a sinistra il dividendo (intero ≥ 0), a destra il divisore (intero > 0), entrambi anche come espressioni.
 */
object IntegerDivision {
    const val OPERATOR = 'R'
    const val SYMBOL = "÷R"

    sealed interface Result {
        data class Success(val quotient: BigInteger, val remainder: BigInteger) : Result
        data class Failure(val error: CalcError) : Result
    }

    fun evaluate(
        expression: String,
        angleUnit: AngleUnit = AngleUnit.DEGREES,
        ans: BigDecimal? = null,
        variables: Map<Char, BigDecimal> = emptyMap(),
        ansExact: Fraction? = null,
        variableExact: Map<Char, Fraction> = emptyMap(),
    ): Result {
        val at = expression.indexOf(OPERATOR)
        if (at < 0 || expression.indexOf(OPERATOR, at + 1) >= 0 || depth(expression, at) != 0) return Result.Failure(CalcError.SYNTAX)
        fun side(text: String): Any = when {
            text.isEmpty() -> CalcError.SYNTAX
            else -> when (val r = evaluateDetailed(text, angleUnit, ans, variables, ansExact, variableExact)) {
                is EvalResult.Success -> when {
                    r.exact == null -> r.value
                    r.exact.denominator != BigInteger.ONE -> CalcError.REMAINDER
                    else -> BigDecimal(r.exact.numerator)
                }
                is EvalResult.Failure -> r.error
            }
        }
        val left = side(expression.substring(0, at))
        if (left is CalcError) return Result.Failure(left)
        val right = side(expression.substring(at + 1))
        if (right is CalcError) return Result.Failure(right)
        val dividend = integer(left as BigDecimal) ?: return Result.Failure(CalcError.REMAINDER)
        val divisor = integer(right as BigDecimal) ?: return Result.Failure(CalcError.REMAINDER)
        if (divisor.signum() == 0) return Result.Failure(CalcError.DIVISION_BY_ZERO)
        if (dividend.signum() < 0 || divisor.signum() < 0) return Result.Failure(CalcError.REMAINDER)
        val (q, r) = dividend.divideAndRemainder(divisor)
        return Result.Success(q, r)
    }

    /** Il valore come intero, tollerando l'errore di arrotondamento dell'ultima cifra (√16 = 4). */
    private fun integer(value: BigDecimal): BigInteger? {
        val rounded = value.setScale(20, RoundingMode.HALF_EVEN).stripTrailingZeros()
        return if (rounded.scale() <= 0) rounded.toBigIntegerExact() else null
    }

    /** Profondità di parentesi, frazioni e argomenti in [index]. */
    private fun depth(s: String, index: Int): Int {
        var d = 0
        for (i in 0 until index) when (s[i]) {
            '(', ExpressionText.FRACTION_OPEN -> d++
            ')', ExpressionText.FRACTION_CLOSE -> d--
        }
        return d
    }
}
