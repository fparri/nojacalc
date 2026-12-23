package io.github.fparri.nojacalc

import android.graphics.Color
import android.graphics.Typeface
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.PopupMenu
import android.view.ViewGroup
import io.github.fparri.nojacalc.ui.UiMetrics
import io.github.fparri.nojacalc.ui.markAsHeading
import io.github.fparri.nojacalc.engine.AnalysisItem
import io.github.fparri.nojacalc.engine.AngleUnit
import io.github.fparri.nojacalc.engine.CalcError
import io.github.fparri.nojacalc.engine.CalcException
import io.github.fparri.nojacalc.engine.CalcKey
import io.github.fparri.nojacalc.engine.EvalResult
import io.github.fparri.nojacalc.engine.FunctionAnalysisResult
import io.github.fparri.nojacalc.engine.FunctionCell
import io.github.fparri.nojacalc.engine.FunctionSheet
import io.github.fparri.nojacalc.engine.FunctionTab
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.engine.UserFunction
import io.github.fparri.nojacalc.ui.resultText
import io.github.fparri.nojacalc.engine.FunctionStudyResult
import io.github.fparri.nojacalc.engine.GraphInteraction
import io.github.fparri.nojacalc.engine.LimitResult
import io.github.fparri.nojacalc.engine.LimitSide
import io.github.fparri.nojacalc.engine.Reliability
import io.github.fparri.nojacalc.ui.Chip
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.ParameterSliders
import io.github.fparri.nojacalc.ui.operatorSpans
import io.github.fparri.nojacalc.ui.expressionHints
import io.github.fparri.nojacalc.ui.replaceableText
import io.github.fparri.nojacalc.ui.angleChip
import io.github.fparri.nojacalc.ui.showAngle
import io.github.fparri.nojacalc.ui.showFraction
import io.github.fparri.nojacalc.ui.StudyText
import io.github.fparri.nojacalc.ui.FitTextView
import io.github.fparri.nojacalc.ui.GraphView
import io.github.fparri.nojacalc.ui.HardwareKeys
import io.github.fparri.nojacalc.ui.KeyButton
import io.github.fparri.nojacalc.ui.MathEntry
import io.github.fparri.nojacalc.ui.NamedValue
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.SheetCommand
import io.github.fparri.nojacalc.ui.cellBackground
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.errorMessage
import io.github.fparri.nojacalc.ui.expressionMathEntries
import io.github.fparri.nojacalc.ui.roundedDrawable
import io.github.fparri.nojacalc.ui.rippleColor
import io.github.fparri.nojacalc.ui.showMathMenu
import io.github.fparri.nojacalc.ui.showSaveToVariable
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Funzioni e grafici: si scrive f(X) (e, se serve, una seconda funzione g(X)) e si sceglie tra tabella
 * dei valori, grafico e analisi (valore e derivata in un punto, integrale definito, zeri e intersezioni
 * in un intervallo). Solo View di sistema.
 */
class FunctionActivity : SheetActivity() {

    override val helpSection = HelpSection.FUNCTIONS
    override fun helpTopic() = when (sheet.tab) {
        FunctionTab.TABLE -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.tab_table,R.array.help_topic_table)
        FunctionTab.GRAPH -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.tab_graph,R.array.help_topic_graph)
        FunctionTab.ANALYSIS -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.tab_analysis,R.array.help_topic_analysis)
        FunctionTab.STUDY -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.tab_study,R.array.help_topic_study)
    }
    override val prefsName = PREFS_NAME
    override val clipboardLabel = R.string.functions

    private lateinit var sheet: FunctionSheet

    private var tabButtons: List<KeyButton> = emptyList()
    private lateinit var angleChip: Chip
    private val functionViews = LinkedHashMap<FunctionCell, FitTextView>()
    private val parameterViews = HashMap<FunctionCell, TextView>()

    private lateinit var bodyHost: FrameLayout
    private lateinit var fields: LinearLayout
    private var attachedTab: FunctionTab? = null
    private lateinit var confirmKey: KeyButton
    private lateinit var equalsKey: io.github.fparri.nojacalc.ui.PadKey
    private lateinit var functionKeypad: View
    private lateinit var keyboardChip: Chip
    private lateinit var hiddenCalculate: KeyButton
    private var keyboardVisible = true
    private lateinit var tableBox: View
    private lateinit var tableMessage: TextView
    private lateinit var tableScroll: ScrollView
    private var tableRows: List<Triple<TextView, TextView, TextView>> = emptyList()
    private var tableRowViews: List<LinearLayout> = emptyList()
    private var tableXValues: List<BigDecimal> = emptyList()
    private lateinit var tablePointSelection: TextView
    private var selectedTraceX: BigDecimal? = null
    private var selectedTraceFromGraph = false
    private lateinit var secondHeader: View

    private lateinit var graphBox: View
    private lateinit var graphView: GraphView
    private var graphKey: Any? = null
    private lateinit var sliders: ParameterSliders
    private var currentFunction: UserFunction? = null
    private var currentSecond: UserFunction? = null

    private lateinit var analysisBox: View
    private lateinit var limitChip: Chip
    private lateinit var analysisView: TextView
    private var analysis: Result<FunctionAnalysisResult>? = null
    private var analysisRunning = false

    private lateinit var studyBox: View
    private lateinit var studyView: TextView
    private var study: Result<FunctionStudyResult>? = null
    private var studyRunning = false

    /** Funzione e unità degli angoli dell'ultimo studio: i suoi punti si segnano sul grafico solo se non sono cambiate. */
    private var studyFor: Pair<String, AngleUnit>? = null

    /** Cresce a ogni modifica: un calcolo in background ormai superato non viene mostrato. */
    private var analysisGeneration = 0
    private var studyGeneration = 0

    /** Fogli dei calcoli in background in corso: [cancelBackground] li interrompe davvero. */
    private var runningAnalysis: FunctionSheet? = null
    private var runningStudy: FunctionSheet? = null

    private fun cancelBackground() {
        runningAnalysis?.cancelled = true
        runningStudy?.cancelled = true
        runningAnalysis = null
        runningStudy = null
    }
    private var storable: List<NamedValue> = emptyList()

    /** Risultati in forma esatta (frazioni, radici, π), come nelle equazioni. */
    private var asFraction = true
    private lateinit var fractionChip: Chip

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sheet = restoreSheet()
        asFraction = prefs.getBoolean(PREF_FRACTION, true)
        savedInstanceState?.getString(KEY_SELECTED)
            ?.let { name -> FunctionCell.entries.firstOrNull { it.name == name } }
            ?.let { sheet.select(it) }

        keyboardVisible = savedInstanceState?.getBoolean("keyboardVisible", true) ?: true
        setContentView(buildContent())
        render()
    }

    override fun onPause() {
        super.onPause()
        saveSheet()
    }

    override fun onDestroy() {
        super.onDestroy()
        analysisGeneration++ // un calcolo ancora in corso non aggiornerà più lo schermo
        studyGeneration++
        cancelBackground()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SELECTED, sheet.selected.name)
        outState.putBoolean("keyboardVisible", keyboardVisible)
    }

    // ---------------------------------------------------------------- azioni

    override fun onAction(action: PadAction) {
        when (action) {
            is PadAction.Input -> if (action.key == CalcKey.Equals) {
                sheet.onKey(action.key) // la casella torna "nuova"
                when (sheet.tab) {
                    FunctionTab.ANALYSIS -> runAnalysis()
                    FunctionTab.STUDY -> runStudy()
                    else -> Unit
                }
            } else {
                val functionChanged = sheet.selected in FunctionSheet.FUNCTIONS
                sheet.onKey(action.key)
                if (functionChanged) clearTraceSelection()
                invalidateAnalysis()
            }
            is PadAction.SetFunctionTab -> sheet.setTab(action.tab)
            is PadAction.Sheet -> when (action.command) {
                SheetCommand.NEXT_CELL -> sheet.next()
                SheetCommand.PREVIOUS_CELL -> sheet.previous()
                SheetCommand.CLEAR_CELLS -> {
                    sheet.clearAll()
                    clearTraceSelection()
                    invalidateAnalysis()
                }
            }
            PadAction.ToggleAngle -> {
                sheet.angleUnit = if (sheet.angleUnit == AngleUnit.DEGREES) AngleUnit.RADIANS else AngleUnit.DEGREES
                clearTraceSelection()
                invalidateAnalysis()
            }
            PadAction.ToggleFraction -> {
                asFraction = !asFraction
                prefs.edit().putBoolean(PREF_FRACTION, asFraction).apply()
            }
            PadAction.ShowMath -> showMathMenu(mathMenu(), palette) { onAction(it) }
            PadAction.Back -> {
                finish()
                return
            }
            else -> Unit
        }
        render()
        if (action is PadAction.Sheet && action.command != SheetCommand.CLEAR_CELLS) revealSelected()
    }

    private fun setKeyboardVisible(visible: Boolean) {
        keyboardVisible = visible
        functionKeypad.visibility = if (visible) View.VISIBLE else View.GONE
        keyboardChip.update(getString(R.string.function_keyboard), visible)
        keyboardChip.contentDescription = getString(if (visible) R.string.hide_function_keyboard else R.string.show_function_keyboard)
        updateHiddenCalculate()
    }

    private fun updateHiddenCalculate() {
        hiddenCalculate.visibility = if (!keyboardVisible && (sheet.tab == FunctionTab.ANALYSIS || sheet.tab == FunctionTab.STUDY)) View.VISIBLE else View.GONE
    }

    private fun revealSelected() {
        val view: View = functionViews[sheet.selected] ?: parameterViews[sheet.selected] ?: return
        view.post { if (view.isShown) view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, view.height), false) }
    }

    private fun revealResult(view: View, tab: FunctionTab) {
        if (sheet.tab != tab) return
        view.post {
            if (sheet.tab == tab && view.isShown) {
                // Porta in vista l'inizio dei risultati, non l'ultima riga di un elenco lungo.
                view.requestRectangleOnScreen(android.graphics.Rect(0, 0, view.width, minOf(view.height, dp(80))), false)
            }
        }
    }

    /** Nella schermata funzioni il menu MATH contiene anche le funzioni che qui non hanno un tasto. */
    /** In cima i parametri A–D: scritti in f o g, nel grafico compare un cursore per ciascuno. */
    private fun mathMenu(): List<MathEntry> =
        "ABCD".map { MathEntry(it.toString(), getString(R.string.math_parameter), CalcKey.Variable(it)) } +
            expressionMathEntries(display, withBasics = false)

    private fun invalidateAnalysis() {
        cancelBackground()
        analysis = null
        analysisRunning = false
        if (study != null) graphKey = null // i punti dello studio spariscono dal grafico
        study = null
        studyRunning = false
        studyFor = null
        analysisGeneration++
        studyGeneration++
    }

    /** Studio di funzione: qualche secondo di calcolo, in background come l'analisi. */
    private fun runStudy() {
        val current = ++studyGeneration
        studyRunning = true
        val snapshot = FunctionSheet(sheet.cells(), FunctionTab.STUDY, sheet.angleUnit)
        runningStudy?.cancelled = true
        runningStudy = snapshot
        val key = sheet.expression to sheet.angleUnit
        val variables = settings.variables
        Thread {
            val result = try {
                snapshot.study(variables)
            } catch (e: Exception) {
                Result.failure(CalcException(CalcError.UNDEFINED))
            } catch (e: StackOverflowError) {
                Result.failure(CalcException(CalcError.OVERFLOW))
            }
            runOnUiThread {
                if (current == studyGeneration && !isFinishing && !isDestroyed) {
                    study = result
                    studyFor = key
                    studyRunning = false
                    runningStudy = null
                    graphKey = null // il grafico segna i punti trovati
                    render()
                    revealResult(studyView, FunctionTab.STUDY)
                }
            }
        }.start()
    }

    /** Derivate, integrali e zeri possono richiedere qualche decimo di secondo: si calcolano in background. */
    private fun runAnalysis() {
        val current = ++analysisGeneration
        analysisRunning = true
        val snapshot = FunctionSheet(sheet.cells(), FunctionTab.ANALYSIS, sheet.angleUnit, sheet.limitSide)
        runningAnalysis?.cancelled = true
        runningAnalysis = snapshot
        val variables = settings.variables
        Thread {
            // Qualunque errore imprevisto diventa un messaggio, mai una chiusura dell'app.
            val result = try {
                snapshot.analyze(variables)
            } catch (e: Exception) {
                Result.failure(CalcException(CalcError.UNDEFINED))
            } catch (e: StackOverflowError) {
                Result.failure(CalcException(CalcError.OVERFLOW))
            }
            runOnUiThread {
                if (current == analysisGeneration && !isFinishing && !isDestroyed) {
                    analysis = result
                    analysisRunning = false
                    runningAnalysis = null
                    render()
                    revealResult(analysisView, FunctionTab.ANALYSIS)
                }
            }
        }.start()
    }

    /** Qui la x è la variabile (per moltiplicare si usa *). */
    override fun characterKey(c: Char): CalcKey? = when (c) {
        'x', 'X' -> CalcKey.Variable('X')
        's' -> CalcKey.Function("sin")
        'c' -> CalcKey.Function("cos")
        't' -> CalcKey.Function("tan")
        'l' -> CalcKey.Function("ln")
        'g' -> CalcKey.Function("log")
        'e' -> CalcKey.Constant('e')
        ';' -> CalcKey.Separator
        else -> HardwareKeys.basic(c)
    }

    override fun resultsText(): CharSequence? = when (sheet.tab) {
        FunctionTab.ANALYSIS -> analysis?.takeIf { it.isSuccess && !analysisRunning }?.let { analysisView.text }
        FunctionTab.STUDY -> study?.takeIf { it.isSuccess && !studyRunning }?.let { studyView.text }
        FunctionTab.TABLE -> tableRows.filter { (x, _, _) -> x.visibility == View.VISIBLE }
            .joinToString("\n") { (x, y, g) -> listOfNotNull(x.text, y.text, g.text.takeIf { g.visibility == View.VISIBLE }).joinToString("\t") }
        FunctionTab.GRAPH -> null
    }

    // ---------------------------------------------------------------- disegno

    private fun render() {
        val tab = sheet.tab
        tabButtons.zip(keys.functionTabs(tab)).forEach { (button, key) -> if (button.key != key) button.bind(key, palette) }
        angleChip.showAngle(sheet.angleUnit)
        fractionChip.showFraction(asFraction)

        for ((cell, view) in functionViews) {
            val expression = sheet.cell(cell)
            val first = cell == FunctionCell.EXPRESSION
            val parsed = if (expression.isEmpty()) null else if (first) sheet.function() else sheet.secondFunction()
            val valid = parsed?.isSuccess != false
            val replaceable = sheet.selected == cell && sheet.fresh
            view.text = when {
                // Nelle funzioni la variabile si scrive minuscola, come sul quaderno.
                expression.isNotEmpty() && replaceable ->
                    replaceableText(expressionHints(expression, display, false, null, palette), palette.accent)
                expression.isNotEmpty() -> expressionHints(expression, display, sheet.selected == cell, (parsed?.exceptionOrNull() as? io.github.fparri.nojacalc.engine.CalcException)?.range?.takeIf { sheet.fresh }, palette)
                first -> getString(R.string.function_hint)
                else -> getString(R.string.second_function_hint)
            }
            view.setTextColor(if (expression.isEmpty()) palette.onBackgroundVariant else palette.onBackground)
            view.background = cellBackground(palette, selected = sheet.selected == cell, error = !valid)
            view.contentDescription = getString(
                if (first) R.string.function_cell_description else R.string.second_function_cell_description,
                spoken(view.text),
            )
        }

        for ((cell, view) in parameterViews) {
            val text = sheet.cell(cell)
            view.text = when {
                text.isEmpty() -> "0"
                sheet.selected == cell && sheet.fresh -> replaceableText(display.format(text), palette.accent)
                else -> display.format(text)
            }
            val invalid = sheet.parameter(cell) is EvalResult.Failure
            view.background = cellBackground(palette, selected = sheet.selected == cell, error = invalid)
            view.contentDescription = getString(R.string.parameter_description, parameterName(cell), view.text)
        }

        attachBody(tab)
        val confirm = equalsKey.let {
            if (tab == FunctionTab.ANALYSIS || tab == FunctionTab.STUDY) it.copy(label = getString(R.string.calculate_action), description = getString(R.string.calculate_action)) else it
        }
        if (confirmKey.key != confirm) confirmKey.bind(confirm, palette)
        updateHiddenCalculate()
        when (tab) {
            FunctionTab.TABLE -> renderTable()
            FunctionTab.GRAPH -> renderGraph()
            FunctionTab.ANALYSIS -> renderAnalysis()
            FunctionTab.STUDY -> renderStudy()
        }
    }

    private fun parameterName(cell: FunctionCell): String = when (cell) {
        FunctionCell.TABLE_START -> getString(R.string.table_from)
        FunctionCell.TABLE_STEP -> getString(R.string.table_step)
        FunctionCell.POINT -> getString(R.string.analysis_point)
        FunctionCell.FROM -> getString(R.string.analysis_from)
        FunctionCell.TO -> getString(R.string.analysis_to)
        FunctionCell.EXPRESSION -> getString(R.string.function_label)
        FunctionCell.SECOND -> getString(R.string.second_function_label)
        FunctionCell.STUDY_FROM -> getString(R.string.analysis_from)
        FunctionCell.STUDY_TO -> getString(R.string.analysis_to)
    }

    private fun number(x: BigDecimal) = solutions.value(x, asFraction = false)

    /** Un risultato: in forma esatta se a/b è attivo e il valore ne ha una. */
    /** Frazioni su due livelli quando i risultati sono in forma esatta. */
    private fun stacked(text: String): CharSequence = resultText(text, asFraction)

    private fun result(x: BigDecimal, approximate: Boolean = false) = solutions.value(x, asFraction && !approximate)

    private fun failureText(error: Throwable?): String =
        if (sheet.expression.isEmpty()) {
            getString(R.string.function_hint)
        } else {
            getString(errorMessage((error as? CalcException)?.error ?: CalcError.SYNTAX))
        }

    private fun clearTraceSelection() {
        selectedTraceX = null
        selectedTraceFromGraph = false
        if (::graphView.isInitialized) graphView.setTraceX(null)
        if (::tablePointSelection.isInitialized) updateTablePointSelection()
    }

    private fun selectTableRow(index: Int) {
        val x = tableXValues.getOrNull(index) ?: return
        selectedTraceX = x
        selectedTraceFromGraph = false
        graphView.setTraceX(x.toDouble(), reveal = true)
        updateTablePointSelection()
    }

    /** Aggiorna il riepilogo del punto e seleziona una riga solo quando x coincide davvero. */
    private fun updateTablePointSelection() {
        val x = selectedTraceX
        if (x == null) {
            if (tableXValues.isEmpty()) {
                tablePointSelection.visibility = View.GONE
            } else {
                tablePointSelection.text = getString(R.string.graph_table_hint)
                tablePointSelection.contentDescription = tablePointSelection.text
                tablePointSelection.textSize = 14f
                tablePointSelection.setTextColor(palette.onBackgroundVariant)
                tablePointSelection.setPadding(dp(4), dp(4), dp(4), dp(4))
                tablePointSelection.background = null
                tablePointSelection.visibility = View.VISIBLE
            }
            tablePointSelection.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
        } else {
            val variables = settings.variables
            val f = sheet.function(variables).getOrNull()
            val g = sheet.secondFunction(variables)?.getOrNull()
            val exactPresentation = asFraction && !selectedTraceFromGraph
            fun value(function: UserFunction?): String = when (val result = function?.result(x)) {
                is EvalResult.Success -> solutions.value(result.value, exactPresentation, compound = false)
                is EvalResult.Failure -> getString(R.string.undefined_short)
                null -> getString(R.string.undefined_short)
            }
            val xText = display.format(ResultFormatter.toInternal(x))
            val fText = value(f)
            tablePointSelection.text = if (g == null) {
                getString(R.string.graph_selected_point, xText, fText)
            } else {
                getString(R.string.graph_selected_point_with_g, xText, fText, value(g))
            }
            tablePointSelection.contentDescription = tablePointSelection.text
            tablePointSelection.textSize = UiMetrics.LABEL_SP
            tablePointSelection.setTextColor(palette.accent)
            tablePointSelection.setPadding(dp(12), dp(8), dp(12), dp(8))
            tablePointSelection.background = roundedDrawable(palette.panel, dp(12).toFloat())
            tablePointSelection.visibility = View.VISIBLE
            tablePointSelection.accessibilityLiveRegion = if (selectedTraceFromGraph) {
                View.ACCESSIBILITY_LIVE_REGION_POLITE
            } else {
                View.ACCESSIBILITY_LIVE_REGION_NONE
            }
        }

        val exactIndex = x?.let { GraphInteraction.exactTableRow(tableXValues, it) }
        tableRowViews.forEachIndexed { index, row ->
            val selected = index == exactIndex
            row.background = if (selected) {
                cellBackground(palette, selected = true, error = false)
            } else {
                RippleDrawable(
                    ColorStateList.valueOf(rippleColor(palette.onBackground)),
                    roundedDrawable(if (index % 2 == 0) palette.panel else Color.TRANSPARENT, dp(12).toFloat()),
                    null,
                )
            }
            row.isSelected = selected
            val color = if (selected) palette.onSelectedContainer else palette.onBackground
            tableRows.getOrNull(index)?.let { (xView, yView, gView) ->
                xView.setTextColor(color)
                yView.setTextColor(color)
                gView.setTextColor(color)
            }
        }

        if (x != null && selectedTraceFromGraph && sheet.tab == FunctionTab.TABLE) {
            val nearest = GraphInteraction.nearestTableRow(tableXValues, x)
            if (nearest != null) tableScroll.post {
                tableRowViews.getOrNull(nearest)?.let { row ->
                    if (tableScroll.isShown) tableScroll.smoothScrollTo(0, row.top)
                }
            }
        }
    }

    private fun renderTable() {
        val result = sheet.table(variables = settings.variables)
        val rows = result.getOrNull()
        tableMessage.visibility = if (rows == null) View.VISIBLE else View.GONE
        tableScroll.visibility = if (rows == null) View.GONE else View.VISIBLE
        if (rows == null) {
            tableXValues = emptyList()
            tableMessage.text = failureText(result.exceptionOrNull())
            updateTablePointSelection()
            return
        }
        tableXValues = rows.map { it.x }
        val withSecond = sheet.secondExpression.isNotEmpty()
        secondHeader.visibility = if (withSecond) View.VISIBLE else View.GONE
        tableRows.forEachIndexed { i, (xView, yView, gView) ->
            val row = rows.getOrNull(i)
            xView.visibility = if (row == null) View.GONE else View.VISIBLE
            yView.visibility = xView.visibility
            gView.visibility = if (row != null && withSecond) View.VISIBLE else View.GONE
            if (row == null) return@forEachIndexed
            xView.text = number(row.x)
            showValue(yView, row.f)
            row.g?.let { showValue(gView, it) }
            val fDescription = when (val value = row.f) {
                is EvalResult.Success -> solutions.value(value.value, asFraction, compound = false)
                is EvalResult.Failure -> getString(R.string.undefined_short)
            }
            val gDescription = row.g?.let { value -> when (value) {
                is EvalResult.Success -> solutions.value(value.value, asFraction, compound = false)
                is EvalResult.Failure -> getString(R.string.undefined_short)
            } }
            tableRowViews.getOrNull(i)?.contentDescription = if (gDescription == null) {
                getString(R.string.graph_table_row_description, display.format(ResultFormatter.toInternal(row.x)), fDescription)
            } else {
                getString(R.string.graph_table_row_description_with_g, display.format(ResultFormatter.toInternal(row.x)), fDescription, gDescription)
            }
        }
        updateTablePointSelection()
    }

    private fun showValue(view: TextView, value: EvalResult) {
        when (value) {
            is EvalResult.Success -> {
                view.text = stacked(solutions.value(value.value, asFraction, compound = false))
                view.setTextColor(palette.onBackground)
            }
            is EvalResult.Failure -> {
                view.text = getString(R.string.undefined_short)
                view.setTextColor(palette.onBackgroundVariant)
            }
        }
        view.contentDescription = spoken(view.text)
    }

    /** Parametri A–D che compaiono in f o in g, in ordine alfabetico. */
    private fun usedParameters(): List<Char> =
        "ABCD".filter { it in sheet.expression || it in sheet.secondExpression }.toList()

    private fun renderGraph() {
        // Si ricompila solo quando cambiano le funzioni, l'unità degli angoli o i parametri usati.
        val variables = settings.variables
        val used = usedParameters()
        sliders.show(used, variables)
        val key = listOf(sheet.expression, sheet.secondExpression, sheet.angleUnit, used.map { variables[it] })
        if (graphKey != key) {
            graphKey = key
            currentFunction = sheet.function(variables).getOrNull()
            currentSecond = sheet.secondFunction(variables)?.getOrNull()
            graphView.showFunctions(currentFunction?.fast(), currentSecond?.fast())
            graphView.marks = study?.getOrNull()?.takeIf { studyFor == (sheet.expression to sheet.angleUnit) }?.let { r ->
                GraphView.StudyMarks(
                    extrema = (r.maxima + r.minima).map { it.x.toDouble() to it.y.toDouble() },
                    inflections = r.inflections.map { it.x.toDouble() to it.y.toDouble() },
                    zeros = r.zeros.map { it.toDouble() },
                    verticals = r.vertical.map { it.toDouble() },
                    lines = r.lines.map { Triple(it.m.toDouble(), it.q.toDouble(), it.side) },
                    holes = r.holes.map { it.x.toDouble() to it.y.toDouble() },
                )
            }
        }
        val step = (sheet.parameter(FunctionCell.TABLE_STEP) as? EvalResult.Success)?.value?.abs()?.toDouble()
        graphView.traceStep = step?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        graphView.setTraceX(selectedTraceX?.toDouble())
    }

    /** Testo del punto toccato sul grafico, calcolato a 34 cifre e arrotondato per la lettura. */
    private fun traceText(x: Double): String? {
        val f = currentFunction ?: return null
        val xRounded = BigDecimal.valueOf(x).round(MathContext(5, RoundingMode.HALF_EVEN))
        fun valueAt(function: UserFunction) = when (val r = function.result(xRounded)) {
            is EvalResult.Success -> display.format(ResultFormatter.toInternal(r.value.round(MathContext(8, RoundingMode.HALF_EVEN))))
            is EvalResult.Failure -> getString(R.string.undefined_short)
        }
        val xText = "x = ${display.format(ResultFormatter.toInternal(xRounded))}"
        val g = currentSecond ?: return "$xText   y = ${valueAt(f)}"
        return "$xText   f = ${valueAt(f)}   g = ${valueAt(g)}"
    }

    /** "x → 2⁻", "x → +∞"… per il chip e per il testo del limite. */
    private fun limitArrow(side: LimitSide): String {
        val point = sheet.cell(FunctionCell.POINT).ifEmpty { "0" }.let { display.format(it) }
        return when (side) {
            LimitSide.BOTH -> "x → $point"
            LimitSide.LEFT -> "x → $point⁻"
            LimitSide.RIGHT -> "x → $point⁺"
            LimitSide.PLUS_INFINITY -> "x → +∞"
            LimitSide.MINUS_INFINITY -> "x → −∞"
        }
    }

    /** Righe del limite, con "≈" e, se serve, "da verificare". */
    private fun limitLines(result: LimitResult?): List<String> {
        val name = "lim ${limitArrow(sheet.limitSide)} f(x)"
        fun mark(r: LimitResult) = if (r.reliability == Reliability.RISKY) "  (" + getString(R.string.study_risky) + ")" else ""
        fun text(r: LimitResult): String = when (r) {
            is LimitResult.Value -> "≈ " + result(r.value) + mark(r)
            is LimitResult.Infinite -> (if (r.sign > 0) "+∞" else "−∞") + mark(r)
            is LimitResult.Oscillating -> getString(R.string.limit_oscillates) + mark(r)
            is LimitResult.Undetermined -> getString(R.string.limit_undetermined)
            is LimitResult.Undefined -> getString(R.string.limit_undefined)
            is LimitResult.Different -> getString(R.string.limit_different)
        }
        return when (result) {
            null -> listOf("$name: " + getString(R.string.error_syntax))
            is LimitResult.Different -> listOf(
                "lim ${limitArrow(LimitSide.LEFT)} f(x) = " + text(result.left),
                "lim ${limitArrow(LimitSide.RIGHT)} f(x) = " + text(result.right),
                getString(R.string.limit_different),
            )
            is LimitResult.Value, is LimitResult.Infinite -> listOf("$name = " + text(result))
            else -> listOf("$name: " + text(result))
        }
    }

    private fun renderAnalysis() {
        limitChip.update(limitArrow(sheet.limitSide) + " ▾", checked = false)
        limitChip.contentDescription = getString(R.string.limit_side_description, limitArrow(sheet.limitSide))
        val result = analysis
        storable = emptyList()
        analysisView.contentDescription = null
        analysisView.setTextColor(palette.onBackground)
        // Le istruzioni e i messaggi si leggono da sinistra; i risultati restano allineati a destra.
        analysisView.gravity = if (result?.isSuccess == true && !analysisRunning) Gravity.END else Gravity.START
        when {
            analysisRunning -> {
                analysisView.text = getString(R.string.analysis_running)
                analysisView.setTextColor(palette.onBackgroundVariant)
            }
            result == null -> { analysisView.setText(R.string.calculation_pending); analysisView.setTextColor(palette.onBackgroundVariant) }
            result.isFailure -> {
                analysisView.text = failureText(result.exceptionOrNull())
                analysisView.setTextColor(palette.error)
            }
            else -> showAnalysis(result.getOrThrow())
        }
    }

    /** "da verificare" nel colore degli errori, come nello studio di funzione. */
    private fun highlightRisky(text: CharSequence): CharSequence {
        val risky = getString(R.string.study_risky)
        var index = text.indexOf(risky)
        if (index < 0) return text
        val builder = android.text.SpannableStringBuilder(text)
        while (index >= 0) {
            builder.setSpan(
                android.text.style.ForegroundColorSpan(palette.error), index, index + risky.length,
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            index = text.indexOf(risky, index + risky.length)
        }
        return builder
    }

    private fun renderStudy() {
        val result = study
        studyView.contentDescription = null
        studyView.setTextColor(palette.onBackground)
        when {
            studyRunning -> {
                studyView.text = getString(R.string.study_running)
                studyView.setTextColor(palette.onBackgroundVariant)
            }
            result == null -> { studyView.setText(R.string.calculation_pending); studyView.setTextColor(palette.onBackgroundVariant) }
            result.isFailure -> {
                studyView.text = failureText(result.exceptionOrNull())
                studyView.setTextColor(palette.error)
            }
            else -> {
                val text = StudyText(this, palette) { result(it) }.build(result.getOrThrow())
                studyView.text = resultText(text, asFraction)
                studyView.contentDescription = spoken(text)
            }
        }

    }

    private fun showAnalysis(r: FunctionAnalysisResult) {
        val lines = ArrayList<String>()
        val values = ArrayList<NamedValue>()
        fun add(name: String, item: AnalysisItem, undefinedText: String? = null) {
            when (item) {
                is AnalysisItem.Value -> {
                    val text = (if (item.approximate) "≈ " else "") + result(item.value, item.approximate)
                    lines += "$name = $text"
                    values += NamedValue("$name = $text", item.value)
                }
                is AnalysisItem.Error -> lines += "$name: " + (
                    if (item.error == CalcError.UNDEFINED && undefinedText != null) undefinedText else getString(errorMessage(item.error))
                    )
                is AnalysisItem.Values, is AnalysisItem.Points -> Unit
            }
        }
        add("f(x₀)", r.value)
        val derivativeUndefined = if (r.value is AnalysisItem.Value) getString(R.string.not_differentiable) else null
        add("f′(x₀)", r.derivative, derivativeUndefined)
        if ((r.integral as? AnalysisItem.Value)?.approximate == true) {
            lines += "∫ₐᵇ f(x) dx: " + getString(R.string.integral_uncertain)
        } else add("∫ₐᵇ f(x) dx", r.integral)
        // Il limite subito dopo i valori: zeri e intersezioni possono essere lunghi e lo spingerebbero fuori vista.
        lines += limitLines(r.limit)
        when (val zeros = r.zeros) {
            is AnalysisItem.Values -> {
                lines += ""
                if (zeros.values.isEmpty()) {
                    lines += getString(R.string.analysis_zeros) + ": " + getString(R.string.analysis_no_zeros)
                } else {
                    lines += getString(R.string.analysis_zeros) + ":"
                    zeros.values.forEach { x ->
                        lines += "x = ${result(x)}"
                        values += NamedValue("x = ${result(x)}", x)
                    }
                    if (zeros.truncated) lines += getString(R.string.zeros_truncated, zeros.values.size)
                }
            }
            is AnalysisItem.Error -> lines += getString(R.string.analysis_zeros) + ": " + getString(errorMessage(zeros.error))
            is AnalysisItem.Value, is AnalysisItem.Points -> Unit
        }
        when (val crossings = r.intersections) {
            is AnalysisItem.Points -> {
                lines += ""
                if (crossings.points.isEmpty()) {
                    lines += getString(R.string.analysis_intersections) + ": " + getString(R.string.analysis_no_intersections)
                } else {
                    lines += getString(R.string.analysis_intersections) + ":"
                    crossings.points.forEach { (x, y) ->
                        lines += "(${result(x)}; ${result(y)})"
                        values += NamedValue("x = ${result(x)}", x)
                    }
                }
            }
            is AnalysisItem.Error ->
                lines += getString(R.string.analysis_intersections) + ": " + getString(errorMessage(crossings.error))
            else -> Unit
        }
        val text = lines.joinToString("\n")
        analysisView.text = highlightRisky(stacked(text))
        analysisView.contentDescription = spoken(text)
        storable = values
    }

    // ---------------------------------------------------------------- layout

    private fun buildContent(): View {
        val editor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        angleChip = angleChip(this, palette) { onAction(PadAction.ToggleAngle) }.apply { showAngle(sheet.angleUnit) }
        fractionChip = fractionChip()
        keyboardChip = Chip(this, palette, checkable = true).apply {
            update(getString(R.string.function_keyboard), checked = true)
            setOnClickListener { setKeyboardVisible(!keyboardVisible) }
        }
        editor.addView(
            topBar(titleView(getString(R.string.functions_short)), fractionChip, angleChip, keyboardChip),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
        val (tabRow, buttons) = pad.row(keys.functionTabs(sheet.tab), dp(6), 15f, uniformText = true)
        tabButtons = buttons
        editor.addView(tabRow, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(8) })
        fields = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fields.addView(buildExpressionRow(FunctionCell.EXPRESSION, getString(R.string.function_label)),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        fields.addView(buildExpressionRow(FunctionCell.SECOND, getString(R.string.second_function_label)),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) })
        tableBox = buildTable()
        graphBox = buildGraph()
        analysisBox = buildAnalysis()
        studyBox = buildStudy()
        bodyHost = FrameLayout(this)
        editor.addView(bodyHost, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(UiMetrics.GAP) })
        functionKeypad = keypad(listOf(keys.functionTools(), keys.functionTools2()), keys.functionMain(decimalSeparator), 24f) {
            confirmKey = it.last().last()
            equalsKey = requireNotNull(confirmKey.key)
        }
        hiddenCalculate = pad.button(equalsKey.copy(label = getString(R.string.calculate_action), description = getString(R.string.calculate_action)), UiMetrics.FIELD_SP)
        editor.addView(hiddenCalculate, LinearLayout.LayoutParams(MATCH_PARENT, dp(UiMetrics.CONTROL)).apply { topMargin = dp(UiMetrics.GAP) })
        setKeyboardVisible(keyboardVisible)
        return scaffold(editor, functionKeypad)
    }

    /** Solo al cambio scheda: gli stessi campi, nessuna duplicazione dello stato o del grafico. */
    private fun attachBody(tab: FunctionTab) {
        if (attachedTab == tab) return
        attachedTab = tab
        (fields.parent as? ViewGroup)?.removeView(fields)
        val pane = when (tab) {
            FunctionTab.TABLE -> tableBox
            FunctionTab.GRAPH -> graphBox
            FunctionTab.ANALYSIS -> analysisBox
            FunctionTab.STUDY -> studyBox
        }
        (pane.parent as? ViewGroup)?.removeView(pane)
        bodyHost.removeAllViews()
        val scrollable = tab == FunctionTab.ANALYSIS || tab == FunctionTab.STUDY
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(fields, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(pane, LinearLayout.LayoutParams(MATCH_PARENT, if (scrollable) WRAP_CONTENT else 0, if (scrollable) 0f else 1f).apply { topMargin = dp(UiMetrics.SECTION) })
        if (scrollable) {
            bodyHost.addView(ScrollView(this).apply { isFillViewport = true; addView(column); isScrollbarFadingEnabled = false }, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        } else bodyHost.addView(column, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(palette.onBackgroundVariant)
        // Solo le etichette matematiche, non quelle testuali, usano il corsivo.
        typeface = Typeface.create("sans-serif", if (text in setOf("x", "f(x)", "g(x)", "f(x) =", "g(x) =", "x₀", "x₁", "x₂", "a", "b")) Typeface.ITALIC else Typeface.NORMAL)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun buildExpressionRow(cell: FunctionCell, name: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(label(name), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        val view = FitTextView(this).apply {
            setSizeRange(UiMetrics.FIELD_SP, 14f)
            minimumHeight = dp(UiMetrics.CONTROL)
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(12), dp(8), dp(12), dp(8))
            ellipsize = TextUtils.TruncateAt.START
            isClickable = true
            isFocusable = true
            setOnClickListener {
                sheet.select(cell)
                setKeyboardVisible(true)
                render()
                revealSelected()
            }
        }
        functionViews[cell] = view
        row.addView(view, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        return row
    }

    private fun parameterCell(cell: FunctionCell): TextView = TextView(this).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        textSize = UiMetrics.FIELD_SP
        minHeight = dp(UiMetrics.CONTROL)
        setTextColor(palette.onBackground)
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(4), 0, dp(4), 0)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            sheet.select(cell)
            setKeyboardVisible(true)
            render()
            revealSelected()
        }
        parameterViews[cell] = this
    }

    /** Riga di parametri: etichetta e casella per ognuno. */
    private fun parameterRow(cells: List<Pair<FunctionCell, String>>): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cells.forEachIndexed { index, (cell, name) ->
            row.addView(label(name), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { if (index > 0) marginStart = dp(10) })
            row.addView(parameterCell(cell), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(6) })
        }
        return row
    }

    private fun buildTable(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(
            parameterRow(
                listOf(
                    FunctionCell.TABLE_START to getString(R.string.table_from),
                    FunctionCell.TABLE_STEP to getString(R.string.table_step),
                ),
            ),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
        tablePointSelection = TextView(this).apply {
            textSize = UiMetrics.LABEL_SP
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(palette.accent)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = roundedDrawable(palette.panel, dp(12).toFloat())
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_NONE
        }
        box.addView(tablePointSelection, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) })
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        header.addView(label("x"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(label("f(x)"), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
        secondHeader = label("g(x)")
        header.addView(secondHeader, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
        box.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) })

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val rowViews = ArrayList<LinearLayout>(FunctionSheet.TABLE_ROWS)
        tableRows = List(FunctionSheet.TABLE_ROWS) { i ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                minimumHeight = dp(UiMetrics.CONTROL)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
                background = RippleDrawable(
                    ColorStateList.valueOf(rippleColor(palette.onBackground)),
                    roundedDrawable(if (i % 2 == 0) palette.panel else Color.TRANSPARENT, dp(12).toFloat()),
                    null,
                )
                isClickable = true
                isFocusable = true
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
                setOnClickListener { selectTableRow(i) }
            }
            fun cellText() = TextView(this).apply {
                textSize = if (landscape) 16f else 17f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.onBackground)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val x = cellText()
            val y = cellText()
            val g = cellText()
            row.addView(x, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            row.addView(y, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
            row.addView(g, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1.4f))
            list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            rowViews += row
            Triple(x, y, g)
        }
        tableRowViews = rowViews
        tableScroll = ScrollView(this).apply {
            addView(list)
            setOnLongClickListener {
                copyResults()
                true
            }
        }
        box.addView(tableScroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(4) })
        tableMessage = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(palette.onBackgroundVariant)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        box.addView(tableMessage, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return box
    }

    /**
     * Mentre si trascina un cursore si ridisegna in double (FastEval); al rilascio il valore è definitivo
     * e analisi e studio si ricalcolano.
     */
    private fun onParameter(name: Char, value: BigDecimal, final: Boolean) {
        settings.storeVariable(name, value)
        if (final) {
            invalidateAnalysis()
            graphKey = null
            render()
        } else {
            val variables = settings.variables
            graphKey = null
            graphView.marks = null // i punti dello studio valgono per il valore di prima
            currentFunction = sheet.function(variables).getOrNull()
            currentSecond = sheet.secondFunction(variables)?.getOrNull()
            graphView.showFunctions(currentFunction?.fast(), currentSecond?.fast())
        }
    }

    private fun buildGraph(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sliders = ParameterSliders(this, palette, display, ::onParameter)
        graphView = GraphView(this, palette).apply {
            decimalSeparator = this@FunctionActivity.decimalSeparator
            emptyMessage = getString(R.string.graph_empty)
            traceLabel = ::traceText
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            clipToOutline = true
            onTraceChanged = { x ->
                selectedTraceX = x?.let { BigDecimal.valueOf(it).round(MathContext(10, RoundingMode.HALF_EVEN)) }
                selectedTraceFromGraph = x != null
                if (sheet.tab == FunctionTab.TABLE) updateTablePointSelection()
            }
            onViewportChanged = { low, high -> updateGraphAccessibilityDescription(low, high) }
        }
        val graphActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val graphHint = TextView(this).apply {
            text = getString(R.string.graph_hint)
            textSize = 14f
            setTextColor(palette.onBackgroundVariant)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val reset = Chip(this, palette, checkable = false).apply {
            update(getString(R.string.graph_reset_view), checked = false)
            contentDescription = getString(R.string.graph_reset_view_description)
            setOnClickListener { graphView.resetView() }
        }
        graphActions.addView(graphHint, LinearLayout.LayoutParams(0, dp(UiMetrics.CONTROL), 1f))
        graphActions.addView(reset, LinearLayout.LayoutParams(WRAP_CONTENT, dp(UiMetrics.CONTROL)))
        box.addView(graphActions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(UiMetrics.GAP) })
        box.addView(graphView, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        box.addView(sliders, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
        updateGraphAccessibilityDescription(-10.0, 10.0)
        return box
    }

    private fun updateGraphAccessibilityDescription(low: Double, high: Double) {
        val range = getString(
            R.string.graph_description,
            display.format(ResultFormatter.toInternal(BigDecimal.valueOf(low).round(MathContext(3)))),
            display.format(ResultFormatter.toInternal(BigDecimal.valueOf(high).round(MathContext(3)))),
        )
        graphView.contentDescription = "$range. ${getString(R.string.graph_interaction_description)}"
    }

    private fun sectionLabel(id: Int) = TextView(this).apply {
        setText(id); textSize = UiMetrics.LABEL_SP
        setTextColor(palette.onBackgroundVariant)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        markAsHeading()
    }

    private fun buildAnalysis(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(sectionLabel(R.string.analysis_point_group))
        val pointRow = parameterRow(listOf(FunctionCell.POINT to getString(R.string.analysis_point)))
        limitChip = Chip(this, palette, checkable = false).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener { anchor ->
                PopupMenu(this@FunctionActivity, anchor).apply {
                    LimitSide.entries.forEachIndexed { index, side ->
                        val title = when (side) {
                            LimitSide.BOTH -> R.string.limit_both_choice
                            LimitSide.LEFT -> R.string.limit_left_choice
                            LimitSide.RIGHT -> R.string.limit_right_choice
                            LimitSide.PLUS_INFINITY -> R.string.limit_positive_choice
                            LimitSide.MINUS_INFINITY -> R.string.limit_negative_choice
                        }
                        menu.add(1, index, index, getString(title, limitArrow(side)))
                    }
                    menu.setGroupCheckable(1, true, true)
                    menu.findItem(sheet.limitSide.ordinal)?.isChecked = true
                    setOnMenuItemClickListener { item ->
                        val selected = LimitSide.entries[item.itemId]
                        if (selected != sheet.limitSide) { sheet.limitSide = selected; invalidateAnalysis(); render() }
                        true
                    }
                    show()
                }
            }
        }
        // Riga distinta: anche con font grandi la scelta del limite non comprime x₀.
        box.addView(pointRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) })
        val limitRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        limitRow.addView(label(getString(R.string.limit_label)), LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        limitRow.addView(limitChip, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(UiMetrics.GAP) })
        box.addView(limitRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) })
        box.addView(sectionLabel(R.string.analysis_interval_group), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.SECTION) })
        box.addView(parameterRow(listOf(FunctionCell.FROM to getString(R.string.analysis_from), FunctionCell.TO to getString(R.string.analysis_to))),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) })
        analysisView = TextView(this).apply {
            textSize = UiMetrics.FIELD_SP
            gravity = Gravity.END
            setLineSpacing(dp(4).toFloat(), 1f)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            // Tocco: salva un risultato in una variabile; pressione prolungata: copia.
            setOnClickListener { showSaveToVariable(storable, settings, this@FunctionActivity.display) }
            setOnLongClickListener {
                copyResults()
                true
            }
        }
        box.addView(analysisView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.SECTION) })
        return box
    }

    private fun buildStudy(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(sectionLabel(R.string.study_interval_group), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(UiMetrics.GAP) })
        box.addView(
            parameterRow(
                listOf(
                    FunctionCell.STUDY_FROM to getString(R.string.analysis_from),
                    FunctionCell.STUDY_TO to getString(R.string.analysis_to),
                ),
            ),
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
        studyView = TextView(this).apply {
            textSize = if (landscape) 15f else 16f
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setOnLongClickListener {
                copyResults()
                true
            }
        }
        studyView.background = roundedDrawable(palette.panel, dp(24).toFloat())
        box.addView(studyView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.SECTION) })
        return box
    }

    // ---------------------------------------------------------------- salvataggio

    private fun restoreSheet(): FunctionSheet = runCatching {
        val saved = JSONObject(prefs.getString(PREF_SHEET, null) ?: return FunctionSheet())
        val cells = saved.optJSONObject("cells") ?: JSONObject()
        FunctionSheet(
            cells = FunctionCell.entries.filter { cells.has(it.name) }.associateWith { cells.getString(it.name) },
            tab = FunctionTab.entries.firstOrNull { it.name == saved.optString("tab") } ?: FunctionTab.TABLE,
            angleUnit = AngleUnit.entries.firstOrNull { it.name == saved.optString("angle") } ?: AngleUnit.RADIANS,
            limitSide = LimitSide.entries.firstOrNull { it.name == saved.optString("limit") } ?: LimitSide.BOTH,
        )
    }.getOrElse { FunctionSheet() }

    private fun saveSheet() {
        val cells = JSONObject()
        sheet.cells().forEach { (cell, text) -> cells.put(cell.name, text) }
        val saved = JSONObject()
            .put("cells", cells)
            .put("tab", sheet.tab.name)
            .put("angle", sheet.angleUnit.name)
            .put("limit", sheet.limitSide.name)
        prefs.edit().putString(PREF_SHEET, saved.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "functions"
        const val PREF_SHEET = "sheet"
        const val KEY_SELECTED = "selected"
        const val PREF_FRACTION = "fractions"

    }
}
