package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class FactoringTest {
    private fun text(vararg coefficients: String): String {
        val values = coefficients.map { evaluateValue(it) }
        val outcome = Factoring.factor(values) as FactoringOutcome.Factored
        return FactorText.factorization(outcome.factorization) { k ->
            when {
                k.denominator.toString() == "1" && k.numerator.toString() == "1" -> ""
                k.denominator.toString() == "1" && k.numerator.toString() == "-1" -> "−"
                k.denominator.toString() == "1" -> k.numerator.toString().replace('-', '−')
                else -> "${k.numerator}/${k.denominator}".replace('-', '−')
            }
        }
    }

    private fun evaluateValue(expression: String): BigDecimal =
        (evaluate(expression, AngleUnit.DEGREES) as EvalResult.Success).value

    @Test
    fun schoolExamples() {
        assertEquals("(x + 1)(x − 1)", text("0", "0", "1", "0", "-1"))
        assertEquals("2(x + 3)²(x − 1)".let(::reorder), text("0", "2", "10", "6", "-18").let(::reorder))
        assertEquals("x(x² + 1)", text("0", "1", "0", "1", "0"))
        assertEquals("x² + x + 1", text("0", "0", "1", "1", "1"))
        assertEquals("(x² + 1)²", text("1", "0", "2", "0", "1"))
        assertEquals("(x² − 2)(x² + 3)", text("1", "0", "1", "0", "-6"))
        assertEquals("(x − 1)⁴", text("1", "-4", "6", "-4", "1"))
        assertEquals("(2x − 1)(3x + 2)".let(::reorder), text("0", "0", "6", "1", "-2").let(::reorder))
        assertEquals("x⁴ + 1", text("1", "0", "0", "0", "1"))
        assertEquals("(x² − x + 1)(x² + x + 1)", text("1", "0", "1", "0", "1"))
    }

    @Test
    fun constantsAndFractions() {
        assertEquals("1/2(x − 1)", text("0", "0", "0", "1/2", "-1/2"))
        assertEquals("−(x − 2)(x + 2)".let(::reorder), text("0", "0", "-1", "0", "4").let(::reorder))
        assertEquals("1/6(2x − 1)(3x + 1)".let(::reorder), text("0", "0", "1", "-1/6", "-1/6").let(::reorder))
        assertEquals("5", text("0", "0", "0", "0", "5"))
        assertEquals("3x²", text("0", "0", "3", "0", "0"))
    }

    @Test
    fun irrationalCoefficientIsReported() {
        val outcome = Factoring.factor(listOf("0", "0", "1", "0", "√2").map(::evaluateValue))
        assertEquals(FactoringOutcome.NotRational(4), outcome)
    }

    @Test
    fun realNotes() {
        fun note(vararg c: String) = (Factoring.factor(c.map(::evaluateValue)) as FactoringOutcome.Factored).factorization.realNote
        assertEquals(Factorization.RealNote.NEGATIVE_DELTA, note("0", "0", "1", "1", "1"))
        assertEquals(Factorization.RealNote.IRRATIONAL, note("0", "0", "1", "0", "-2"))
        assertEquals(Factorization.RealNote.IRRATIONAL, note("0", "1", "0", "0", "-2"))
        assertEquals(Factorization.RealNote.NONE, note("0", "0", "1", "0", "-1"))
    }

    @Test
    fun largeCoefficientsStillWork() {
        // (x − 997)(x + 991)(x − 983)(x + 977): tanti divisori del termine noto, ricerca guidata dalle radici.
        assertEquals("(x + 991)(x + 977)(x − 983)(x − 997)", text("1", "-12", "-1948382", "11690508", "948892238557"))
        // Primo coefficiente e termine noto con 240 divisori ciascuno: candidati dalle radici numeriche.
        assertEquals("(720720x − 1)(x − 720720)", text("0", "0", "720720", "-519437318401", "720720"))
    }

    @Test
    fun everyResultMultipliesBack() {
        val random = java.util.Random(7)
        repeat(300) {
            val c = List(5) { (random.nextInt(21) - 10).toBigInteger() }
            if (c.all { it.signum() == 0 }) return@repeat
            val f = (Factoring.factor(c.map { BigDecimal(it) }) as FactoringOutcome.Factored).factorization
            var product = listOf(f.constant.numerator)
            f.factors.forEach { factor -> repeat(factor.power) { product = times(product, factor.coefficients) } }
            val expected = c.dropWhile { it.signum() == 0 }.map { it * f.constant.denominator }
            assertEquals(c.toString(), expected, product)
        }
    }

    private fun times(a: List<java.math.BigInteger>, b: List<java.math.BigInteger>): List<java.math.BigInteger> {
        val out = MutableList(a.size + b.size - 1) { java.math.BigInteger.ZERO }
        a.forEachIndexed { i, x -> b.forEachIndexed { j, y -> out[i + j] += x * y } }
        return out
    }

    /** I fattori in ordine alfabetico, per confrontare senza dipendere dall'ordine. */
    private fun reorder(s: String): String {
        val prefix = s.substringBefore('(')
        val factors = Regex("""\([^)]*\)[²³⁴]?""").findAll(s).map { it.value }.sorted()
        return prefix + factors.joinToString("")
    }
}
