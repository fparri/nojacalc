package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/** Statistica descrittiva univariata, frequenze intere senza espansione delle osservazioni. */
object Statistics {
    const val MAX_ROWS = 200
    const val MAX_FREQUENCY = 1_000_000_000L
    private val mc = MathSupport.MC
    private val two = BigDecimal(2)
    data class Observation(val value: BigDecimal, val frequency: Long = 1)
    data class Frequency(val value: BigDecimal, val count: Long, val relative: BigDecimal,
                         val percent: BigDecimal, val cumulative: Long)
    data class Result(val count: Long, val sum: BigDecimal, val mean: BigDecimal,
                      val median: BigDecimal, val modes: List<BigDecimal>, val minimum: BigDecimal,
                      val maximum: BigDecimal, val range: BigDecimal, val variance: BigDecimal,
                      val deviation: BigDecimal, val frequencies: List<Frequency>)

    private val literal = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?")

    /** Input decimale letterale, non una formula. Limiti espliciti per contenere memoria e tempi. */
    fun parseValue(text: String): BigDecimal? {
        val s = text.trim().replace(',', '.').replace('−', '-')
        if (s.length > 100 || !literal.matches(s)) return null
        return try { BigDecimal(s).takeIf(::supported) } catch (_: NumberFormatException) { null }
    }
    private fun supported(x: BigDecimal): Boolean = x.precision() <= 100 && x.scale() in -1000..1000 &&
        (x.signum() == 0 || MathSupport.exponentOf(x) in -1000..1000)

    fun calculate(observations: List<Observation>): Result {
        require(observations.size in 1..MAX_ROWS)
        val counts = sortedMapOf<BigDecimal, Long>()
        observations.forEach { (x, f) ->
            require(supported(x) && f in 0..MAX_FREQUENCY)
            if (f > 0) counts[x.stripTrailingZeros()] = (counts[x.stripTrailingZeros()] ?: 0L) + f
        }
        require(counts.isNotEmpty())
        val n = counts.values.sum()
        val total = BigDecimal.valueOf(n)
        val origin = counts.firstKey()
        // Somme centrate esatte: nessuna sottrazione tra quantità già arrotondate.
        var shifted = BigDecimal.ZERO
        var squares = BigDecimal.ZERO
        for ((x, f) in counts) {
            val d = x.subtract(origin)
            val w = BigDecimal.valueOf(f)
            shifted = shifted.add(d.multiply(w))
            squares = squares.add(d.multiply(d).multiply(w))
        }
        val sum = origin.multiply(total).add(shifted)
        val variance = squares.multiply(total).subtract(shifted.multiply(shifted))
            .divide(total.multiply(total), mc)
        var cumulative = 0L
        val frequencies = counts.map { (x, f) ->
            cumulative += f
            val w = BigDecimal.valueOf(f)
            Frequency(x, f, w.divide(total, mc), w.movePointRight(2).divide(total, mc), cumulative)
        }
        fun atRank(rank: Long) = frequencies.first { it.cumulative >= rank }.value
        val median = atRank((n + 1) / 2).add(atRank((n + 2) / 2)).divide(two, mc)
        val largest = counts.values.maxOrNull()!!
        // Convenzione scolastica: nessuna moda prevalente se tutti i valori distinti sono equiprobabili.
        val modes = if (counts.size > 1 && counts.values.all { it == largest }) emptyList()
            else counts.filterValues { it == largest }.keys.toList()
        return Result(n, sum.round(mc), sum.divide(total, mc), median, modes, origin, counts.lastKey(),
            counts.lastKey().subtract(origin).round(mc), variance, MathSupport.sqrt(variance), frequencies)
    }
}
