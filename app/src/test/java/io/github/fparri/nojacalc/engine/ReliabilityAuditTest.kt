package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

/** Proprietà indipendenti dall'implementazione; nessuna aspettativa ricavata dal motore stesso. */
class ReliabilityAuditTest {
    private fun n(s: String) = BigDecimal(s)
    private fun f(s: String) = UserFunction(s, AngleUnit.RADIANS)
    private fun equal(expected: String, actual: BigDecimal) = assertEquals(0, n(expected).compareTo(actual))
    private fun close(expected: BigDecimal, actual: BigDecimal, tolerance: String = "1E-15") {
        assertTrue("expected $expected, got $actual", actual.subtract(expected).abs() <= expected.abs().multiply(n(tolerance)))
    }
    @Test fun nonzeroScaledLimits() {
        for (k in listOf("1E-25", "1E-40", "1E25", "-1E-40")) {
            for (side in listOf(LimitSide.LEFT, LimitSide.RIGHT, LimitSide.BOTH)) {
                val r = FunctionLimits.limit(f("($k)*(1+X)"), BigDecimal.ZERO, side) as LimitResult.Value
                close(n(k), r.value)
            }
        }
    }
    @Test fun scaledPoles() {
        for (k in listOf("1E-40", "1E-25", "1E25")) {
            val r = FunctionLimits.limit(f("$k/X"), BigDecimal.ZERO, LimitSide.RIGHT) as LimitResult.Infinite
            assertEquals(1, r.sign)
        }
    }
    @Test fun derivativeScaleAndCorner() {
        for (k in listOf("1E-25", "1E-40", "1E25")) {
            equal(k, FunctionAnalysis.derivative(f("$k*X"), BigDecimal.ZERO))
            close(n(k), FunctionAnalysis.derivative(f("$k*sin(X)"), BigDecimal.ZERO))
            val failure = runCatching { FunctionAnalysis.derivative(f("$k*abs(X)"), BigDecimal.ZERO) }.exceptionOrNull()
            assertEquals(CalcError.UNDEFINED, (failure as CalcException).error)
        }
    }
    @Test fun polynomialZerosWithUnderflowingProducts() {
        // Coefficienti del controllo strutturale sono limitati; qui 10^-200 è supportato.
        val roots = FunctionAnalysis.zeros(f("1E-200*(X-1)*(X+2)"), n("-10"), n("10"))
        assertEquals(2, roots.size); equal("-2", roots[0]); equal("1", roots[1])
    }
    @Test fun rationalSmallAsymptote() {
        val s = FunctionStudy.study(f("(1E-25*X+1)/(X+1)"), n("-4"), n("4"))
        val line = s.lines.single()
        equal("0", line.m); equal("1E-25", line.q)
    }
    @Test fun scaledAsymptoteAndPoleNotZero() {
        val s = FunctionStudy.study(f("1E-25*(X+1/X)"), n("-4"), n("4"))
        val line = s.lines.single()
        equal("1E-25", line.m); equal("0", line.q)
        assertEquals(1, s.vertical.size)
        val pole = f("1E-40/(3X-1)")
        assertNull(NumericSolver.rootBetween(pole::atOrNull, n("0.3"), n("0.4")))
    }
    @Test fun smallExtremumAndParity() {
        val s = FunctionStudy.study(f("1E-25*(X^2+1)"), n("-4"), n("4"))
        equal("1E-25", s.minima.single().y)
        assertEquals(Parity.EVEN, s.parity)
    }
    @Test fun statisticsFrequencyScaling() {
        val original = listOf(Statistics.Observation(n("-2"), 2), Statistics.Observation(n("3"), 3))
        val a = Statistics.calculate(original)
        val b = Statistics.calculate(original.map { it.copy(frequency = it.frequency * 1000) })
        equal("1", a.mean); equal("6", a.variance)
        assertEquals(0, a.mean.compareTo(b.mean)); assertEquals(0, a.variance.compareTo(b.variance))
        assertEquals(a.count * 1000, b.count)
    }
    @Test fun integralReversed() {
        val a = FunctionAnalysis.integral(f("X^2"), n("0"), n("2"))
        val b = FunctionAnalysis.integral(f("X^2"), n("2"), n("0"))
        close(n("8").divide(n("3"), MathSupport.MC), a.value)
        assertEquals(0, a.value.compareTo(b.value.negate()))
    }
    @Test fun equationScale() {
        for (k in listOf("1", "1E-30", "1E30")) {
            val r = FreeEquation.solve("$k*(2X-6)", "0", AngleUnit.DEGREES) as FreeSolution.Roots
            equal("3", r.roots.single())
        }
    }
    @Test fun exactFormsGuard() {
        assertNull(ExactForms.recognize(n("1E-40")))
        val formatter = SolutionFormatter(DisplayFormatter('.', null))
        val near = n("0.333333333333333333334")
        assertNull(formatter.exact(near, strict = true))
        assertNull(ResultFormatter.periodic(near, strict = true))
        val third = (evaluate("1/3") as EvalResult.Success).value
        assertEquals("1/3", formatter.exact(third, strict = true))
        assertEquals("0._3", ResultFormatter.periodic(third, strict = true))
    }
    @Test fun doubleSuspiciousSamples() {
        val cancellation = f("1/(X+1E-20-1)")
        val points = listOf(n("0.9"), n("1"), n("1.1"))
        assertTrue(cancellation.fast()(1.0).isNaN())
        assertEquals(1E20, cancellation.analysisSamples(points, cancellation.fast())[1], 1E6)
        val pole = f("1/X")
        assertTrue(pole.analysisSamples(listOf(n("-1"), n("0"), n("1")), pole.fast())[1].isNaN())
        val tan = f("tan(X)").fast()
        assertTrue(tan(Math.PI/2).isNaN())
        assertTrue(tan(Math.PI/2+1E-8).isFinite())
        val roots = FunctionAnalysis.zeros(f("1E-400*(X-1)"), n("-10"), n("10"))
        equal("1", roots.single())
    }
    @Test fun ordinaryDoubleAgreement() {
        for (expr in listOf("sin(X)+X^2", "1/(X+3)", "√(X+3)", "ln(X+3)")) {
            val function = f(expr); val fast = function.fast()
            for (x in listOf(-2.0, -0.5, 0.0, 0.5, 2.0)) {
                val exact = function.at(BigDecimal.valueOf(x)).toDouble()
                assertEquals(exact, fast(x), maxOf(1.0, kotlin.math.abs(exact))*1e-13)
            }
        }
    }
    @Test fun schoolPercentAndConversion() {
        val price = evaluate("150-150*20/100") as EvalResult.Success
        equal("120", price.value)
        val from = Units.find(Quantity.LENGTH,"km")!!; val to = Units.find(Quantity.LENGTH,"m")!!
        val forward = Units.convert(Quantity.LENGTH,n("2.5"),from,to) as Conversion.Value
        equal("2500",forward.value)
        val reverse = Units.convert(Quantity.LENGTH,forward.value,to,from) as Conversion.Value
        equal("2.5",reverse.value)
    }
}
