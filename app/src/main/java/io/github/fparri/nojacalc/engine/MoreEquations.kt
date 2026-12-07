package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger

/** Risultato di un'equazione scritta per intero, come sul quaderno. */
sealed interface FreeSolution {
    /** Soluzioni reali trovate, dalla più piccola; [truncated] se ce n'erano più di quelle mostrate. */
    data class Roots(val roots: List<BigDecimal>, val truncated: Boolean, val structural: Boolean = false,
                     val checks: List<Pair<BigDecimal?, BigDecimal?>> = emptyList()) : FreeSolution

    /** I due membri sono uguali per ogni x in cui sono definiti. */
    data object Identity : FreeSolution

    /** I campioni coincidono, ma non costituiscono una dimostrazione. */
    data object PossibleIdentity : FreeSolution
}

/**
 * Equazione in x con i due membri scritti liberamente (`3(x−2) = x/2 + 1`, `√(x+3) = x − 3`, `2^x = 8`).
 * Gli zeri di primo membro − secondo membro si cercano numericamente su tratti sempre più ampi fino a ±10⁶
 * (la stessa ricerca degli zeri delle funzioni) e si raffinano a 34 cifre: un numero "bello" esce in forma
 * esatta come nel resto dell'app. Non è calcolo simbolico: si controllano le soluzioni, non i passaggi.
 */
object FreeEquation {
    const val MAX_ROOTS = 20

    /** Tratti di ricerca: fitti vicino a 0, dove stanno quasi tutte le soluzioni degli esercizi. */
    private val EDGES = listOf("0", "10", "100", "1E3", "1E4", "1E5", "1E6").map(::BigDecimal)

    /** Valore massimo cercato: −LIMIT ≤ x ≤ LIMIT. */
    val LIMIT: BigDecimal = EDGES.last()

    /** [isCancelled]: true interrompe la ricerca con [Cancelled] (l'utente ha cambiato l'equazione). */
    fun solve(
        left: String,
        right: String,
        angleUnit: AngleUnit,
        variables: Map<Char, BigDecimal> = emptyMap(),
        isCancelled: () -> Boolean = { false },
    ): FreeSolution {
        val l = left.ifEmpty { "0" }
        val r = right.ifEmpty { "0" }
        val h = UserFunction("($l)-($r)", angleUnit, variables, isCancelled)
        val polynomial = PolynomialCheck.coefficients(h.root, variables)
        if (polynomial != null && polynomial.all { it.signum() == 0 }) return FreeSolution.Identity
        val lhs = UserFunction(l, angleUnit, variables, isCancelled)
        val rhs = UserFunction(r, angleUnit, variables, isCancelled)
        fun checked(roots: List<BigDecimal>, truncated: Boolean, structural: Boolean) = FreeSolution.Roots(
            roots, truncated, structural, roots.map { lhs.atOrNull(it) to rhs.atOrNull(it) })
        if (polynomial != null) PolynomialCheck.realRoots(polynomial)?.let { return checked(it, false, true) }
        if (polynomial == null && isPossibleIdentity(h)) return FreeSolution.PossibleIdentity
        val pieces = buildList {
            add(EDGES[1].negate() to EDGES[1])
            for (k in 1 until EDGES.size - 1) {
                add(EDGES[k] to EDGES[k + 1])
                add(EDGES[k + 1].negate() to EDGES[k].negate())
            }
        }
        val found = ArrayList<BigDecimal>()
        var truncated = false
        for ((a, b) in pieces) {
            // Dal tratto più vicino a 0 verso l'esterno: trovate abbastanza soluzioni, ci si ferma.
            if (found.size > MAX_ROOTS) {
                truncated = true
                break
            }
            val search = FunctionAnalysis.findZeros(h, a, b, MAX_ROOTS)
            truncated = truncated || search.truncated
            for (z in search.zeros) {
                // Gli estremi in comune tra due tratti non contano due volte.
                val tolerance = z.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-20"))
                if (found.none { it.subtract(z).abs() <= tolerance }) found += z
            }
        }
        // Se sono troppe (sin x = 1/2) si tengono le più vicine a 0, poi in ordine.
        val shown = found.sortedBy { it.abs() }.take(MAX_ROOTS).sortedWith(Comparator { x, y -> x.compareTo(y) })
        return checked(shown, truncated || found.size > MAX_ROOTS, false)
    }

    /** Coincidenza nei punti di prova: solo indizio, mai identità dimostrata. */
    private fun isPossibleIdentity(h: UserFunction): Boolean {
        val probes = listOf("-7.31", "-2.17", "-0.613", "0.389", "1.7", "3.14159", "5.83", "12.9", "47.3").map(::BigDecimal)
        val values = probes.mapNotNull { h.atOrNull(it) }
        return values.size >= 5 && values.all { it.signum() == 0 }
    }
}

/** Retta per due punti A e B. */
sealed interface LineThroughPoints {
    /** y = mx + q. */
    data class Sloped(val m: BigDecimal, val q: BigDecimal) : LineThroughPoints

    /** x = k: la pendenza non esiste. */
    data class Vertical(val x: BigDecimal) : LineThroughPoints

    companion object {
        /** null se A e B coincidono (per un punto passano infinite rette). */
        fun of(x1: BigDecimal, y1: BigDecimal, x2: BigDecimal, y2: BigDecimal): LineThroughPoints? {
            val mc = MathSupport.MC
            val dx = x2.subtract(x1, mc)
            val dy = y2.subtract(y1, mc)
            val scale = x1.abs().max(x2.abs()).max(BigDecimal.ONE).multiply(BigDecimal("1E-25"))
            if (dx.abs() <= scale) {
                return if (dy.abs() <= y1.abs().max(y2.abs()).max(BigDecimal.ONE).multiply(BigDecimal("1E-25"))) null else Vertical(x1)
            }
            val m = dy.divide(dx, mc)
            val q = y1.subtract(m.multiply(x1, mc), mc)
            return Sloped(tidy(m), tidy(q))
        }

        /**
         * Forma implicita ax + by + c = 0 con a, b, c interi primi tra loro e a > 0 (o b > 0 se a = 0),
         * se le coordinate sono razionali; altrimenti null.
         */
        fun implicit(x1: BigDecimal, y1: BigDecimal, x2: BigDecimal, y2: BigDecimal): List<BigInteger>? {
            val p = listOf(x1, y1, x2, y2).map { Fractions.toFraction(it) ?: return null }
            val lcm = p.fold(BigInteger.ONE) { acc, f -> acc / acc.gcd(f.denominator) * f.denominator }
            val (ax, ay, bx, by) = p.map { it.numerator * (lcm / it.denominator) }
            // a = y₂ − y₁, b = x₁ − x₂, c = x₂y₁ − x₁y₂ (con le coordinate moltiplicate per lcm, c va diviso per lcm).
            var a = (by - ay) * lcm
            var b = (ax - bx) * lcm
            var c = bx * ay - ax * by
            if (a.signum() == 0 && b.signum() == 0) return null
            val g = a.gcd(b).gcd(c)
            a /= g
            b /= g
            c /= g
            if (a.signum() < 0 || (a.signum() == 0 && b.signum() < 0)) {
                a = a.negate()
                b = b.negate()
                c = c.negate()
            }
            return listOf(a, b, c)
        }

        fun distance(x1: BigDecimal, y1: BigDecimal, x2: BigDecimal, y2: BigDecimal): BigDecimal {
            val mc = MathSupport.MC
            val dx = x2.subtract(x1, mc)
            val dy = y2.subtract(y1, mc)
            return tidy(MathSupport.sqrt(dx.multiply(dx, mc).add(dy.multiply(dy, mc), mc)))
        }

        fun midpoint(x1: BigDecimal, y1: BigDecimal, x2: BigDecimal, y2: BigDecimal): Pair<BigDecimal, BigDecimal> {
            val mc = MathSupport.MC
            val two = BigDecimal(2)
            return tidy(x1.add(x2, mc).divide(two, mc)) to tidy(y1.add(y2, mc).divide(two, mc))
        }

        private fun tidy(x: BigDecimal): BigDecimal =
            if (x.abs() < BigDecimal("1E-30")) BigDecimal.ZERO else MathSupport.checked(x.round(MathSupport.MC))
    }
}

/** Determinanti del metodo di Cramer: D, poi Dx, Dy (e Dz), sostituendo una colonna con i termini noti. */
object Cramer {
    /** [rows]: n righe di n coefficienti seguiti dal termine noto (n = 2 o 3). */
    fun determinants(rows: List<List<BigDecimal>>): List<BigDecimal> {
        val n = rows.size
        val matrix = rows.map { it.subList(0, n) }
        val known = rows.map { it[n] }
        return listOf(determinant(matrix)) + (0 until n).map { column ->
            determinant(matrix.mapIndexed { r, row -> row.mapIndexed { c, v -> if (c == column) known[r] else v } })
        }
    }

    private fun determinant(m: List<List<BigDecimal>>): BigDecimal {
        val mc = MathSupport.MC
        fun p(vararg x: BigDecimal) = x.reduce { acc, v -> acc.multiply(v, mc) }
        val value = when (m.size) {
            2 -> p(m[0][0], m[1][1]).subtract(p(m[0][1], m[1][0]), mc)
            3 -> p(m[0][0], m[1][1], m[2][2]).add(p(m[0][1], m[1][2], m[2][0]), mc).add(p(m[0][2], m[1][0], m[2][1]), mc)
                .subtract(p(m[0][2], m[1][1], m[2][0]), mc).subtract(p(m[0][0], m[1][2], m[2][1]), mc)
                .subtract(p(m[0][1], m[1][0], m[2][2]), mc)
            else -> throw IllegalArgumentException("Solo 2×2 e 3×3")
        }
        // Residui come 1/3·3 − 1 contano come zero, rispetto alla grandezza dei prodotti.
        val scale = m.flatten().maxOf { it.abs() }.max(BigDecimal.ONE).pow(m.size, mc)
        return if (value.abs() <= scale.multiply(BigDecimal("1E-25"))) BigDecimal.ZERO else MathSupport.checked(value.round(mc))
    }
}
