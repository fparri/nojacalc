package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger

/** Frazioni ridotte, denominatore positivo. Limiti prima delle allocazioni potenzialmente grandi. */
internal object RationalMath {
    private const val BITS = 4096
    private const val DECIMAL_DIGITS = 1233
    private val one = BigInteger.ONE
    private val zero = BigInteger.ZERO
    val ZERO = Fraction(zero, one)
    val ONE = Fraction(one, one)
    val HUNDRED = Fraction(BigInteger.valueOf(100), one)

    fun of(n: BigInteger, d: BigInteger): Fraction? {
        if (d.signum() == 0) throw CalcException(CalcError.DIVISION_BY_ZERO)
        if (n.signum() == 0) return ZERO
        val g = n.gcd(d)
        val sign = if (d.signum() < 0) g.negate() else g
        val top = n / sign
        val bottom = d / sign
        return if (top.abs().bitLength() <= BITS && bottom.bitLength() <= BITS) Fraction(top, bottom) else null
    }

    fun decimal(x: BigDecimal): Fraction? {
        if (x.signum() == 0) return ZERO
        val v = x.stripTrailingZeros()
        val s = v.scale()
        if (s !in -DECIMAL_DIGITS..DECIMAL_DIGITS || v.precision() > DECIMAL_DIGITS) return null
        return if (s >= 0) of(v.unscaledValue(), BigInteger.TEN.pow(s))
        else of(v.unscaledValue() * BigInteger.TEN.pow(-s), one)
    }

    fun periodic(text: String): Fraction? {
        val parts = text.split(ExpressionText.PERIOD)
        val base = parts[0]
        val period = parts[1]
        if (period.isEmpty()) return base.toBigDecimalOrNull()?.let(::decimal)
        if (text.length > DECIMAL_DIGITS || '.' !in base) return null
        val digits = base.replace(".", "")
        val pre = base.length - base.indexOf('.') - 1
        val d = BigInteger.TEN.pow(pre) * (BigInteger.TEN.pow(period.length) - one)
        return of(BigInteger(digits + period) - BigInteger(digits), d)
    }

    fun value(f: Fraction): BigDecimal = BigDecimal(f.numerator).divide(BigDecimal(f.denominator), MathSupport.MC)
    fun negate(f: Fraction) = Fraction(f.numerator.negate(), f.denominator)
    fun add(a: Fraction, b: Fraction, subtract: Boolean = false): Fraction? {
        val g = a.denominator.gcd(b.denominator)
        val ad = a.denominator / g
        val bd = b.denominator / g
        val right = b.numerator * ad
        return of(a.numerator * bd + if (subtract) right.negate() else right, ad * b.denominator)
    }
    fun multiply(a: Fraction, b: Fraction): Fraction? {
        val g1 = a.numerator.gcd(b.denominator)
        val g2 = b.numerator.gcd(a.denominator)
        return of((a.numerator / g1) * (b.numerator / g2), (a.denominator / g2) * (b.denominator / g1))
    }
    fun divide(a: Fraction, b: Fraction): Fraction? {
        if (b.numerator.signum() == 0) throw CalcException(CalcError.DIVISION_BY_ZERO)
        return multiply(a, Fraction(b.denominator, b.numerator))
    }

    fun power(a: Fraction, b: Fraction): Fraction? {
        if (b.denominator != one) return null
        val e = b.numerator
        if (e.signum() == 0) return ONE
        if (a.numerator.signum() == 0) {
            if (e.signum() < 0) throw CalcException(CalcError.DIVISION_BY_ZERO)
            return ZERO
        }
        if (a.denominator == one && a.numerator.abs() == one)
            return if (a.numerator.signum() < 0 && e.testBit(0)) negate(ONE) else ONE
        if (e.abs() > BigInteger.valueOf(BITS.toLong())) return null
        val k = e.abs().toInt()
        val bits = maxOf(a.numerator.abs().bitLength(), a.denominator.bitLength())
        if (bits.toLong() * k > BITS) return null
        val n = a.numerator.pow(k)
        val d = a.denominator.pow(k)
        return if (e.signum() < 0) of(d, n) else of(n, d)
    }

    fun sqrt(f: Fraction): Fraction? {
        if (f.numerator.signum() < 0) return null
        val n = Surds.isqrt(f.numerator)
        val d = Surds.isqrt(f.denominator)
        return if (n * n == f.numerator && d * d == f.denominator) Fraction(n, d) else null
    }

    fun encode(f: Fraction?): String = f?.let { "${it.numerator}/${it.denominator}" }.orEmpty()
    fun decode(text: String?): Fraction? {
        if (text.isNullOrEmpty() || text.length > 2 * DECIMAL_DIGITS + 3) return null
        return runCatching {
            val p = text.split('/')
            if (p.size != 2) null else of(BigInteger(p[0]), BigInteger(p[1]))
        }.getOrNull()
    }

    /** Il metadato persistito deve corrispondere al valore decimale compatibile con le vecchie versioni. */
    fun restore(text: String?, value: BigDecimal?): Fraction? =
        decode(text)?.takeIf {
            value != null && (RationalMath.value(it).compareTo(value) == 0 ||
                value.multiply(BigDecimal(it.denominator)).compareTo(BigDecimal(it.numerator)) == 0)
        }

    fun restoreRoot(text: String?, value: BigDecimal?): Fraction? =
        decode(text)?.takeIf { value != null && it.numerator.signum() > 0 &&
            MathSupport.sqrt(RationalMath.value(it)).compareTo(value.abs()) == 0 }

    fun restorePi(text: String?, value: BigDecimal?): Fraction? =
        decode(text)?.takeIf { value != null && ProvenMath.piValue(it).compareTo(value) == 0 }

    fun expression(f: Fraction): String = if (f.denominator == one) f.numerator.toString()
        else "{${f.numerator}~${f.denominator}}"
}
