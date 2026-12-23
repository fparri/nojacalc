package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger

/** Dimostrazioni locali, solo per forme razionali, q√r e qπ. Nessuna riscrittura generale dell'AST. */
internal object ProvenMath {
    private val one = BigInteger.ONE
    private fun f(n: Long, d: Long = 1) = Fraction(BigInteger.valueOf(n), BigInteger.valueOf(d))
    fun square(a: Fraction) = RationalMath.multiply(a, a)
    fun piValue(q: Fraction) = BigMath.PI.multiply(BigDecimal(q.numerator).divide(BigDecimal(q.denominator), BigMath.WORK), BigMath.WORK).round(MathSupport.MC)

    /** Valore in gradi normalizzato prima dell'arrotondamento, anche per angoli razionali enormi. */
    fun degrees(q: Fraction): Fraction? {
        val period = q.denominator * BigInteger.valueOf(360)
        return RationalMath.of(q.numerator.mod(period), q.denominator)
    }

    /** Angoli notevoli: riduzione modulare esatta; sin/cos razionali o radicali. */
    data class Proof(val exact: Fraction? = null, val root: Fraction? = null, val sign: Int = 1)
    fun trig(name: String, angle: Fraction): Proof? {
        val normalized = degrees(angle) ?: return null
        if (normalized.denominator != one) return null
        val deg = normalized.numerator.toInt()
        fun sine(d: Int): Proof? {
            val a = ((d % 360) + 360) % 360
            val sign = if (a >= 180) -1 else 1
            val b = a % 180
            return when (minOf(b, 180-b)) {
                0 -> Proof(f(0))
                30 -> Proof(f(sign.toLong(),2))
                45 -> Proof(root=f(1,2),sign=sign)
                60 -> Proof(root=f(3,4),sign=sign)
                90 -> Proof(f(sign.toLong()))
                else -> null
            }
        }
        val s = sine(deg)
        val c = sine(deg+90)
        return when (name) {
            "sin" -> s
            "cos" -> c
            else -> {
                if (c?.exact?.numerator?.signum() == 0) throw CalcException(CalcError.UNDEFINED)
                if (s == null || c == null) return null
                if (s.exact != null && c.exact != null) return RationalMath.divide(s.exact,c.exact)?.let { Proof(it) }
                val ss = s.root ?: s.exact?.let(::square) ?: return null
                val cc = c.root ?: c.exact?.let(::square) ?: return null
                val r = RationalMath.divide(ss,cc) ?: return null
                val sign = (s.exact?.numerator?.signum() ?: s.sign) * (c.exact?.numerator?.signum() ?: c.sign)
                RationalMath.sqrt(r)?.let { Proof(if (sign < 0) RationalMath.negate(it) else it) }
                    ?: Proof(root=r,sign=sign)
            }
        }
    }

    /** Radice intera perfetta, Newton intero con limite esplicito; ogni candidato è verificato. */
    private fun integerRoot(n: BigInteger, k: Int): BigInteger? {
        if (n <= one) return n
        if (k == 2) return Surds.isqrt(n).takeIf { it * it == n }
        if (k > n.bitLength()) return null
        var x = one.shiftLeft((n.bitLength()+k-1)/k)
        val degree = BigInteger.valueOf(k.toLong())
        repeat(64) {
            val y = (x * (degree-one) + n / x.pow(k-1)) / degree
            if (y >= x) return x.takeIf { it.pow(k)==n }
            x=y
        }
        return null
    }

    fun root(index: Fraction, value: Fraction): Fraction? {
        if (index.denominator != one || index.numerator.abs() > BigInteger.valueOf(32) || index.numerator.signum()==0) return null
        val k=index.numerator.abs().toInt()
        if (value.numerator.signum()<0 && k%2==0) return null
        if (value.numerator.signum()==0 && index.numerator.signum()<0) return null
        val n=integerRoot(value.numerator.abs(),k) ?: return null
        val d=integerRoot(value.denominator,k) ?: return null
        val r=RationalMath.of(if(value.numerator.signum()<0) n.negate() else n,d) ?: return null
        return if(index.numerator.signum()<0) RationalMath.divide(RationalMath.ONE,r) else r
    }

    /** Candidato numerico ammesso soltanto se b^p = x^q esattamente. */
    fun logarithm(base: Fraction, x: Fraction, computed: BigDecimal): Fraction? {
        if (base.numerator.signum()<=0 || x.numerator.signum()<=0 || base==RationalMath.ONE) return null
        val candidate=Fractions.toFraction(computed) ?: return null
        if (candidate.numerator.abs()>BigInteger.valueOf(64) || candidate.denominator>BigInteger.valueOf(64)) return null
        val l=RationalMath.power(base,Fraction(candidate.numerator,one)) ?: return null
        val r=RationalMath.power(x,Fraction(candidate.denominator,one)) ?: return null
        return candidate.takeIf { l==r }
    }
}
