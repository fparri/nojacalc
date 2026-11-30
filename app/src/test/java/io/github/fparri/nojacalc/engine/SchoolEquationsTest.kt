package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.math.BigInteger

/** Equazioni scritte per intero, retta per due punti, determinanti di Cramer. */
class SchoolEquationsTest {
    private fun n(text: String) = (evaluate(text) as EvalResult.Success).value
    private fun show(x: BigDecimal) = ResultFormatter.toInternal(x)

    private fun roots(left: String, right: String): List<String> {
        val s = FreeEquation.solve(left, right, AngleUnit.DEGREES) as FreeSolution.Roots
        return s.roots.map(::show)
    }

    @Test
    fun linearAndQuadratic() {
        assertEquals(listOf("2"), roots("3*(X-2)", "X/2-1")) // 3x − 6 = x/2 − 1 → 5x/2 = 5
        assertEquals(listOf("-3", "2"), roots("X^2+X", "6"))
        assertEquals(listOf("1"), roots("X^2-2*X+1", "")) // soluzione doppia
        assertEquals(emptyList<String>(), roots("X^2", "-1"))
    }

    @Test
    fun fractionalAndIrrational() {
        // x/(x−1) = 1/(x−1): x = 1 non è accettabile, quindi impossibile.
        assertEquals(emptyList<String>(), roots("X/(X-1)", "1/(X-1)"))
        assertEquals(listOf("6"), roots("√(X+3)", "X-3"))
        assertEquals(listOf("3"), roots("2^X", "8"))
        assertEquals(listOf("100"), roots("log(X)", "2"))
    }

    @Test
    fun farAndManySolutions() {
        assertEquals(listOf("5000"), roots("X", "5000"))
        assertEquals(listOf("-250000"), roots("X+250000", ""))
        val trig = FreeEquation.solve("sin(X)", "1/2", AngleUnit.DEGREES) as FreeSolution.Roots
        assertTrue(trig.truncated)
        assertTrue(show(trig.roots.first { it.signum() > 0 }) == "30")
    }

    @Test
    fun identitiesAndConstants() {
        assertEquals(FreeSolution.Identity, FreeEquation.solve("2*(X+1)", "2*X+2", AngleUnit.DEGREES))
        assertEquals(FreeSolution.Identity, FreeEquation.solve("3", "3", AngleUnit.DEGREES))
        assertEquals(emptyList<String>(), roots("2", "3"))
    }

    @Test
    fun sheetReportsTheWrongSide() {
        val sheet = EquationSheet(EquationMode.EQUATION, mapOf(EquationMode.EQUATION to listOf("X+", "2")))
        val outcome = sheet.solve()
        assertTrue(outcome is EquationOutcome.Free || outcome is EquationOutcome.Error)
        val broken = EquationSheet(EquationMode.EQUATION, mapOf(EquationMode.EQUATION to listOf("2", "X)(")))
        assertEquals(1, (broken.solve() as EquationOutcome.Error).cell)
    }

    @Test
    fun lineThroughTwoPoints() {
        val line = LineThroughPoints.of(n("1"), n("3"), n("3"), n("7")) as LineThroughPoints.Sloped
        assertEquals("2", show(line.m))
        assertEquals("1", show(line.q))
        assertEquals(listOf(2, -1, 1).map { BigInteger.valueOf(it.toLong()) }, LineThroughPoints.implicit(n("1"), n("3"), n("3"), n("7")))
        val vertical = LineThroughPoints.of(n("2"), n("1"), n("2"), n("5")) as LineThroughPoints.Vertical
        assertEquals("2", show(vertical.x))
        assertEquals(listOf(1, 0, -2).map { BigInteger.valueOf(it.toLong()) }, LineThroughPoints.implicit(n("2"), n("1"), n("2"), n("5")))
        assertNull(LineThroughPoints.of(n("1"), n("1"), n("1"), n("1")))
        // Coordinate frazionarie: forma implicita con interi.
        assertEquals(listOf(1, 2, -1).map { BigInteger.valueOf(it.toLong()) }, LineThroughPoints.implicit(n("0"), n("1/2"), n("1"), n("0")))
        assertEquals("5", show(LineThroughPoints.distance(n("0"), n("0"), n("3"), n("4"))))
        val (mx, my) = LineThroughPoints.midpoint(n("1"), n("2"), n("4"), n("-2"))
        assertEquals("2.5", show(mx))
        assertEquals("0", show(my))
    }

    @Test
    fun cramerDeterminants() {
        // 2x + y = 5, x − y = 1: D = −3, Dx = −6, Dy = −3.
        val d = Cramer.determinants(listOf(listOf("2", "1", "5"), listOf("1", "-1", "1")).map { r -> r.map(::n) })
        assertEquals(listOf("-3", "-6", "-3"), d.map(::show))
        val three = Cramer.determinants(
            listOf(listOf("1", "1", "1", "6"), listOf("0", "2", "5", "-4"), listOf("2", "5", "-1", "27")).map { r -> r.map(::n) },
        )
        assertEquals(listOf("-21", "-105", "-63", "42"), three.map(::show))
        val singular = Cramer.determinants(listOf(listOf("1/3", "1", "1"), listOf("1", "3", "3")).map { r -> r.map(::n) })
        assertEquals("0", show(singular[0]))
    }
}
