package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToLong

/** Fattore a coefficienti interi (dal grado più alto), primitivo e con il primo coefficiente positivo, elevato a [power]. */
data class PolynomialFactor(val coefficients: List<BigInteger>, val power: Int) {
    val degree: Int get() = coefficients.size - 1
}

/**
 * Scomposizione in ℚ: [constant] · ∏ fattori. [roots] sono le radici razionali (dai fattori di primo grado),
 * [realNote] dice come si comportano in ℝ i fattori irriducibili rimasti.
 */
data class Factorization(
    val constant: Fraction,
    val factors: List<PolynomialFactor>,
) {
    val roots: List<Fraction>
        get() = factors.filter { it.degree == 1 }.map { f ->
            val (t, s) = f.coefficients
            reduced(s.negate(), t)
        }

    /** Il polinomio non si scompone: al più una costante per un solo fattore di grado ≥ 2. */
    val irreducible: Boolean get() = factors.size == 1 && factors[0].power == 1 && factors[0].degree >= 2

    /** Cosa resta da dire sui fattori irriducibili in ℚ, guardando ℝ. */
    val realNote: RealNote
        get() {
            val rest = factors.filter { it.degree >= 2 }
            return when {
                rest.isEmpty() -> RealNote.NONE
                rest.any { it.degree >= 3 || discriminant(it) > BigInteger.ZERO } -> RealNote.IRRATIONAL
                else -> RealNote.NEGATIVE_DELTA
            }
        }

    enum class RealNote {
        NONE,

        /** Tutti i fattori di grado 2 rimasti hanno Δ < 0: non si scompongono neanche in ℝ. */
        NEGATIVE_DELTA,

        /** In ℝ si scompone ancora, ma con coefficienti irrazionali. */
        IRRATIONAL,
    }

    private fun discriminant(f: PolynomialFactor): BigInteger {
        val (a, b, c) = f.coefficients
        return b * b - BigInteger.valueOf(4) * a * c
    }
}

/**
 * Scomposizione dei polinomi fino al quarto grado a coefficienti razionali, come a scuola: raccoglimento
 * totale, raccoglimento di x, regola di Ruffini (radici razionali p/q) e, per il quarto grado senza radici
 * razionali, prodotto di due trinomi a coefficienti interi. Ogni fattore trovato è verificato con la divisione
 * esatta, quindi il risultato è sempre corretto; il calcolo numerico serve solo a indicare i candidati.
 */
object Factoring {
    /** Oltre questi valori (dopo aver tolto i denominatori) la ricerca dei divisori diventa troppo lenta. */
    private val MAX_TERM = BigInteger.TEN.pow(12)
    private const val MAX_CANDIDATES = 40_000

    /**
     * [values] dal grado più alto (a x⁴ + b x³ + … ). Restituisce l'indice del primo coefficiente non
     * razionale con [NotRational], oppure la scomposizione.
     */
    fun factor(values: List<BigDecimal>): FactoringOutcome {
        val fractions = values.mapIndexed { i, v -> Fractions.toFraction(v) ?: return FactoringOutcome.NotRational(i) }
        val first = fractions.indexOfFirst { it.numerator.signum() != 0 }
        if (first < 0) return FactoringOutcome.Factored(Factorization(Fraction(BigInteger.ZERO, BigInteger.ONE), emptyList()))
        val rational = fractions.subList(first, fractions.size)

        // Raccoglimento totale: denominatori via, MCD dei numeratori, primo coefficiente positivo.
        val lcm = rational.fold(BigInteger.ONE) { acc, f -> acc / acc.gcd(f.denominator) * f.denominator }
        var integers = rational.map { it.numerator * (lcm / it.denominator) }
        var content = integers.fold(BigInteger.ZERO) { acc, c -> acc.gcd(c) }
        if (integers[0].signum() < 0) content = content.negate()
        integers = integers.map { it / content }
        val constant = reduced(content, lcm)

        val factors = ArrayList<BigIntegerPoly>()
        // Raccoglimento di x.
        var p: BigIntegerPoly = integers
        while (p.size > 1 && p.last().signum() == 0) {
            factors += listOf(BigInteger.ONE, BigInteger.ZERO)
            p = p.dropLast(1)
        }
        if (p.any { it.abs() > MAX_TERM }) throw CalcException(CalcError.TOO_COMPLEX)

        // Ruffini: radici razionali s/t con s | termine noto e t | primo coefficiente.
        while (p.size > 1) {
            val root = rationalRoot(p) ?: break
            val (s, t) = root
            factors += listOf(t, s.negate())
            p = divide(p, listOf(t, s.negate())) ?: break
        }

        // Quarto grado senza radici razionali: forse prodotto di due trinomi.
        if (p.size == 5) {
            splitQuartic(p)?.let { (first, second) ->
                factors += first
                factors += second
                p = listOf(BigInteger.ONE)
            }
        }
        if (p.size > 1) factors += p
        val lead = p[0] // dopo le divisioni resta un numero solo se il polinomio si è scomposto del tutto
        val finalConstant = if (p.size == 1 && lead != BigInteger.ONE) multiply(constant, lead) else constant

        val grouped = factors.groupingBy { it }.eachCount()
            .map { (poly, count) -> PolynomialFactor(poly, count) }
            .sortedWith(compareBy<PolynomialFactor>({ it.degree }, { rootOrder(it) }))
        return FactoringOutcome.Factored(Factorization(finalConstant, grouped))
    }

    /** x prima di tutto, poi i fattori di primo grado dalla radice più piccola. */
    private fun rootOrder(f: PolynomialFactor): Double = when {
        f.degree != 1 -> 0.0
        f.coefficients[1].signum() == 0 -> Double.NEGATIVE_INFINITY
        else -> -f.coefficients[1].toDouble() / f.coefficients[0].toDouble()
    }

    private fun multiply(f: Fraction, k: BigInteger) = reduced(f.numerator * k, f.denominator)

    /** Una radice razionale (s, t) di [p], oppure null. */
    private fun rationalRoot(p: BigIntegerPoly): Pair<BigInteger, BigInteger>? {
        val lead = p.first().abs()
        val last = p.last().abs()
        if (last.signum() == 0) return BigInteger.ZERO to BigInteger.ONE
        val tops = divisors(last.toLong())
        val bottoms = divisors(lead.toLong())
        if (tops.size.toLong() * bottoms.size <= MAX_CANDIDATES) {
            for (t in bottoms) for (s in tops) for (sign in intArrayOf(1, -1)) {
                val sv = BigInteger.valueOf(s * sign)
                val tv = BigInteger.valueOf(t)
                if (sv.gcd(tv) == BigInteger.ONE && evaluatesToZero(p, sv, tv)) return sv to tv
            }
            return null
        }
        // Troppi candidati: si provano solo quelli vicini alle radici reali calcolate numericamente.
        val roots = numericRoots(p).filter { abs(it.im) <= 1e-6 * maxOf(1.0, hypot(it.re, it.im)) }
        for (t in bottoms) for (z in roots) {
            val guess = (z.re * t).roundToLong()
            for (s in longArrayOf(guess, guess - 1, guess + 1)) {
                val sv = BigInteger.valueOf(s)
                val tv = BigInteger.valueOf(t)
                if (s != 0L && sv.gcd(tv) == BigInteger.ONE && evaluatesToZero(p, sv, tv)) return sv to tv
            }
        }
        return null
    }

    /** t^n · p(s/t) == 0, tutto in interi. */
    private fun evaluatesToZero(p: BigIntegerPoly, s: BigInteger, t: BigInteger): Boolean {
        val n = p.size - 1
        var sum = BigInteger.ZERO
        p.forEachIndexed { i, c -> sum += c * s.pow(n - i) * t.pow(i) }
        return sum.signum() == 0
    }

    /** a x² + b x + c che dividono [p] esattamente, con a | primo coefficiente: candidati dalle radici complesse. */
    private fun splitQuartic(p: BigIntegerPoly): Pair<BigIntegerPoly, BigIntegerPoly>? {
        val z = numericRoots(p)
        if (z.size != 4) return null
        val pairings = listOf(listOf(0, 1), listOf(0, 2), listOf(0, 3))
        val leads = divisors(p[0].abs().toLong())
        for ((i, j) in pairings) {
            val sum = z[i] + z[j]
            val product = z[i] * z[j]
            if (abs(sum.im) > 1e-5 * maxOf(1.0, abs(sum.re)) || abs(product.im) > 1e-5 * maxOf(1.0, abs(product.re))) continue
            for (a in leads) {
                val b = (-sum.re * a).roundToLong()
                val c = (product.re * a).roundToLong()
                val candidate = listOf(BigInteger.valueOf(a), BigInteger.valueOf(b), BigInteger.valueOf(c))
                if (candidate.fold(BigInteger.ZERO) { g, x -> g.gcd(x) } != BigInteger.ONE) continue
                val quotient = divide(p, candidate) ?: continue
                return listOf(candidate, quotient).sortedWith(compareBy<BigIntegerPoly>({ it[1] }, { it[2] })).let { it[0] to it[1] }
            }
        }
        return null
    }

    /** Divisione esatta tra polinomi a coefficienti interi; null se non è esatta o il quoziente non è intero. */
    internal fun divide(p: BigIntegerPoly, d: BigIntegerPoly): BigIntegerPoly? {
        val rest = p.toMutableList()
        val quotient = ArrayList<BigInteger>()
        for (k in 0..p.size - d.size) {
            val (q, r) = rest[k].divideAndRemainder(d[0])
            if (r.signum() != 0) return null
            quotient += q
            for (j in d.indices) rest[k + j] -= q * d[j]
        }
        if (rest.any { it.signum() != 0 }) return null
        return quotient
    }

    /** Divisori positivi di |n| > 0, in ordine crescente. */
    private fun divisors(n: Long): List<Long> {
        val small = ArrayList<Long>()
        val large = ArrayList<Long>()
        var i = 1L
        while (i * i <= n) {
            if (n % i == 0L) {
                small += i
                if (i != n / i) large += n / i
            }
            i++
        }
        return small + large.reversed()
    }

    // ------------------------------------------------------------ radici numeriche (Durand–Kerner)

    private data class Complex(val re: Double, val im: Double) {
        operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
        operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
        operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
        operator fun div(o: Complex): Complex {
            val d = o.re * o.re + o.im * o.im
            return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
        }
    }

    private fun numericRoots(p: BigIntegerPoly): List<Complex> {
        val n = p.size - 1
        val lead = BigDecimal(p[0])
        val monic = p.map { BigDecimal(it).divide(lead, MathSupport.MC).toDouble() }
        if (monic.any { !it.isFinite() }) return emptyList()
        fun at(x: Complex): Complex = monic.fold(Complex(0.0, 0.0)) { acc, c -> acc * x + Complex(c, 0.0) }
        val radius = 1 + monic.drop(1).maxOf { abs(it) }
        var roots = List(n) { k ->
            val angle = 2 * Math.PI * k / n + 0.4
            Complex(radius * 0.9 * kotlin.math.cos(angle), radius * 0.9 * kotlin.math.sin(angle))
        }
        repeat(2000) {
            var moved = 0.0
            roots = roots.mapIndexed { i, z ->
                var denominator = Complex(1.0, 0.0)
                roots.forEachIndexed { j, w -> if (j != i) denominator *= (z - w) }
                val next = z - at(z) / denominator
                moved = maxOf(moved, hypot(next.re - z.re, next.im - z.im))
                if (next.re.isFinite() && next.im.isFinite()) next else z
            }
            if (moved < 1e-15 * radius) return roots
        }
        return roots
    }
}

typealias BigIntegerPoly = List<BigInteger>

sealed interface FactoringOutcome {
    data class Factored(val factorization: Factorization) : FactoringOutcome

    /** Il coefficiente [cell] non è un numero razionale (√2, π…): la scomposizione in ℚ non ha senso. */
    data class NotRational(val cell: Int) : FactoringOutcome
}

fun Fraction.toBigDecimal(): BigDecimal = BigDecimal(numerator).divide(BigDecimal(denominator), MathSupport.MC)

internal fun reduced(numerator: BigInteger, denominator: BigInteger): Fraction {
    val g = numerator.gcd(denominator).let { if (it.signum() == 0) BigInteger.ONE else it }
    val sign = if (denominator.signum() < 0) BigInteger.ONE.negate() else BigInteger.ONE
    return Fraction(numerator / g * sign, denominator / g * sign)
}

/** Testo dei polinomi e delle scomposizioni, come si scrive a quaderno: 2(x − 1)(x + 3)², x(x² + 1). */
object FactorText {
    private const val SUPERSCRIPTS = "⁰¹²³⁴⁵⁶⁷⁸⁹"

    /** Polinomio con coefficienti [coefficients] dal grado più alto, scritti da [number] (senza segno). */
    fun <T> polynomial(coefficients: List<T>, sign: (T) -> Int, number: (T) -> String): String {
        val n = coefficients.size - 1
        val out = StringBuilder()
        coefficients.forEachIndexed { i, c ->
            val s = sign(c)
            if (s == 0) return@forEachIndexed
            val power = n - i
            val digits = number(c)
            val magnitude = if (power > 0 && digits == "1") "" else digits
            out.append(
                when {
                    out.isEmpty() -> if (s < 0) "−" else ""
                    s < 0 -> " − "
                    else -> " + "
                },
            )
            out.append(magnitude)
            if (power > 0) out.append('x')
            if (power > 1) out.append(superscript(power))
        }
        return out.ifEmpty { "0" }.toString()
    }

    fun integerPolynomial(coefficients: List<BigInteger>): String =
        polynomial(coefficients, { it.signum() }, { it.abs().toString() })

    /** [constant] è il testo del fattore numerico ("2", "−", "1/2", "" se è 1). */
    fun factorization(f: Factorization, constant: (Fraction) -> String): String {
        if (f.factors.isEmpty()) return constant(f.constant).let { if (it.isEmpty() || it == "−") it + "1" else it }
        val single = f.factors.size == 1 && f.factors[0].power == 1
        val k = constant(f.constant)
        val body = f.factors.joinToString("") { factor ->
            val text = integerPolynomial(factor.coefficients)
            val isX = factor.coefficients == listOf(BigInteger.ONE, BigInteger.ZERO)
            val bare = isX || (single && k.isEmpty())
            val base = if (bare) text else "($text)"
            if (factor.power > 1) base + superscript(factor.power) else base
        }
        return k + body
    }

    fun superscript(n: Int): String = n.toString().map { SUPERSCRIPTS[it - '0'] }.joinToString("")
}
