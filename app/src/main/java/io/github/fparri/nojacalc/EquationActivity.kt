package io.github.fparri.nojacalc

import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.fparri.nojacalc.engine.EquationMode
import io.github.fparri.nojacalc.engine.EquationOutcome
import io.github.fparri.nojacalc.engine.EquationSheet
import io.github.fparri.nojacalc.engine.CalcKey
import io.github.fparri.nojacalc.engine.Cancelled
import io.github.fparri.nojacalc.engine.FactorText
import io.github.fparri.nojacalc.engine.FreeEquation
import io.github.fparri.nojacalc.engine.FreeSolution
import io.github.fparri.nojacalc.engine.LineThroughPoints
import io.github.fparri.nojacalc.engine.Surd
import io.github.fparri.nojacalc.engine.SurdText
import io.github.fparri.nojacalc.engine.Surds
import io.github.fparri.nojacalc.engine.Factorization
import io.github.fparri.nojacalc.engine.Fraction
import io.github.fparri.nojacalc.engine.toBigDecimal
import io.github.fparri.nojacalc.engine.InequalityText
import io.github.fparri.nojacalc.engine.LinearSolution
import io.github.fparri.nojacalc.engine.QuadraticSolution
import io.github.fparri.nojacalc.engine.Relation
import io.github.fparri.nojacalc.engine.Vertex
import io.github.fparri.nojacalc.ui.operatorSpans
import io.github.fparri.nojacalc.ui.replaceableText
import io.github.fparri.nojacalc.ui.resultText
import io.github.fparri.nojacalc.ui.Chip
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.showFraction
import io.github.fparri.nojacalc.ui.KeyButton
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.NamedValue
import io.github.fparri.nojacalc.ui.SheetCommand
import io.github.fparri.nojacalc.ui.cellBackground
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.errorMessage
import io.github.fparri.nojacalc.ui.roundedDrawable
import io.github.fparri.nojacalc.ui.expressionMathEntries
import io.github.fparri.nojacalc.ui.showMathMenu
import io.github.fparri.nojacalc.ui.showSaveToVariable
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.BigInteger

/**
 * Equazioni e sistemi, come la modalità EQN delle calcolatrici scientifiche: si sceglie il tipo
 * di problema, si scrivono i coefficienti nella tabella e "=" risolve. Ogni coefficiente può essere
 * un'espressione (1/3, √2, −π…). Solo View di sistema, nessuna libreria.
 */
class EquationActivity : SheetActivity() {

    override val helpSection = HelpSection.EQUATIONS
    override val prefsName = PREFS_NAME
    override val clipboardLabel = R.string.equations

    private lateinit var sheet: EquationSheet
    private var asFraction = true

    private lateinit var titleView: TextView
    private lateinit var fractionChip: Chip
    private var modeButtons: List<KeyButton> = emptyList()
    private lateinit var modeScroll: HorizontalScrollView
    private lateinit var keypadHolder: FrameLayout

    /** Tastierino mostrato: con la x per le equazioni scritte per intero, senza per i coefficienti. */
    private var keypadWithX: Boolean? = null
    private lateinit var gridView: LinearLayout
    private var cellViews: List<TextView> = emptyList()
    /** Segni delle disequazioni (> ≥ < ≤), uno per riga, solo nella modalità disequazioni. */
    private var relationViews: List<TextView> = emptyList()
    private var gridMode: EquationMode? = null
    private lateinit var resultsBox: View
    private lateinit var messageView: TextView
    private lateinit var resultView: TextView
    private lateinit var noteView: TextView

    /**
     * Testo dei risultati: messaggio, righe principali, nota (il vertice della parabola)
     * e i valori reali che si possono salvare in una variabile.
     */
    private data class Description(
        val message: String?,
        val lines: List<String>,
        val note: String? = null,
        val values: List<NamedValue> = emptyList(),
    )

    /** Valori dell'ultimo risultato mostrato, per "salva in una variabile". */
    private var storable: List<NamedValue> = emptyList()

    /** Copia del foglio su cui si sta risolvendo un'equazione scritta per intero, se c'è. */
    private var solving: EquationSheet? = null
    private var solveGeneration = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        asFraction = prefs.getBoolean(PREF_FRACTION, true)

        sheet = restoreSheet()
        // Un'equazione scritta per intero si risolve di nuovo in background, come con =.
        val resolve = prefs.getBoolean(PREF_SOLVED, false)
        if (resolve && sheet.mode != EquationMode.EQUATION) sheet.solve()
        savedInstanceState?.getInt(KEY_SELECTED, -1)
            ?.takeIf { it in 0 until sheet.mode.cellCount }
            ?.let { sheet.select(it) }

        setContentView(buildContent())
        if (resolve && sheet.mode == EquationMode.EQUATION) solveInBackground()
        render()
    }

    override fun onPause() {
        super.onPause()
        saveSheet()
    }

    override fun onDestroy() {
        super.onDestroy()
        cancelSolving()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_SELECTED, sheet.selected)
    }

    // ---------------------------------------------------------------- azioni

    override fun onAction(action: PadAction) {
        // Qualsiasi altro tasto rende vecchia una risoluzione ancora in corso.
        if (action != PadAction.Input(CalcKey.Equals)) cancelSolving()
        when (action) {
            is PadAction.Input -> if (action.key == CalcKey.Equals && sheet.mode == EquationMode.EQUATION) {
                solveInBackground()
            } else {
                sheet.onKey(action.key)
            }
            is PadAction.SetEquationMode -> sheet.setMode(action.mode)
            PadAction.ShowMath -> showMathMenu(expressionMathEntries(display, withBasics = true), palette) { onAction(it) }
            is PadAction.Sheet -> when (action.command) {
                SheetCommand.NEXT_CELL -> sheet.next()
                SheetCommand.PREVIOUS_CELL -> sheet.previous()
                SheetCommand.CLEAR_CELLS -> sheet.clearAll()
            }
            PadAction.ToggleFraction -> {
                asFraction = !asFraction
                prefs.edit().putBoolean(PREF_FRACTION, asFraction).apply()
            }
            PadAction.Back -> {
                finish()
                return
            }
            else -> Unit
        }
        render()
    }

    override fun resultsText(): CharSequence? {
        if (sheet.outcome == null) return null
        return listOf(messageView, resultView, noteView)
            .filter { it.visibility == View.VISIBLE }
            .joinToString("\n") { it.text }
    }

    /**
     * Le equazioni scritte per intero si risolvono in un thread: la ricerca numerica può durare un attimo
     * (sin x = 1/2 ha infinite soluzioni) e lo schermo deve restare libero. Si lavora su una copia.
     */
    private fun solveInBackground() {
        cancelSolving()
        val copy = EquationSheet(EquationMode.EQUATION, mapOf(EquationMode.EQUATION to sheet.expressions(EquationMode.EQUATION)))
        solving = copy
        val generation = ++solveGeneration
        Thread {
            val result = try {
                copy.solve()
            } catch (e: Cancelled) {
                return@Thread
            }
            runOnUiThread {
                if (generation != solveGeneration || isDestroyed) return@runOnUiThread
                solving = null
                sheet.show(result)
                render()
            }
        }.apply { isDaemon = true }.start()
    }

    private fun cancelSolving() {
        solving?.cancelled = true
        solving = null
        solveGeneration++
    }

    // ---------------------------------------------------------------- disegno

    private fun render() {
        val mode = sheet.mode
        if (gridMode != mode) buildGrid(mode)
        showKeypad(mode == EquationMode.EQUATION)

        titleView.text = formula(mode)
        modeButtons.zip(keys.equationModes(mode)).forEach { (button, key) ->
            if (button.key != key) button.bind(key, palette)
        }
        revealMode(mode)
        fractionChip.showFraction(asFraction)

        val outcome = sheet.outcome
        val errorCell = (outcome as? EquationOutcome.Error)?.cell
        val expressions = sheet.expressions()
        // Nelle disequazioni la seconda e la terza riga sono facoltative: vuote, non contano e restano in disparte.
        val unusedRows = if (mode == EquationMode.INEQUALITY) {
            (1 until mode.equations).filter { r -> expressions.subList(r * 3, r * 3 + 3).all { it.isEmpty() } }.toSet()
        } else {
            emptySet()
        }
        val rational = mode == EquationMode.RATIONAL
        cellViews.forEachIndexed { index, cell ->
            val expression = expressions[index]
            val unused = index / mode.coefficients in unusedRows
            val text = when {
                unused -> ""
                expression.isEmpty() -> "0"
                // Nelle equazioni scritte per intero la x si legge minuscola, come sul quaderno.
                mode == EquationMode.EQUATION -> operatorSpans(display.format(expression).replace('X', 'x'), palette.symbol)
                else -> display.format(expression)
            }
            val selected = index == sheet.selected
            cell.text = if (selected && sheet.fresh && expression.isNotEmpty() && !unused) replaceableText(text, palette.accent) else text
            cell.setTextColor(if (expression.isEmpty()) palette.onBackgroundVariant else palette.onBackground)
            cell.background = cellBackground(palette, selected, error = index == errorCell)
            cell.isSelected = selected
            cell.contentDescription = when (mode) {
                EquationMode.RATIONAL -> getString(
                    R.string.rational_cell_description,
                    getString(if (index < 3) R.string.rational_numerator else R.string.rational_denominator),
                    RATIONAL_POWERS[index % 3],
                    text,
                )
                EquationMode.EQUATION -> getString(if (index == 0) R.string.equation_left else R.string.equation_right) + ": " + spoken(text)
                EquationMode.LINE -> getString(R.string.line_cell_description, POINTS[index / 2], "xy"[index % 2].toString(), text)
                else -> getString(R.string.cell_description, index / mode.coefficients + 1, LETTERS[index % mode.coefficients].toString(), text)
            }
        }

        relationViews.forEachIndexed { row, view ->
            val relation = sheet.relation(if (rational) EquationSheet.RATIONAL_RELATION else row)
            view.text = relation.symbol
            view.alpha = if (row in unusedRows) UNUSED_ALPHA else 1f
            view.contentDescription = getString(R.string.relation_description, row + 1, relationName(relation))
        }

        val description = describe(outcome)
        messageView.text = description.message.orEmpty()
        messageView.visibility = if (description.message == null) View.GONE else View.VISIBLE
        messageView.setTextColor(if (outcome is EquationOutcome.Error) palette.error else palette.onBackgroundVariant)
        val results = description.lines.joinToString("\n")
        resultView.text = resultText(results, asFraction)
        resultView.contentDescription = spoken(results)
        resultView.visibility = if (description.lines.isEmpty()) View.GONE else View.VISIBLE
        noteView.text = description.note.orEmpty()
        noteView.visibility = if (description.note == null) View.GONE else View.VISIBLE
        val empty = description.message == null && description.lines.isEmpty() && description.note == null
        resultsBox.visibility = if (empty) View.INVISIBLE else View.VISIBLE
        storable = description.values
    }

    private fun relationName(relation: Relation): String = getString(
        when (relation) {
            Relation.GREATER -> R.string.relation_greater
            Relation.GREATER_EQUAL -> R.string.relation_greater_equal
            Relation.LESS -> R.string.relation_less
            Relation.LESS_EQUAL -> R.string.relation_less_equal
        },
    )

    private fun describe(outcome: EquationOutcome?): Description = when (outcome) {
        // Prima di risolvere la scheda resta nascosta: le istruzioni sono nella guida (icona "?").
        null -> Description(if (solving != null) getString(R.string.equation_solving) else null, emptyList())
        is EquationOutcome.Inequality -> describeInequality(outcome)
        is EquationOutcome.Error -> Description(getString(errorMessage(outcome.error)), emptyList())
        is EquationOutcome.System -> describeSystem(outcome)
        is EquationOutcome.Free -> describeFree(outcome.solution)
        is EquationOutcome.Line -> describeLine(outcome)
        is EquationOutcome.Quadratic -> describeQuadratic(outcome.solution, outcome.exact)
        is EquationOutcome.Factored -> describeFactored(outcome)
    }

    /**
     * Sopra il polinomio scritto per esteso, poi la scomposizione; sotto le radici razionali (salvabili)
     * e che cosa succede in ℝ ai fattori che in ℚ non si scompongono.
     */
    private fun describeFactored(outcome: EquationOutcome.Factored): Description {
        val f = outcome.factorization
        val polynomial = FactorText.polynomial(outcome.coefficients, { it.signum() }, { value(it.abs()) })
        val factored = FactorText.factorization(f, ::constantText)
        val roots = f.roots.map { it.toBigDecimal() }
        val note = listOfNotNull(
            if (f.irreducible) getString(R.string.factor_irreducible) else null,
            when (f.realNote) {
                Factorization.RealNote.NONE -> null
                Factorization.RealNote.NEGATIVE_DELTA -> getString(R.string.factor_negative_delta)
                Factorization.RealNote.IRRATIONAL -> realFactorization(f)?.let { getString(R.string.factor_real, it) }
                    ?: getString(R.string.factor_irrational)
            },
            roots.takeIf { it.isNotEmpty() }?.let { getString(R.string.factor_roots, it.joinToString(", ") { x -> "x = ${value(x)}" }) },
        ).joinToString("\n").ifEmpty { null }
        // Se non c'è niente da raccogliere né da scomporre basta una riga.
        val lines = if (factored == polynomial) listOf("P(x) = $polynomial") else listOf("P(x) = $polynomial", "= $factored")
        return Description(null, lines, note, roots.map { NamedValue("x = ${value(it)}", it) })
    }

    /**
     * La scomposizione in ℝ quando i fattori di secondo grado rimasti hanno Δ > 0: x² − 2 = (x − √2)(x + √2).
     * Null se resta un fattore di terzo o quarto grado (lì le radici non si scrivono con radici quadrate).
     */
    private fun realFactorization(f: Factorization): String? {
        if (f.factors.any { it.degree > 2 }) return null
        var changed = false
        val pieces = f.factors.joinToString("") { factor ->
            val power = if (factor.power > 1) FactorText.superscript(factor.power) else ""
            val roots = if (factor.degree == 2) {
                val (a, b, c) = factor.coefficients
                Surds.integerRoots(a, b, c)?.takeIf { !it.first.imaginary }
            } else {
                null
            }
            if (roots == null) {
                val text = FactorText.integerPolynomial(factor.coefficients)
                val isX = factor.coefficients == listOf(BigInteger.ONE, BigInteger.ZERO)
                (if (isX) text else "($text)") + power
            } else {
                changed = true
                // Il primo coefficiente del trinomio va davanti: 2x² − 1 = 2(x − √2/2)(x + √2/2).
                val lead = factor.coefficients[0]
                val leadText = if (lead == BigInteger.ONE) "" else display.format(lead.toString())
                val (big, small) = roots.toList().sortedByDescending { it.value }
                leadText + surdText.factor(big) + power + surdText.factor(small) + power
            }
        }
        if (!changed) return null
        return constantText(f.constant) + pieces
    }

    /** Il numero davanti ai fattori: niente se è 1, solo il segno se è −1. */
    private fun constantText(k: Fraction): String {
        if (k.denominator == BigInteger.ONE && k.numerator.abs() == BigInteger.ONE) {
            return if (k.numerator.signum() < 0) "−" else ""
        }
        return value(k.toBigDecimal())
    }

    /** Soluzioni in forma algebrica e, sotto, come intervalli; gli estremi si possono salvare. */
    private fun describeInequality(outcome: EquationOutcome.Inequality): Description {
        val solution = outcome.solution
        val italian = resources.configuration.locales[0].language == "it"
        val text = InequalityText({ exactValue(it, outcome.surds) }, italianIntervals = italian)
        // Sistema: quante disequazioni; fratta: la condizione di esistenza (zeri del denominatore esclusi).
        val title = listOfNotNull(
            if (outcome.system) getString(R.string.inequality_system, outcome.count) else null,
            outcome.excluded.takeIf { it.isNotEmpty() }?.let { zeros ->
                getString(R.string.rational_domain, zeros.joinToString(" ∧ ") { "x ≠ ${exactValue(it, outcome.surds)}" })
            },
        ).joinToString("\n").ifEmpty { null }
        return when {
            solution.isEmpty -> Description(listOfNotNull(title, getString(R.string.no_solution)).joinToString("\n"), emptyList())
            solution.isAll -> Description(
                listOfNotNull(title, getString(R.string.all_real_solutions)).joinToString("\n"),
                listOf("∀x ∈ ℝ"),
            )
            else -> {
                val bounds = solution.intervals
                    .flatMap { listOfNotNull(it.low?.value, it.high?.value) }
                    .distinctBy { it.stripTrailingZeros() }
                Description(
                    title,
                    listOf(text.algebraic(solution).orEmpty()),
                    text.intervals(solution),
                    bounds.map { NamedValue("x = ${value(it)}", it) },
                )
            }
        }
    }

    /** Soluzioni del sistema e, sotto, i determinanti del metodo di Cramer. */
    private fun describeSystem(outcome: EquationOutcome.System): Description {
        val names = listOf("x", "y", "z")
        val determinants = outcome.determinants.mapIndexed { i, d ->
            (if (i == 0) "D" else "D" + names[i - 1]) + " = " + value(d)
        }.joinToString("   ").ifEmpty { null }
        val base = describeLinear(outcome.solution, names)
        return base.copy(note = listOfNotNull(base.note, determinants).joinToString("\n").ifEmpty { null })
    }

    /** Soluzioni dell'equazione scritta per intero, con quanto è ampia la ricerca. */
    private fun describeFree(solution: FreeSolution): Description = when (solution) {
        FreeSolution.Identity -> Description(getString(R.string.equation_identity), emptyList())
        is FreeSolution.Roots -> {
            val range = getString(R.string.equation_range, value(FreeEquation.LIMIT))
            when {
                solution.roots.isEmpty() -> Description(getString(R.string.no_real_solution), emptyList(), range)
                else -> {
                    val names = if (solution.roots.size == 1) listOf("x") else solution.roots.indices.map { "x" + subscript(it + 1) }
                    val note = listOfNotNull(
                        if (solution.truncated) getString(R.string.equation_truncated, FreeEquation.MAX_ROOTS) else null,
                        range,
                    ).joinToString("\n")
                    named(names.zip(solution.roots), null, note)
                }
            }
        }
    }

    /** Retta per due punti: equazione esplicita e implicita, distanza AB e punto medio. */
    private fun describeLine(outcome: EquationOutcome.Line): Description {
        val (x1, y1, x2, y2) = outcome.points
        val line = outcome.line ?: return Description(getString(R.string.line_same_points), emptyList())
        val distance = LineThroughPoints.distance(x1, y1, x2, y2)
        val (mx, my) = LineThroughPoints.midpoint(x1, y1, x2, y2)
        val lines = ArrayList<String>()
        val values = ArrayList<NamedValue>()
        var note: String? = null
        when (line) {
            is LineThroughPoints.Sloped -> {
                lines += "y = " + linear(line.m, line.q)
                values += NamedValue("m = ${value(line.m)}", line.m)
                values += NamedValue("q = ${value(line.q)}", line.q)
            }
            is LineThroughPoints.Vertical -> {
                lines += "x = ${value(line.x)}"
                note = getString(R.string.line_vertical)
            }
        }
        // Forma implicita con coefficienti interi, se le coordinate sono razionali e dice qualcosa di nuovo.
        LineThroughPoints.implicit(x1, y1, x2, y2)?.let { (a, b, c) ->
            if (line is LineThroughPoints.Sloped) lines += implicitText(a, b, c)
        }
        lines += "AB = ${value(distance)}"
        lines += "M = (${value(mx)}; ${value(my)})"
        values += NamedValue("AB = ${value(distance)}", distance)
        values += NamedValue("xM = ${value(mx)}", mx)
        values += NamedValue("yM = ${value(my)}", my)
        return Description(null, lines, note, values)
    }

    /** mx + q scritto come a scuola: y = 2x − 1, y = −x, y = 3. */
    private fun linear(m: BigDecimal, q: BigDecimal): String {
        val slope = when {
            m.signum() == 0 -> ""
            m.compareTo(BigDecimal.ONE) == 0 -> "x"
            m.compareTo(BigDecimal.ONE.negate()) == 0 -> "−x"
            else -> value(m) + "x"
        }
        return when {
            slope.isEmpty() -> value(q)
            q.signum() == 0 -> slope
            q.signum() < 0 -> "$slope − ${value(q.abs())}"
            else -> "$slope + ${value(q)}"
        }
    }

    /** ax + by + c = 0 con interi: 2x − y + 3 = 0. */
    private fun implicitText(a: BigInteger, b: BigInteger, c: BigInteger): String {
        val out = StringBuilder()
        fun term(k: BigInteger, letter: String) {
            if (k.signum() == 0) return
            val digits = if (letter.isNotEmpty() && k.abs() == BigInteger.ONE) "" else k.abs().toString()
            out.append(
                when {
                    out.isEmpty() -> if (k.signum() < 0) "−" else ""
                    k.signum() < 0 -> " − "
                    else -> " + "
                },
            )
            out.append(display.format(digits)).append(letter)
        }
        term(a, "x")
        term(b, "y")
        term(c, "")
        return "$out = 0"
    }

    private fun subscript(n: Int): String = n.toString().map { SUBSCRIPTS[it - '0'] }.joinToString("")

    private fun describeLinear(solution: LinearSolution, names: List<String>): Description = when (solution) {
        is LinearSolution.Unique -> named(solution.values.mapIndexed { i, v -> names[i] to v }, null)
        LinearSolution.None -> Description(getString(R.string.no_solution), emptyList())
        LinearSolution.Infinite -> Description(getString(R.string.infinite_solutions), emptyList())
    }

    /**
     * Con le frazioni attive e Δ non quadrato le soluzioni si scrivono con le radici, (1 ± √5)/2 come sul
     * quaderno, e sotto c'è il loro valore approssimato.
     */
    private fun describeQuadratic(solution: QuadraticSolution, exact: Pair<Surd, Surd>?): Description = when (solution) {
        is QuadraticSolution.TwoReal -> if (asFraction && exact != null) {
            // x₁ è la più grande: con a < 0 è la radice con −√.
            val (big, small) = exact.toList().sortedByDescending { it.value }
            val names = listOf("x₁" to solution.x1, "x₂" to solution.x2)
            Description(
                null,
                listOf("x₁ = ${surdText.text(big)}", "x₂ = ${surdText.text(small)}"),
                listOf(
                    "x₁ ≈ ${decimal(solution.x1)}   x₂ ≈ ${decimal(solution.x2)}",
                    vertex(solution.vertex),
                ).joinToString("\n"),
                names.map { (name, x) -> NamedValue("$name ≈ ${decimal(x)}", x) },
            )
        } else {
            named(listOf("x₁" to solution.x1, "x₂" to solution.x2), null, vertex(solution.vertex))
        }
        is QuadraticSolution.DoubleRoot ->
            named(listOf("x" to solution.x), getString(R.string.double_root), vertex(solution.vertex))
        is QuadraticSolution.ComplexPair -> Description(
            getString(R.string.no_real_solution),
            if (asFraction && exact != null) {
                listOf("x₁ = ${surdText.text(exact.first)}", "x₂ = ${surdText.text(exact.second)}")
            } else listOf(
                "x₁ = " + solutions.complex(solution.re, solution.im, plus = true, asFraction = asFraction),
                "x₂ = " + solutions.complex(solution.re, solution.im, plus = false, asFraction = asFraction),
            ),
            vertex(solution.vertex),
        )
        is QuadraticSolution.Linear -> {
            val linear = describeLinear(solution.solution, listOf("x"))
            linear.copy(message = listOfNotNull(getString(R.string.linear_equation), linear.message).joinToString("\n"))
        }
    }

    /** Righe "nome = valore", con i valori salvabili in una variabile. */
    private fun named(values: List<Pair<String, BigDecimal>>, message: String?, note: String? = null) = Description(
        message,
        values.map { (name, x) -> "$name = ${value(x)}" },
        note,
        values.map { (name, x) -> NamedValue("$name = ${value(x)}", x) },
    )

    private fun value(x: BigDecimal) = solutions.value(x, asFraction)

    private fun decimal(x: BigDecimal) = solutions.value(x, asFraction = false)

    /** Radici scritte con le cifre dello schermo. */
    private val surdText by lazy { SurdText { display.format(it.toString()) } }

    /** Come [value], ma un numero che è una delle radici [surds] si scrive con la radice: (1 − √5)/2. */
    private fun exactValue(x: BigDecimal, surds: List<Surd>): String {
        if (!asFraction) return value(x)
        val tolerance = x.abs().max(BigDecimal.ONE).multiply(BigDecimal("1E-25"))
        return surds.firstOrNull { it.value.subtract(x).abs() <= tolerance }?.let(surdText::text) ?: value(x)
    }

    private fun vertex(v: Vertex) = getString(
        if (v.isMinimum) R.string.vertex_minimum else R.string.vertex_maximum,
        value(v.x),
        value(v.y),
    )

    private fun formula(mode: EquationMode): String = when (mode) {
        EquationMode.SYSTEM_2 -> getString(R.string.formula_system_2)
        EquationMode.SYSTEM_3 -> getString(R.string.formula_system_3)
        EquationMode.QUADRATIC -> getString(R.string.formula_quadratic)
        EquationMode.INEQUALITY -> getString(R.string.formula_inequality, sheet.relation(0).symbol)
        EquationMode.RATIONAL -> getString(R.string.formula_rational, sheet.relation(EquationSheet.RATIONAL_RELATION).symbol)
        EquationMode.FACTOR -> getString(R.string.formula_factor)
        EquationMode.EQUATION -> getString(R.string.formula_equation)
        EquationMode.LINE -> getString(R.string.formula_line)
    }

    /** Le modalità scorrono in orizzontale: quella scelta resta sempre visibile. */
    private fun revealMode(mode: EquationMode) {
        val button = modeButtons.getOrNull(keys.equationModes(mode).indexOfFirst { it.active }) ?: return
        modeScroll.post {
            val left = button.left - dp(12)
            val right = button.right + dp(12) - modeScroll.width
            when {
                left < modeScroll.scrollX -> modeScroll.smoothScrollTo(left.coerceAtLeast(0), 0)
                right > modeScroll.scrollX -> modeScroll.smoothScrollTo(right, 0)
            }
        }
    }

    // ---------------------------------------------------------------- layout

    private fun buildContent(): View {
        val editor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleView = titleView()
        fractionChip = fractionChip()
        editor.addView(topBar(titleView, fractionChip), LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
        val (modeRow, buttons) = pad.row(keys.equationModes(sheet.mode), dp(6), 14f, uniformText = true)
        modeButtons = buttons
        // Sette modalità: se lo schermo è stretto la fila scorre, con tasti larghi almeno MODE_MIN_WIDTH.
        modeRow.minimumWidth = buttons.size * dp(MODE_MIN_WIDTH) + (buttons.size - 1) * dp(6)
        modeScroll = HorizontalScrollView(this).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = false
            addView(modeRow, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        }
        editor.addView(modeScroll, LinearLayout.LayoutParams(MATCH_PARENT, dp(40)).apply { topMargin = dp(4) })
        gridView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        editor.addView(gridView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        editor.addView(buildResults(), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) })
        keypadHolder = FrameLayout(this)
        return scaffold(editor, keypadHolder, EDITOR_WEIGHT)
    }

    /** Il tastierino cambia solo passando dalle equazioni scritte per intero (con la x) ai coefficienti. */
    private fun showKeypad(withX: Boolean) {
        if (keypadWithX == withX) return
        keypadWithX = withX
        keypadHolder.removeAllViews()
        val view = if (withX) {
            keypad(listOf(keys.freeEquationTools()), keys.functionMain(decimalSeparator).map { row ->
                row.map { if (it.action == PadAction.Input(CalcKey.Equals)) it.copy(description = getString(R.string.solve)) else it }
            })
        } else {
            keypad(listOf(keys.equationTools()), keys.equationMain(decimalSeparator))
        }
        keypadHolder.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    /** Tastiera fisica: nelle equazioni scritte per intero x è la variabile, non il per. */
    override fun characterKey(c: Char): CalcKey? =
        if (sheet.mode == EquationMode.EQUATION && (c == 'x' || c == 'X')) CalcKey.Variable('X') else super.characterKey(c)

    private fun buildResults(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            // Scheda dei risultati (Material 3: contenitore tonale con angoli ampi).
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            setPadding(dp(20), dp(12), dp(20), dp(12))
            // Tocco: salva un risultato in una variabile; pressione prolungata: copia i risultati.
            setOnClickListener { showSaveToVariable(storable, settings, this@EquationActivity.display) }
            setOnLongClickListener {
                copyResults()
                true
            }
        }
        messageView = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.END
        }
        resultView = TextView(this).apply {
            textSize = if (landscape) 20f else 24f
            gravity = Gravity.END
            setTextColor(palette.onBackground)
            setLineSpacing(dp(4).toFloat(), 1f)
            // TalkBack annuncia i risultati quando cambiano.
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        noteView = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.END
            setTextColor(palette.onBackgroundVariant)
        }
        box.addView(messageView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        box.addView(resultView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
        box.addView(noteView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
        resultsBox = box
        return ScrollView(this).apply { addView(box) }
    }

    /**
     * Tabella delle caselle: in alto il nome di ogni colonna (lettere della formula, potenze di x, x e y…),
     * a sinistra il nome della riga quando serve (N(x) e D(x), i punti A e B), a destra il segno delle
     * disequazioni. Le equazioni scritte per intero hanno i due membri separati da "=".
     */
    private fun buildGrid(mode: EquationMode) {
        gridView.removeAllViews()
        val spacing = dp(6)
        val inequality = mode == EquationMode.INEQUALITY || mode == EquationMode.RATIONAL
        val free = mode == EquationMode.EQUATION
        val rowLabels = when (mode) {
            EquationMode.RATIONAL -> listOf("N(x)", "D(x)")
            EquationMode.LINE -> POINTS
            else -> null
        }
        val headers = when (mode) {
            EquationMode.RATIONAL -> RATIONAL_POWERS
            EquationMode.LINE -> listOf("x", "y")
            EquationMode.EQUATION -> listOf(getString(R.string.equation_left), getString(R.string.equation_right))
            else -> LETTERS.take(mode.coefficients).map { it.toString() }
        }
        fun label(text: String, italic: Boolean = true) = TextView(this).apply {
            this.text = text
            textSize = 15f
            gravity = Gravity.CENTER
            maxLines = 1
            setTextColor(palette.onBackgroundVariant)
            typeface = if (italic) Typeface.create("serif", Typeface.ITALIC) else Typeface.DEFAULT
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        fun cellParams(c: Int) = LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { if (c > 0 || rowLabels != null) marginStart = spacing }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (rowLabels != null) header.addView(View(this), LinearLayout.LayoutParams(0, 1, LABEL_WEIGHT))
        headers.forEachIndexed { c, text ->
            if (free && c == 1) header.addView(View(this), LinearLayout.LayoutParams(0, 1, EQUALS_WEIGHT).apply { marginStart = spacing })
            header.addView(label(text, italic = !free).apply { if (free) textSize = 13f }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (c > 0 || rowLabels != null) marginStart = spacing })
        }
        if (inequality) header.addView(View(this), LinearLayout.LayoutParams(0, 1, RELATION_WEIGHT).apply { marginStart = spacing })
        gridView.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val cellHeight = dp(if (landscape) 38 else if (free) 52 else 44)
        val cells = ArrayList<TextView>(mode.cellCount)
        val relations = ArrayList<TextView>()
        for (r in 0 until mode.equations) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowLabels?.let { row.addView(label(it[r]), LinearLayout.LayoutParams(0, MATCH_PARENT, LABEL_WEIGHT)) }
            for (c in 0 until mode.coefficients) {
                if (free && c == 1) {
                    row.addView(label("=", italic = false).apply { textSize = 22f }, LinearLayout.LayoutParams(0, MATCH_PARENT, EQUALS_WEIGHT).apply { marginStart = spacing })
                }
                val index = r * mode.coefficients + c
                val cell = TextView(this).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(6), 0, dp(6), 0)
                    setAutoSizeTextTypeUniformWithConfiguration(10, if (free) 22 else 20, 1, TypedValue.COMPLEX_UNIT_SP)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        sheet.select(index)
                        render()
                    }
                }
                cells += cell
                row.addView(cell, cellParams(c))
            }
            if (mode == EquationMode.RATIONAL && r > 0) {
                // Un solo segno per la fratta: sulla riga del denominatore resta lo spazio vuoto.
                row.addView(View(this), LinearLayout.LayoutParams(0, MATCH_PARENT, RELATION_WEIGHT).apply { marginStart = spacing })
            } else if (inequality) {
                // Il segno della disequazione: un tocco passa al successivo (> ≥ < ≤).
                val relation = TextView(this).apply {
                    gravity = Gravity.CENTER
                    textSize = 22f
                    setTextColor(palette.accent)
                    background = roundedDrawable(palette.selectedContainer, dp(16).toFloat())
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        sheet.cycleRelation(if (mode == EquationMode.RATIONAL) EquationSheet.RATIONAL_RELATION else r)
                        render()
                    }
                }
                relations += relation
                row.addView(relation, LinearLayout.LayoutParams(0, MATCH_PARENT, RELATION_WEIGHT).apply { marginStart = spacing })
            }
            gridView.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, cellHeight).apply { topMargin = spacing })
        }
        cellViews = cells
        relationViews = relations
        gridMode = mode
    }

    // ---------------------------------------------------------------- salvataggio

    /** I coefficienti restano salvati anche chiudendo la schermata, come sulle calcolatrici. */
    private fun restoreSheet(): EquationSheet {
        val json = prefs.getString(PREF_SHEET, null) ?: return EquationSheet(EquationMode.EQUATION)
        return runCatching {
            val saved = JSONObject(json)
            val savedCells = saved.getJSONObject("cells")
            val cells = EquationMode.entries.associateWith { mode ->
                val array = savedCells.optJSONArray(mode.name) ?: JSONArray()
                List(array.length()) { array.getString(it) }
            }
            val savedRelations = saved.optJSONArray("relations") ?: JSONArray()
            val relations = List(savedRelations.length()) { i ->
                Relation.entries.firstOrNull { it.name == savedRelations.optString(i) } ?: Relation.GREATER
            }
            val mode = EquationMode.entries.firstOrNull { it.name == saved.getString("mode") } ?: EquationMode.EQUATION
            EquationSheet(mode, cells, relations)
        }.getOrElse { EquationSheet(EquationMode.EQUATION) }
    }

    private fun saveSheet() {
        val cells = JSONObject()
        EquationMode.entries.forEach { mode -> cells.put(mode.name, JSONArray(sheet.expressions(mode))) }
        val saved = JSONObject()
            .put("mode", sheet.mode.name)
            .put("cells", cells)
            .put("relations", JSONArray(sheet.relations().map { it.name }))
        prefs.edit()
            .putString(PREF_SHEET, saved.toString())
            .putBoolean(PREF_SOLVED, sheet.outcome != null || solving != null)
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "equations"
        const val PREF_SHEET = "sheet"
        const val PREF_SOLVED = "solved"
        const val PREF_FRACTION = "fractions"
        const val KEY_SELECTED = "selected"
        const val LETTERS = "abcde"
        const val MODE_MIN_WIDTH = 64
        val RATIONAL_POWERS = listOf("x²", "x", "1")
        val POINTS = listOf("A", "B")
        const val LABEL_WEIGHT = 0.55f
        const val SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉"
        const val EQUALS_WEIGHT = 0.22f
        const val RELATION_WEIGHT = 0.6f
        const val UNUSED_ALPHA = 0.4f

        /** In verticale la parte con tabella e risultati è un po' più alta della tastiera. */
        const val EDITOR_WEIGHT = 1.15f
    }
}
