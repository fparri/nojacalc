package io.github.fparri.nojacalc

import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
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
import io.github.fparri.nojacalc.engine.Circle
import io.github.fparri.nojacalc.engine.Ellipse
import io.github.fparri.nojacalc.engine.Hyperbola
import io.github.fparri.nojacalc.engine.LineMeetsConic
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.engine.LineThroughPoints
import io.github.fparri.nojacalc.engine.ModeGroup
import io.github.fparri.nojacalc.engine.Parabola
import io.github.fparri.nojacalc.engine.Point
import io.github.fparri.nojacalc.engine.StraightLine
import io.github.fparri.nojacalc.engine.TwoLines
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
import io.github.fparri.nojacalc.ui.expressionHints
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
 * un'espressione (1/3, √2, −π…). La stessa schermata, con le schede delle figure, è il Piano cartesiano
 * ([GeometryActivity]). Solo View di sistema, nessuna libreria.
 */
open class EquationActivity : SheetActivity() {

    override val helpSection = HelpSection.EQUATIONS
    override fun helpTopic() = when (sheet.mode) {
        EquationMode.EQUATION -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_equation,R.array.help_topic_equation)
        EquationMode.QUADRATIC -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_quadratic,R.array.help_topic_quadratic)
        EquationMode.SYSTEM_2 -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_system_2,R.array.help_topic_system)
        EquationMode.SYSTEM_3 -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_system_3,R.array.help_topic_system3)
        EquationMode.INEQUALITY -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_inequality,R.array.help_topic_inequality)
        EquationMode.RATIONAL -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_rational,R.array.help_topic_rational)
        EquationMode.FACTOR -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_factor,R.array.help_topic_factor)
        EquationMode.SEGMENT -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_segment,R.array.help_topic_segment)
        EquationMode.STRAIGHT_LINE -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_line,R.array.help_topic_line)
        EquationMode.PARABOLA -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_parabola,R.array.help_topic_parabola)
        EquationMode.CIRCLE -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_circle,R.array.help_topic_circle)
        EquationMode.ELLIPSE -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_ellipse,R.array.help_topic_ellipse)
        EquationMode.HYPERBOLA -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.mode_hyperbola,R.array.help_topic_hyperbola)
    }
    override val prefsName = PREFS_NAME
    override val clipboardLabel = R.string.equations

    /** Le schede della schermata: equazioni, oppure le figure del piano cartesiano. */
    protected open val group: ModeGroup get() = ModeGroup.ALGEBRA

    private lateinit var sheet: EquationSheet
    private var asFraction = true

    private lateinit var titleView: TextView
    private lateinit var fractionChip: Chip
    private var modeButtons: List<KeyButton> = emptyList()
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
        modeButtons.zip(keys.equationModes(mode, group)).forEach { (button, key) ->
            if (button.key != key) button.bind(key, palette)
        }
        fractionChip.showFraction(asFraction)

        val outcome = sheet.outcome
        val errorCell = (outcome as? EquationOutcome.Error)?.cell ?: (outcome as? EquationOutcome.NotAFigure)?.cell
        val expressions = sheet.expressions()
        // Righe facoltative (disequazioni, punto P e retta s…): vuote, non contano e restano in disparte.
        val unusedRows = (0 until mode.equations).filterNot(sheet::rowUsed).toSet()
        val rational = mode == EquationMode.RATIONAL
        cellViews.forEachIndexed { index, cell ->
            val expression = expressions[index]
            val (row, column) = mode.position(index)
            val unused = row in unusedRows
            val text = when {
                unused -> ""
                expression.isEmpty() -> display.format(ResultFormatter.toInternal(mode.emptyValue(index)))
                // Nelle equazioni scritte per intero la x si legge minuscola, come sul quaderno.
                mode == EquationMode.EQUATION -> expressionHints(expression, display, index == sheet.selected, (outcome as? EquationOutcome.Error)?.range?.takeIf { index == errorCell }, palette)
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
                    getString(if (row == 0) R.string.rational_numerator else R.string.rational_denominator),
                    RATIONAL_POWERS[column],
                    text,
                )
                EquationMode.EQUATION -> getString(if (index == 0) R.string.equation_left else R.string.equation_right) + ": " + spoken(text)
                EquationMode.SEGMENT, EquationMode.STRAIGHT_LINE, EquationMode.PARABOLA, EquationMode.CIRCLE,
                EquationMode.ELLIPSE, EquationMode.HYPERBOLA,
                ->
                    getString(R.string.named_cell_description, rowName(mode, row), headers(mode, row)[column], text)
                else -> getString(R.string.cell_description, row + 1, LETTERS[column].toString(), text)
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
        is EquationOutcome.Straight -> describeStraight(outcome)
        is EquationOutcome.ParabolaOutcome -> withExtras(describeParabola(outcome.parabola), outcome.extras)
        is EquationOutcome.CircleOutcome -> withExtras(describeCircle(outcome), outcome.extras)
        is EquationOutcome.EllipseOutcome -> withExtras(describeEllipse(outcome.ellipse), outcome.extras)
        is EquationOutcome.HyperbolaOutcome -> withExtras(describeHyperbola(outcome.hyperbola), outcome.extras)
        is EquationOutcome.NotAFigure -> Description(getString(notAFigure(sheet.mode, outcome.cell)), emptyList())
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
        FreeSolution.PossibleIdentity -> Description(getString(R.string.equation_possible_identity), emptyList())
        is FreeSolution.Roots -> {
            val range = if (solution.structural) getString(R.string.equation_structural) else getString(R.string.equation_range, value(FreeEquation.LIMIT))
            when {
                solution.roots.isEmpty() -> Description(getString(R.string.equation_no_roots_found), emptyList(), range)
                else -> {
                    val names = if (solution.roots.size == 1) listOf("x") else solution.roots.indices.map { "x" + subscript(it + 1) }
                    val note = listOfNotNull(
                        if (solution.truncated) getString(R.string.equation_truncated, FreeEquation.MAX_ROOTS) else null,
                        range,
                        solution.checks.mapIndexed { i, (l, r) ->
                            if (l == null || r == null) getString(R.string.equation_check_undefined, names[i])
                            else getString(R.string.equation_check, names[i], decimal(l), decimal(r), decimal(l.subtract(r)))
                        }.joinToString("\n").ifEmpty { null },
                    ).joinToString("\n")
                    named(names.zip(solution.roots), null, note)
                }
            }
        }
    }

    /** Segmento AB: lunghezza, punto medio, retta AB in forma esplicita e implicita, asse del segmento. */
    private fun describeLine(outcome: EquationOutcome.Line): Description {
        val (x1, y1, x2, y2) = outcome.points
        val line = outcome.line ?: return Description(getString(R.string.line_same_points), emptyList())
        val segment = outcome.segment ?: return Description(getString(R.string.line_same_points), emptyList())
        val lines = ArrayList<String>()
        val values = ArrayList<NamedValue>()
        var note: String? = null
        lines += "AB = ${value(segment.length)}"
        lines += "M = ${point(segment.midpoint)}"
        values += NamedValue("AB = ${value(segment.length)}", segment.length)
        values += NamedValue("xM = ${value(segment.midpoint.x)}", segment.midpoint.x)
        values += NamedValue("yM = ${value(segment.midpoint.y)}", segment.midpoint.y)
        when (line) {
            is LineThroughPoints.Sloped -> {
                lines += getString(R.string.segment_line, "y = " + linear(line.m, line.q))
                values += NamedValue("m = ${value(line.m)}", line.m)
                values += NamedValue("q = ${value(line.q)}", line.q)
            }
            is LineThroughPoints.Vertical -> {
                lines += getString(R.string.segment_line, "x = ${value(line.x)}")
                note = getString(R.string.line_vertical)
            }
        }
        // Forma implicita con coefficienti interi, se le coordinate sono razionali e dice qualcosa di nuovo.
        LineThroughPoints.implicit(x1, y1, x2, y2)?.let { (a, b, c) ->
            if (line is LineThroughPoints.Sloped) lines += implicitText(a, b, c)
        }
        lines += getString(R.string.segment_bisector, lineText(segment.bisector))
        return Description(null, lines, note, values)
    }

    /** Retta r; con P: parallela e perpendicolare per P, distanza, piede e simmetrico; con s: posizione reciproca. */
    private fun describeStraight(outcome: EquationOutcome.Straight): Description {
        val r = outcome.r
        val lines = ArrayList<String>()
        val values = ArrayList<NamedValue>()
        val notes = ArrayList<String>()
        lines += "r: " + lineText(r)
        val m = r.slope
        val q = r.intercept
        if (m != null && q != null) {
            values += NamedValue("m = ${value(m)}", m)
            values += NamedValue("q = ${value(q)}", q)
        } else {
            notes += getString(R.string.line_vertical)
        }
        r.xAxis?.let { lines += getString(R.string.cross_x_axis, point(it)) }
        r.yAxis?.let { lines += getString(R.string.cross_y_axis, point(it)) }
        val p = outcome.withPoint
        if (p != null) {
            if (p.onLine) {
                notes += getString(R.string.point_on_line)
            } else {
                lines += getString(R.string.parallel_through_p, lineText(p.parallel))
            }
            lines += getString(R.string.perpendicular_through_p, lineText(p.perpendicular))
            if (!p.onLine) {
                lines += "d(P, r) = ${value(p.distance)}"
                lines += "H = ${point(p.foot)}"
                lines += "P′ = ${point(p.mirror)}"
                values += NamedValue("d(P, r) = ${value(p.distance)}", p.distance)
                notes += getString(R.string.foot_and_mirror)
            }
        }
        when (val two = outcome.withLine) {
            null -> Unit
            TwoLines.Coincident -> lines += "r ≡ s"
            is TwoLines.Parallel -> {
                lines += "r ∥ s"
                lines += "d(r, s) = ${value(two.distance)}"
                values += NamedValue("d(r, s) = ${value(two.distance)}", two.distance)
            }
            is TwoLines.Incident -> {
                if (two.perpendicular) lines += "r ⊥ s"
                lines += "r ∩ s = ${point(two.point)}"
                values += NamedValue("x = ${value(two.point.x)}", two.point.x)
                values += NamedValue("y = ${value(two.point.y)}", two.point.y)
            }
        }
        return Description(null, lines, notes.joinToString("\n").ifEmpty { null }, values)
    }

    /** Parabola: vertice, fuoco, asse, direttrice, intersezioni con gli assi e concavità. */
    private fun describeParabola(p: Parabola): Description {
        val lines = mutableListOf(
            "V = ${point(p.vertex)}",
            "F = ${point(p.focus)}",
            getString(R.string.parabola_axis, "x = ${value(p.vertex.x)}"),
            getString(R.string.parabola_directrix, "y = ${value(p.directrix)}"),
        )
        if (p.xAxis.isNotEmpty()) lines += getString(R.string.cross_x_axis, p.xAxis.joinToString("  ") { "(${value(it)}; 0)" })
        lines += getString(R.string.cross_y_axis, "(0; ${value(p.yAxis)})")
        val notes = listOfNotNull(
            getString(if (p.opensUp) R.string.parabola_up else R.string.parabola_down),
            if (p.xAxis.isEmpty()) getString(R.string.parabola_no_x_axis) else null,
        )
        val values = listOf(
            NamedValue("xV = ${value(p.vertex.x)}", p.vertex.x),
            NamedValue("yV = ${value(p.vertex.y)}", p.vertex.y),
        ) + p.xAxis.map { NamedValue("x = ${value(it)}", it) }
        return Description(null, lines, notes.joinToString("\n"), values)
    }

    /** Circonferenza: centro e raggio dall'equazione, l'equazione da centro e raggio. */
    private fun describeCircle(outcome: EquationOutcome.CircleOutcome): Description {
        val lines = ArrayList<String>()
        val values = ArrayList<NamedValue>()
        var message: String? = null
        outcome.fromEquation?.let { c ->
            val radius = c.radius
            when {
                radius != null -> {
                    lines += "C = ${point(c.center)}"
                    lines += "r = ${value(radius)}"
                    values += NamedValue("xC = ${value(c.center.x)}", c.center.x)
                    values += NamedValue("yC = ${value(c.center.y)}", c.center.y)
                    values += NamedValue("r = ${value(radius)}", radius)
                }
                c.radiusSquared.signum() == 0 -> message = getString(R.string.circle_point, point(c.center))
                else -> message = getString(R.string.circle_not_real, value(c.radiusSquared))
            }
        }
        outcome.fromCenter?.let { lines += circleEquation(it) }
        return Description(message, lines, null, values)
    }

    /** x² + y² + ax + by + c = 0, con i termini nulli tolti. */
    private fun circleEquation(c: Circle): String {
        val out = StringBuilder("x² + y²")
        fun term(k: BigDecimal, letter: String) {
            if (k.signum() == 0) return
            val digits = if (letter.isNotEmpty() && k.abs().compareTo(BigDecimal.ONE) == 0) "" else value(k.abs())
            out.append(if (k.signum() < 0) " − " else " + ").append(digits).append(letter)
        }
        term(c.a, "x")
        term(c.b, "y")
        term(c.c, "")
        return "$out = 0"
    }

    /** y = mx + q, oppure x = k per una retta verticale. */
    private fun lineText(line: StraightLine): String {
        val m = line.slope ?: return "x = ${value(line.verticalX)}"
        return "y = " + linear(m, line.intercept!!)
    }

    private fun point(p: Point) = "(${value(p.x)}; ${value(p.y)})"

    /** Perché i dati non descrivono la figura: dipende dalla casella sbagliata. */
    private fun notAFigure(mode: EquationMode, cell: Int): Int {
        val row = mode.position(cell).first
        return when {
            rowLabels(mode)?.get(row) in listOf("r", "s") -> R.string.not_a_line
            mode == EquationMode.PARABOLA -> R.string.not_a_parabola
            mode == EquationMode.CIRCLE -> R.string.circle_radius_positive
            mode == EquationMode.HYPERBOLA && cell == 2 -> R.string.hyperbola_zero
            mode == EquationMode.ELLIPSE || mode == EquationMode.HYPERBOLA -> R.string.conic_positive
            else -> R.string.not_a_line
        }
    }

    /** Ellisse: semiassi, vertici, fuochi ed eccentricità. */
    private fun describeEllipse(e: Ellipse): Description {
        val lines = mutableListOf(
            "a = ${value(e.a)}   b = ${value(e.b)}",
            getString(R.string.conic_vertices, "(±${value(e.a)}; 0)  (0; ±${value(e.b)})"),
        )
        val note = if (e.isCircle) {
            getString(R.string.ellipse_circle, value(e.a))
        } else {
            lines += getString(R.string.conic_foci, axisPair(e.c, e.fociOnX))
            lines += "e = ${value(e.eccentricity)}"
            null
        }
        val values = listOf(NamedValue("a = ${value(e.a)}", e.a), NamedValue("b = ${value(e.b)}", e.b), NamedValue("c = ${value(e.c)}", e.c))
        return Description(null, lines, note, values)
    }

    /** Iperbole: semiassi, vertici, fuochi, asintoti ed eccentricità. */
    private fun describeHyperbola(h: Hyperbola): Description {
        val lines = listOf(
            "a = ${value(h.a)}   b = ${value(h.b)}",
            getString(R.string.conic_vertices, axisPair(if (h.fociOnX) h.a else h.b, h.fociOnX)),
            getString(R.string.conic_foci, axisPair(h.c, h.fociOnX)),
            getString(R.string.asymptotes, "y = ±" + (if (h.asymptote.compareTo(BigDecimal.ONE) == 0) "" else value(h.asymptote)) + "x"),
            "e = ${value(h.eccentricity)}",
        )
        val values = listOf(NamedValue("a = ${value(h.a)}", h.a), NamedValue("b = ${value(h.b)}", h.b), NamedValue("c = ${value(h.c)}", h.c))
        return Description(null, lines, if (h.equilateral) getString(R.string.hyperbola_equilateral) else null, values)
    }

    /** (±k; 0) sull'asse x, (0; ±k) sull'asse y. */
    private fun axisPair(k: BigDecimal, onX: Boolean) = if (onX) "(±${value(k)}; 0)" else "(0; ±${value(k)})"

    /** Aggiunge ai risultati di una conica la posizione della retta r e le tangenti da P. */
    private fun withExtras(base: Description, extras: EquationOutcome.ConicExtras): Description {
        val lines = base.lines.toMutableList()
        val notes = listOfNotNull(base.note).toMutableList()
        val values = base.values.toMutableList()
        when (val l = extras.line) {
            null -> Unit
            is LineMeetsConic.Secant -> lines += getString(R.string.conic_secant, l.points.joinToString("  ") { point(it) })
            is LineMeetsConic.Tangent -> lines += getString(R.string.conic_tangent, point(l.point))
            LineMeetsConic.External -> lines += getString(R.string.conic_external)
        }
        val t = extras.tangents
        when {
            t == null -> Unit
            t.onCurve -> lines += getString(R.string.tangent_at_p, lineText(t.lines.single().first))
            t.lines.isEmpty() -> notes += getString(R.string.no_tangents)
            else -> {
                t.lines.forEachIndexed { i, (line, touch) ->
                    val k = subscript(i + 1)
                    lines += "t$k: ${lineText(line)}"
                    lines += "T$k = ${point(touch)}"
                    line.slope?.let { values += NamedValue("m$k = ${value(it)}", it) }
                }
                notes += getString(R.string.tangents_note)
            }
        }
        return base.copy(lines = lines, note = notes.joinToString("\n").ifEmpty { null }, values = values)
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
        EquationMode.SEGMENT -> getString(R.string.formula_segment)
        EquationMode.STRAIGHT_LINE -> getString(R.string.formula_straight_line)
        EquationMode.PARABOLA -> getString(R.string.formula_parabola)
        EquationMode.CIRCLE -> getString(R.string.formula_circle)
        EquationMode.ELLIPSE -> getString(R.string.formula_ellipse)
        EquationMode.HYPERBOLA -> getString(R.string.formula_hyperbola)
    }

    // ---------------------------------------------------------------- layout

    private fun buildContent(): View {
        val editor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleView = titleView(formula(sheet.mode))
        fractionChip = fractionChip()
        editor.addView(topBar(titleView, fractionChip), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        // Le schede tutte visibili: fino a quattro in una riga, altrimenti su due righe (4 + 3, 3 + 3),
        // larghe uguali anche nell'ultima riga.
        val buttons = ArrayList<KeyButton>()
        val modes = keys.equationModes(sheet.mode, group)
        val perRow = if (modes.size <= MAX_MODES_PER_ROW) modes.size else (modes.size + 1) / 2
        modes.chunked(perRow).forEach { chunk ->
            val (modeRow, rowButtons) = pad.row(chunk, dp(6), 14f, uniformText = true)
            repeat(perRow - chunk.size) {
                modeRow.addView(View(this), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginStart = dp(6) })
            }
            buttons += rowButtons
            editor.addView(modeRow, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(8) })
        }
        modeButtons = buttons
        // Tabella e risultati scorrono insieme: con le righe facoltative delle coniche non sempre ci stanno.
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gridView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(gridView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(buildResults(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        editor.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        keypadHolder = FrameLayout(this)
        return scaffold(editor, keypadHolder)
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
        keypadHolder.minimumHeight = view.minimumHeight
        keypadHolder.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    /** Tastiera fisica: nelle equazioni scritte per intero x è la variabile, non il per. */
    override fun characterKey(c: Char): CalcKey? =
        if (sheet.mode == EquationMode.EQUATION && (c == 'x' || c == 'X')) CalcKey.Variable('X') else super.characterKey(c)

    private fun buildResults(): LinearLayout {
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
            // Le figure danno molte righe (fino a dieci per la retta con P e s): testo un po' più piccolo.
            textSize = (if (landscape) 20f else 24f) - (if (group == ModeGroup.GEOMETRY) 4f else 0f)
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
        return box
    }

    /** Nome di ogni colonna della riga [row]: lettere della formula, potenze di x, x e y, centro e raggio. */
    private fun headers(mode: EquationMode, row: Int): List<String> = when (mode) {
        EquationMode.RATIONAL -> RATIONAL_POWERS
        EquationMode.SEGMENT -> listOf("x", "y")
        EquationMode.STRAIGHT_LINE -> if (row == 1) listOf("x", "y") else ABC
        EquationMode.PARABOLA -> if (row == 2) listOf("x", "y") else ABC
        EquationMode.CIRCLE -> when (row) {
            1 -> listOf("xC", "yC", getString(R.string.radius))
            3 -> listOf("x", "y")
            else -> ABC
        }
        EquationMode.ELLIPSE, EquationMode.HYPERBOLA -> when (row) {
            0 -> if (mode == EquationMode.ELLIPSE) listOf("a²", "b²") else listOf("a²", "b²", "±1")
            1 -> ABC
            else -> listOf("x", "y")
        }
        EquationMode.EQUATION -> listOf(getString(R.string.equation_left), getString(R.string.equation_right))
        else -> LETTERS.take(mode.coefficients).map { it.toString() }
    }

    /** Nome della riga a sinistra, quando serve: N(x) e D(x), i punti A e B, r, P e s. */
    private fun rowLabels(mode: EquationMode): List<String>? = when (mode) {
        EquationMode.RATIONAL -> listOf("N(x)", "D(x)")
        EquationMode.SEGMENT -> POINTS
        EquationMode.STRAIGHT_LINE -> listOf("r", "P", "s")
        // Coniche: la prima riga è la curva (senza nome), poi la retta r e il punto P; nella circonferenza C con il raggio.
        EquationMode.PARABOLA, EquationMode.ELLIPSE, EquationMode.HYPERBOLA -> listOf("", "r", "P")
        EquationMode.CIRCLE -> listOf("", "C", "r", "P")
        else -> null
    }

    /** Nome della riga per TalkBack. */
    private fun rowName(mode: EquationMode, row: Int): String = when {
        mode == EquationMode.CIRCLE && row < 2 -> getString(if (row == 0) R.string.circle_equation_row else R.string.circle_center_row)
        else -> rowLabels(mode)?.get(row)?.takeIf { it.isNotEmpty() } ?: getString(R.string.figure_row)
    }

    /**
     * Tabella delle caselle: sopra il nome di ogni colonna (ripetuto dove cambia, come per il punto P),
     * a sinistra il nome della riga quando serve, a destra il segno delle disequazioni. Le equazioni scritte
     * per intero hanno i due membri separati da "=".
     */
    private fun buildGrid(mode: EquationMode) {
        gridView.removeAllViews()
        val spacing = dp(8)
        val inequality = mode == EquationMode.INEQUALITY || mode == EquationMode.RATIONAL
        val free = mode == EquationMode.EQUATION
        val rowLabels = rowLabels(mode)
        fun label(text: String, italic: Boolean = true) = TextView(this).apply {
            this.text = text
            textSize = 15f
            gravity = Gravity.CENTER
            maxLines = 1
            setTextColor(palette.onBackgroundVariant)
            typeface = if (italic) Typeface.create("sans-serif", Typeface.ITALIC) else Typeface.DEFAULT
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        fun columnParams(c: Int, height: Int) =
            LinearLayout.LayoutParams(0, height, 1f).apply { if (c > 0 || rowLabels != null) marginStart = spacing }

        fun header(row: Int) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            if (rowLabels != null) line.addView(View(this), LinearLayout.LayoutParams(0, 1, LABEL_WEIGHT))
            val names = headers(mode, row)
            for (c in 0 until mode.coefficients) {
                if (free && c == 1) line.addView(View(this), LinearLayout.LayoutParams(0, 1, EQUALS_WEIGHT).apply { marginStart = spacing })
                val name = names.getOrNull(c)
                line.addView(
                    if (name == null) View(this) else label(name, italic = !free).apply { if (free) textSize = 13f },
                    columnParams(c, WRAP_CONTENT),
                )
            }
            if (inequality) line.addView(View(this), LinearLayout.LayoutParams(0, 1, RELATION_WEIGHT).apply { marginStart = spacing })
            gridView.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { if (row > 0) topMargin = spacing })
        }

        val cellHeight = dp(if (free) 52 else 48)
        val cells = ArrayList<TextView>(mode.cellCount)
        val relations = ArrayList<TextView>()
        for (r in 0 until mode.equations) {
            if (r == 0 || headers(mode, r) != headers(mode, r - 1)) header(r)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            rowLabels?.let { row.addView(label(it[r]), LinearLayout.LayoutParams(0, MATCH_PARENT, LABEL_WEIGHT)) }
            for (c in 0 until mode.coefficients) {
                if (free && c == 1) {
                    row.addView(label("=", italic = false).apply { textSize = 22f }, LinearLayout.LayoutParams(0, MATCH_PARENT, EQUALS_WEIGHT).apply { marginStart = spacing })
                }
                if (c >= mode.rowSizes[r]) {
                    // Riga più corta (il punto P): le caselle restano allineate alle colonne di sopra.
                    row.addView(View(this), columnParams(c, MATCH_PARENT))
                    continue
                }
                val index = mode.rowStart(r) + c
                val cell = TextView(this).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(dp(6), 0, dp(6), 0)
                    setAutoSizeTextTypeUniformWithConfiguration(12, 18, 1, TypedValue.COMPLEX_UNIT_SP)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        sheet.select(index)
                        render()
                    }
                }
                cells += cell
                row.addView(cell, columnParams(c, MATCH_PARENT))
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
        val first = EquationMode.entries.first { it.group == group }
        val json = prefs.getString(PREF_SHEET, null) ?: return EquationSheet(first)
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
            val mode = EquationMode.entries.firstOrNull { it.name == saved.getString("mode") && it.group == group } ?: first
            EquationSheet(mode, cells, relations)
        }.getOrElse { EquationSheet(first) }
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
        const val MAX_MODES_PER_ROW = 4
        val RATIONAL_POWERS = listOf("x²", "x", "1")
        val POINTS = listOf("A", "B")
        val ABC = listOf("a", "b", "c")
        const val LABEL_WEIGHT = 0.55f
        const val SUBSCRIPTS = "₀₁₂₃₄₅₆₇₈₉"
        const val EQUALS_WEIGHT = 0.22f
        const val RELATION_WEIGHT = 0.6f
        const val UNUSED_ALPHA = 0.4f

        /** In verticale la parte con tabella e risultati è un po' più alta della tastiera. */
    }
}

/** Piano cartesiano: le figure (segmento, retta, parabola, circonferenza) con le stesse caselle delle equazioni. */
class GeometryActivity : EquationActivity() {
    override val group: ModeGroup get() = ModeGroup.GEOMETRY
    override val helpSection = HelpSection.GEOMETRY
    override val prefsName = "geometry"
    override val clipboardLabel = R.string.geometry
}
