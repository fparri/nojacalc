package io.github.fparri.nojacalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class GeometryTest {
    private val format = SolutionFormatter(DisplayFormatter(',', '.'))
    private fun v(x: BigDecimal) = format.value(x, true)
    private fun n(x: String) = (evaluate(x) as EvalResult.Success).value
    private fun p(x: String, y: String) = Point(n(x), n(y))
    private fun show(p: Point) = "(${v(p.x)}; ${v(p.y)})"
    private fun line(a: String, b: String, c: String) = Geometry.line(n(a), n(b), n(c))!!

    @Test
    fun segment() {
        val s = Geometry.segment(p("1", "2"), p("3", "6"))!!
        assertEquals("2√5", v(s.length))
        assertEquals("(2; 4)", show(s.midpoint))
        // Asse: perpendicolare ad AB (m = 2) nel punto medio: y = −x/2 + 5.
        assertEquals(listOf("−1/2", "5"), listOf(v(s.bisector.slope!!), v(s.bisector.intercept!!)))
        assertNull(Geometry.segment(p("1", "1"), p("1", "1")))
    }

    @Test
    fun straightLine() {
        val r = line("2", "-1", "3") // y = 2x + 3
        assertEquals(listOf("2", "3"), listOf(v(r.slope!!), v(r.intercept!!)))
        assertEquals("(−3/2; 0)", show(r.xAxis!!))
        val vertical = line("1", "0", "-4") // x = 4
        assertTrue(vertical.vertical)
        assertEquals("4", v(vertical.verticalX))
        assertNull(Geometry.line(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE))
    }

    @Test
    fun pointAndLine() {
        // r: x − 2y + 3 = 0 e P(1; 0).
        val r = line("1", "-2", "3")
        val pl = Geometry.pointAndLine(p("1", "0"), r)
        assertEquals("4√5/5", v(pl.distance))
        assertEquals(listOf("1/2", "−1/2"), listOf(v(pl.parallel.slope!!), v(pl.parallel.intercept!!)))
        assertEquals(listOf("−2", "2"), listOf(v(pl.perpendicular.slope!!), v(pl.perpendicular.intercept!!)))
        assertEquals("(1/5; 8/5)", show(pl.foot))
        assertEquals("(−3/5; 16/5)", show(pl.mirror))
        assertTrue(Geometry.pointAndLine(p("1", "2"), r).onLine)
    }

    @Test
    fun twoLines() {
        val r = line("1", "-1", "0") // y = x
        assertEquals(TwoLines.Incident(Point(BigDecimal.ONE, BigDecimal.ONE), true), Geometry.twoLines(r, line("1", "1", "-2")))
        val parallel = Geometry.twoLines(r, line("2", "-2", "4")) as TwoLines.Parallel
        assertEquals("√2", v(parallel.distance))
        assertEquals(TwoLines.Coincident, Geometry.twoLines(r, line("3", "-3", "0")))
        val incident = Geometry.twoLines(r, line("0", "1", "-3")) as TwoLines.Incident
        assertEquals("(3; 3)", show(incident.point))
        assertTrue(!incident.perpendicular)
    }

    @Test
    fun parabola() {
        val p = Geometry.parabola(n("1"), n("-4"), n("3"))!! // y = x² − 4x + 3
        assertEquals("(2; −1)", show(p.vertex))
        assertEquals("(2; −3/4)", show(p.focus))
        assertEquals("−5/4", v(p.directrix))
        assertEquals(listOf("1", "3"), p.xAxis.map(::v))
        assertEquals("3", v(p.yAxis))
        assertTrue(p.opensUp)
        assertEquals(listOf("1 − √2", "1 + √2"), Geometry.parabola(n("1"), n("-2"), n("-1"))!!.xAxis.map(::v))
        assertEquals(emptyList<String>(), Geometry.parabola(n("-1"), n("0"), n("-1"))!!.xAxis.map(::v))
        assertNull(Geometry.parabola(BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE))
    }

    @Test
    fun circle() {
        // x² + y² − 4x + 6y − 3 = 0: C(2; −3), r = 4.
        val c = Geometry.circle(n("-4"), n("6"), n("-3"))
        assertEquals("(2; −3)", show(c.center))
        assertEquals("4", v(c.radius!!))
        assertEquals("2√2", v(Geometry.circle(n("0"), n("0"), n("-8")).radius!!))
        assertNull(Geometry.circle(n("0"), n("0"), n("1")).radius) // r² < 0
        // Da C(1; −2) e r = 3: x² + y² − 2x + 4y − 4 = 0.
        val e = Geometry.circle(p("1", "-2"), n("3"))!!
        assertEquals(listOf("−2", "4", "−4"), listOf(v(e.a), v(e.b), v(e.c)))
        assertNull(Geometry.circle(p("0", "0"), BigDecimal.ZERO))
    }

    private fun lineText(l: StraightLine) = l.slope?.let { "y = ${v(it)}x + ${v(l.intercept!!)}" } ?: "x = ${v(l.verticalX)}"

    @Test
    fun lineAndConic() {
        val parabola = Geometry.parabolaConic(n("1"), n("0"), n("0")) // y = x²
        assertEquals(LineMeetsConic.Tangent(Point(BigDecimal.ONE, BigDecimal.ONE)), Geometry.lineAndConic(parabola, line("2", "-1", "-1")))
        val secant = Geometry.lineAndConic(parabola, line("1", "-1", "0")) as LineMeetsConic.Secant
        assertEquals(listOf("(0; 0)", "(1; 1)"), secant.points.map(::show))
        assertEquals(LineMeetsConic.External, Geometry.lineAndConic(parabola, line("0", "1", "1")))
        // x = 2: parallela all'asse, un solo punto ma secante.
        assertEquals(listOf("(2; 4)"), (Geometry.lineAndConic(parabola, line("1", "0", "-2")) as LineMeetsConic.Secant).points.map(::show))
        // Circonferenza x² + y² = 25 e x = 5: tangente in (5; 0).
        val circle = Geometry.circleConic(Geometry.circle(n("0"), n("0"), n("-25")))
        assertEquals("(5; 0)", show((Geometry.lineAndConic(circle, line("1", "0", "-5")) as LineMeetsConic.Tangent).point))
        // Iperbole x²/9 − y²/16 = 1 e una parallela all'asintoto: un punto solo.
        val hyperbola = Geometry.hyperbolaConic(n("9"), n("16"), n("1"))
        assertEquals(1, (Geometry.lineAndConic(hyperbola, line("4", "-3", "3")) as LineMeetsConic.Secant).points.size)
    }

    @Test
    fun tangents() {
        val parabola = Geometry.parabolaConic(n("1"), n("0"), n("0"))
        val outside = Geometry.tangents(parabola, p("0", "-1"))
        assertTrue(!outside.onCurve)
        assertEquals(listOf("y = −2x + −1", "y = 2x + −1"), outside.lines.map { lineText(it.first) })
        assertEquals(listOf("(−1; 1)", "(1; 1)"), outside.lines.map { show(it.second) })
        val on = Geometry.tangents(parabola, p("2", "4"))
        assertTrue(on.onCurve)
        assertEquals(listOf("y = 4x + −4"), on.lines.map { lineText(it.first) })
        // Da P(5; 5) alla circonferenza x² + y² = 25: y = 5 e la verticale x = 5.
        val circle = Geometry.circleConic(Geometry.circle(n("0"), n("0"), n("-25")))
        val fromCorner = Geometry.tangents(circle, p("5", "5"))
        assertEquals(listOf("y = 0x + 5", "x = 5"), fromCorner.lines.map { lineText(it.first) })
        assertEquals(listOf("(0; 5)", "(5; 0)"), fromCorner.lines.map { show(it.second) })
        // P interno: nessuna tangente. Dal centro dell'iperbole equilatera solo gli asintoti, che non sono tangenti.
        assertTrue(Geometry.tangents(circle, p("1", "1")).lines.isEmpty())
        assertTrue(Geometry.tangents(Geometry.hyperbolaConic(n("1"), n("1"), n("1")), p("0", "0")).lines.isEmpty())
        // Ellisse x²/4 + y² = 1 da P(0; 2): y = ±(√3/2)x + 2.
        val slopes = Geometry.tangents(Geometry.ellipseConic(n("4"), n("1")), p("0", "2")).lines.map { v(it.first.slope!!) }
        assertEquals(listOf("−√3/2", "√3/2"), slopes)
    }

    @Test
    fun ellipseAndHyperbola() {
        val e = Geometry.ellipse(n("25"), n("9"))!!
        assertEquals(listOf("5", "3", "4", "4/5"), listOf(e.a, e.b, e.c, e.eccentricity).map(::v))
        assertTrue(e.fociOnX)
        assertTrue(Geometry.ellipse(n("4"), n("4"))!!.isCircle)
        assertNull(Geometry.ellipse(n("-4"), n("4")))
        val h = Geometry.hyperbola(n("9"), n("16"), n("1"))!!
        assertEquals(listOf("3", "4", "5", "5/3", "4/3"), listOf(h.a, h.b, h.c, h.eccentricity, h.asymptote).map(::v))
        val down = Geometry.hyperbola(n("9"), n("16"), n("-1"))!!
        assertTrue(!down.fociOnX)
        assertEquals("5/4", v(down.eccentricity))
        assertTrue(Geometry.hyperbola(n("2"), n("2"), n("1"))!!.equilateral)
        assertNull(Geometry.hyperbola(n("9"), n("16"), BigDecimal.ZERO))
    }

    @Test
    fun sheetRows() {
        // Retta: P e s contano solo se scritti; s con a = b = 0 non è una retta.
        val m = EquationMode.STRAIGHT_LINE
        assertEquals(listOf(3, 2, 3), m.rowSizes)
        assertEquals(8, m.cellCount)
        assertEquals(1 to 1, m.position(4))
        val only = EquationSheet(m, mapOf(m to listOf("1", "-2", "3"))).solve() as EquationOutcome.Straight
        assertNull(only.withPoint)
        assertNull(only.withLine)
        val both = EquationSheet(m, mapOf(m to listOf("1", "-2", "3", "1", "", "2", "1", "0"))).solve() as EquationOutcome.Straight
        assertEquals("(1; 0)", show(both.point!!))
        assertTrue(both.withLine is TwoLines.Incident)
        assertEquals(EquationOutcome.NotAFigure(5), EquationSheet(m, mapOf(m to listOf("1", "1", "1", "", "", "0", "0", "4"))).solve())
        assertEquals(EquationOutcome.NotAFigure(0), EquationSheet(EquationMode.PARABOLA, mapOf(EquationMode.PARABOLA to listOf("", "1", "2"))).solve())
        // Circonferenza: basta centro e raggio; l'equazione vuota allora non conta.
        val c = EquationMode.CIRCLE
        val fromCenter = EquationSheet(c, mapOf(c to listOf("", "", "", "1", "-2", "3"))).solve() as EquationOutcome.CircleOutcome
        assertNull(fromCenter.fromEquation)
        assertEquals("−4", v(fromCenter.fromCenter!!.c))
        assertEquals(EquationOutcome.NotAFigure(5), EquationSheet(c, mapOf(c to listOf("", "", "", "1", "1", "-1"))).solve())
        // Parabola y = x² con r: y = 2x − 1 (tangente) e P(0; −1): due tangenti.
        val pm = EquationMode.PARABOLA
        val parabola = EquationSheet(pm, mapOf(pm to listOf("1", "", "", "2", "-1", "-1", "0", "-1"))).solve() as EquationOutcome.ParabolaOutcome
        assertTrue(parabola.extras.line is LineMeetsConic.Tangent)
        assertEquals(2, parabola.extras.tangents!!.lines.size)
        assertEquals(EquationOutcome.NotAFigure(3), EquationSheet(pm, mapOf(pm to listOf("1", "", "", "0", "0", "5"))).solve())
        // Circonferenza da centro e raggio con la retta y = 5: tangente.
        val tangentCircle = EquationSheet(c, mapOf(c to listOf("", "", "", "0", "0", "5", "0", "1", "-5"))).solve() as EquationOutcome.CircleOutcome
        assertEquals(LineMeetsConic.Tangent(Point(BigDecimal.ZERO, BigDecimal(5))), tangentCircle.extras.line)
        // Iperbole: il secondo membro vuoto vale 1; a² ≤ 0 non va.
        val hm = EquationMode.HYPERBOLA
        assertEquals(BigDecimal.ONE, hm.emptyValue(2))
        assertTrue((EquationSheet(hm, mapOf(hm to listOf("9", "16"))).solve() as EquationOutcome.HyperbolaOutcome).hyperbola.fociOnX)
        assertEquals(EquationOutcome.NotAFigure(2), EquationSheet(hm, mapOf(hm to listOf("9", "16", "0"))).solve())
        assertEquals(EquationOutcome.NotAFigure(1), EquationSheet(EquationMode.ELLIPSE, mapOf(EquationMode.ELLIPSE to listOf("4", "-1"))).solve())
    }
}
