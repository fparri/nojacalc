package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import java.math.BigInteger

/** Tasti che modificano l'espressione. */
sealed interface CalcKey {
    data class Digit(val digit: Char) : CalcKey
    data object Decimal : CalcKey

    /** Le cifre scritte dopo si ripetono: 0,1 → periodo → 6 è 0,1666… */
    data object Period : CalcKey
    /** `+ - * / ^` */
    data class Operator(val symbol: Char) : CalcKey
    data object Percent : CalcKey
    data object Factorial : CalcKey
    data object Square : CalcKey
    data object Reciprocal : CalcKey
    data object SquareRoot : CalcKey
    /** `sin cos tan asin acos atan ln log` */
    data class Function(val name: String) : CalcKey
    /** `π` oppure `e` */
    data class Constant(val symbol: Char) : CalcKey
    /** Una delle [VARIABLES]. */
    data class Variable(val name: Char) : CalcKey
    data object ExpE : CalcKey
    data object Exp10 : CalcKey
    /** ×10ⁿ: notazione scientifica (`6.02E23`); da solo vale 1×10ⁿ. */
    data object Exponent : CalcKey
    /** Frazione su due livelli (tasto ▫/▫): il cursore va nel numeratore. */
    data object Fraction : CalcKey
    /** Parentesi "intelligente": apre o chiude in base al contesto. */
    data object Parentheses : CalcKey
    /** `;`: separa gli argomenti delle funzioni come `log(2;8)` o `nCr(5;2)`. */
    data object Separator : CalcKey
    data object OpenParen : CalcKey
    data object CloseParen : CalcKey
    data object Backspace : CalcKey
    data object Clear : CalcKey
    data object Equals : CalcKey
}

/**
 * Stato dell'editor.
 * @property expression espressione nel formato interno; `@` indica il risultato precedente.
 * @property ans risultato dell'ultimo calcolo, a piena precisione.
 * @property justEvaluated true subito dopo aver premuto "=".
 * @property error errore dell'ultimo "=", se presente.
 * @property cursor posizione del cursore nell'espressione; null = in fondo (il caso normale).
 *   Quando il cursore non è in fondo l'espressione non contiene `@`.
 */
data class CalculatorState(
    val expression: String = "",
    val ans: BigDecimal? = null,
    val justEvaluated: Boolean = false,
    val error: CalcError? = null,
    val cursor: Int? = null,
    /** Resto della divisione con resto (÷R): il risultato è "[ans] resto [remainder]". */
    val remainder: BigInteger? = null,
    val errorRange: IntRange? = null,
    val ansExact: Fraction? = null,
    val ansRootOf: Fraction? = null,
    val ansPiMultiple: Fraction? = null,
)

/** Calcolo completato con "=", da salvare nella cronologia (formato interno). */
data class CompletedCalculation(val expression: String, val result: String, val remainder: String? = null, val exact: Fraction? = null, val raw: String? = null, val rootOf: Fraction? = null, val piMultiple: Fraction? = null)

data class Transition(val state: CalculatorState, val completed: CompletedCalculation? = null)

/** Funzioni di utilità sul testo dell'espressione. */
object ExpressionText {
    private val FUNCTION_TOKENS = Tokenizer.FUNCTIONS.map { "$it(" }

    /**
     * Frazioni su due livelli nel formato interno: `{numeratore~denominatore}`. I tre segni si inseriscono
     * e si cancellano sempre insieme, quindi una frazione è sempre completa.
     */
    const val FRACTION_OPEN = '{'
    const val FRACTION_BAR = '~'
    const val FRACTION_CLOSE = '}'

    /**
     * Numeri periodici: le cifre dopo `_` sono il periodo (`0.1_6` = 0,1̅6̅… cioè 1/6). Sullo schermo `_`
     * non si vede e le cifre del periodo hanno la linea sopra.
     */
    const val PERIOD = '_'

    /**
     * Inizio della parte in cui si sta scrivendo: subito dopo `{` o `~` della frazione aperta più
     * all'interno, oppure 0 fuori dalle frazioni. Parentesi e `;` contano solo in questa parte.
     */
    fun slotStart(s: String): Int {
        val stack = ArrayDeque<Int>()
        s.forEachIndexed { i, c ->
            when (c) {
                FRACTION_OPEN -> stack.add(i + 1)
                FRACTION_BAR -> if (stack.isNotEmpty()) {
                    stack.removeLast()
                    stack.add(i + 1)
                }
                FRACTION_CLOSE -> stack.removeLastOrNull()
            }
        }
        return stack.lastOrNull() ?: 0
    }

    /**
     * True se [s] finisce dentro il denominatore di una frazione con un operando completo e le parentesi
     * del denominatore chiuse: il punto in cui, scrivendo "su una riga", la frazione è finita.
     */
    fun finishedDenominator(s: String): Boolean {
        val start = slotStart(s)
        if (start == 0 || s[start - 1] != FRACTION_BAR) return false
        val slot = s.substring(start)
        return slot.isNotEmpty() && slot.count { it == '(' } == slot.count { it == ')' } && endsWithOperand(s)
    }

    /** Frazioni ancora aperte prima della fine di [s] (quante frazioni contengono il cursore). */
    fun fractionDepth(s: String): Int {
        var depth = 0
        for (c in s) {
            if (c == FRACTION_OPEN) depth++
            if (c == FRACTION_CLOSE) depth = maxOf(0, depth - 1)
        }
        return depth
    }

    /** Frazioni una dentro l'altra al massimo: oltre non si leggono più (e il disegno resta leggero). */
    const val MAX_FRACTION_DEPTH = 6

    /** True se [s] contiene una frazione su due livelli. */
    fun hasFraction(s: CharSequence): Boolean = s.contains(FRACTION_OPEN)

    /**
     * Sostituisce `@` con il valore di Ans. Un valore negativo va tra parentesi se non è in prima posizione
     * o se è seguito da `^ ! %`: altrimenti `−5^2` si leggerebbe −(5²) invece di (−5)².
     */
    fun expandAns(expression: String, ans: BigDecimal, exact: Fraction? = null, rootOf: Fraction? = null, piMultiple: Fraction? = null): String {
        if ('@' !in expression) return expression
        // Un periodico resta esatto: 1/3 diventa 0.3_ e non 0.333333333333333.
        val text = exact?.let { ResultFormatter.periodic(it) ?: RationalMath.expression(it) }
            ?: piMultiple?.let { "(${RationalMath.expression(it)}*π)" }
            ?: rootOf?.let { "(${if (ans.signum() < 0) "-" else ""}√(${RationalMath.expression(it)}))" }
            ?: ans.stripTrailingZeros().let { if (it.scale() <= 0 && it.precision() - it.scale() <= 15) it.toPlainString() else it.toString().replace("E+", "E") }
        val out = StringBuilder()
        expression.forEachIndexed { index, c ->
            if (c == '@') {
                val next = expression.getOrNull(index + 1)
                val wrap = text.startsWith('-') && (index > 0 || (next != null && next in "^!%"))
                if (wrap) out.append('(').append(text).append(')') else out.append(text)
            } else {
                out.append(c)
            }
        }
        return out.toString()
    }

    /** Espansione comune a cronologia, editor e visualizzazione. */
    fun expandHistoryAns(expression: String, state: CalculatorState, value: BigDecimal): String =
        expandAns(expression, value, state.ansExact, state.ansRootOf, state.ansPiMultiple)

    /** Offset nella forma espansa, per cursore e sottolineatura degli errori. */
    internal fun expandedOffsets(expression: String, ans: BigDecimal?, exact: Fraction?, rootOf: Fraction? = null, piMultiple: Fraction? = null): IntArray {
        if (ans == null || '@' !in expression) return IntArray(expression.length + 1) { it }
        val offsets = IntArray(expression.length + 1)
        val text = expandAns("@", ans, exact, rootOf, piMultiple)
        expression.forEachIndexed { i, c ->
            offsets[i + 1] = offsets[i] + if (c != '@') 1 else {
                val wrap = text.startsWith('-') && (i > 0 || expression.getOrNull(i + 1)?.let { it in "^!%" } == true)
                text.length + if (wrap) 2 else 0
            }
        }
        return offsets
    }

    /**
     * La funzione la cui parentesi è ancora aperta più all'interno alla fine di [s]:
     * il nome (es. `"log"`), `""` per una parentesi semplice, null se nessuna parentesi è aperta.
     */
    fun openFunction(s: String): String? {
        val stack = ArrayDeque<String>()
        var i = slotStart(s)
        while (i < s.length) {
            val token = FUNCTION_TOKENS.firstOrNull { s.startsWith(it, i) }
            when {
                token != null -> {
                    stack.add(token.dropLast(1))
                    i += token.length
                    continue
                }
                s[i] == '(' -> stack.add("")
                s[i] == ')' -> stack.removeLastOrNull()
            }
            i++
        }
        return stack.lastOrNull()
    }

    /** Il numero che si sta digitando alla fine dell'espressione (può essere vuoto). */
    fun currentNumber(s: String): String {
        var i = s.length
        while (i > 0) {
            val c = s[i - 1]
            if (c.isDigit() || c == '.' || c == 'E' || c == PERIOD) {
                i--
            } else if (c == '-' && i >= 2 && s[i - 2] == 'E') {
                i--
            } else {
                break
            }
        }
        return s.substring(i)
    }

    /** True se l'espressione termina con un operando completo (numero, costante, variabile, parentesi chiusa...). */
    fun endsWithOperand(s: String): Boolean {
        val c = s.lastOrNull() ?: return false
        return c.isDigit() || c == '.' || c == PERIOD || c in ")πe!%@" || c == FRACTION_CLOSE || c in VARIABLES
    }

    fun endsWithFunctionToken(s: String): String? = FUNCTION_TOKENS.firstOrNull { s.endsWith(it) }

    /** True se l'espressione è un solo numero: non c'è nulla da calcolare. */
    fun isSingleNumber(s: String): Boolean = s.isNotEmpty() && currentNumber(s) == s && PERIOD !in s

    /** Intervalli [inizio, fine) dei token di più caratteri (`sin(`, `asin(`…), dentro i quali il cursore non va. */
    fun tokenSpans(s: String): List<IntRange> {
        val spans = mutableListOf<IntRange>()
        var i = 0
        while (i < s.length) {
            val token = FUNCTION_TOKENS.firstOrNull { s.startsWith(it, i) }
            if (token != null) {
                spans += i until i + token.length
                i += token.length
            } else {
                i++
            }
        }
        return spans
    }

    /**
     * Dove inizia l'operando che termina in fondo a [s] (numero, variabile, parentesi, funzione, frazione,
     * con eventuali √ davanti, !/% dopo e potenze), oppure null se [s] non termina con un operando.
     * È il numeratore che il tasto ÷ prende in modalità "come Casio".
     */
    fun operandStart(s: String): Int? {
        if (!endsWithOperand(s)) return null
        var end = s.length
        while (end > 0 && s[end - 1] in "!%") end--
        if (end == 0) return null
        var start = when (val c = s[end - 1]) {
            ')', FRACTION_CLOSE -> {
                val open = if (c == ')') '(' else FRACTION_OPEN
                var depth = 0
                var k = end - 1
                while (k >= 0) {
                    if (s[k] == c) depth++
                    if (s[k] == open && --depth == 0) break
                    k--
                }
                if (k < 0) return null
                // Il nome della funzione fa parte dell'operando: sin(30) intero.
                val function = FUNCTION_TOKENS.firstOrNull { s.startsWith(it, k - it.length + 1) && k - it.length + 1 >= 0 }
                if (c == ')' && function != null) k - function.length + 1 else k
            }
            else -> if (c.isDigit() || c == '.' || c == PERIOD) end - currentNumber(s.substring(0, end)).length else end - 1
        }
        while (start > 0 && s[start - 1] == '√') start--
        // Una potenza resta intera: 2^3 ÷ … → (2³)/….
        if (start > 0 && s[start - 1] == '^') {
            val base = operandStart(s.substring(0, start - 1))
            if (base != null) start = base
        }
        return start
    }

    /** Porta una posizione interna a un token al suo inizio (direction < 0) o alla sua fine. */
    fun snap(s: String, position: Int, direction: Int = 1): Int {
        val span = tokenSpans(s).firstOrNull { position > it.first && position <= it.last } ?: return position
        return if (direction < 0) span.first else span.last + 1
    }
}

/** Logica di inserimento dei tasti, indipendente da Android e quindi facilmente testabile. */
object CalculatorEditor {
    private const val OPERATORS = "+-*/^" + IntegerDivision.OPERATOR
    private const val MAX_DIGITS = 20

    fun onKey(
        state: CalculatorState,
        key: CalcKey,
        angleUnit: AngleUnit,
        variables: Map<Char, BigDecimal> = emptyMap(),
        /** Modalità "come Casio": il tasto ÷ scrive una frazione su due livelli. */
        divisionMakesFraction: Boolean = false,
        variableExact: Map<Char, Fraction> = emptyMap(),
    ): Transition {
        if (key == CalcKey.Equals) return equals(state, angleUnit, variables, variableExact)
        if (key == CalcKey.Clear) return Transition(CalculatorState())
        if (key == CalcKey.Backspace && state.ans != null && state.expression.endsWith('@') && state.cursor == null) {
            val expanded = editable(state)
            if (expanded.expression.endsWith(ExpressionText.FRACTION_CLOSE))
                return onKey(expanded, key, angleUnit, variables, divisionMakesFraction, variableExact)
        }

        // Le regole guardano il testo prima del cursore; quello dopo resta com'è.
        val full = state.expression
        val position = (state.cursor ?: full.length).coerceIn(0, full.length)
        val s = full.substring(0, position)
        val rest = full.substring(position)
        val fresh = state.justEvaluated
        // Modalità "come Casio": le frazioni nascono dal ÷, quindi si scrive come su una riga. Un operatore
        // dopo un denominatore finito esce dalla frazione, così 2÷3+1 è 2/3 + 1 e 2÷3÷4 è (2/3)/4, come
        // vuole la precedenza delle operazioni (la potenza invece resta dentro: 2÷3² = 2/9).
        if (divisionMakesFraction && !fresh && key is CalcKey.Operator && key.symbol in "+-*/" &&
            rest.startsWith(ExpressionText.FRACTION_CLOSE) && ExpressionText.finishedDenominator(s)
        ) {
            val after = position + 1
            return onKey(state.copy(cursor = after.takeIf { it < full.length }), key, angleUnit, variables, divisionMakesFraction, variableExact)
        }
        fractionKey(state, s, rest, key, divisionMakesFraction)?.let { return Transition(it) }
        // Dentro un esponente appena aperto ("1E", "1E-") vanno bene solo cifre, il segno meno e la cancellazione.
        val inExponent = !fresh && (s.endsWith('E') || s.endsWith("E-"))
        val exponentKey = key is CalcKey.Digit || key == CalcKey.Backspace || key == CalcKey.Operator('-')
        val prefix = if (inExponent && !exponentKey) s else when (key) {
            is CalcKey.Digit -> if (fresh) key.digit.toString() else digit(s, key.digit)
            CalcKey.Decimal -> if (fresh) "0." else decimal(s)
            CalcKey.Period -> if (fresh) "0.${ExpressionText.PERIOD}" else period(s)
            is CalcKey.Operator -> if (fresh) "@${key.symbol}" else operator(s, key.symbol)
            CalcKey.Percent -> postfix(s, "%", fresh)
            CalcKey.Factorial -> postfix(s, "!", fresh)
            CalcKey.Square -> postfix(s, "^2", fresh)
            CalcKey.Reciprocal -> postfix(s, "^-1", fresh)
            CalcKey.SquareRoot -> operandStart(s, "√", fresh)
            is CalcKey.Function -> operandStart(s, "${key.name}(", fresh)
            is CalcKey.Constant -> operandStart(s, key.symbol.toString(), fresh)
            is CalcKey.Variable -> operandStart(s, key.name.toString(), fresh)
            CalcKey.ExpE -> operandStart(s, "e^(", fresh)
            CalcKey.Exp10 -> operandStart(s, "10^(", fresh)
            CalcKey.Exponent -> if (fresh) exponentAfterResult(state.ans, state.ansExact) else exponent(s)
            CalcKey.Fraction -> s // gestito da fractionKey
            CalcKey.Parentheses -> if (fresh) "(" else parentheses(s)
            CalcKey.Separator -> if (fresh) s else separator(s)
            CalcKey.OpenParen -> operandStart(s, "(", fresh)
            CalcKey.CloseParen -> if (fresh) s else closeParen(s)
            CalcKey.Backspace -> backspace(s, state)
            CalcKey.Clear, CalcKey.Equals -> s
        }
        val keepRest = !fresh && rest.isNotEmpty()
        return Transition(
            state.copy(
                expression = if (keepRest) prefix + rest else prefix,
                justEvaluated = false,
                error = null, errorRange = null,
                cursor = if (keepRest) prefix.length else null,
            ),
        )
    }

    /**
     * Tasti che riguardano le frazioni su due livelli (il cursore finisce dentro la frazione, quindi non
     * seguono la regola generale "testo prima del cursore + resto"); null per tutti gli altri casi.
     */
    private fun fractionKey(
        state: CalculatorState,
        s: String,
        rest: String,
        key: CalcKey,
        divisionMakesFraction: Boolean,
    ): CalculatorState? {
        val fresh = state.justEvaluated
        if (!fresh && (s.endsWith('E') || s.endsWith("E-"))) return null
        val makesFraction = key == CalcKey.Fraction || (key == CalcKey.Operator('/') && divisionMakesFraction)
        if (makesFraction && !fresh && ExpressionText.fractionDepth(s) >= ExpressionText.MAX_FRACTION_DEPTH) return state
        val open = ExpressionText.FRACTION_OPEN
        val bar = ExpressionText.FRACTION_BAR
        val close = ExpressionText.FRACTION_CLOSE
        fun place(before: String, after: String, cursor: Int) = state.copy(
            expression = before + after,
            justEvaluated = false,
            error = null, errorRange = null,
            cursor = cursor.takeIf { it < (before + after).length },
        )
        val tail = if (fresh) "" else rest
        return when {
            key == CalcKey.Fraction -> {
                // Frazione vuota, cursore nel numeratore.
                val before = operandStart(s, open.toString(), fresh)
                place(before, "$bar$close$tail", before.length)
            }
            key == CalcKey.Operator('/') && divisionMakesFraction -> {
                if (fresh) return place("$open@$bar", "$close", 3)
                // L'operando prima del cursore diventa il numeratore; il cursore va nel denominatore.
                val start = ExpressionText.operandStart(s)
                if (start == null) {
                    val before = s + open
                    place(before, "$bar$close$tail", before.length)
                } else {
                    val before = s.substring(0, start) + open + s.substring(start) + bar
                    place(before, "$close$tail", before.length)
                }
            }
            key == CalcKey.Backspace && !fresh -> when (s.lastOrNull()) {
                // Dopo una frazione si entra nel denominatore; all'inizio del denominatore si torna al numeratore.
                close, bar -> state.copy(cursor = s.length - 1, error = null, errorRange = null)
                open -> if (rest.startsWith("$bar$close")) {
                    // Frazione vuota: sparisce.
                    place(s.dropLast(1), rest.drop(2), s.length - 1)
                } else {
                    state.copy(cursor = s.length - 1, error = null, errorRange = null)
                }
                else -> null
            }
            else -> null
        }
    }

    /** Inserisce un valore (per esempio dalla cronologia) nella posizione del cursore. */
    fun insertValue(state: CalculatorState, value: String, exact: Fraction? = null, raw: BigDecimal? = null, rootOf: Fraction? = null, piMultiple: Fraction? = null): CalculatorState {
        val s = state.expression
        if (state.justEvaluated || s.isEmpty()) {
            // Come dopo "=": il valore diventa Ans, quindi x², ! e % si applicano al numero intero
            // (anche negativo) e una cifra digitata subito dopo lo sostituisce.
            val number = raw ?: exact?.let(RationalMath::value) ?: if (ExpressionText.PERIOD in value) runCatching { Tokenizer.periodic(value) }.getOrNull() else value.toBigDecimalOrNull()
            if (number != null) return CalculatorState(expression = "@", ans = number, justEvaluated = true, ansExact = exact, ansRootOf = rootOf, ansPiMultiple = piMultiple)
        }
        // A metà espressione il valore resta un blocco unico: negativi e notazione E vanno tra parentesi,
        // altrimenti x² agirebbe senza il segno o una cifra digitata dopo finirebbe nell'esponente.
        val inserted = exact?.let(RationalMath::expression) ?: piMultiple?.let { "("+RationalMath.expression(it)+"*π)" }
            ?: rootOf?.takeIf { raw != null }?.let { "("+(if(raw!!.signum()<0) "-" else "")+"√("+RationalMath.expression(it)+"))" } ?: raw?.toString()?.replace("E+", "E") ?: value
        val text = if (inserted.startsWith('-') || 'E' in inserted || ExpressionText.PERIOD in inserted) "($inserted)" else inserted
        val position = (state.cursor ?: s.length).coerceIn(0, s.length)
        val before = s.substring(0, position)
        val after = s.substring(position)
        val prefix = when {
            state.justEvaluated || before.isEmpty() -> text
            ExpressionText.endsWithOperand(before) -> "$before*$text"
            else -> before + text
        }
        val keepRest = !state.justEvaluated && after.isNotEmpty()
        return state.copy(
            expression = if (keepRest) prefix + after else prefix,
            justEvaluated = false,
            error = null, errorRange = null,
            cursor = if (keepRest) prefix.length else null,
        )
    }

    /** Anteprima del risultato mentre si digita; null se non c'è nulla da mostrare. */
    fun preview(
        state: CalculatorState,
        angleUnit: AngleUnit,
        variables: Map<Char, BigDecimal> = emptyMap(),
    ): BigDecimal? = previewResult(state, angleUnit, variables)?.value

    internal fun previewResult(
        state: CalculatorState,
        angleUnit: AngleUnit,
        variables: Map<Char, BigDecimal>,
        variableExact: Map<Char, Fraction> = emptyMap(),
    ): EvalResult.Success? {
        val s = state.expression
        if (state.justEvaluated || s.isEmpty() || ExpressionText.isSingleNumber(s) || s.length > 2048) return null
        return evaluateDetailed(s, angleUnit, state.ans, variables, state.ansExact, variableExact,
            EvaluationBudget.preview(), state.ansRootOf, state.ansPiMultiple) as? EvalResult.Success
    }

    /**
     * Sposta il cursore in [position], contata sull'espressione con Ans già sostituito
     * (come la mostra lo schermo). Dopo "=" il risultato diventa testo modificabile.
     */
    fun moveCursorTo(state: CalculatorState, position: Int): CalculatorState {
        val editable = editable(state)
        val text = editable.expression
        val p = ExpressionText.snap(text, position.coerceIn(0, text.length))
        return editable.copy(cursor = if (p >= text.length) null else p, error = null, errorRange = null)
    }

    /** Sposta il cursore di una posizione a sinistra (delta < 0) o a destra, saltando i token interi. */
    fun moveCursor(state: CalculatorState, delta: Int): CalculatorState {
        val editable = editable(state)
        val text = editable.expression
        val current = (editable.cursor ?: text.length).coerceIn(0, text.length)
        val target = ExpressionText.snap(text, (current + delta).coerceIn(0, text.length), delta)
        return editable.copy(cursor = if (target >= text.length) null else target, error = null, errorRange = null)
    }

    private fun editable(state: CalculatorState): CalculatorState {
        val ans = state.ans
        val text = if ('@' in state.expression && ans != null) {
            ExpressionText.expandHistoryAns(state.expression, state, ans)
        } else {
            state.expression
        }
        val cursor = state.cursor?.let { ExpressionText.expandedOffsets(state.expression, ans, state.ansExact, state.ansRootOf, state.ansPiMultiple)[it.coerceIn(0, state.expression.length)] }
        return state.copy(expression = text, cursor = cursor, justEvaluated = false)
    }

    private fun equals(state: CalculatorState, angleUnit: AngleUnit, variables: Map<Char, BigDecimal>, variableExact: Map<Char, Fraction>): Transition {
        val s = state.expression
        if (s.isEmpty() || state.justEvaluated) return Transition(state)
        if (IntegerDivision.OPERATOR in s) {
            return when (val result = IntegerDivision.evaluate(s, angleUnit, state.ans, variables, state.ansExact, variableExact)) {
                is IntegerDivision.Result.Success -> {
                    val expanded = state.ans?.let { ExpressionText.expandHistoryAns(s, state, it) } ?: s
                    val quotient = BigDecimal(result.quotient)
                    Transition(
                        state = CalculatorState(expression = "@", ans = quotient, justEvaluated = true, remainder = result.remainder, ansExact = RationalMath.decimal(quotient)),
                        completed = CompletedCalculation(expanded, result.quotient.toString(), result.remainder.toString(), RationalMath.decimal(quotient), quotient.toString()),
                    )
                }
                is IntegerDivision.Result.Failure -> Transition(state.copy(error = result.error, errorRange = null))
            }
        }
        return when (val result = evaluateDetailed(s, angleUnit, state.ans, variables, state.ansExact, variableExact, ansRootOf = state.ansRootOf, ansPiMultiple = state.ansPiMultiple)) {
            is EvalResult.Success -> {
                val expanded = state.ans?.let { ExpressionText.expandHistoryAns(s, state, it) } ?: s
                Transition(
                    state = CalculatorState(expression = "@", ans = result.value, justEvaluated = true, ansExact = result.exact, ansRootOf = result.rootOf, ansPiMultiple = result.piMultiple),
                    completed = if (ExpressionText.isSingleNumber(expanded)) {
                        null
                    } else {
                        CompletedCalculation(expanded, result.exact?.let(ResultFormatter::periodic) ?: ResultFormatter.toInternal(result.value), exact = result.exact, raw = result.value.toString(), rootOf = result.rootOf, piMultiple = result.piMultiple)
                    },
                )
            }
            is EvalResult.Failure -> Transition(state.copy(error = result.error, errorRange = result.range))
        }
    }

    private fun digit(s: String, d: Char): String {
        val number = ExpressionText.currentNumber(s)
        return when {
            number == "0" -> s.dropLast(1) + d
            number.count { it.isDigit() } >= MAX_DIGITS -> s
            ExpressionText.endsWithOperand(s) && number.isEmpty() -> "$s*$d"
            else -> s + d
        }
    }

    private fun decimal(s: String): String {
        val number = ExpressionText.currentNumber(s)
        return when {
            '.' in number || 'E' in number -> s
            number.isNotEmpty() -> "$s."
            ExpressionText.endsWithOperand(s) -> "$s*0."
            else -> "${s}0."
        }
    }

    /** Inizio del periodo: dopo la virgola (aggiunta se manca), una volta sola per numero e mai con ×10ⁿ. */
    private fun period(s: String): String {
        val number = ExpressionText.currentNumber(s)
        val mark = ExpressionText.PERIOD
        return when {
            mark in number || 'E' in number -> s
            '.' in number -> "$s$mark"
            number.isNotEmpty() -> "$s.$mark"
            ExpressionText.endsWithOperand(s) -> "$s*0.$mark"
            else -> "${s}0.$mark"
        }
    }

    private fun operator(s: String, op: Char): String {
        val last = s.lastOrNull() ?: return if (op == '-') "-" else s
        if (last in OPERATORS) {
            // Permette numeri negativi dopo ×, ÷ e ^ (es. 3×−2), altrimenti sostituisce l'operatore.
            if (op == '-' && last in "*/^") return s + op
            val trimmed = s.trimEnd { it in OPERATORS }
            if (trimmed.endsWith('E')) return if (op == '-') "$trimmed-" else trimmed
            return when {
                trimmed.isEmpty() -> if (op == '-') "-" else ""
                trimmed.last() in "(;√{~" -> if (op == '-') "$trimmed-" else trimmed
                else -> trimmed + op
            }
        }
        if (last == '(' || last == ';' || last == ExpressionText.FRACTION_OPEN || last == ExpressionText.FRACTION_BAR) {
            return if (op == '-') s + op else s
        }
        if (last == '√') return s
        // Dopo la E dell'esponente è ammesso solo il meno (1E-5).
        if (last == 'E') return if (op == '-') "$s-" else s
        return s + op
    }

    /** ×10ⁿ dopo un numero: ne diventa l'esponente; senza numero davanti vale 1×10ⁿ. */
    private fun exponent(s: String): String {
        val number = ExpressionText.currentNumber(s)
        return when {
            'E' in number || ExpressionText.PERIOD in number -> s
            number.any { it.isDigit() } -> "${s}E"
            ExpressionText.endsWithOperand(s) -> "$s*1E"
            else -> "${s}1E"
        }
    }

    /** ×10ⁿ subito dopo "=": il risultato (se è un numero semplice) diventa la mantissa, altrimenti Ans×1×10ⁿ. */
    private fun exponentAfterResult(ans: BigDecimal?, exact: Fraction?): String {
        val text = ans?.let { ResultFormatter.toInternal(it) } ?: return "1E"
        return if (text.all { it.isDigit() || it == '.' } && exact != null &&
            RationalMath.decimal(text.toBigDecimal()) == exact) "${text}E" else "@*1E"
    }

    private fun postfix(s: String, suffix: String, fresh: Boolean): String = when {
        fresh -> "@$suffix"
        ExpressionText.endsWithOperand(s) -> s + suffix
        else -> s
    }

    private fun operandStart(s: String, text: String, fresh: Boolean): String = when {
        fresh -> text
        ExpressionText.endsWithOperand(s) -> "$s*$text"
        else -> s + text
    }

    private fun parentheses(s: String): String {
        // Dentro una frazione contano solo le parentesi della parte in cui si scrive.
        val slot = s.substring(ExpressionText.slotStart(s))
        val open = slot.count { it == '(' }
        val close = slot.count { it == ')' }
        return when {
            ExpressionText.endsWithOperand(s) && open > close -> "$s)"
            ExpressionText.endsWithOperand(s) -> "$s*("
            else -> "$s("
        }
    }

    /** `;` solo dopo un argomento completo, dentro una funzione che ne accetta più d'uno. */
    private fun separator(s: String): String {
        val function = ExpressionText.openFunction(s)
        return if (function in Tokenizer.MULTI_ARGUMENT && ExpressionText.endsWithOperand(s)) "$s;" else s
    }

    private fun closeParen(s: String): String {
        val slot = s.substring(ExpressionText.slotStart(s))
        val open = slot.count { it == '(' }
        val close = slot.count { it == ')' }
        return if (open > close && ExpressionText.endsWithOperand(s)) "$s)" else s
    }

    private fun backspace(prefix: String, state: CalculatorState): String {
        val ans = state.ans
        var s = prefix
        // Dopo "=" si può modificare il risultato: Ans diventa il suo testo.
        if (s.endsWith('@') && ans != null) s = ExpressionText.expandHistoryAns(s, state, ans)
        val function = ExpressionText.endsWithFunctionToken(s)
        s = if (function != null) s.dropLast(function.length) else s.dropLast(1)
        // Un esponente rimasto vuoto ("1.5E-" o "1.5E") sparisce insieme alla E, così la cifra
        // o l'operatore successivo non finiscono nell'esponente.
        return when {
            s.endsWith("E-") -> s.dropLast(2)
            s.endsWith('E') -> s.dropLast(1)
            else -> s
        }
    }
}
