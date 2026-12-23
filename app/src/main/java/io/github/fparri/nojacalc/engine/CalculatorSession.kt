package io.github.fparri.nojacalc.engine

import java.math.BigDecimal

/**
 * Un calcolo nella cronologia, nel formato interno (formattato per la lingua solo a schermo).
 * @property time quando è stato fatto (millisecondi; 0 = sconosciuto, per la cronologia delle versioni precedenti).
 * @property remainder resto della divisione con resto: allora [result] è il quoziente.
 */
data class HistoryEntry(val expression: String, val result: String, val time: Long = 0, val remainder: String? = null, val exact: Fraction? = null, val raw: String? = null, val angle: AngleUnit? = null, val rootOf: Fraction? = null, val piMultiple: Fraction? = null) {
    val usesAngle: Boolean get() = listOf("sin(", "cos(", "tan(").any(expression::contains)
}

/**
 * Stato completo della calcolatrice, indipendente da Android.
 * L'Activity lo mostra a schermo e ne salva le parti persistenti.
 */
class CalculatorSession(
    calc: CalculatorState = CalculatorState(),
    angleUnit: AngleUnit = AngleUnit.DEGREES,
    var inverse: Boolean = false,
    /** Modalità "come Casio": il tasto ÷ scrive una frazione su due livelli. */
    var divisionMakesFraction: Boolean = false,
    history: List<HistoryEntry> = emptyList(),
    lastExpression: String? = null,
    variables: Map<Char, BigDecimal> = emptyMap(),
    /** Orologio per l'ora dei calcoli (sostituibile nei test). */
    private val clock: () -> Long = System::currentTimeMillis,
    variableExact: Map<Char, Fraction> = emptyMap(),
    deferredPreview: Boolean = false,
) {
    var calc: CalculatorState = calc
        private set
    var angleUnit: AngleUnit = angleUnit
        private set
    var history: List<HistoryEntry> = history
        private set

    /** Valori delle variabili A, B, C, D, X, Y (assenti = 0). */
    var variables: Map<Char, BigDecimal> = variables.filterKeys { it in VARIABLES }
        private set

    var variableExact: Map<Char, Fraction> = variableExact.filterKeys { it in this.variables }
        private set

    /** Espressione dell'ultimo "=", mostrata sopra il risultato. */
    var lastExpression: String? = lastExpression
        private set

    /** L'Activity usa snapshot immutabili sul worker; i test del motore restano sincroni. */
    internal var deferredPreview = deferredPreview
    internal var previewRevision = 0L
        private set
    internal data class PreviewRequest(
        val revision: Long, val state: CalculatorState, val angle: AngleUnit,
        val variables: Map<Char, BigDecimal>, val exact: Map<Char, Fraction>,
    ) {
        fun compute() = CalculatorEditor.previewResult(state, angle, variables, exact)
    }
    internal fun previewRequest() = PreviewRequest(previewRevision, calc, angleUnit, variables, variableExact)
    internal fun acceptPreview(request: PreviewRequest, result: EvalResult.Success?): Boolean {
        if (request.revision != previewRevision) return false
        previewResult = result
        return true
    }

    /** Anteprima del risultato mentre si digita. */
    internal var previewResult = if (deferredPreview) null else CalculatorEditor.previewResult(calc, angleUnit, this.variables, this.variableExact)
        private set
    val preview: BigDecimal? get() = previewResult?.value

    /** Applica un tasto. Restituisce true se la cronologia è cambiata (va salvata). */
    fun onKey(key: CalcKey): Boolean {
        val transition = CalculatorEditor.onKey(calc, key, angleUnit, variables, divisionMakesFraction, variableExact)
        return applyTransition(transition)
    }

    private fun applyTransition(transition: Transition): Boolean {
        val completed = transition.completed
        calc = transition.state
        lastExpression = when {
            !calc.justEvaluated -> null
            completed != null -> completed.expression
            else -> lastExpression
        }
        if (completed != null) {
            val entry = HistoryEntry(completed.expression, completed.result, clock(), completed.remainder, completed.exact, completed.raw, angleUnit, completed.rootOf, completed.piMultiple)
            history = (listOf(entry) + history).take(MAX_HISTORY)
        }
        updatePreview()
        return completed != null
    }

    internal data class CompletionRequest(val revision: Long, val state: CalculatorState, val angle: AngleUnit,
        val variables: Map<Char,BigDecimal>, val exact: Map<Char,Fraction>) {
        fun compute() = CalculatorEditor.onKey(state, CalcKey.Equals, angle, variables, variableExact = exact)
    }
    internal fun completionRequest() = CompletionRequest(previewRevision,calc,angleUnit,variables,variableExact)
    internal fun acceptCompletion(request: CompletionRequest, transition: Transition): Boolean? =
        if(request.revision != previewRevision) null else applyTransition(transition)

    /** Ripristina la modalità originale se nota; per le voci legacy resta la modalità corrente. */
    fun editHistory(entry: HistoryEntry) {
        if (entry.usesAngle) entry.angle?.let { angleUnit=it }
        editExpression(entry.expression)
    }

    fun toggleAngleUnit() {
        angleUnit = if (angleUnit == AngleUnit.DEGREES) AngleUnit.RADIANS else AngleUnit.DEGREES
        updatePreview()
    }

    fun useHistoryValue(entry: HistoryEntry) {
        calc = CalculatorEditor.insertValue(calc, entry.result, entry.exact, entry.raw?.toBigDecimalOrNull(), entry.rootOf, entry.piMultiple)
        lastExpression = null
        updatePreview()
    }

    /**
     * Inserisce un numero o un calcolo copiato da un'altra app ([ClipboardNumbers]). Un calcolo diventa
     * l'espressione da modificare se il display è vuoto, altrimenti entra tra parentesi dove c'è il cursore.
     */
    fun insertCopied(value: String) {
        val isNumber = value.toBigDecimalOrNull() != null
        if (!isNumber && (calc.expression.isEmpty() || calc.justEvaluated)) {
            editExpression(value)
            return
        }
        calc = CalculatorEditor.insertValue(calc, if (isNumber) value else "($value)",
            if (isNumber) value.toBigDecimalOrNull()?.let(RationalMath::decimal) else null)
        lastExpression = null
        updatePreview()
    }

    /**
     * Riprende un calcolo già fatto (la riga del calcolo precedente o una voce della cronologia):
     * l'espressione torna modificabile, con il cursore in fondo. Ans resta quello di prima.
     */
    fun editExpression(expression: String) {
        if (expression.isEmpty()) return
        calc = CalculatorState(expression = expression, ans = calc.ans, ansExact = calc.ansExact, ansRootOf = calc.ansRootOf, ansPiMultiple = calc.ansPiMultiple)
        lastExpression = null
        updatePreview()
    }

    /** Riporta in modifica l'ultimo calcolo (tocco sulla riga grigia, pressione lunga su =). */
    fun editLast(): Boolean {
        val last = lastExpression ?: return false
        editExpression(last)
        return true
    }

    fun removeHistory(entry: HistoryEntry) {
        history = history.filter { it !== entry }
    }

    fun clearHistory() {
        history = emptyList()
    }

    // ------------------------------------------------------------ cursore

    /** Sposta il cursore di una posizione (delta −1 o +1). */
    fun moveCursor(delta: Int) = edit { CalculatorEditor.moveCursor(it, delta) }

    /** Sposta il cursore in un punto dell'espressione mostrata. */
    fun moveCursorTo(position: Int) = edit { CalculatorEditor.moveCursorTo(it, position) }

    private inline fun edit(change: (CalculatorState) -> CalculatorState) {
        if (calc.expression.isEmpty()) return
        calc = change(calc)
        lastExpression = null
        updatePreview()
    }

    // ------------------------------------------------------------ variabili e memoria

    /** True se c'è un valore da salvare con STO o M+ (un risultato o un'espressione da calcolare). */
    val canStore: Boolean get() = calc.expression.isNotEmpty() || calc.ans != null

    fun setVariables(values: Map<Char, BigDecimal>, exact: Map<Char, Fraction> = emptyMap()) {
        variables = values.filterKeys { it in VARIABLES }
        variableExact = exact.filterKeys { it in variables }
        updatePreview()
    }

    fun clearVariables() {
        variables = emptyMap()
        variableExact = emptyMap()
        updatePreview()
    }

    /** STO: calcola l'espressione (se serve) e ne salva il risultato in [name]. True se la cronologia è cambiata. */
    fun store(name: Char): Boolean {
        require(name in VARIABLES)
        val (value, historyChanged) = commitValue()
        if (value != null) setVariable(name, value, calc.ansExact)
        return historyChanged
    }

    private fun setVariable(name: Char, value: BigDecimal, exact: Fraction?) {
        variables = variables + (name to value)
        variableExact = if (exact == null) variableExact - name else variableExact + (name to exact)
        updatePreview()
    }

    /** Il risultato corrente, premendo "=" se l'espressione non è ancora stata calcolata. */
    private fun commitValue(): Pair<BigDecimal?, Boolean> {
        if (calc.justEvaluated || calc.expression.isEmpty()) return calc.ans to false
        val historyChanged = onKey(CalcKey.Equals)
        return (if (calc.justEvaluated) calc.ans else null) to historyChanged
    }

    private fun updatePreview() {
        previewRevision++
        previewResult = if (deferredPreview) null else CalculatorEditor.previewResult(calc, angleUnit, variables, variableExact)
    }

    companion object {
        const val MAX_HISTORY = 100
    }
}
