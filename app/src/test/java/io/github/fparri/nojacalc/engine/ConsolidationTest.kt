package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class ConsolidationTest {
    private fun study(expression: String, from: String = "-10", to: String = "10") =
        FunctionStudy.study(UserFunction(expression, AngleUnit.RADIANS), BigDecimal(from), BigDecimal(to))

    @Test fun removableHole() {
        val s = study("(X-0.123)/(X-0.123)")
        assertEquals(2, s.domain.intervals.size)
        val a = s.domain.intervals[0].high!!
        assertEquals(0, a.value.compareTo(BigDecimal("0.123")))
        assertFalse(a.closed)
        assertFalse(s.domain.intervals[1].low!!.closed)
        assertTrue(s.vertical.isEmpty())
        assertEquals(Parity.NONE, s.parity)
        assertEquals(Reliability.APPROXIMATE, s.domainReliability)
    }

    @Test fun narrowDomain() {
        val s = study("√(X-0.123)*√(0.124-X)")
        val i = s.domain.intervals.single()
        assertEquals(0, i.low!!.value.compareTo(BigDecimal("0.123")))
        assertEquals(0, i.high!!.value.compareTo(BigDecimal("0.124")))
        assertTrue(i.low!!.closed && i.high!!.closed)
        assertEquals(listOf("0.123", "0.124"), s.zeros.map(ResultFormatter::toInternal))
    }

    @Test fun endpointHole() {
        val s = study("X/X", "0", "10")
        assertEquals(0, s.domain.intervals.single().low!!.value.signum())
        assertFalse(s.domain.intervals.single().low!!.closed)
    }

    @Test fun numericalDomainNotCertified() {
        assertEquals(Reliability.APPROXIMATE, study("sin(X)").domainReliability)
    }

    @Test fun scaledEquationIsNotIdentity() {
        val s = FreeEquation.solve("1E-26*X", "0", AngleUnit.RADIANS) as FreeSolution.Roots
        assertEquals(listOf(BigDecimal.ZERO), s.roots)
    }

    @Test fun exactPolynomialAndRestrictedIdentity() {
        assertEquals(FreeSolution.Identity, FreeEquation.solve("(X+1)^2", "X^2+2X+1", AngleUnit.RADIANS))
        assertEquals(FreeSolution.PossibleIdentity, FreeEquation.solve("X/X", "1", AngleUnit.RADIANS))
    }

    @Test fun probePolynomialIsNotIdentity() {
        val probes = listOf("-7.31", "-2.17", "-0.613", "0.389", "1.7", "3.14159", "5.83", "12.9", "47.3")
        val p = probes.joinToString("*") { "(X-($it))" }
        val c = PolynomialCheck.coefficients(ExpressionParser.parse(p), emptyMap())!!
        assertTrue(c.any { it.signum() != 0 })
        assertTrue(FreeEquation.solve(p, "0", AngleUnit.RADIANS) is FreeSolution.Roots)
    }

    @Test fun tinyNonzeroIsNotRationalZero() {
        for (x in listOf("1E-26", "-1E-26", "1E-100")) {
            assertNull(Fractions.toFraction(BigDecimal(x)))
            assertNull(ExactForms.recognize(BigDecimal(x)))
        }
        assertEquals(Fraction(java.math.BigInteger.ZERO, java.math.BigInteger.ONE), Fractions.toFraction(BigDecimal.ZERO))
    }

    @Test fun asymmetricIntervalDoesNotCertifyParity() {
        assertNull(study("X^2", "-1", "10").parity)
    }

    @Test fun fastCancellation() {
        var cancelled = false
        val fast = UserFunction("X", AngleUnit.RADIANS, isCancelled = { cancelled }).fast()
        assertEquals(2.0, fast(2.0), 0.0)
        cancelled = true
        assertTrue(runCatching { fast(2.0) }.exceptionOrNull() is Cancelled)
    }
}
