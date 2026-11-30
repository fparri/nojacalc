package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

class SurdsTest {
    private fun n(text: String) = (evaluate(text) as EvalResult.Success).value
    private val text = SurdText()

    private fun roots(a: String, b: String, c: String): List<String>? =
        Surds.quadraticRoots(n(a), n(b), n(c))?.toList()?.map(text::text)

    @Test
    fun schoolQuadratics() {
        assertEquals(listOf("(1 + √5)/2", "(1 − √5)/2"), roots("1", "-1", "-1"))
        assertEquals(listOf("√2", "−√2"), roots("1", "0", "-2"))
        assertEquals(listOf("√2/2", "−√2/2"), roots("2", "0", "-1"))
        assertEquals(listOf("2 + √3", "2 − √3"), roots("1", "-4", "1"))
        assertEquals(listOf("(−1 + √5)/2", "(−1 − √5)/2"), roots("1", "1", "-1"))
        assertEquals(listOf("1 + 2√2", "1 − 2√2"), roots("1", "-2", "-7")) // Δ = 32 = 16·2
        assertEquals(listOf("(−1 + i√3)/2", "(−1 − i√3)/2"), roots("1", "1", "1"))
        // Coefficienti frazionari: x² − x/2 − 1/4 = 0 → 4x² − 2x − 1 = 0.
        assertEquals(listOf("(1 + √5)/4", "(1 − √5)/4"), roots("1", "-1/2", "-1/4"))
        // a negativo: −x² + 2 = 0.
        assertEquals(listOf("√2", "−√2"), roots("-1", "0", "2"))
    }

    @Test
    fun rationalOrUnknownGiveNothing() {
        assertNull(roots("1", "-3", "2")) // Δ = 1: radici intere
        assertNull(roots("1", "2", "1")) // Δ = 0
        assertNull(roots("1", "0", "-√2")) // coefficiente irrazionale
        assertNull(roots("0", "1", "1"))
    }

    @Test
    fun valuesMatch() {
        val (plus, minus) = Surds.quadraticRoots(n("1"), n("-1"), n("-1"))!!
        assertTrue(plus.value.subtract(n("(1+√5)/2")).abs() < BigDecimal("1E-30"))
        assertTrue(minus.value < BigDecimal.ZERO)
    }

    @Test
    fun squareFreePart() {
        assertEquals(BigInteger.valueOf(2) to BigInteger.valueOf(5), Surds.squareFree(BigInteger.valueOf(20)))
        assertEquals(BigInteger.valueOf(6) to BigInteger.ONE, Surds.squareFree(BigInteger.valueOf(36)))
        assertEquals(BigInteger.ONE to BigInteger.valueOf(30), Surds.squareFree(BigInteger.valueOf(30)))
        val big = BigInteger.valueOf(1_000_003).pow(2).multiply(BigInteger.valueOf(7))
        assertEquals(BigInteger.valueOf(1_000_003) to BigInteger.valueOf(7), Surds.squareFree(big))
    }

    @Test
    fun factors() {
        val (p, m) = Surds.integerRoots(BigInteger.ONE, BigInteger.ZERO, BigInteger.valueOf(-2))!!
        assertEquals("(x − √2)", text.factor(p))
        assertEquals("(x + √2)", text.factor(m))
        val (p2, _) = Surds.integerRoots(BigInteger.ONE, BigInteger.valueOf(-2), BigInteger.valueOf(-1))!!
        assertEquals("(x − 1 − √2)", text.factor(p2))
        val (p3, _) = Surds.integerRoots(BigInteger.ONE, BigInteger.valueOf(-1), BigInteger.valueOf(-1))!!
        assertEquals("(x − (1 + √5)/2)", text.factor(p3))
        assertEquals("(1 ± √5)/2", text.plusMinus(p3))
    }
}
