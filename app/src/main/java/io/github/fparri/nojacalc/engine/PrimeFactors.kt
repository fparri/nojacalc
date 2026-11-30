package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Scomposizione in fattori primi di un intero, come il tasto FACT delle calcolatrici scientifiche. */
object PrimeFactors {
    /** Oltre 10¹⁵ la divisione per tentativi (fino a √n ≈ 3·10⁷) diventerebbe lenta. */
    val MAX: BigDecimal = BigDecimal("1E15")

    /** Fattori primi di [x] con gli esponenti, dal più piccolo; null se [x] non è un intero tra 2 e [MAX]. */
    fun of(x: BigDecimal): List<Pair<Long, Int>>? {
        if (!MathSupport.isInteger(x) || x < BigDecimal(2) || x > MAX) return null
        var n = x.toLong()
        val factors = ArrayList<Pair<Long, Int>>()
        fun take(p: Long) {
            var count = 0
            while (n % p == 0L) {
                n /= p
                count++
            }
            if (count > 0) factors += p to count
        }
        take(2)
        take(3)
        // Poi solo i numeri 6k ± 1: gli altri sono multipli di 2 o di 3.
        var p = 5L
        while (p * p <= n) {
            take(p)
            take(p + 2)
            p += 6
        }
        if (n > 1) factors += n to 1
        return factors
    }

    /** "2³ × 3² × 5", con le cifre nel formato dello schermo ([digits] aggiunge i separatori delle migliaia). */
    fun text(factors: List<Pair<Long, Int>>, digits: (String) -> String = { it }): String =
        factors.joinToString(" × ") { (p, e) -> digits(p.toString()) + if (e > 1) FactorText.superscript(e) else "" }
}
