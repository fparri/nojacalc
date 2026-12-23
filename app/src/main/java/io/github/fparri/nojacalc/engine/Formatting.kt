package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Formato di visualizzazione dei risultati, come i modi Norm/Fix/Sci delle calcolatrici. */
sealed interface NumberFormat {
    /** Fino a 15 cifre significative; notazione scientifica per numeri molto grandi o piccoli. */
    data object Normal : NumberFormat

    /** Numero fisso di decimali (0–9). */
    data class Fix(val decimals: Int) : NumberFormat {
        init {
            require(decimals in 0..9)
        }
    }

    /** Notazione scientifica con un numero fisso di cifre significative (1–10). */
    data class Sci(val digits: Int) : NumberFormat {
        init {
            require(digits in 1..10)
        }
    }

    /** Arrotondato a un numero di cifre significative (1–15), senza zeri finali: 9,8066 → 9,81. */
    data class Sig(val digits: Int) : NumberFormat {
        init {
            require(digits in 1..15)
        }
    }

    /** Codice da salvare e da mostrare: NORM, FIX 2, SCI 4. */
    val code: String
        get() = when (this) {
            Normal -> "NORM"
            is Fix -> "FIX $decimals"
            is Sci -> "SCI $digits"
            is Sig -> "SIG $digits"
        }

    companion object {
        fun parse(code: String?): NumberFormat {
            val parts = code.orEmpty().split(' ')
            val n = parts.getOrNull(1)?.toIntOrNull()
            return when {
                parts[0] == "FIX" && n != null && n in 0..9 -> Fix(n)
                parts[0] == "SCI" && n != null && n in 1..10 -> Sci(n)
                parts[0] == "SIG" && n != null && n in 1..15 -> Sig(n)
                // "ENG" (formato tolto) e valori sconosciuti tornano al formato normale.
                else -> Normal
            }
        }
    }
}

/** Conversione dei risultati nel formato interno (punto decimale, notazione `E`). */
object ResultFormatter {
    /** Cifre significative mostrate all'utente. */
    const val DISPLAY_DIGITS = 15

    private val LARGE = BigDecimal("1E15")
    private val SMALL = BigDecimal("1E-9")

    /** Al massimo tante cifre tra parte intera, antiperiodo e periodo, come le altre cifre mostrate. */
    private const val PERIODIC_DIGITS = 15

    /**
     * Il valore come numero periodico nel formato interno (`0.1_6`, `-2._142857`), se è una frazione il cui
     * decimale si ripete e ci sta in [PERIODIC_DIGITS] cifre; altrimenti null (decimale limitato o troppo lungo).
     */
    fun periodic(value: BigDecimal, strict: Boolean = false): String? {
        val f = Fractions.toFraction(value) ?: return null
        if (strict && BigDecimal(f.denominator).multiply(value).subtract(BigDecimal(f.numerator)).abs() >
            value.abs().multiply(BigDecimal(f.denominator)).multiply(BigDecimal("1E-30"))) return null
        return periodic(f)
    }

    internal fun periodic(f: Fraction): String? {
        var d = f.denominator
        var twos = 0
        var fives = 0
        val two = BigInteger.valueOf(2)
        val five = BigInteger.valueOf(5)
        while (d.mod(two).signum() == 0) {
            d /= two
            twos++
        }
        while (d.mod(five).signum() == 0) {
            d /= five
            fives++
        }
        if (d == BigInteger.ONE) return null
        val pre = maxOf(twos, fives)
        // Lunghezza del periodo: il più piccolo k con 10^k ≡ 1 (mod d).
        var k = 1
        var power = BigInteger.TEN.mod(d)
        while (power != BigInteger.ONE) {
            if (++k > PERIODIC_DIGITS) return null
            power = (power * BigInteger.TEN).mod(d)
        }
        val numerator = f.numerator.abs()
        val integer = numerator / f.denominator
        if (integer.toString().length + pre + k > PERIODIC_DIGITS) return null
        var rest = numerator.mod(f.denominator)
        val digits = StringBuilder()
        repeat(pre + k) {
            rest *= BigInteger.TEN
            digits.append(rest / f.denominator)
            rest = rest.mod(f.denominator)
        }
        val sign = if (f.numerator.signum() < 0) "-" else ""
        return "$sign$integer.${digits.substring(0, pre)}${ExpressionText.PERIOD}${digits.substring(pre)}"
    }

    fun toInternal(value: BigDecimal): String {
        if (value.signum() == 0) return "0"
        val rounded = value.round(MathContext(DISPLAY_DIGITS, RoundingMode.HALF_EVEN)).stripTrailingZeros()
        val abs = rounded.abs()
        if (abs >= LARGE || abs < SMALL) {
            val exponent = MathSupport.exponentOf(rounded)
            val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString()
            return "${mantissa}E$exponent"
        }
        return rounded.toPlainString()
    }

    /** Il risultato nel [format] scelto, sempre nel formato interno. */
    fun format(value: BigDecimal, format: NumberFormat): String = when (format) {
        NumberFormat.Normal -> toInternal(value)
        is NumberFormat.Fix -> fixed(value, format.decimals)
        is NumberFormat.Sci -> scientific(value, format.digits)
        is NumberFormat.Sig -> toInternal(value.round(MathContext(format.digits, RoundingMode.HALF_UP)))
    }

    private fun fixed(value: BigDecimal, decimals: Int): String {
        // Troppe cifre intere per la visualizzazione: si torna al formato normale.
        if (value.abs() >= LARGE) return toInternal(value)
        return value.setScale(decimals, RoundingMode.HALF_UP).toPlainString()
    }

    private fun scientific(value: BigDecimal, digits: Int): String {
        if (value.signum() == 0) return BigDecimal.ZERO.setScale(digits - 1).toPlainString() + "E0"
        val rounded = value.round(MathContext(digits, RoundingMode.HALF_UP))
        val exponent = MathSupport.exponentOf(rounded)
        val mantissa = rounded.movePointLeft(exponent).setScale(digits - 1, RoundingMode.HALF_UP)
        return "${mantissa.toPlainString()}E$exponent"
    }
}

/**
 * Converte il formato interno in testo leggibile secondo la lingua dell'utente:
 * separatori di migliaia e decimali locali, simboli matematici tipografici (× ÷ −)
 * ed esponenti interi brevi scritti in apice (3² e 10⁻³ invece di 3^2 e 10^-3).
 */
class DisplayFormatter(
    private val decimalSeparator: Char = '.',
    /** null = nessun raggruppamento delle migliaia (utile per copiare il numero). */
    private val groupingSeparator: Char? = ',',
    /** Nomi delle funzioni nella lingua dell'utente (es. `gcd` → `MCD`), oltre a quelli predefiniti. */
    functionNames: Map<String, String> = emptyMap(),
    /**
     * true: la notazione scientifica si mostra come sul quaderno (`6,02×10²³`); false: con la E
     * (`6,02E23`), comoda da incollare in altre app.
     */
    private val scientificPowers: Boolean = true,
) {
    /** Token interno (`ncr(`) → testo mostrato (`nCr(`), per ogni funzione. */
    private val functionDisplay: List<Pair<String, String>> = Tokenizer.FUNCTIONS.map { name ->
        val shown = functionNames[name] ?: DISPLAY_NAMES[name] ?: name
        "$name(" to "$shown("
    }
    /**
     * Testo per lo schermo e, per ogni posizione dell'espressione (con Ans già sostituito),
     * la posizione corrispondente nel testo: serve per disegnare e spostare il cursore.
     */
    class Layout(val text: String, val positions: IntArray)

    /** Testo su una riga (le frazioni su due livelli diventano `a/b`): cronologia, appunti, risultati. */
    fun format(internal: String, ans: BigDecimal? = null): String = FractionText.linearize(layout(internal, ans).text)

    fun layout(internal: String, ans: BigDecimal? = null, exact: Fraction? = null, rootOf: Fraction? = null, piMultiple: Fraction? = null): Layout {
        val s = if (ans != null) ExpressionText.expandAns(internal, ans, exact, rootOf, piMultiple) else internal
        val out = StringBuilder()
        val positions = IntArray(s.length + 1)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c.isDigit() || c == '.') {
                i = appendNumber(s, i, out, positions)
                continue
            }
            if (c == '^') {
                val end = superscriptEnd(s, i)
                if (end != null) {
                    positions[i] = out.length
                    for (k in i + 1 until end) {
                        positions[k] = out.length
                        out.append(SUPERSCRIPTS.getValue(s[k]))
                    }
                    i = end
                    continue
                }
            }
            // I token delle funzioni si scrivono interi: "nCr(" non va letto lettera per lettera.
            val function = functionDisplay.firstOrNull { s.startsWith(it.first, i) }
            if (function != null) {
                for (k in i until i + function.first.length) positions[k] = out.length
                out.append(function.second)
                i += function.first.length
                continue
            }
            if (c == ';') {
                positions[i] = out.length
                out.append("; ")
                i++
                continue
            }
            positions[i] = out.length
            out.append(
                when (c) {
                    '*' -> '×'
                    '/' -> '÷'
                    '-' -> '−'
                    else -> c
                }.let { if (it == IntegerDivision.OPERATOR) IntegerDivision.SYMBOL else it.toString() },
            )
            i++
        }
        positions[s.length] = out.length
        return Layout(out.toString(), positions)
    }

    /** Aggiunge il numero che inizia in [start] (con eventuale esponente) e restituisce dove finisce. */
    private fun appendNumber(s: String, start: Int, out: StringBuilder, positions: IntArray): Int {
        var i = start
        while (i < s.length && (s[i].isDigit() || s[i] == '.' || s[i] == ExpressionText.PERIOD)) i++
        val number = s.substring(start, i)
        val dot = number.indexOf('.')
        val integerDigits = if (dot >= 0) dot else number.indexOf(ExpressionText.PERIOD).takeIf { it >= 0 } ?: number.length
        var repeating = false
        number.forEachIndexed { k, ch ->
            positions[start + k] = out.length
            if (groupingSeparator != null && k in 1 until integerDigits && (integerDigits - k) % 3 == 0) {
                out.append(groupingSeparator)
            }
            when {
                // Il segno del periodo non si vede: le cifre dopo hanno la linea sopra.
                ch == ExpressionText.PERIOD -> repeating = true
                ch == '.' -> out.append(decimalSeparator)
                repeating -> out.append(ch).append(OVERLINE)
                else -> out.append(ch)
            }
        }
        // Esponente della notazione scientifica: niente separatori delle migliaia.
        if (i < s.length && s[i] == 'E') {
            positions[i] = out.length
            out.append(if (scientificPowers) "×10" else "E")
            i++
            if (i < s.length && s[i] == '-') {
                positions[i] = out.length
                out.append(if (scientificPowers) '⁻' else '−')
                i++
            }
            while (i < s.length && s[i].isDigit()) {
                positions[i] = out.length
                out.append(if (scientificPowers) SUPERSCRIPTS.getValue(s[i]) else s[i])
                i++
            }
        }
        return i
    }

    /**
     * Se dopo `^` in [caret] c'è un esponente intero breve (es. `2`, `-1`, `10`) che finisce lì,
     * restituisce la posizione dopo l'esponente; altrimenti null e `^` resta visibile.
     */
    private fun superscriptEnd(s: String, caret: Int): Int? {
        var j = caret + 1
        if (j < s.length && s[j] == '-') j++
        val digitsStart = j
        while (j < s.length && s[j].isDigit()) j++
        val digits = j - digitsStart
        if (digits !in 1..3) return null
        // 2^1.5, 2^3! (= 2^6) e 2^3^2 restano scritti per esteso per non confondere.
        if (j < s.length && s[j] in ".E!%^") return null
        return j
    }

    companion object {
        /** Linea sopra le cifre del periodo (carattere combinante, dopo ogni cifra). */
        const val OVERLINE = '\u0305'

        /** Nomi mostrati per le funzioni il cui nome interno è diverso. */
        private val DISPLAY_NAMES = mapOf(
            "asin" to "sin⁻¹",
            "acos" to "cos⁻¹",
            "atan" to "tan⁻¹",
            "root" to "ⁿ√",
            "ncr" to "nCr",
            "npr" to "nPr",
        )
        private val SUPERSCRIPTS = mapOf(
            '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
            '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹', '-' to '⁻',
        )
    }
}

/**
 * Testo dei risultati: in forma esatta (frazione, radicale, multiplo di π) oppure come decimale
 * nel [format] scelto. I numeri interi restano sempre nel formato scelto.
 */
class SolutionFormatter(
    private val display: DisplayFormatter,
    private val format: NumberFormat = NumberFormat.Normal,
) {

    /**
     * @param asFraction true per la forma esatta (tasto a/b), se il valore ne ha una.
     * @param compound false nelle tabelle: niente (1 + √5)/2, troppo largo e lento da cercare per tante celle.
     */
    fun value(x: BigDecimal, asFraction: Boolean, compound: Boolean = true, literal: String? = null): String {
        // Un decimale scritto esplicitamente non è una costante irrazionale o un periodico.
        // Converti in frazione soltanto quando il prodotto esatto verifica il valore originario.
        val entered = literal?.toBigDecimalOrNull()
        if (entered != null) {
            if (asFraction && entered.compareTo(x) == 0) {
                val fraction = Fractions.toFraction(x)
                if (fraction != null && BigDecimal(fraction.denominator).multiply(entered).compareTo(BigDecimal(fraction.numerator)) == 0) {
                    exact(x, compound)?.let { return it }
                }
            }
            return display.format(ResultFormatter.format(x, format))
        }
        if (asFraction) exact(x, compound, strict = literal != null)?.let { return it }
        // In decimale i numeri periodici si scrivono con il periodo: 0,3̅ invece di 0,333333333333333.
        if (format == NumberFormat.Normal) ResultFormatter.periodic(x, strict = literal != null)?.let { return display.format(it) }
        return display.format(ResultFormatter.format(x, format))
    }

    /** Risultato della calcolatrice con provenienza nota. Nessun riconoscimento euristico per i razionali provati. */
    internal fun calculator(result: EvalResult.Success, asFraction: Boolean): Pair<String, Boolean> {
        val f = result.exact
        if (f != null) {
            if (asFraction && f.denominator != BigInteger.ONE &&
                f.numerator.abs().toString().length <= 15 && f.denominator.toString().length <= 15)
                return ratio(f.numerator, "", f.denominator) to true
            if (format == NumberFormat.Normal) ResultFormatter.periodic(f)?.let { return display.format(it) to true }
            val shown = ResultFormatter.format(result.value, format)
            val decimal = shown.toBigDecimalOrNull()
            val equal = decimal != null && decimal.multiply(BigDecimal(f.denominator)).compareTo(BigDecimal(f.numerator)) == 0
            return display.format(shown) to equal
        }
        // Una radice diretta ha una prova semplice: il quadrato della forma riconosciuta
        // deve coincidere esattamente con il radicando razionale e il segno deve essere positivo.
        if (asFraction && result.piMultiple != null) {
            val q = result.piMultiple
            if (q.numerator.abs().toString().length <= 15 && q.denominator.toString().length <= 15)
                return ratio(q.numerator,"π",q.denominator) to true
        }
        if (asFraction && result.rootOf != null) {
            val form = ExactForms.recognize(result.value, compound = false, strict = true)
            if (form is ExactForm.Radical && form.coefficient.numerator.signum() == result.value.signum()) {
                val square = RationalMath.multiply(form.coefficient, form.coefficient)?.let {
                    RationalMath.multiply(it, Fraction(BigInteger.valueOf(form.radicand), BigInteger.ONE))
                }
                if (square == result.rootOf)
                    return ratio(form.coefficient.numerator, "√${display.format(form.radicand.toString())}", form.coefficient.denominator) to true
            }
        }
        // Le altre forme riconosciute numericamente restano compatibili, ma non dimostrate.
        return value(result.value, asFraction, literal = "") to false
    }

    /** La forma esatta di [x] (es. "√3/2", "−3π/4", "11/12", "1/e", "(1 + √5)/2"), oppure null per gli interi e i valori senza forma esatta. */
    fun exact(x: BigDecimal, compound: Boolean = true, strict: Boolean = false): String? = when (val form = ExactForms.recognize(x, compound, strict)) {
        is ExactForm.Rational -> if (form.value.denominator == BigInteger.ONE) null else ratio(form.value.numerator, "", form.value.denominator)
        is ExactForm.Radical -> ratio(form.coefficient.numerator, "√${display.format(form.radicand.toString())}", form.coefficient.denominator)
        is ExactForm.PiMultiple -> ratio(form.coefficient.numerator, "π", form.coefficient.denominator)
        is ExactForm.EPower -> ePower(form.coefficient.numerator, form.coefficient.denominator, form.power)
        is ExactForm.Quadratic -> SurdText { display.format(it.toString()) }.text(form.surd)
        null -> null
    }

    /** k·eⁿ come a scuola: "e²", "3e/2", "1/e", "2/e²", "3/(2e)". */
    private fun ePower(numerator: BigInteger, denominator: BigInteger, power: Int): String {
        val symbol = "e" + when (kotlin.math.abs(power)) { 2 -> "²"; 3 -> "³"; else -> "" }
        if (power > 0) return ratio(numerator, symbol, denominator)
        val sign = if (numerator.signum() < 0) "−" else ""
        val top = display.format(numerator.abs().toString())
        val bottom = if (denominator == BigInteger.ONE) symbol else "(" + display.format(denominator.toString()) + symbol + ")"
        return "$sign$top/$bottom"
    }

    /** p·simbolo/q, scritto come a scuola: "√3/2", "2√2", "−π", "3π/4". */
    private fun ratio(numerator: BigInteger, symbol: String, denominator: BigInteger): String {
        val sign = if (numerator.signum() < 0) "−" else ""
        val magnitude = numerator.abs()
        val coefficient = if (symbol.isNotEmpty() && magnitude == BigInteger.ONE) "" else display.format(magnitude.toString())
        val top = sign + coefficient + symbol
        return if (denominator == BigInteger.ONE) top else top + "/" + display.format(denominator.toString())
    }

    /** `re + im·i` oppure `re − im·i`. */
    fun complex(re: BigDecimal, im: BigDecimal, plus: Boolean, asFraction: Boolean): String {
        val imText = value(im, asFraction)
        val imaginary = when {
            imText == "1" -> "i"
            '/' in imText -> "($imText)i"
            // i√3 e 2i√3: la i prima della radice, per non leggere √(3i).
            '√' in imText -> imText.replace("√", "i√")
            else -> imText + "i"
        }
        if (re.signum() == 0) return if (plus) imaginary else "−$imaginary"
        return value(re, asFraction) + (if (plus) " + " else " − ") + imaginary
    }
}
