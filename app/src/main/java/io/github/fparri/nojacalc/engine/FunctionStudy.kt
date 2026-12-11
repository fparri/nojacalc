package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Quanto ci si può fidare di un risultato dello studio di funzione:
 * - [RELIABLE]: risultato supportato da un controllo strutturale limitato;
 * - [APPROXIMATE]: trovato numericamente, preciso ma non garantito (confini del dominio, flessi, asintoti verticali);
 * - [RISKY]: stimato con valori molto grandi di x, da controllare con i limiti (asintoti orizzontali e obliqui).
 */
enum class Reliability { RELIABLE, APPROXIMATE, RISKY }

enum class Parity { EVEN, ODD, NONE }

/** Un punto notevole del grafico (massimo, minimo, flesso). */
data class StudyPoint(val x: BigDecimal, val y: BigDecimal)

/** Asintoto: verticale x = [x], oppure y = [m]x + [q] (orizzontale se m = 0) verso [side] (−1, +1 o 0 per entrambi). */
sealed interface Asymptote {
    data class Vertical(val x: BigDecimal) : Asymptote
    data class Line(val m: BigDecimal, val q: BigDecimal, val side: Int) : Asymptote
}

/**
 * Risultato dello studio di f in [from, to]. Gli insiemi usano −∞ e +∞ per i tratti che arrivano agli
 * estremi dell'intervallo studiato (si legge: "nell'intervallo studiato").
 */
data class FunctionStudyResult(
    val from: BigDecimal,
    val to: BigDecimal,
    val domain: SolutionSet,
    val domainReliability: Reliability,
    /** null se l'intervallo non è simmetrico rispetto a 0 (non si può dire). */
    val parity: Parity?,
    val yIntercept: BigDecimal?,
    val zeros: List<BigDecimal>,
    /** True se gli zeri sono più di quelli mostrati (la ricerca si ferma a 20). */
    val zerosTruncated: Boolean,
    val positive: SolutionSet,
    val negative: SolutionSet,
    val increasing: SolutionSet,
    val decreasing: SolutionSet,
    val maxima: List<StudyPoint>,
    val minima: List<StudyPoint>,
    val convex: SolutionSet,
    val concave: SolutionSet,
    val inflections: List<StudyPoint>,
    val vertical: List<BigDecimal>,
    val lines: List<Asymptote.Line>,
    val holes: List<StudyPoint> = emptyList(),
)

/**
 * Studio di funzione numerico: dominio, simmetrie, intersezioni, segno, crescenza, massimi e minimi,
 * concavità e flessi, asintoti. Prima si campiona con il calcolo veloce in double, poi ogni punto
 * trovato si raffina a 34 cifre. Può richiedere qualche secondo: va fatto fuori dal thread principale.
 */
object FunctionStudy {
    private val MC = MathSupport.MC
    private val WORK = BigMath.WORK
    private val TWO = BigDecimal(2)
    private const val SAMPLES = 800

    fun study(f: UserFunction, from: BigDecimal, to: BigDecimal): FunctionStudyResult {
        val low = from.min(to)
        val high = from.max(to)
        if (low.compareTo(high) == 0) throw CalcException(CalcError.UNDEFINED)
        val fast = f.fast()
        val step = high.subtract(low, WORK).divide(BigDecimal(SAMPLES), WORK)
        val xs = List(SAMPLES + 1) { low.add(step.multiply(BigDecimal(it), WORK), WORK) }
        val ys = f.analysisSamples(xs, fast)

        // ---------------------------------------------------------------- dominio e poli
        val boundaries = ArrayList<Pair<BigDecimal, Boolean>>() // (punto, appartiene al dominio)
        val poles = ArrayList<BigDecimal>()
        for (i in 0 until SAMPLES) {
            val a = ys[i].isFinite()
            val b = ys[i + 1].isFinite()
            when {
                a && !b -> if (f.atOrNull(xs[i]) != null && f.atOrNull(xs[i+1]) == null) boundaries += boundary(f, xs[i], xs[i + 1])
                !a && b -> if (f.atOrNull(xs[i+1]) != null && f.atOrNull(xs[i]) == null) boundaries += boundary(f, xs[i + 1], xs[i])
                a && b -> pole(f, xs[i], xs[i + 1], ys[i], ys[i + 1])?.let { poles += it }
            }
        }
        // Poli di ordine pari (1/x²): massimi di |f| senza cambio di segno. Tra due campioni |f| può restare
        // modesta (1/(3x−1)² vale "solo" 1600 accanto a 1/3), quindi niente soglia: decide diverges().
        for (i in 1 until SAMPLES) {
            val y = abs(ys[i])
            if (!y.isFinite() || !ys[i - 1].isFinite() || !ys[i + 1].isFinite()) continue
            if (y > abs(ys[i - 1]) && y >= abs(ys[i + 1])) {
                evenPole(f, fast, xs[i - 1], xs[i + 1])?.let { p -> if (poles.none { near(it, p, step) }) poles += p }
            }
        }
        // Condizioni di esistenza affini: anche un buco o un intervallo stretto tra campioni.
        for (candidate in PolynomialCheck.domainCandidates(f.root, f.variables)) {
            val x = candidate.x
            if (x < low || x > high) continue
            val defined = !candidate.excluded && f.atOrNull(x) != null
            val h = x.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-12"))
            // Una radice di una potenza ordinaria non è necessariamente una frontiera.
            if (defined && f.atOrNull(x.subtract(h)) != null && f.atOrNull(x.add(h)) != null) continue
            boundaries.removeAll { it.first.subtract(x).abs() <= x.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-22")) }
            boundaries += x to defined
        }
        val domainPieces = domain(f, low, high, boundaries, poles)
        val domainReliability = if (boundaries.isEmpty() && poles.isEmpty() &&
            f.polynomial != null && ys.all { it.isFinite() })
            Reliability.RELIABLE else Reliability.APPROXIMATE
        // Poli e confini del dominio: lì segno, crescenza e concavità possono cambiare senza uno zero.
        val barriers = poles + boundaries.map { it.first }

        // ---------------------------------------------------------------- simmetrie e intersezioni
        val parity = if (low.compareTo(high.negate()) == 0 && barriers.any { x ->
            fun excludedAt(t: BigDecimal) = boundaries.any { !it.second && it.first.compareTo(t) == 0 } || f.atOrNull(t) == null
            excludedAt(x) != excludedAt(x.negate())
        }) Parity.NONE else parity(f, low, high)
        val zero = BigDecimal.ZERO
        val yIntercept = if (zero in low..high) f.atOrNull(zero) else null
        val zeroSearch = FunctionAnalysis.findZeros(f, low, high)
        val boundaryZeros = boundaries.filter { it.second && f.atOrNull(it.first)?.signum() == 0 }.map { it.first }
        val allZeros = (zeroSearch.zeros + boundaryZeros).filter { z -> poles.none { near(it, z, step) } && boundaries.none { !it.second && it.first.compareTo(z) == 0 } }
            .distinctBy { it.stripTrailingZeros() }.sorted()
        val zeros = allZeros.take(20)

        // ---------------------------------------------------------------- segno
        val breaks = (zeros + barriers).sorted()
        val sign = signs(domainPieces, breaks, low, high) { x -> f.atOrNull(x)?.signum() }

        // ---------------------------------------------------------------- derivata prima
        val d1: (BigDecimal) -> BigDecimal? = { x -> try { FunctionAnalysis.derivative(f, x) } catch (_: CalcException) { null } catch (_: ArithmeticException) { null } }
        val fastD1: (Double) -> Double = { x ->
            val h = 1e-6 * maxOf(1.0, abs(x))
            (fast(x + h) - fast(x - h)) / (2 * h)
        }
        val stationary = changes(xs, fastD1, d1, barriers, step)
        val d1Breaks = (stationary + barriers).sorted()
        val growth = signs(domainPieces, d1Breaks, low, high) { x -> d1(x)?.signum() }
        val maxima = ArrayList<StudyPoint>()
        val minima = ArrayList<StudyPoint>()
        for (x in stationary) {
            val y = f.atOrNull(x) ?: continue
            val before = d1(x.subtract(step.divide(BigDecimal(4), WORK), WORK))?.signum() ?: continue
            val after = d1(x.add(step.divide(BigDecimal(4), WORK), WORK))?.signum() ?: continue
            if (before > 0 && after < 0) maxima += StudyPoint(x, tidy(y))
            if (before < 0 && after > 0) minima += StudyPoint(x, tidy(y))
        }

        // ---------------------------------------------------------------- derivata seconda
        val d2: (BigDecimal) -> BigDecimal? = { x -> secondDerivative(f, x) }
        val fastD2: (Double) -> Double = { x ->
            val h = 1e-4 * maxOf(1.0, abs(x))
            (fast(x + h) - 2 * fast(x) + fast(x - h)) / (h * h)
        }
        val flexes = changes(xs, fastD2, d2, barriers, step).filter { x -> f.atOrNull(x) != null }
        val d2Breaks = (flexes + barriers).sorted()
        val curvature = signs(domainPieces, d2Breaks, low, high) { x -> d2(x)?.signum() }
        val inflections = flexes.mapNotNull { x -> f.atOrNull(x)?.let { y ->
            // Una quota piccola non basta: uno zero vicino deve essere corroborato dai segni.
            val delta = x.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-20"))
            val before = f.atOrNull(x.subtract(delta, WORK))
            val after = f.atOrNull(x.add(delta, WORK))
            val crosses = before != null && after != null && before.signum() * after.signum() <= 0
            StudyPoint(x, if (crosses && y.abs() <= before!!.abs().max(after!!.abs())) BigDecimal.ZERO else tidy(y))
        } }

        // ---------------------------------------------------------------- asintoti
        val vertical = (poles + boundaries.filter { !it.second }.map { it.first }.filter { diverges(f, it) })
            .sorted()
            .fold(ArrayList<BigDecimal>()) { list, x -> if (list.none { near(it, x, step) }) list += x; list }
        // Pallino vuoto soltanto quando entrambi i limiti numerici finiti concordano.
        val holes = boundaries.filter { !it.second && vertical.none { v -> near(v, it.first, step) } }.mapNotNull { (x, _) ->
            val l = FunctionLimits.limit(f, x, LimitSide.LEFT) as? LimitResult.Value ?: return@mapNotNull null
            val r = FunctionLimits.limit(f, x, LimitSide.RIGHT) as? LimitResult.Value ?: return@mapNotNull null
            if (l.reliability == Reliability.RISKY || r.reliability == Reliability.RISKY ||
                l.value.subtract(r.value).abs() > l.value.abs().max(r.value.abs()).multiply(BigDecimal("1E-12"))) null
            else StudyPoint(x, l.value.add(r.value, WORK).divide(TWO, MC))
        }
        val lines = ArrayList<Asymptote.Line>()
        // Verso +∞ e −∞, solo se il dominio arriva fino all'estremo dell'intervallo studiato.
        val right = if (domainPieces.lastOrNull()?.high == null) lineAt(f, 1) else null
        val left = if (domainPieces.firstOrNull()?.low == null) lineAt(f, -1) else null
        if (left != null && right != null && left.m.compareTo(right.m) == 0 && left.q.compareTo(right.q) == 0) {
            lines += Asymptote.Line(left.m, left.q, 0)
        } else {
            listOfNotNull(left, right).forEach { lines += it }
        }

        return FunctionStudyResult(
            from = low,
            to = high,
            domain = SolutionSet(domainPieces),
            domainReliability = domainReliability,
            parity = parity,
            yIntercept = yIntercept?.let(::tidy),
            zeros = zeros,
            zerosTruncated = zeroSearch.truncated || allZeros.size > 20,
            positive = sign.first,
            negative = sign.second,
            increasing = growth.first,
            decreasing = growth.second,
            maxima = maxima,
            minima = minima,
            convex = curvature.first,
            concave = curvature.second,
            inflections = inflections,
            vertical = vertical,
            lines = lines,
            holes = holes,
        )
    }

    // -------------------------------------------------------------------- dominio

    /** Confine del dominio tra [inside] (definita) e [outside] (non definita), per bisezione a 34 cifre. */
    private fun boundary(f: UserFunction, inside: BigDecimal, outside: BigDecimal): Pair<BigDecimal, Boolean> {
        var a = inside
        var b = outside
        repeat(110) {
            val mid = a.add(b, WORK).divide(TWO, WORK)
            if (f.atOrNull(mid) != null) a = mid else b = mid
        }
        val point = clean(a)
        return point to (f.atOrNull(point) != null)
    }

    /**
     * Polo tra due campioni definiti con segni opposti: lo zero "finto" che lo strumento degli zeri scarta.
     * Si cerca per bisezione sul segno e si conferma che |f| cresce senza limite.
     */
    private fun pole(f: UserFunction, a: BigDecimal, b: BigDecimal, ya: Double, yb: Double): BigDecimal? {
        if (ya == 0.0 || yb == 0.0 || (ya > 0) == (yb > 0)) return null
        if (f.polynomial != null) return null // nessun polo polinomiale nel sottoinsieme strutturale
        var lo = a
        var hi = b
        val loSign = ya > 0
        repeat(110) {
            val mid = lo.add(hi, WORK).divide(TWO, WORK)
            val y = f.atOrNull(mid)
            when {
                y == null -> return clean(mid) // non definita proprio nel polo
                (y.signum() > 0) == loSign -> lo = mid
                else -> hi = mid
            }
        }
        val x = clean(lo.add(hi, WORK).divide(TWO, WORK))
        return x.takeIf { diverges(f, it) }
    }

    /**
     * Polo di ordine pari tra [a] e [b]: massimo di |f| (ricerca ternaria) dove |f| esplode.
     * Prima in double (veloce, per scartare i massimi normali), poi a 34 cifre attorno alla stima,
     * così 1/(3x−1)² dà x = 1/3 e 1/(x²−2)² dà ±√2 invece di 15 cifre approssimate.
     */
    private fun evenPole(f: UserFunction, fast: (Double) -> Double, a: BigDecimal, b: BigDecimal): BigDecimal? {
        var lo = a.toDouble()
        var hi = b.toDouble()
        repeat(200) {
            val m1 = lo + (hi - lo) / 3
            val m2 = hi - (hi - lo) / 3
            val y1 = abs(fast(m1)).let { if (it.isNaN()) Double.POSITIVE_INFINITY else it }
            val y2 = abs(fast(m2)).let { if (it.isNaN()) Double.POSITIVE_INFINITY else it }
            if (y1 < y2) lo = m1 else hi = m2
        }
        val estimate = BigDecimal((lo + hi) / 2)
        if (!diverges(f, clean(estimate))) return null
        val scale = estimate.abs().max(BigDecimal.ONE)
        val radius = scale.multiply(BigDecimal("1E-9"))
        var left = estimate.subtract(radius, WORK)
        var right = estimate.add(radius, WORK)
        val stop = scale.multiply(BigDecimal("1E-28"))
        fun size(x: BigDecimal): BigDecimal? = when (val r = f.result(x)) {
            is EvalResult.Success -> r.value.abs()
            is EvalResult.Failure -> null // non definita: proprio nel polo
        }
        while (right.subtract(left, WORK) > stop) {
            val third = right.subtract(left, WORK).divide(BigDecimal(3), WORK)
            val m1 = left.add(third, WORK)
            val m2 = right.subtract(third, WORK)
            val y1 = size(m1) ?: return clean(m1)
            val y2 = size(m2) ?: return clean(m2)
            if (y1 < y2) left = m1 else right = m2
        }
        return clean(left.add(right, WORK).divide(TWO, WORK))
    }

    /** True se |f| cresce senza limite avvicinandosi a [x] da almeno un lato (o se f non vi è definita per overflow). */
    private fun diverges(f: UserFunction, x: BigDecimal): Boolean {
        val scale = x.abs().max(BigDecimal.ONE)
        return listOf(1, -1).any { side ->
            val samples = listOf("1E-3", "1E-6", "1E-9", "1E-12").map { h ->
                f.result(x.add(scale.multiply(BigDecimal(h)).multiply(BigDecimal(side)), WORK))
            }
            val values = samples.mapNotNull { (it as? EvalResult.Success)?.value?.abs() }
            // La crescita dei valori e degli incrementi deve essere relativa alla funzione, non a 10 unità assolute.
            if (values.size != samples.size) {
                // Overflow finale dopo almeno due valori finiti crescenti: evidenza numerica, non prova.
                val prefix = samples.takeWhile { it is EvalResult.Success }.map { (it as EvalResult.Success).value.abs() }
                prefix.size >= 2 && prefix.zipWithNext().all { (a,b) -> b > a } &&
                    samples.drop(prefix.size).all { it is EvalResult.Failure && it.error == CalcError.OVERFLOW }
            } else if (values.first().signum() == 0) false
            else {
                val increments = values.zipWithNext { a,b -> b.subtract(a, WORK) }
                increments.all { it.signum() > 0 } &&
                    values.last() >= values.first().multiply(TWO) &&
                    increments.zipWithNext().all { (a,b) -> b >= a.multiply(BigDecimal("0.95")) }
            }
        }
    }

    /** Tratti del dominio dentro [low, high], tra i confini trovati e senza i poli. */
    private fun domain(
        f: UserFunction,
        low: BigDecimal,
        high: BigDecimal,
        boundaries: List<Pair<BigDecimal, Boolean>>,
        poles: List<BigDecimal>,
    ): List<Interval> {
        val points = (boundaries.map { it.first } + poles).sorted()
        val cuts = (listOf(low) + points + listOf(high)).distinctBy { it.stripTrailingZeros() }.sorted()
        val pieces = ArrayList<Interval>()
        for (i in 0 until cuts.size - 1) {
            val a = cuts[i]
            val b = cuts[i + 1]
            if (a.compareTo(b) >= 0) continue
            val mid = a.add(b, WORK).divide(TWO, WORK)
            if (f.atOrNull(mid) == null) continue
            fun bound(x: BigDecimal, isEdge: Boolean): Bound? {
                if (isEdge && boundaries.none { it.first.compareTo(x) == 0 && !it.second } && f.atOrNull(x) != null) return null
                val closed = boundaries.firstOrNull { it.first.compareTo(x) == 0 }?.second == true && poles.none { it.compareTo(x) == 0 }
                return Bound(x, closed)
            }
            pieces += Interval(bound(a, a.compareTo(low) == 0), bound(b, b.compareTo(high) == 0))
        }
        // Tratti consecutivi separati da un punto del dominio si uniscono.
        val merged = ArrayList<Interval>()
        for (piece in pieces) {
            val last = merged.lastOrNull()
            if (last != null && last.high != null && piece.low != null &&
                last.high.value.compareTo(piece.low.value) == 0 && (last.high.closed || piece.low.closed)
            ) {
                merged[merged.size - 1] = Interval(last.low, piece.high)
            } else {
                merged += piece
            }
        }
        // Un dominio può contenere punti isolati, ad esempio √(−x²).
        for ((x, closed) in boundaries) {
            if (closed && merged.none { i ->
                (i.low == null || x > i.low.value || (x.compareTo(i.low.value) == 0 && i.low.closed)) &&
                    (i.high == null || x < i.high.value || (x.compareTo(i.high.value) == 0 && i.high.closed))
            }) merged += Interval(Bound(x, true), Bound(x, true))
        }
        return merged.sortedBy { it.low?.value ?: low }
    }

    // -------------------------------------------------------------------- simmetrie

    private fun parity(f: UserFunction, low: BigDecimal, high: BigDecimal): Parity? {
        if (low.compareTo(high.negate()) != 0) return null
        val reach = high.min(low.negate())
        if (reach.signum() <= 0) return null
        var even = true
        var odd = true
        var tested = 0
        for (k in 1..24) {
            val x = reach.multiply(BigDecimal(k)).divide(BigDecimal(25), WORK).add(BigDecimal("0.0123456789"), WORK)
            if (x > reach) continue
            val p = f.atOrNull(x)
            val n = f.atOrNull(x.negate())
            if ((p == null) != (n == null)) return Parity.NONE // dominio non simmetrico
            if (p == null || n == null) continue
            val tolerance = BigDecimal("1E-25").multiply(p.abs().max(n.abs()))
            if (p.subtract(n).abs() > tolerance) even = false
            if (p.add(n).abs() > tolerance) odd = false
            tested++
        }
        return when {
            tested < 5 -> null
            even && !odd -> Parity.EVEN
            odd && !even -> Parity.ODD
            even && odd -> Parity.EVEN // f = 0
            else -> Parity.NONE
        }
    }

    // -------------------------------------------------------------------- segni

    /**
     * Insiemi dove [sign] è positivo e negativo, dentro i tratti del dominio, spezzati nei punti [breaks].
     * Il segno di ogni tratto si legge nel suo punto medio a 34 cifre.
     */
    private fun signs(pieces: List<Interval>, breaks: List<BigDecimal>, low: BigDecimal, high: BigDecimal, sign: (BigDecimal) -> Int?): Pair<SolutionSet, SolutionSet> {
        val plus = ArrayList<Interval>()
        val minus = ArrayList<Interval>()
        for (piece in pieces) {
            val inner = breaks.filter { x ->
                x > (piece.low?.value ?: low) && x < (piece.high?.value ?: high)
            }.distinct()
            val lows = listOf(piece.low) + inner.map { Bound(it, false) }
            val highs = inner.map { Bound(it, false) } + listOf(piece.high)
            for (i in lows.indices) {
                val a = lows[i]
                val b = highs[i]
                val test = (a?.value ?: low).add(b?.value ?: high, WORK).divide(TWO, WORK)
                val s = sign(test) ?: continue
                if (s == 0) continue
                // Gli estremi interni sono zeri o punti esclusi: aperti. Un estremo chiuso del dominio resta
                // chiuso solo se lì il segno è lo stesso del tratto (√x in 0 vale 0: non è positiva).
                fun keep(bound: Bound?, edge: Boolean) =
                    bound?.let { Bound(it.value, it.closed && edge && sign(it.value) == s) }
                val interval = Interval(keep(a, i == 0), keep(b, i == lows.size - 1))
                if (s > 0) plus += interval else minus += interval
            }
        }
        return SolutionSet(plus) to SolutionSet(minus)
    }

    /**
     * Punti dove g cambia segno: cercati con la stima veloce [fastG] sui campioni, confermati con [exactG]
     * a 34 cifre (così il rumore di una stima vicina a zero, come f″ di una retta, non conta) e raffinati.
     * Se il raffinamento non riesce (spigolo, come |x| in 0) si tiene il punto trovato per bisezione.
     */
    private fun changes(
        xs: List<BigDecimal>,
        fastG: (Double) -> Double,
        exactG: (BigDecimal) -> BigDecimal?,
        barriers: List<BigDecimal>,
        step: BigDecimal,
    ): List<BigDecimal> {
        val signs = xs.map { x -> fastG(x.toDouble()).let { if (it.isFinite()) it.compareTo(0.0).coerceIn(-1, 1) else 0 } }
        val found = ArrayList<BigDecimal>()
        var previous = -1
        for (i in xs.indices) {
            if (signs[i] == 0) continue
            val start = previous
            previous = i
            if (start < 0 || signs[start] == signs[i]) continue
            val a = xs[start]
            val b = xs[i]
            if (barriers.any { it >= a.subtract(step, WORK) && it <= b.add(step, WORK) }) continue
            // Conferma a 34 cifre: segni opposti e non nulli agli estremi.
            val ea = exactG(a)?.signum()
            val eb = exactG(b)?.signum()
            if (ea != null && eb != null) {
                if (ea == eb) continue // rumore della stima veloce (f″ di una retta, per esempio)
                if (ea == 0 || eb == 0) {
                    // Zero esatto su un campione: vale se a sinistra e a destra il segno cambia davvero.
                    val p = if (ea == 0) a else b
                    val delta = step.divide(TWO, WORK)
                    val left = exactG(p.subtract(delta, WORK))?.signum()
                    val right = exactG(p.add(delta, WORK))?.signum()
                    if (left != null && right != null && left != 0 && right != 0 && left != right && found.none { near(it, p, step) }) {
                        found += clean(p)
                    }
                    continue
                }
            }
            val root = NumericSolver.rootBetween(exactG, a, b) ?: run {
                var lo = a.toDouble()
                var hi = b.toDouble()
                val loSign = signs[start]
                repeat(80) {
                    val mid = (lo + hi) / 2
                    if (fastG(mid).compareTo(0.0).coerceIn(-1, 1) == loSign) lo = mid else hi = mid
                }
                // Trovato in double: 13 cifre al massimo.
                val mid = (lo + hi) / 2
                if (abs(mid) < 1e-13 * maxOf(1.0, abs(a.toDouble()))) BigDecimal.ZERO else BigDecimal(mid).round(MathContext(13))
            }
            val x = clean(root)
            if (found.none { near(it, x, step) }) found += x
        }
        return found
    }

    /**
     * f″(x) con differenze centrali ed estrapolazione di Richardson su h, h/2, h/4 (errore dell'ordine di h⁶):
     * circa 22 cifre corrette, abbastanza per riconoscere i flessi esatti (x = √3, y = −5/9).
     * Sotto il rumore di calcolo vale 0 (f″ di una retta). null dove non si può calcolare.
     */
    private fun secondDerivative(f: UserFunction, x: BigDecimal): BigDecimal? {
        val center = f.atOrNull(x) ?: return null
        fun d(h: BigDecimal): BigDecimal? {
            val plus = f.atOrNull(x.add(h, WORK)) ?: return null
            val minus = f.atOrNull(x.subtract(h, WORK)) ?: return null
            return plus.subtract(center.multiply(TWO), WORK).add(minus, WORK).divide(h.multiply(h, WORK), WORK)
        }
        val h = x.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-4"))
        val d1 = d(h) ?: return null
        val d2 = d(h.divide(TWO)) ?: return null
        val d3 = d(h.divide(BigDecimal(4))) ?: return null
        val r1 = BigDecimal(4).multiply(d2).subtract(d1).divide(BigDecimal(3), WORK)
        val r2 = BigDecimal(4).multiply(d3).subtract(d2).divide(BigDecimal(3), WORK)
        val value = BigDecimal(16).multiply(r2).subtract(r1).divide(BigDecimal(15), WORK)
        val noise = center.abs().multiply(BigDecimal("1E-22"))
        return if (value.abs() < noise) BigDecimal.ZERO else value
    }

    // -------------------------------------------------------------------- asintoti orizzontali e obliqui

    /**
     * Retta y = mx + q a cui f si avvicina per x → ±∞ ([side]), stimata con x = 10⁶, 10⁹, 10¹²:
     * m e q devono stabilizzarsi. Rischioso per natura (convergenze lente, oscillazioni): null se i
     * valori non si stabilizzano.
     */
    private fun lineAt(f: UserFunction, side: Int): Asymptote.Line? {
        val points = listOf("1E6", "1E9", "1E12").map { BigDecimal(it).multiply(BigDecimal(side)) }
        // Per un quoziente polinomiale, divisione dei termini principali (nessuna soglia assoluta).
        val quotient = f.root as? Expr.Quotient
        if (quotient != null) {
            val a = PolynomialCheck.coefficients(quotient.left, f.variables)
            val b = PolynomialCheck.coefficients(quotient.right, f.variables)
            if (a != null && b != null && b.last().signum() != 0 && b.size > 1) {
                val degree = a.size - b.size
                if (degree > 1) return null
                if (a.all { it.signum() == 0 }) return null
                if (degree < 0) return Asymptote.Line(BigDecimal.ZERO, BigDecimal.ZERO, side)
                val leading = a.last().divide(b.last(), WORK)
                val m = if (degree == 1) leading else BigDecimal.ZERO
                val q = if (degree == 0) leading else a[a.lastIndex-1]
                    .subtract(m.multiply(b[b.lastIndex-1], WORK), WORK).divide(b.last(), WORK)
                val coincident = a.indices.all { i ->
                    a[i].compareTo(b.getOrElse(i) { BigDecimal.ZERO }.multiply(q)
                        .add(b.getOrElse(i-1) { BigDecimal.ZERO }.multiply(m))) == 0
                }
                return if (coincident) null else Asymptote.Line(m.round(MC).stripTrailingZeros(), q.round(MC).stripTrailingZeros(), side)
            }
        }
        val values = points.map { f.atOrNull(it) ?: return null }
        fun slope(i: Int, j: Int) = values[j].subtract(values[i], WORK).divide(points[j].subtract(points[i], WORK), WORK)
        val m1 = slope(0, 1)
        val m2 = slope(1, 2)
        // Stima separata per pendenza e quota: non usare l'unità come pavimento.
        // Se due stime decrescono nettamente si propone zero, sempre come risultato numerico da verificare.
        fun stableOrDecaying(first: BigDecimal, second: BigDecimal): BigDecimal? {
            val scale = first.abs().max(second.abs())
            if (first.subtract(second, WORK).abs() <= scale.multiply(BigDecimal("1E-5")))
                return round(second)
            if (first.signum() != 0 && second.abs() <= first.abs().movePointLeft(2)) return BigDecimal.ZERO
            return null
        }
        val m = stableOrDecaying(m1, m2) ?: return null
        val q1 = values[1].subtract(m.multiply(points[1], WORK), WORK)
        val q2 = values[2].subtract(m.multiply(points[2], WORK), WORK)
        val q = stableOrDecaying(q1, q2) ?: return null
        // Una retta non ha asintoti: f coincide già con y = mx + q (si controlla vicino all'origine).
        val exact = listOf("1.37", "2.91", "4.53").all { t ->
            val x = BigDecimal(t).multiply(BigDecimal(side))
            val y = f.atOrNull(x) ?: return@all false
            val line = m.multiply(x, WORK).add(q, WORK)
            y.subtract(line, WORK).abs() <= BigDecimal("1E-20").multiply(y.abs().max(line.abs()))
        }
        return if (exact) null else Asymptote.Line(m, q, side)
    }

    // -------------------------------------------------------------------- utilità

    /** Pendenza e quota di un asintoto: 10 cifre significative (le stime ai grandi x non danno di più). */
    private fun round(x: BigDecimal): BigDecimal {
        return x.round(MathContext(10, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    }

    /** Toglie il rumore delle ultime cifre dei punti trovati per bisezione o con il risolutore. */
    private fun clean(x: BigDecimal): BigDecimal {
        if (x.abs() < BigDecimal("1E-24")) return BigDecimal.ZERO
        return x.round(MathContext(26, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    }

    private fun tidy(y: BigDecimal): BigDecimal {
        return y.round(MathContext(22, RoundingMode.HALF_EVEN)).stripTrailingZeros()
    }

    private fun near(a: BigDecimal, b: BigDecimal, step: BigDecimal) = a.subtract(b, WORK).abs() <= step.divide(BigDecimal(100), WORK)
}
