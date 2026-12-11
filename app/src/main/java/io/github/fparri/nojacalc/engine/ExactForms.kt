package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/** Forma esatta di un risultato, come la mostrano le calcolatrici scolastiche. */
sealed interface ExactForm {
    /** p/q (anche intero). */
    data class Rational(val value: Fraction) : ExactForm

    /** (p/q)·√r, con r > 1 senza fattori quadrati. */
    data class Radical(val coefficient: Fraction, val radicand: Long) : ExactForm

    /** (p/q)·π. */
    data class PiMultiple(val coefficient: Fraction) : ExactForm

    /** (p/q)·eⁿ con n = ±1, ±2, ±3: i massimi e i flessi delle funzioni con esponenziali e logaritmi. */
    data class EPower(val coefficient: Fraction, val power: Int) : ExactForm

    /** (p + q√r)/s: radicali razionalizzati, (1 + √5)/2, 2 − √3. */
    data class Quadratic(val surd: Surd) : ExactForm
}

/**
 * Riconosce le forme esatte dal valore numerico, senza un motore simbolico: con 34 cifre
 * si possono proporre forme compatibili entro una tolleranza, non dimostrare identità. √8 → 2√2, sin 60° → √3/2, arccos 0 → π/2.
 *
 * - p/q: frazioni continue ([Fractions]);
 * - (p/q)·√r: si riconosce x² come frazione a/b, poi √(a/b) = √(a·b)/b e si portano fuori i quadrati;
 * - (p/q)·π: si riconosce x/π come frazione;
 * - (p/q)·eⁿ: si riconosce x/eⁿ come frazione (1/e, e², 2/e²);
 * - (p + q√r)/s: x è soluzione di Ax² + Bx + C = 0 con interi piccoli, cercati prima in double e confermati
 *   a 34 cifre; poi la soluzione si scrive come nella schermata 2° grado ([Surds.integerRoots]).
 *
 * Restano decimali le somme di radicali diversi (√2 + √3, sin 15° = (√6 − √2)/4): servirebbero equazioni di
 * 4° grado, con ricerche lente e il rischio di riconoscimenti sbagliati.
 * Un numero digitato con poche cifre (1,4142135623) non viene scambiato per √2: il suo quadrato
 * non è una frazione con tutte le 34 cifre.
 */
object ExactForms {
    private val MAX_SQUARE_NUMERATOR = BigInteger.valueOf(1_000_000)
    private val MAX_SQUARE_DENOMINATOR = BigInteger.valueOf(10_000)
    private val MAX_PI_TERM = BigInteger.valueOf(1_000)
    private val MAX_E_TERM = BigInteger.valueOf(100)

    /** @param compound false per non cercare (p + q√r)/s: è la ricerca più lenta e nelle tabelle non sta. */
    fun recognize(x: BigDecimal, compound: Boolean = true, strict: Boolean = false): ExactForm? {
        val form = recognizeCandidate(x, compound) ?: return null
        if (!strict) return form
        // Un risultato della calcolatrice ha 34 cifre; non applicare la tolleranza più larga
        // necessaria per i flessi o altri punti stimati numericamente.
        val candidate = when (form) {
            is ExactForm.Rational -> form.value.decimal()
            is ExactForm.Radical -> form.coefficient.decimal().multiply(BigMath.sqrt(BigDecimal.valueOf(form.radicand)), BigMath.WORK)
            is ExactForm.PiMultiple -> form.coefficient.decimal().multiply(BigMath.PI, BigMath.WORK)
            is ExactForm.EPower -> form.coefficient.decimal().multiply(E_POWERS.first { it.first == form.power }.second, BigMath.WORK)
            is ExactForm.Quadratic -> form.surd.value
        }
        return form.takeIf { candidate.subtract(x).abs() <= x.abs().multiply(BigDecimal("1E-30")) }
    }

    private fun Fraction.decimal() = BigDecimal(numerator).divide(BigDecimal(denominator), BigMath.WORK)

    private fun recognizeCandidate(x: BigDecimal, compound: Boolean): ExactForm? {
        Fractions.toFraction(x)?.let { return ExactForm.Rational(it) }
        radical(x)?.let { return it }
        piMultiple(x)?.let { return it }
        ePower(x)?.let { return it }
        return if (compound) quadratic(x) else null
    }

    private fun radical(x: BigDecimal): ExactForm.Radical? {
        val square = Fractions.toFraction(x.multiply(x, MathSupport.MC)) ?: return null
        val a = square.numerator
        val b = square.denominator
        if (a.signum() <= 0 || a > MAX_SQUARE_NUMERATOR || b > MAX_SQUARE_DENOMINATOR) return null
        // √(a/b) = √(a·b)/b = s·√r/b con a·b = s²·r.
        val (s, r) = splitSquare(a.toLong() * b.toLong())
        if (r == 1L) return null // sarebbe razionale: già escluso dalle frazioni continue
        var numerator = BigInteger.valueOf(s)
        var denominator = b
        val common = numerator.gcd(denominator)
        numerator /= common
        denominator /= common
        if (x.signum() < 0) numerator = numerator.negate()
        return ExactForm.Radical(Fraction(numerator, denominator), r)
    }

    private fun piMultiple(x: BigDecimal): ExactForm.PiMultiple? {
        val ratio = Fractions.toFraction(x.divide(MathSupport.PI, MathSupport.MC)) ?: return null
        if (ratio.numerator.signum() == 0) return null
        if (ratio.numerator.abs() > MAX_PI_TERM || ratio.denominator > MAX_PI_TERM) return null
        return ExactForm.PiMultiple(ratio)
    }

    private val E_POWERS: List<Pair<Int, BigDecimal>> by lazy {
        listOf(1, -1, 2, -2, 3, -3).map { n ->
            val power = MathSupport.E.pow(kotlin.math.abs(n), MathSupport.MC)
            n to if (n > 0) power else BigDecimal.ONE.divide(power, MathSupport.MC)
        }
    }

    private fun ePower(x: BigDecimal): ExactForm.EPower? {
        if (x.signum() == 0) return null
        for ((n, power) in E_POWERS) {
            val ratio = Fractions.toFraction(x.divide(power, MathSupport.MC)) ?: continue
            if (ratio.numerator.abs() > MAX_E_TERM || ratio.denominator > MAX_E_TERM) continue
            return ExactForm.EPower(ratio, n)
        }
        return null
    }

    private const val MAX_A = 144 // denominatori fino a 12: A = s²
    private const val MAX_B = 500
    private val MAX_C = BigInteger.valueOf(1_000_000)
    private val QUADRATIC_TOLERANCE = BigDecimal("1E-20")

    /**
     * x = (p + q√r)/s cercando A·x² + B·x + C = 0 con 1 ≤ A ≤ 144 e |B| ≤ 500 (C è l'intero più vicino).
     * Un numero scritto con poche cifre decimali (1,4142135623) non è irrazionale: si salta, così
     * non può soddisfare per caso la relazione entro la tolleranza.
     */
    private fun quadratic(x: BigDecimal): ExactForm.Quadratic? {
        // Con i limiti A/B/C qui sotto una radice non nulla non può avere questo ordine di grandezza.
        if (x.abs() < BigDecimal("1E-6") || x.abs() > BigDecimal(1_000_000) || x.stripTrailingZeros().scale() <= 20) return null
        val xd = x.toDouble()
        val x2 = x.multiply(x, MathSupport.MC)
        for (a in 1..MAX_A) {
            for (step in 0..2 * MAX_B) {
                val b = if (step % 2 == 0) step / 2 else -(step + 1) / 2 // 0, −1, 1, −2, 2…
                val c = -(a * xd * xd + b * xd)
                val rounded = Math.rint(c)
                if (kotlin.math.abs(c - rounded) > 1e-7 * maxOf(1.0, kotlin.math.abs(c))) continue
                val cc = BigDecimal(rounded)
                if (cc.toBigInteger().abs() > MAX_C) continue
                val ax2 = x2.multiply(BigDecimal(a), MathSupport.MC)
                val bx = x.multiply(BigDecimal(b), MathSupport.MC)
                val residual = ax2.add(bx, MathSupport.MC).add(cc, MathSupport.MC)
                val scale = ax2.abs().max(bx.abs()).max(BigDecimal.ONE)
                if (residual.abs() > scale.multiply(QUADRATIC_TOLERANCE)) continue
                val roots = Surds.integerRoots(BigInteger.valueOf(a.toLong()), BigInteger.valueOf(b.toLong()), cc.toBigInteger()) ?: continue
                if (roots.first.imaginary) return null
                val surd = listOf(roots.first, roots.second).minByOrNull { it.value.subtract(x).abs() }!!
                if (surd.value.subtract(x).abs() > x.abs().multiply(QUADRATIC_TOLERANCE)) continue
                return ExactForm.Quadratic(surd)
            }
        }
        return null
    }

    /** n = s²·r con r senza fattori quadrati. */
    internal fun splitSquare(n: Long): Pair<Long, Long> {
        var s = 1L
        var r = n
        var f = 2L
        while (f * f <= r) {
            while (r % (f * f) == 0L) {
                r /= f * f
                s *= f
            }
            f++
        }
        return s to r
    }
}

/** Frazione ridotta con denominatore positivo. */
data class Fraction(val numerator: BigInteger, val denominator: BigInteger)

object Fractions {
    /** Come sulle calcolatrici: oltre questi limiti il valore resta decimale. */
    private val MAX_DENOMINATOR = BigInteger.valueOf(1_000_000)
    private const val MAX_NUMERATOR_DIGITS = 12
    private val TOLERANCE = BigDecimal("1E-20")

    /**
     * Riconosce la frazione che corrisponde a [x] (calcolato a 34 cifre) con le frazioni continue.
     * Restituisce null se il valore non è razionale con numeri "ragionevoli", per esempio √2 o π.
     */
    fun toFraction(x: BigDecimal): Fraction? {
        if (x.signum() == 0) return Fraction(BigInteger.ZERO, BigInteger.ONE)
        val target = x.abs()
        // La più piccola frazione positiva ammessa è 1/1_000_000: mai confondere un nonzero con 0.
        if (target < BigDecimal("0.0000005")) return null
        val tolerance = target.multiply(TOLERANCE)
        val mc = MathSupport.MC
        var h1 = BigInteger.ONE
        var h2 = BigInteger.ZERO
        var k1 = BigInteger.ZERO
        var k2 = BigInteger.ONE
        var y = target
        repeat(64) {
            val a = y.setScale(0, RoundingMode.FLOOR).toBigIntegerExact()
            val h = a * h1 + h2
            val k = a * k1 + k2
            if (k > MAX_DENOMINATOR) return null
            val approximation = BigDecimal(h).divide(BigDecimal(k), mc)
            if (target.subtract(approximation).abs() <= tolerance) {
                if (h.toString().length > MAX_NUMERATOR_DIGITS) return null
                return Fraction(if (x.signum() < 0) h.negate() else h, k)
            }
            val rest = y.subtract(BigDecimal(a))
            if (rest.signum() == 0) return null
            y = BigDecimal.ONE.divide(rest, mc)
            h2 = h1
            h1 = h
            k2 = k1
            k1 = k
        }
        return null
    }
}
