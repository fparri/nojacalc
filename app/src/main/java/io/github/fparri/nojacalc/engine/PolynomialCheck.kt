package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Controllo limitato dei coefficienti decimali esatti, non un risolutore simbolico. */
internal object PolynomialCheck {
    private const val MAX_DEGREE = 12
    private const val MAX_DIGITS = 256
    private const val MAX_SCALE = 1024
    private fun bounded(x: BigDecimal): BigDecimal {
        if (x.precision() > MAX_DIGITS || x.scale() !in -MAX_SCALE..MAX_SCALE) throw ArithmeticException()
        return x
    }
    fun coefficients(root: Expr, variables: Map<Char, BigDecimal>): List<BigDecimal>? {
        fun constant(x: BigDecimal) = listOf(bounded(x))
        fun add(a: List<BigDecimal>, b: List<BigDecimal>, subtract: Boolean): List<BigDecimal> =
            List(maxOf(a.size, b.size)) { i ->
                val x = a.getOrElse(i) { BigDecimal.ZERO }
                val y = b.getOrElse(i) { BigDecimal.ZERO }
                bounded(if (subtract) x.subtract(y) else x.add(y))
            }
        fun mul(a: List<BigDecimal>, b: List<BigDecimal>): List<BigDecimal> {
            if (a.size + b.size - 2 > MAX_DEGREE) throw ArithmeticException()
            val out = MutableList(a.size + b.size - 1) { BigDecimal.ZERO }
            for (i in a.indices) for (j in b.indices) out[i+j] = bounded(out[i+j].add(bounded(a[i].multiply(b[j]))))
            return out
        }
        fun visit(e: Expr): List<BigDecimal> {
            val c = when (e) {
                is Expr.Num -> constant(e.value)
                is Expr.Var -> if (e.name == 'X') listOf(BigDecimal.ZERO, BigDecimal.ONE) else constant(variables[e.name] ?: BigDecimal.ZERO)
                is Expr.Neg -> visit(e.operand).map { it.negate() }
                is Expr.Sum -> {
                    val a = visit(e.left); val b = visit(e.right)
                    add(a, if (e.percentOfLeft) mul(a, b) else b, e.subtract)
                }
                is Expr.Product -> mul(visit(e.left), visit(e.right))
                is Expr.Quotient -> {
                    val a = visit(e.left); val b = visit(e.right)
                    if (b.size != 1 || b[0].signum() == 0) throw ArithmeticException()
                    a.map { bounded(it.divide(b[0])) }
                }
                is Expr.Percent -> visit(e.operand).map { bounded(it.movePointLeft(2)) }
                is Expr.Power -> {
                    val a = visit(e.base); val b = visit(e.exponent)
                    if (b.size != 1) throw ArithmeticException()
                    val n = b[0].intValueExact()
                    // Lascia le potenze nulle e negative al motore normale.
                    if (n !in 1..MAX_DEGREE) throw ArithmeticException()
                    var out = constant(BigDecimal.ONE)
                    repeat(n) { out = mul(out, a) }
                    out
                }
                else -> throw ArithmeticException()
            }
            return c.dropLastWhile { it.signum() == 0 }.ifEmpty { listOf(BigDecimal.ZERO) }
        }
        return try { visit(root) } catch (_: ArithmeticException) { null }
    }

    /** Radici reali dei polinomi di grado 1/2 con coefficienti esatti.
     * Il discriminante non usa la tolleranza dei coefficienti ottenuti per via numerica. */
    fun realRoots(c: List<BigDecimal>): List<BigDecimal>? {
        val work = BigMath.WORK
        val two = BigDecimal(2)
        fun rounded(x: BigDecimal) = x.round(MathSupport.MC).stripTrailingZeros()
        return when (c.size) {
            1 -> emptyList()
            2 -> listOf(rounded(c[0].negate().divide(c[1], work)))
            3 -> {
                val (k,b,a) = c
                val delta = b.multiply(b).subtract(BigDecimal(4).multiply(a).multiply(k))
                when (delta.signum()) {
                    -1 -> emptyList()
                    0 -> listOf(rounded(b.negate().divide(two.multiply(a), work)))
                    else -> {
                        val sqrt = BigMath.sqrt(delta)
                        val q = (if (b.signum() >= 0) b.add(sqrt) else b.subtract(sqrt)).negate().divide(two, work)
                        val roots = listOf(rounded(q.divide(a, work)), rounded(k.divide(q, work))).sorted()
                        if (roots[0].compareTo(roots[1]) == 0) null else roots
                    }
                }
            }
            else -> null
        }
    }

    /** Punto strutturale; excluded implica zero di un denominatore o argomento del logaritmo. */
    data class DomainCandidate(val x: BigDecimal, val excluded: Boolean)
    fun domainCandidates(root: Expr, variables: Map<Char, BigDecimal>): List<DomainCandidate> {
        val result = ArrayList<DomainCandidate>()
        fun zero(e: Expr, excluded: Boolean = false) {
            coefficients(e, variables)?.let(::realRoots)?.forEach { result += DomainCandidate(it, excluded) }
        }
        fun denominator(e: Expr) {
            zero(e, true)
            when (e) {
                is Expr.Product -> { denominator(e.left); denominator(e.right) }
                is Expr.Power -> {
                    val exponent = coefficients(e.exponent, variables)?.singleOrNull()
                    if (exponent != null && exponent.signum() > 0) denominator(e.base)
                }
                else -> Unit
            }
        }
        fun walk(e: Expr) {
            when (e) {
                is Expr.Neg -> walk(e.operand)
                is Expr.Sum -> { walk(e.left); walk(e.right) }
                is Expr.Product -> { walk(e.left); walk(e.right) }
                is Expr.Quotient -> { denominator(e.right); walk(e.left); walk(e.right) }
                is Expr.Power -> { zero(e.base); walk(e.base); walk(e.exponent) }
                is Expr.Sqrt -> { zero(e.operand); walk(e.operand) }
                is Expr.Call -> {
                    if (e.name in listOf("ln", "log")) {
                        e.args.forEach { zero(it, true) }
                        if (e.name == "log" && e.args.size == 2) zero(Expr.Sum(e.args[0], Expr.Num(BigDecimal.ONE), true, false), true)
                    }
                    if (e.name == "root") e.args.forEach { zero(it) }
                    e.args.forEach(::walk)
                }
                is Expr.Percent -> walk(e.operand)
                is Expr.Factorial -> walk(e.operand)
                else -> Unit
            }
        }
        walk(root)
        return result.groupBy { it.x.stripTrailingZeros() }.map { (x, list) -> DomainCandidate(x, list.any { it.excluded }) }.sortedBy { it.x }
    }
}
