package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger

/**
 * Numero della forma (p + q√r)/s, con r > 1 senza fattori quadrati e s > 0: le radici di un'equazione di
 * secondo grado a coefficienti razionali quando Δ non è un quadrato perfetto. Con [imaginary] è
 * (p + q·i√r)/s, per Δ < 0.
 */
data class Surd(
    val p: BigInteger,
    val q: BigInteger,
    val r: BigInteger,
    val s: BigInteger,
    val imaginary: Boolean = false,
) {
    /** Il valore reale (solo se non è immaginario). */
    val value: BigDecimal
        get() {
            val mc = MathSupport.MC
            val root = MathSupport.sqrt(BigDecimal(r)).multiply(BigDecimal(q), mc)
            return BigDecimal(p).add(root, mc).divide(BigDecimal(s), mc)
        }

    /** La radice coniugata: (p − q√r)/s. */
    fun conjugate() = copy(q = q.negate())
}

object Surds {
    /** Oltre questo valore di |Δ| non si cercano i quadrati da portare fuori dalla radice (troppo lento). */
    private val MAX_DISCRIMINANT = BigInteger.TEN.pow(24)

    /**
     * Le due radici esatte di ax² + bx + c = 0, prima quella con +√ poi quella con −√ (per a > 0 la più grande),
     * se i coefficienti sono razionali e Δ non è un quadrato perfetto (altrimenti le radici sono razionali, e ci
     * pensano già le frazioni). Con Δ < 0 le radici sono immaginarie: (p ± q·i√r)/s.
     */
    fun quadraticRoots(a: BigDecimal, b: BigDecimal, c: BigDecimal): Pair<Surd, Surd>? {
        if (a.signum() == 0) return null
        val fractions = listOf(a, b, c).map { Fractions.toFraction(it) ?: return null }
        val lcm = fractions.fold(BigInteger.ONE) { acc, f -> acc / acc.gcd(f.denominator) * f.denominator }
        var (aa, bb, cc) = fractions.map { it.numerator * (lcm / it.denominator) }
        if (aa.signum() < 0) {
            aa = aa.negate()
            bb = bb.negate()
            cc = cc.negate()
        }
        return integerRoots(aa, bb, cc)
    }

    /** Come [quadraticRoots], con coefficienti interi e [a] > 0. */
    fun integerRoots(a: BigInteger, b: BigInteger, c: BigInteger): Pair<Surd, Surd>? {
        val delta = b * b - BigInteger.valueOf(4) * a * c
        if (delta.signum() == 0 || delta.abs() > MAX_DISCRIMINANT) return null
        val (k, r) = squareFree(delta.abs())
        if (r == BigInteger.ONE && delta.signum() > 0) return null // Δ quadrato perfetto: radici razionali
        // (−b ± k√r) / 2a, poi si semplifica per il MCD di tutti e tre.
        var p = b.negate()
        var q = k
        var s = a.shiftLeft(1)
        val g = p.gcd(q).gcd(s)
        p /= g
        q /= g
        s /= g
        val imaginary = delta.signum() < 0
        val plus = Surd(p, q, r, s, imaginary)
        return plus to plus.conjugate()
    }

    /** n = k²·r con r senza fattori quadrati (n > 0). */
    fun squareFree(n: BigInteger): Pair<BigInteger, BigInteger> {
        var rest = n
        var k = BigInteger.ONE
        var r = BigInteger.ONE
        var d = 2L
        val limit = 1_000_000L
        while (d <= limit && BigInteger.valueOf(d).pow(2) <= rest) {
            val bd = BigInteger.valueOf(d)
            var count = 0
            while (rest.mod(bd).signum() == 0) {
                rest /= bd
                count++
            }
            if (count >= 2) k *= bd.pow(count / 2)
            if (count % 2 == 1) r *= bd
            d += if (d == 2L) 1 else 2
        }
        // Quel che resta è 1, un primo, o un prodotto di primi grandi: può essere al più un quadrato perfetto.
        if (rest > BigInteger.ONE) {
            val root = isqrt(rest)
            if (root * root == rest) k *= root else r *= rest
        }
        return k to r
    }

    /** Parte intera della radice quadrata (BigInteger.sqrt c'è solo da Android 13). */
    internal fun isqrt(n: BigInteger): BigInteger {
        if (n.signum() <= 0) return BigInteger.ZERO
        var x = BigInteger.ONE.shiftLeft((n.bitLength() + 1) / 2)
        while (true) {
            val y = (x + n / x).shiftRight(1)
            if (y >= x) return x
            x = y
        }
    }
}

/**
 * Testo delle forme con le radici, come si scrive a scuola: √2, 2√3/3, (1 + √5)/2, (1 ± √5)/2, (−1 + i√3)/2.
 * [number] scrive un intero positivo con le cifre dello schermo.
 */
class SurdText(private val number: (BigInteger) -> String = { it.toString() }) {

    /** q√r senza segno (q > 0): √5, 2√5, i√3. */
    private fun radical(q: BigInteger, surd: Surd): String {
        val coefficient = if (q == BigInteger.ONE) "" else number(q)
        val i = if (surd.imaginary) "i" else ""
        return "$coefficient$i√${number(surd.r)}"
    }

    fun text(surd: Surd): String = build(surd, sign = if (surd.q.signum() < 0) "−" else "+")

    /** Le due radici insieme: (1 ± √5)/2, ±√2. */
    fun plusMinus(surd: Surd): String = build(surd, sign = "±")

    private fun build(surd: Surd, sign: String): String {
        val core = radical(surd.q.abs(), surd)
        val numerator = when {
            surd.p.signum() == 0 -> when (sign) {
                "+" -> core
                "−" -> "−$core"
                else -> "±$core"
            }
            else -> {
                val head = (if (surd.p.signum() < 0) "−" else "") + number(surd.p.abs())
                "$head $sign $core"
            }
        }
        return when {
            surd.s == BigInteger.ONE -> numerator
            surd.p.signum() == 0 -> "$numerator/${number(surd.s)}"
            else -> "($numerator)/${number(surd.s)}"
        }
    }

    /** Il fattore (x − radice): (x − √2), (x + √2), (x − 1 − √2), (x − (1 + √5)/2). */
    fun factor(surd: Surd): String {
        if (surd.s == BigInteger.ONE) {
            // x − (p + q√r) = x − p − q√r
            val parts = StringBuilder("x")
            if (surd.p.signum() != 0) parts.append(if (surd.p.signum() > 0) " − " else " + ").append(number(surd.p.abs()))
            parts.append(if (surd.q.signum() > 0) " − " else " + ").append(radical(surd.q.abs(), surd))
            return "($parts)"
        }
        if (surd.p.signum() == 0) {
            val sign = if (surd.q.signum() > 0) " − " else " + "
            return "(x$sign${radical(surd.q.abs(), surd)}/${number(surd.s)})"
        }
        return "(x − ${text(surd)})"
    }
}
