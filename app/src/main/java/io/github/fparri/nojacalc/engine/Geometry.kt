package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Punto (x; y) del piano cartesiano. */
data class Point(val x: BigDecimal, val y: BigDecimal)

/**
 * Retta ax + by + c = 0, con a e b non entrambi nulli. Se b ≠ 0 si scrive anche come y = mx + q;
 * se b = 0 è verticale, x = −c/a, e la pendenza non esiste.
 */
data class StraightLine(val a: BigDecimal, val b: BigDecimal, val c: BigDecimal) {
    val vertical: Boolean get() = Geometry.isZero(b)

    /** Pendenza m = −a/b (null se la retta è verticale). */
    val slope: BigDecimal? get() = if (vertical) null else Geometry.tidy(a.negate().divide(b, MC))

    /** Ordinata all'origine q = −c/b (null se la retta è verticale). */
    val intercept: BigDecimal? get() = if (vertical) null else Geometry.tidy(c.negate().divide(b, MC))

    /** L'ascissa di una retta verticale, x = −c/a. */
    val verticalX: BigDecimal get() = Geometry.tidy(c.negate().divide(a, MC))

    /** Intersezione con l'asse x, (−c/a; 0); null se la retta è orizzontale. */
    val xAxis: Point? get() = if (Geometry.isZero(a)) null else Point(verticalX, BigDecimal.ZERO)

    /** Intersezione con l'asse y, (0; q); null se la retta è verticale. */
    val yAxis: Point? get() = intercept?.let { Point(BigDecimal.ZERO, it) }

    /** a·x + b·y + c: zero se il punto sta sulla retta. */
    fun at(p: Point): BigDecimal = a.multiply(p.x, MC).add(b.multiply(p.y, MC), MC).add(c, MC)

    private companion object {
        val MC = MathSupport.MC
    }
}

/** Segmento AB: lunghezza, punto medio, retta AB e asse del segmento. */
data class Segment(val length: BigDecimal, val midpoint: Point, val bisector: StraightLine)

/** Un punto P e una retta r. */
data class PointAndLine(
    val parallel: StraightLine,
    val perpendicular: StraightLine,
    val distance: BigDecimal,
    /** Piede della perpendicolare da P a r. */
    val foot: Point,
    /** Simmetrico di P rispetto a r. */
    val mirror: Point,
) {
    val onLine: Boolean get() = distance.signum() == 0
}

/** Posizione reciproca di due rette. */
sealed interface TwoLines {
    data object Coincident : TwoLines
    data class Parallel(val distance: BigDecimal) : TwoLines
    data class Incident(val point: Point, val perpendicular: Boolean) : TwoLines
}

/** Parabola y = ax² + bx + c (a ≠ 0). */
data class Parabola(
    val vertex: Point,
    val focus: Point,
    /** Direttrice y = k. */
    val directrix: BigDecimal,
    val opensUp: Boolean,
    /** Intersezioni con l'asse x, dalla minore alla maggiore (una se tangente, nessuna se non lo taglia). */
    val xAxis: List<BigDecimal>,
    /** Intersezione con l'asse y: (0; c). */
    val yAxis: BigDecimal,
)

/** Circonferenza x² + y² + ax + by + c = 0, con centro C e raggio r (r² ≤ 0: non è una circonferenza reale). */
data class Circle(val a: BigDecimal, val b: BigDecimal, val c: BigDecimal, val center: Point, val radiusSquared: BigDecimal) {
    /** Il raggio, se r² > 0. */
    val radius: BigDecimal? get() = if (radiusSquared.signum() > 0) Geometry.tidy(MathSupport.sqrt(radiusSquared)) else null
}

/**
 * Conica senza termine in xy: A·x² + B·y² + D·x + E·y + F = 0. Comprende la parabola y = ax² + bx + c,
 * la circonferenza e l'ellisse e l'iperbole in forma canonica: per tutte la retta secante o tangente e le
 * tangenti da un punto si trovano allo stesso modo.
 */
data class Conic(val a: BigDecimal, val b: BigDecimal, val d: BigDecimal, val e: BigDecimal, val f: BigDecimal) {
    fun at(p: Point): BigDecimal {
        val mc = MathSupport.MC
        return a.multiply(p.x, mc).multiply(p.x, mc).add(b.multiply(p.y, mc).multiply(p.y, mc), mc)
            .add(d.multiply(p.x, mc), mc).add(e.multiply(p.y, mc), mc).add(f, mc)
    }
}

/** Posizione di una retta rispetto a una conica, con i punti in comune. */
sealed interface LineMeetsConic {
    /** Due punti, oppure uno solo se la retta è parallela all'asse della parabola o a un asintoto. */
    data class Secant(val points: List<Point>) : LineMeetsConic
    data class Tangent(val point: Point) : LineMeetsConic
    data object External : LineMeetsConic
}

/** Tangenti da un punto P: una se P sta sulla conica ([onCurve]), di solito due se è esterno, nessuna se è interno. */
data class Tangents(val onCurve: Boolean, val lines: List<Pair<StraightLine, Point>>)

/** Ellisse x²/a² + y²/b² = 1. */
data class Ellipse(
    val a: BigDecimal,
    val b: BigDecimal,
    /** Semidistanza focale c = √|a² − b²|: i fuochi stanno sull'asse x se a > b, sull'asse y se b > a. */
    val c: BigDecimal,
    val fociOnX: Boolean,
    val eccentricity: BigDecimal,
) {
    val isCircle: Boolean get() = c.signum() == 0
}

/** Iperbole x²/a² − y²/b² = ±1: con +1 i vertici e i fuochi stanno sull'asse x, con −1 sull'asse y. */
data class Hyperbola(
    val a: BigDecimal,
    val b: BigDecimal,
    /** c = √(a² + b²). */
    val c: BigDecimal,
    val fociOnX: Boolean,
    val eccentricity: BigDecimal,
    /** Pendenza degli asintoti y = ±(b/a)x. */
    val asymptote: BigDecimal,
) {
    val equilateral: Boolean get() = a.compareTo(b) == 0
}

/**
 * Gli esercizi più comuni del piano cartesiano, una figura alla volta. Calcoli a 34 cifre: le forme esatte
 * (2√5, 3√5/5, (1 + √5)/2) le riconosce poi [ExactForms] dal valore.
 */
object Geometry {
    private val MC = MathSupport.MC
    private val TWO = BigDecimal(2)
    private val FOUR = BigDecimal(4)

    /** Zero, tolto il rumore delle ultime cifre. */
    internal fun isZero(x: BigDecimal) = x.abs() < BigDecimal("1E-28")

    internal fun tidy(x: BigDecimal): BigDecimal = if (isZero(x)) BigDecimal.ZERO else MathSupport.checked(x.round(MC))

    private fun point(x: BigDecimal, y: BigDecimal) = Point(tidy(x), tidy(y))

    /** null se A e B coincidono. */
    fun segment(a: Point, b: Point): Segment? {
        val dx = b.x.subtract(a.x, MC)
        val dy = b.y.subtract(a.y, MC)
        if (isZero(dx) && isZero(dy)) return null
        val length = tidy(MathSupport.sqrt(dx.multiply(dx, MC).add(dy.multiply(dy, MC), MC)))
        val m = point(a.x.add(b.x, MC).divide(TWO, MC), a.y.add(b.y, MC).divide(TWO, MC))
        // Asse: perpendicolare ad AB nel punto medio, (x₂ − x₁)x + (y₂ − y₁)y − [(x₂ − x₁)xM + (y₂ − y₁)yM] = 0.
        val bisector = StraightLine(tidy(dx), tidy(dy), tidy(dx.multiply(m.x, MC).add(dy.multiply(m.y, MC), MC).negate()))
        return Segment(length, m, bisector)
    }

    /** null se a e b sono entrambi nulli (non è una retta). */
    fun line(a: BigDecimal, b: BigDecimal, c: BigDecimal): StraightLine? =
        if (isZero(a) && isZero(b)) null else StraightLine(tidy(a), tidy(b), tidy(c))

    fun pointAndLine(p: Point, r: StraightLine): PointAndLine {
        val norm2 = r.a.multiply(r.a, MC).add(r.b.multiply(r.b, MC), MC)
        val value = r.at(p)
        val distance = tidy(value.abs().divide(MathSupport.sqrt(norm2), MC))
        // Piede: P − (ax₀ + by₀ + c)/(a² + b²)·(a; b); simmetrico: 2H − P.
        val k = value.divide(norm2, MC)
        val foot = point(p.x.subtract(k.multiply(r.a, MC), MC), p.y.subtract(k.multiply(r.b, MC), MC))
        val mirror = point(foot.x.multiply(TWO, MC).subtract(p.x, MC), foot.y.multiply(TWO, MC).subtract(p.y, MC))
        val parallel = StraightLine(r.a, r.b, tidy(r.a.multiply(p.x, MC).add(r.b.multiply(p.y, MC), MC).negate()))
        val perpendicular = StraightLine(r.b, r.a.negate(), tidy(r.b.multiply(p.x, MC).subtract(r.a.multiply(p.y, MC), MC).negate()))
        return PointAndLine(parallel, perpendicular, if (isZero(distance)) BigDecimal.ZERO else distance, foot, mirror)
    }

    fun twoLines(r: StraightLine, s: StraightLine): TwoLines {
        val det = r.a.multiply(s.b, MC).subtract(s.a.multiply(r.b, MC), MC)
        val scale = r.a.abs().max(r.b.abs()).multiply(s.a.abs().max(s.b.abs()))
        if (det.abs() <= scale.multiply(BigDecimal("1E-25"))) {
            // Parallele: la distanza è quella di un punto di s da r.
            val onS = if (s.vertical) Point(s.verticalX, BigDecimal.ZERO) else Point(BigDecimal.ZERO, s.intercept!!)
            val d = pointAndLine(onS, r).distance
            return if (d.signum() == 0) TwoLines.Coincident else TwoLines.Parallel(d)
        }
        // Cramer: ax + by = −c.
        val x = r.b.multiply(s.c, MC).subtract(s.b.multiply(r.c, MC), MC).divide(det, MC)
        val y = s.a.multiply(r.c, MC).subtract(r.a.multiply(s.c, MC), MC).divide(det, MC)
        val dot = r.a.multiply(s.a, MC).add(r.b.multiply(s.b, MC), MC)
        return TwoLines.Incident(point(x, y), dot.abs() <= scale.multiply(BigDecimal("1E-25")))
    }

    /** null se a = 0 (non è una parabola). */
    fun parabola(a: BigDecimal, b: BigDecimal, c: BigDecimal): Parabola? {
        if (isZero(a)) return null
        val delta = b.multiply(b, MC).subtract(FOUR.multiply(a, MC).multiply(c, MC), MC)
        val fourA = FOUR.multiply(a, MC)
        val xv = b.negate().divide(a.multiply(TWO, MC), MC)
        val vertex = point(xv, delta.negate().divide(fourA, MC))
        val focus = point(xv, BigDecimal.ONE.subtract(delta, MC).divide(fourA, MC))
        val directrix = tidy(BigDecimal.ONE.add(delta, MC).negate().divide(fourA, MC))
        val roots = when (val s = QuadraticEquation.solve(a, b, c)) {
            is QuadraticSolution.TwoReal -> listOf(s.x2, s.x1)
            is QuadraticSolution.DoubleRoot -> listOf(s.x)
            else -> emptyList()
        }.map(::tidy)
        return Parabola(vertex, focus, directrix, a.signum() > 0, roots, tidy(c))
    }

    /** null se a² o b² non sono positivi. */
    fun ellipse(a2: BigDecimal, b2: BigDecimal): Ellipse? {
        if (a2.signum() <= 0 || b2.signum() <= 0 || isZero(a2) || isZero(b2)) return null
        val a = tidy(MathSupport.sqrt(a2))
        val b = tidy(MathSupport.sqrt(b2))
        val c = tidy(MathSupport.sqrt(a2.subtract(b2, MC).abs()))
        val major = a.max(b)
        return Ellipse(a, b, c, a2 >= b2, tidy(c.divide(major, MC)))
    }

    /**
     * x²/p − y²/q = k (k ≠ 0, di solito ±1): si divide per |k|, così a² = p·|k| e b² = q·|k|.
     * null se p o q non sono positivi o se k = 0.
     */
    fun hyperbola(p: BigDecimal, q: BigDecimal, k: BigDecimal): Hyperbola? {
        if (p.signum() <= 0 || q.signum() <= 0 || isZero(p) || isZero(q) || isZero(k)) return null
        val a2 = p.multiply(k.abs(), MC)
        val b2 = q.multiply(k.abs(), MC)
        val a = tidy(MathSupport.sqrt(a2))
        val b = tidy(MathSupport.sqrt(b2))
        val c = tidy(MathSupport.sqrt(a2.add(b2, MC)))
        val fociOnX = k.signum() > 0
        return Hyperbola(a, b, c, fociOnX, tidy(c.divide(if (fociOnX) a else b, MC)), tidy(b.divide(a, MC)))
    }

    fun parabolaConic(a: BigDecimal, b: BigDecimal, c: BigDecimal) = Conic(a, BigDecimal.ZERO, b, BigDecimal.ONE.negate(), c)

    fun circleConic(circle: Circle) = Conic(BigDecimal.ONE, BigDecimal.ONE, circle.a, circle.b, circle.c)

    /** x²/p + y²/q = 1 moltiplicata per p·q: q·x² + p·y² − p·q = 0. */
    fun ellipseConic(p: BigDecimal, q: BigDecimal) = Conic(q, p, BigDecimal.ZERO, BigDecimal.ZERO, p.multiply(q, MC).negate())

    /** x²/p − y²/q = k moltiplicata per p·q: q·x² − p·y² − k·p·q = 0. */
    fun hyperbolaConic(p: BigDecimal, q: BigDecimal, k: BigDecimal) =
        Conic(q, p.negate(), BigDecimal.ZERO, BigDecimal.ZERO, k.multiply(p, MC).multiply(q, MC).negate())

    /** Le soluzioni reali di a·t² + b·t + c = 0 (di primo grado se a è trascurabile), con una sola se doppia. */
    private fun realRoots(a: BigDecimal, b: BigDecimal, c: BigDecimal): Pair<List<BigDecimal>, Boolean> {
        val scale = a.abs().max(b.abs()).max(c.abs())
        if (a.abs() <= scale.multiply(BigDecimal("1E-25"))) {
            if (isZero(b)) return emptyList<BigDecimal>() to false
            return listOf(tidy(c.negate().divide(b, MC))) to false
        }
        return when (val s = QuadraticEquation.solve(a, b, c)) {
            is QuadraticSolution.TwoReal -> listOf(s.x2, s.x1).map(::tidy) to false
            is QuadraticSolution.DoubleRoot -> listOf(tidy(s.x)) to true
            else -> emptyList<BigDecimal>() to false
        }
    }

    /** Retta e conica: si sostituisce y = mx + q (o x = k) e si guarda l'equazione di secondo grado che resta. */
    fun lineAndConic(conic: Conic, r: StraightLine): LineMeetsConic {
        val points: List<Point>
        val double: Boolean
        if (r.vertical) {
            val k = r.verticalX
            val (ys, d) = realRoots(conic.b, conic.e, conic.a.multiply(k, MC).multiply(k, MC).add(conic.d.multiply(k, MC), MC).add(conic.f, MC))
            points = ys.map { Point(k, it) }
            double = d
        } else {
            val m = r.slope!!
            val q = r.intercept!!
            val (xs, d) = realRoots(
                conic.a.add(conic.b.multiply(m, MC).multiply(m, MC), MC),
                conic.d.add(conic.b.multiply(m, MC).multiply(q, MC).multiply(TWO, MC), MC).add(conic.e.multiply(m, MC), MC),
                conic.b.multiply(q, MC).multiply(q, MC).add(conic.e.multiply(q, MC), MC).add(conic.f, MC),
            )
            points = xs.map { point(it, m.multiply(it, MC).add(q, MC)) }
            double = d
        }
        return when {
            points.isEmpty() -> LineMeetsConic.External
            double -> LineMeetsConic.Tangent(points.single())
            else -> LineMeetsConic.Secant(points)
        }
    }

    /**
     * Tangenti da P. Se P sta sulla conica, la tangente è perpendicolare al gradiente (2Ax₀ + D; 2By₀ + E).
     * Altrimenti le rette y − y₀ = m(x − x₀) incontrano la conica in un'equazione di secondo grado in x, il cui
     * Δ è di secondo grado in m (i termini in m³ e m⁴ si annullano): Δ(m) = 0 dà le pendenze. Le rette verticali
     * x = x₀ si controllano a parte.
     */
    fun tangents(conic: Conic, p: Point): Tangents {
        val value = conic.at(p)
        val scale = listOf(conic.a, conic.b, conic.d, conic.e, conic.f).maxOf { it.abs() }
            .multiply(p.x.abs().max(p.y.abs()).max(BigDecimal.ONE).pow(2), MC)
        if (value.abs() <= scale.multiply(BigDecimal("1E-25"))) {
            val gx = conic.a.multiply(p.x, MC).multiply(TWO, MC).add(conic.d, MC)
            val gy = conic.b.multiply(p.y, MC).multiply(TWO, MC).add(conic.e, MC)
            val line = StraightLine(tidy(gx), tidy(gy), tidy(gx.multiply(p.x, MC).add(gy.multiply(p.y, MC), MC).negate()))
            return Tangents(true, listOf(line to p))
        }
        // Coefficienti della retta per P con pendenza m, sostituita nella conica: α(m)x² + β(m)x + γ(m) = 0.
        fun coefficients(m: BigDecimal): Triple<BigDecimal, BigDecimal, BigDecimal> {
            val q = p.y.subtract(m.multiply(p.x, MC), MC)
            return Triple(
                conic.a.add(conic.b.multiply(m, MC).multiply(m, MC), MC),
                conic.d.add(conic.b.multiply(m, MC).multiply(q, MC).multiply(TWO, MC), MC).add(conic.e.multiply(m, MC), MC),
                conic.b.multiply(q, MC).multiply(q, MC).add(conic.e.multiply(q, MC), MC).add(conic.f, MC),
            )
        }
        fun delta(m: BigDecimal): BigDecimal {
            val (a, b, c) = coefficients(m)
            return b.multiply(b, MC).subtract(FOUR.multiply(a, MC).multiply(c, MC), MC)
        }
        val d0 = delta(BigDecimal.ZERO)
        val d1 = delta(BigDecimal.ONE)
        val dm = delta(BigDecimal.ONE.negate())
        val c2 = d1.add(dm, MC).divide(TWO, MC).subtract(d0, MC)
        val c1 = d1.subtract(dm, MC).divide(TWO, MC)
        val lines = ArrayList<Pair<StraightLine, Point>>()
        for (m in realRoots(c2, c1, d0).first) {
            val (a, b, _) = coefficients(m)
            // Parallela all'asse della parabola o a un asintoto: incontra la conica in un punto solo, ma non è tangente.
            if (a.abs() <= scale.multiply(BigDecimal("1E-25"))) continue
            val x = b.negate().divide(a.multiply(TWO, MC), MC)
            val touch = point(x, m.multiply(x.subtract(p.x, MC), MC).add(p.y, MC))
            lines += StraightLine(m, BigDecimal.ONE.negate(), tidy(p.y.subtract(m.multiply(p.x, MC), MC))) to touch
        }
        // x = x₀: B·y² + E·y + (A·x₀² + D·x₀ + F) = 0 con una soluzione doppia.
        if (!isZero(conic.b)) {
            val rest = conic.a.multiply(p.x, MC).multiply(p.x, MC).add(conic.d.multiply(p.x, MC), MC).add(conic.f, MC)
            val (ys, double) = realRoots(conic.b, conic.e, rest)
            if (double) lines += StraightLine(BigDecimal.ONE, BigDecimal.ZERO, tidy(p.x.negate())) to Point(tidy(p.x), ys.single())
        }
        return Tangents(false, lines)
    }

    /** Dall'equazione x² + y² + ax + by + c = 0: C = (−a/2; −b/2), r² = a²/4 + b²/4 − c. */
    fun circle(a: BigDecimal, b: BigDecimal, c: BigDecimal): Circle {
        val center = point(a.negate().divide(TWO, MC), b.negate().divide(TWO, MC))
        val r2 = center.x.multiply(center.x, MC).add(center.y.multiply(center.y, MC), MC).subtract(c, MC)
        return Circle(tidy(a), tidy(b), tidy(c), center, tidy(r2))
    }

    /** Da centro e raggio (r > 0): a = −2xC, b = −2yC, c = xC² + yC² − r². null se r ≤ 0. */
    fun circle(center: Point, radius: BigDecimal): Circle? {
        if (radius.signum() <= 0) return null
        val r2 = radius.multiply(radius, MC)
        val c = center.x.multiply(center.x, MC).add(center.y.multiply(center.y, MC), MC).subtract(r2, MC)
        return Circle(tidy(center.x.multiply(TWO, MC).negate()), tidy(center.y.multiply(TWO, MC).negate()), tidy(c), center, tidy(r2))
    }
}
