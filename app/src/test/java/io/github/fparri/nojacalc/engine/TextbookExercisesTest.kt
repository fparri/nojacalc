package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/**
 * Esercizi tipici dei libri di testo, dalle medie alla quinta, con la risposta del libro scritta come la
 * vede lo studente (chip Frazioni attivo). Controllano il motore come lo usano le schermate.
 */
class TextbookExercisesTest {
    private val format = SolutionFormatter(DisplayFormatter(',', '.'))
    private fun v(x: BigDecimal) = format.value(x, true)
    private fun calc(e: String, unit: AngleUnit = AngleUnit.DEGREES) = v((evaluate(e, unit) as EvalResult.Success).value)

    private fun sheet(mode: EquationMode, vararg cells: String, relations: List<Relation> = emptyList()) =
        EquationSheet(mode, mapOf(mode to cells.toList()), relations).solve()

    private fun quadratic(a: String, b: String, c: String): List<String> {
        val o = sheet(EquationMode.QUADRATIC, a, b, c) as EquationOutcome.Quadratic
        o.exact?.let { (x1, x2) -> return listOf(SurdText().text(x1), SurdText().text(x2)) }
        return when (val s = o.solution) {
            is QuadraticSolution.TwoReal -> listOf(v(s.x1), v(s.x2))
            is QuadraticSolution.DoubleRoot -> listOf(v(s.x))
            else -> emptyList()
        }
    }

    private fun equation(left: String, right: String): List<String> =
        ((sheet(EquationMode.EQUATION, left, right) as EquationOutcome.Free).solution as FreeSolution.Roots).roots.map(::v)

    private fun system(vararg cells: String): List<String> {
        val mode = if (cells.size == 6) EquationMode.SYSTEM_2 else EquationMode.SYSTEM_3
        return ((sheet(mode, *cells) as EquationOutcome.System).solution as LinearSolution.Unique).values.map(::v)
    }

    private fun set(s: SolutionSet): String = s.intervals.joinToString(" ∪ ") { i ->
        if (i.low != null && i.high != null && i.low.value.compareTo(i.high.value) == 0) "{${v(i.low.value)}}"
        else (if (i.low?.closed == true) "[" else "(") + (i.low?.let { v(it.value) } ?: "−∞") + "; " +
            (i.high?.let { v(it.value) } ?: "+∞") + (if (i.high?.closed == true) "]" else ")")
    }

    private fun inequality(relation: Relation, vararg cells: String) =
        set((sheet(EquationMode.INEQUALITY, *cells, relations = listOf(relation)) as EquationOutcome.Inequality).solution)

    private fun rational(relation: Relation, vararg cells: String) = set(
        (sheet(EquationMode.RATIONAL, *cells, relations = List(EquationSheet.RATIONAL_RELATION) { Relation.GREATER } + relation)
            as EquationOutcome.Inequality).solution,
    )

    private fun factor(vararg cells: String): String {
        val f = (sheet(EquationMode.FACTOR, *cells) as EquationOutcome.Factored).factorization
        return f.factors.joinToString("") { p -> "(" + p.coefficients.joinToString(",") + ")" + if (p.power > 1) "^${p.power}" else "" }
    }

    private fun study(e: String) = FunctionStudy.study(UserFunction(e, AngleUnit.RADIANS), BigDecimal("-10"), BigDecimal("10"))
    private fun points(list: List<StudyPoint>) = list.map { "(${v(it.x)}; ${v(it.y)})" }

    @Test
    fun medie() {
        assertEquals("19/12", calc("3/4+5/6"))
        assertEquals("1/3", calc("(2/3)^2-1/9"))
        assertEquals("1/2", calc("0.1_6+1/3")) // 0,16̅ + 1/3
        assertEquals("1", calc("0._9")) // 0,9̅ = 1
        assertEquals("4/5", calc("√(16/25)"))
        assertEquals("1/8", calc("2^-3"))
        assertEquals("−4", calc("-2^2"))
        assertEquals("−8", calc("(-2)^3"))
        assertEquals("12", calc("gcd(48;180)"))
        assertEquals("36", calc("lcm(12;18)"))
        assertEquals(listOf(2L to 3, 3L to 2, 5L to 1), PrimeFactors.of(BigDecimal(360)))
        assertEquals("183", calc("150+22%"))
        assertEquals("9π", calc("π*3^2"))
        assertEquals("10", calc("√(6^2+8^2)"))
        assertEquals(listOf("9"), equation("3/4", "X/12")) // 3 : 4 = x : 12
    }

    @Test
    fun radicaliEPotenze() {
        assertEquals("5√2", calc("√50"))
        assertEquals("2√3", calc("√12"))
        assertEquals("4", calc("√2*√8"))
        assertEquals("√6", calc("3*√2/√3"))
        assertEquals("4", calc("8^(2/3)"))
        assertEquals("1/3", calc("27^(-1/3)"))
        assertEquals("−2", calc("root(3;-8)"))
        assertEquals("3/50", calc("3E4*2E-6"))
        // Razionalizzazioni e prodotti notevoli con i radicali.
        assertEquals("(1 + √3)/2", calc("1/(√3-1)"))
        assertEquals("2 + √3", calc("(√3+1)/(√3-1)"))
        assertEquals("3 − 2√2", calc("(√2-1)^2"))
        assertEquals("(3 + √5)/2", calc("((1+√5)/2)^2"))
    }

    @Test
    fun goniometriaELogaritmi() {
        assertEquals("1/2", calc("sin(30)"))
        assertEquals("√2/2", calc("cos(45)"))
        assertEquals("√3", calc("tan(60)"))
        assertEquals("2 − √3", calc("tan(15)"))
        assertEquals("(1 + √5)/4", calc("cos(36)"))
        assertEquals("π/6", calc("asin(1/2)", AngleUnit.RADIANS))
        assertEquals("−1/2", calc("cos(2π/3)", AngleUnit.RADIANS))
        assertEquals(CalcError.UNDEFINED, (evaluate("tan(90)") as EvalResult.Failure).error)
        assertEquals("3", calc("log(8)/log(2)"))
        assertEquals("3", calc("ln(e^3)"))
        assertEquals("e²", calc("e^2"))
        assertEquals("1/e", calc("e^(-1)"))
        assertEquals("120", calc("ncr(10;3)"))
    }

    @Test
    fun equazioni() {
        assertEquals(listOf("3", "2"), quadratic("1", "-5", "6"))
        assertEquals(listOf("1 + √2", "1 − √2"), quadratic("1", "-2", "-1"))
        assertEquals(listOf("1/2"), quadratic("4", "-4", "1"))
        assertEquals(listOf("0", "−5/3"), quadratic("3", "5", "0"))
        assertEquals(listOf("1", "−1/3"), quadratic("1/2", "-1/3", "-1/6"))
        assertEquals(listOf("2/3", "−1/2"), quadratic("6", "-1", "-2"))
        assertEquals(listOf("√3"), quadratic("1", "-2√3", "3"))
        assertEquals(listOf("22"), equation("(X-1)/3-(X+2)/4", "1"))
        assertEquals(FreeSolution.Identity, (sheet(EquationMode.EQUATION, "2(X-3)", "2X-6") as EquationOutcome.Free).solution)
        assertEquals(emptyList<String>(), equation("1/(X-2)+1/(X+2)", "4/(X^2-4)")) // x = 2 non accettabile
        assertEquals(listOf("1", "2", "3"), equation("X^3-6X^2+11X-6", "0"))
        assertEquals(listOf("−2", "−1", "1", "2"), equation("X^4-5X^2+4", "0"))
        assertEquals(listOf("2"), equation("3^(X+1)", "27"))
        assertEquals(listOf("5"), equation("log(X)+log(X-3)", "1"))
        assertEquals(listOf("−1", "5"), equation("abs(X-2)", "3"))
        assertEquals(listOf("2"), equation("√(X+7)", "X+1")) // x = −3 non accettabile
        assertEquals(listOf("−√2", "√2"), equation("X^2", "2"))
        assertEquals(listOf("(1 − √5)/2", "(1 + √5)/2"), equation("X^2", "X+1"))
    }

    @Test
    fun sistemi() {
        assertEquals(listOf("2", "1"), system("2", "1", "5", "1", "-1", "1"))
        assertEquals(listOf("7/5", "9/10"), system("1/2", "1/3", "1", "1", "-1", "1/2"))
        assertEquals(listOf("1", "2", "3"), system("1", "1", "1", "6", "1", "-1", "1", "2", "2", "1", "-1", "1"))
        assertEquals(LinearSolution.None, (sheet(EquationMode.SYSTEM_2, "1", "1", "2", "2", "2", "5") as EquationOutcome.System).solution)
        assertEquals(LinearSolution.Infinite, (sheet(EquationMode.SYSTEM_2, "1", "1", "2", "2", "2", "4") as EquationOutcome.System).solution)
    }

    @Test
    fun disequazioni() {
        assertEquals("(−∞; 2) ∪ (3; +∞)", inequality(Relation.GREATER, "1", "-5", "6"))
        assertEquals("(−∞; +∞)", inequality(Relation.GREATER, "1", "0", "1"))
        assertEquals("(−∞; 2) ∪ (2; +∞)", inequality(Relation.GREATER, "1", "-4", "4"))
        assertEquals("{2}", inequality(Relation.LESS_EQUAL, "1", "-4", "4"))
        assertEquals("[3; +∞)", inequality(Relation.GREATER_EQUAL, "0", "2", "-6"))
        // Sistema: x² − 4x + 3 > 0 e x − 2 < 0.
        assertEquals("(−∞; 1)", set((sheet(EquationMode.INEQUALITY, "1", "-4", "3", "0", "1", "-2",
            relations = listOf(Relation.GREATER, Relation.LESS)) as EquationOutcome.Inequality).solution))
        // Fratte: (x − 1)/(x + 2) ≥ 0 e (x² − 4)/(x − 3) < 0.
        assertEquals("(−∞; −2) ∪ [1; +∞)", rational(Relation.GREATER_EQUAL, "0", "1", "-1", "0", "1", "2"))
        assertEquals("(−∞; −2) ∪ (2; 3)", rational(Relation.LESS, "1", "0", "-4", "0", "1", "-3"))
    }

    @Test
    fun scomposizioneERetta() {
        assertEquals("(1,-2)(1,-3)", factor("", "", "1", "-5", "6"))
        assertEquals("(1,-2)(1,2,4)", factor("", "1", "0", "0", "-8"))
        assertEquals("(1,1)(1,-1)(1,0,1)", factor("1", "0", "0", "0", "-1"))
        assertEquals("(2,-3)^2", factor("", "", "4", "-12", "9"))
        assertEquals("(3,2)(2,-1)", factor("", "", "6", "1", "-2"))
        val line = (sheet(EquationMode.LINE, "-1", "3", "2", "-3") as EquationOutcome.Line).line as LineThroughPoints.Sloped
        assertEquals(listOf("−2", "1"), listOf(v(line.m), v(line.q)))
        val half = (sheet(EquationMode.LINE, "0", "1/2", "1", "0") as EquationOutcome.Line).line as LineThroughPoints.Sloped
        assertEquals(listOf("−1/2", "1/2"), listOf(v(half.m), v(half.q)))
    }

    @Test
    fun studioDiFunzione() {
        study("(X-1)/(X+2)").run {
            assertEquals(listOf("−2"), vertical.map(::v))
            assertEquals(listOf(Asymptote.Line(BigDecimal.ZERO, BigDecimal.ONE, 0)), lines)
            assertEquals("−1/2", v(yIntercept!!))
        }
        study("X^3-3X").run {
            assertEquals(listOf("−√3", "0", "√3"), zeros.map(::v))
            assertEquals(listOf("(−1; 2)"), points(maxima))
            assertEquals(listOf("(1; −2)"), points(minima))
            assertEquals(Parity.ODD, parity)
        }
        study("X/(X^2+1)").run {
            assertEquals(listOf("(1; 1/2)"), points(maxima))
            assertEquals(listOf("(−√3; −√3/4)", "(0; 0)", "(√3; √3/4)"), points(inflections))
        }
        study("X^4-2X^2").run {
            assertEquals(listOf("(−√3/3; −5/9)", "(√3/3; −5/9)"), points(inflections))
        }
        study("X*e^(-X)").run {
            assertEquals(listOf("(1; 1/e)"), points(maxima))
            assertEquals(listOf("(2; 2/e²)"), points(inflections))
        }
        // Flessi di x²e⁻ˣ in 2 ± √2 (le ordinate restano decimali: (6 ∓ 4√2)/e^(2 ∓ √2)).
        assertEquals(listOf("2 − √2", "2 + √2"), study("X^2*e^(-X)").inflections.map { v(it.x) })
        study("ln(X)/X").run {
            assertEquals(listOf("(e; 1/e)"), points(maxima))
            assertEquals(listOf("0"), vertical.map(::v))
        }
        study("(X^2-4)/(X^2-1)").run {
            assertEquals(listOf("−1", "1"), vertical.map(::v))
            assertEquals(Parity.EVEN, parity)
            assertEquals(listOf("(0; 4)"), points(minima))
        }
        // Flessi dove f vale 0: niente "4,7E−15" al posto di 0.
        assertTrue(study("sin(X)+cos(X)").inflections.all { it.y.signum() == 0 })
    }

    @Test
    fun analisi() {
        val f = { e: String -> UserFunction(e, AngleUnit.RADIANS) }
        assertEquals("1", v((FunctionLimits.limit(f("sin(X)/X"), BigDecimal.ZERO, LimitSide.BOTH) as LimitResult.Value).value))
        assertEquals("2", v((FunctionLimits.limit(f("(X^2-1)/(X-1)"), BigDecimal.ONE, LimitSide.BOTH) as LimitResult.Value).value))
        assertEquals("3", v((FunctionLimits.limit(f("(3X^2+1)/(X^2-2)"), BigDecimal.ZERO, LimitSide.PLUS_INFINITY) as LimitResult.Value).value))
        assertEquals(1, (FunctionLimits.limit(f("1/X"), BigDecimal.ZERO, LimitSide.RIGHT) as LimitResult.Infinite).sign)
        assertEquals("12", v(FunctionAnalysis.derivative(f("X^3"), BigDecimal(2))))
        assertEquals("9", v(FunctionAnalysis.integral(f("X^2"), BigDecimal.ZERO, BigDecimal(3)).value))
        assertEquals("2", v(FunctionAnalysis.integral(f("sin(X)"), BigDecimal.ZERO, MathSupport.PI).value))
        assertEquals("1", v(FunctionAnalysis.integral(f("1/X"), BigDecimal.ONE, MathSupport.E).value))
    }

    @Test
    fun unitaDiMisura() {
        fun conv(q: Quantity, x: String, a: String, b: String) =
            (Units.convert(q, BigDecimal(x), Units.find(q, a)!!, Units.find(q, b)!!) as Conversion.Value).value
        assertEquals("33,3̅", format.value(conv(Quantity.SPEED, "120", "kmh", "ms"), false))
        assertEquals("25.000", v(conv(Quantity.AREA, "2.5", "ha", "m2")))
        assertEquals("98,6", format.value(conv(Quantity.TEMPERATURE, "37", "c", "f"), false))
        assertEquals("π", v(conv(Quantity.ANGLE, "180", "deg", "rad")))
    }
}
