package io.github.fparri.nojacalc.engine

/**
 * Numeri e calcoli dentro un testo copiato in un'altra app, da proporre come chip sopra il tastierino.
 *
 * Prima i calcoli interi (cifre, operatori e parentesi: `3 × (2 + 1)`), poi i numeri da soli, anche con i
 * separatori delle migliaia (`1.234,50 €` → 1234,5). Il risultato è nel formato interno del motore
 * (punto decimale, `*`, `/`, `-`), senza doppioni e al massimo [MAX] valori.
 * Date (30/11/2026), orari (23:40) e numeri di telefono (+39 347 123 4567) si saltano: non sono calcoli.
 */
object ClipboardNumbers {
    const val MAX = 4
    private const val MAX_TEXT = 2000

    /** Cifre, separatori e spazi stretti (anche quelli usati come separatore delle migliaia). */
    private const val NUMBER = "\\d(?:[\\d.,'\\u00A0\\u202F]*\\d)?"
    private val number = Regex(NUMBER)
    private val scientificE = Regex("^([+−-]?$NUMBER)[eE]([+−-]?\\d{1,5})$")
    private val scientificPower = Regex("^([+−-]?$NUMBER)\\s*[×*]\\s*10(?:\\^([+−-]?\\d{1,5})|([⁺⁻⁰¹²³⁴⁵⁶⁷⁸⁹]{1,6}))$")

    /** Solo una notazione scientifica completa negli appunti, senza reinterpretare testo misto. */
    private fun scientific(text: String, decimalSeparator: Char): String? {
        val m = scientificE.matchEntire(text) ?: scientificPower.matchEntire(text) ?: return null
        val mantissaText = m.groupValues[1].replace('−', '-')
        val sign = if (mantissaText.startsWith('-')) -1 else 1
        val mantissa = normalize(mantissaText.trimStart('+', '-'), decimalSeparator)?.toBigDecimalOrNull() ?: return null
        val exponentText = m.groupValues[2].ifEmpty { m.groupValues.getOrElse(3) { "" }.map { c ->
            val i = "⁰¹²³⁴⁵⁶⁷⁸⁹".indexOf(c)
            if (i >= 0) '0' + i else if (c == '⁻') '-' else '+'
        }.joinToString("") }.replace('−','-')
        val exponent = exponentText.toIntOrNull()?.takeIf { it in -MathSupport.MAX_EXPONENT..MathSupport.MAX_EXPONENT } ?: return null
        val value = mantissa.scaleByPowerOfTen(exponent).multiply(java.math.BigDecimal(sign))
        if (value.signum() != 0 && MathSupport.exponentOf(value) !in -MathSupport.MAX_EXPONENT..MathSupport.MAX_EXPONENT) return null
        return ResultFormatter.toInternal(value)
    }
    private val formula = Regex("[(\\d][\\d.,'\\u00A0\\u202F+\\-−*×x/÷:() ]*[\\d)]")
    private val operator = Regex("[+\\-−*×x/÷:]")

    /** Date: 30/11/2026, 30-11-26, 30.11.2026 e 2026-11-30. */
    private val date = Regex("(?<![\\d.,/])(?:\\d{1,2}([/.-])\\d{1,2}\\1\\d{2,4}|\\d{4}-\\d{1,2}-\\d{1,2})(?![\\d/])")

    /** Orari: 8:30, 23:40, 12:05:30 (i due punti attaccati e i minuti fino a 59). */
    private val time = Regex("(?<![\\d:])\\d{1,2}:[0-5]\\d(?::[0-5]\\d)?(?![\\d:])")

    /** Possibili numeri di telefono: cifre a gruppi separati da spazi o trattini, oppure con il + davanti. */
    private val phoneLike = Regex("\\+?\\d[\\d -]{7,}\\d")

    /** Migliaia separate da spazi normali (1 234 567): solo gruppi di tre cifre esatte. */
    private val spacedThousands = Regex("(?<![\\d.,])(\\d{1,3})((?: \\d{3})+)(?![\\d.,]?\\d)")

    /**
     * @param decimalSeparator il separatore decimale del telefono (',' in italiano): un numero come `2,5`
     * o `1.234` si legge secondo la lingua, quando da solo non basta a capirlo.
     */
    fun extract(text: CharSequence, decimalSeparator: Char = ','): List<String> {
        val raw = text.take(MAX_TEXT).toString()
        val trimmed = raw.trim()
        // Non estrarre 2,5 e 10 separatamente se la notazione scientifica è riconosciuta ma fuori range.
        if (scientificE.matches(trimmed) || scientificPower.matches(trimmed)) return listOfNotNull(scientific(trimmed, decimalSeparator))
        val cleaned = raw
            .let { phoneLike.replace(it) { m -> if (isPhone(m.value)) " " else m.value } }
            .let { date.replace(it, " ") }
            .let { time.replace(it, " ") }
        val source = spacedThousands.replace(cleaned) { it.value.replace(" ", "") }
        val found = LinkedHashSet<String>()
        // Calcoli: almeno un operatore tra due numeri, e il motore deve riuscire a calcolarli.
        for (m in formula.findAll(source)) {
            val candidate = m.value.trim()
            if (!operator.containsMatchIn(candidate.drop(1))) continue
            internalFormula(candidate, decimalSeparator)?.let(found::add)
        }
        // Numeri da soli, con il segno meno se attaccato.
        for (m in number.findAll(source)) {
            val negative = m.range.first > 0 && source[m.range.first - 1] in "-−" &&
                (m.range.first < 2 || !source[m.range.first - 2].isLetterOrDigit())
            val value = normalize(m.value, decimalSeparator) ?: continue
            found += if (negative) "-$value" else value
        }
        return found.take(MAX)
    }

    /**
     * Un numero di telefono: con il + davanti, oppure almeno 9 cifre a gruppi irregolari (347 123 4567,
     * 02-1234-5678). Le migliaia scritte con gli spazi (1 234 567) hanno gruppi di tre e restano numeri.
     */
    private fun isPhone(text: String): Boolean {
        val groups = text.trimStart('+').split(' ', '-').filter { it.isNotEmpty() }
        if (groups.sumOf { it.length } < 9 || groups.any { g -> !g.all(Char::isDigit) }) return false
        if (text.startsWith('+')) return true
        if (groups.size < 2) return false
        return '-' in text || groups.drop(1).any { it.length != 3 } || groups[0].length > 3
    }

    /** Un calcolo scritto a mano, nel formato interno; null se non si riesce a calcolare. */
    private fun internalFormula(text: String, decimalSeparator: Char): String? {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val m = number.matchAt(text, i)
            if (m != null) {
                out.append(normalize(m.value, decimalSeparator) ?: return null)
                i = m.range.last + 1
                continue
            }
            when (val c = text[i]) {
                ' ' -> Unit
                '×', 'x', '*' -> out.append('*')
                '÷', ':', '/' -> out.append('/')
                '−', '-' -> out.append('-')
                '+', '(', ')' -> out.append(c)
                else -> return null
            }
            i++
        }
        val result = out.toString()
        return result.takeIf { evaluate(it) is EvalResult.Success }
    }

    /**
     * Un numero con i separatori come lo scrive una persona, nel formato interno ("1234.5").
     * Con punto e virgola insieme l'ultimo è il decimale; un separatore ripetuto, o seguito da tre cifre e
     * diverso da quello del telefono, è delle migliaia.
     */
    internal fun normalize(raw: String, decimalSeparator: Char): String? {
        val text = raw.filterNot { it == ' ' || it == ' ' || it == '\'' }
        val dots = text.count { it == '.' }
        val commas = text.count { it == ',' }
        val decimal: Char? = when {
            dots == 0 && commas == 0 -> null
            dots > 0 && commas > 0 -> if (text.lastIndexOf('.') > text.lastIndexOf(',')) '.' else ','
            else -> {
                val sep = if (dots > 0) '.' else ','
                val count = maxOf(dots, commas)
                val after = text.length - text.lastIndexOf(sep) - 1
                when {
                    count > 1 -> null // 1.234.567: migliaia
                    after == 3 && sep != decimalSeparator -> null // 1.234 in italiano
                    else -> sep
                }
            }
        }
        val grouping = if (decimal == null) setOf('.', ',') else setOf('.', ',') - decimal
        val plain = text.filterNot { it in grouping }.replace(decimal ?: ' ', '.')
        if (plain.count { it == '.' } > 1) return null
        val value = plain.toBigDecimalOrNull() ?: return null
        return ResultFormatter.toInternal(value)
    }
}
