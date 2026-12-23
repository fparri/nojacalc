package io.github.fparri.nojacalc

import android.animation.LayoutTransition
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.fparri.nojacalc.engine.AngleUnit
import io.github.fparri.nojacalc.engine.CalcKey
import io.github.fparri.nojacalc.engine.CalculatorSession
import io.github.fparri.nojacalc.engine.CalculatorState
import io.github.fparri.nojacalc.engine.ClipboardNumbers
import io.github.fparri.nojacalc.engine.DisplayFormatter
import io.github.fparri.nojacalc.engine.ExpressionText
import io.github.fparri.nojacalc.engine.EvalResult
import io.github.fparri.nojacalc.engine.FractionText
import io.github.fparri.nojacalc.engine.IntegerDivision
import io.github.fparri.nojacalc.engine.NumberFormat
import io.github.fparri.nojacalc.engine.PrimeFactors
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.engine.SolutionFormatter
import io.github.fparri.nojacalc.engine.SpokenMath
import io.github.fparri.nojacalc.engine.VARIABLES
import io.github.fparri.nojacalc.ui.CalculatorStore
import io.github.fparri.nojacalc.ui.Chip
import io.github.fparri.nojacalc.ui.ColorTheme
import io.github.fparri.nojacalc.ui.CursorBlinker
import io.github.fparri.nojacalc.ui.FitTextView
import io.github.fparri.nojacalc.ui.HardwareKeys
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.HistoryList
import io.github.fparri.nojacalc.ui.KeyButton
import io.github.fparri.nojacalc.ui.KeyFactory
import io.github.fparri.nojacalc.ui.KeyPad
import io.github.fparri.nojacalc.ui.LauncherIcon
import io.github.fparri.nojacalc.ui.MathEntry
import io.github.fparri.nojacalc.ui.MathText
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.Palette
import io.github.fparri.nojacalc.ui.Settings
import io.github.fparri.nojacalc.ui.WipeView
import io.github.fparri.nojacalc.ui.naturalWidth
import io.github.fparri.nojacalc.ui.settingsStrip
import io.github.fparri.nojacalc.ui.angleChip
import io.github.fparri.nojacalc.ui.applyColorTheme
import io.github.fparri.nojacalc.ui.applyKeepScreenOn
import io.github.fparri.nojacalc.ui.clickLabel
import io.github.fparri.nojacalc.ui.copyText
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.layoutPolicy
import io.github.fparri.nojacalc.ui.errorMessage
import io.github.fparri.nojacalc.ui.fractionChip
import io.github.fparri.nojacalc.ui.localFunctionNames
import io.github.fparri.nojacalc.ui.mathEntries
import io.github.fparri.nojacalc.ui.mathSpans
import io.github.fparri.nojacalc.ui.operatorSpans
import io.github.fparri.nojacalc.ui.padForSystemBars
import io.github.fparri.nojacalc.ui.resultText
import io.github.fparri.nojacalc.ui.rippleDrawable
import io.github.fparri.nojacalc.ui.roundedDrawable
import io.github.fparri.nojacalc.ui.setupEdgeToEdge
import io.github.fparri.nojacalc.ui.showAngle
import io.github.fparri.nojacalc.ui.showFraction
import io.github.fparri.nojacalc.ui.showHelp
import io.github.fparri.nojacalc.ui.showMathMenu
import io.github.fparri.nojacalc.ui.showNumberFormatDialog
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Schermata principale, costruita solo con le View del sistema Android (nessuna libreria).
 * In verticale: display, pannello scientifico a scomparsa e tastierino.
 * In orizzontale (e su tablet ruotati): pannello scientifico e tastierino affiancati.
 */
class MainActivity : Activity() {

    private lateinit var settings: Settings
    private lateinit var store: CalculatorStore
    private lateinit var session: CalculatorSession
    private val previewExecutor = Executors.newSingleThreadExecutor()
    private var previewTask: Future<*>? = null
    private var completionTask: Future<*>? = null
    private var pendingCompletion: CalculatorSession.CompletionRequest? = null
    private var previewScheduled = -1L
    private var previewActive = false
    private lateinit var palette: Palette
    private lateinit var keys: KeyFactory
    private lateinit var pad: KeyPad
    private lateinit var formatter: DisplayFormatter
    private lateinit var plainFormatter: DisplayFormatter
    private var numberFormat: NumberFormat = NumberFormat.Normal
    private var asFraction = false
    private var decimalSeparator = '.'
    private var scientificExpanded = false
    private var landscape = false
    private lateinit var windowLayout: io.github.fparri.nojacalc.engine.LayoutPolicy

    private lateinit var previousView: TextView
    private lateinit var mainView: FitTextView
    private lateinit var secondaryView: FitTextView

    /** Frecce ◀ ▶ accanto all'anteprima: compaiono quando l'espressione contiene una frazione. */
    private lateinit var cursorKeys: View

    /** Tasto ▫/▫ nel tastierino (false: ÷ scrive le frazioni, come Casio). */
    private var fractionKey = true
    private lateinit var angleChip: Chip
    private lateinit var fractionChip: Chip
    private lateinit var menuButton: View

    /** Fattori primi del risultato, quando li si è chiesti dal menu MATH. */
    private var primeFactors: List<Pair<Long, Int>>? = null
    private var primeFactorsUnavailable = false
    private lateinit var toolsButton: View

    /** Cronologia sempre visibile a fianco della calcolatrice, sugli schermi larghi (tablet, pieghevoli). */
    private lateinit var mainGridView: View
    private var scientificButtons: List<List<KeyButton>> = emptyList()
    private var expandButton: KeyButton? = null
    private var scientificExtraRows: View? = null

    /** Posizioni nel testo del display, per spostare il cursore toccando lo schermo. */
    private var displayPositions: IntArray? = null
    private var cursorGlyphAt = -1

    /** Inizio della parte di espressione mostrata quando non sta tutta sulla riga (0 = dall'inizio). */
    private var windowStart = 0

    /** Differenza tra una posizione nel testo mostrato e la stessa nel testo completo (per i tocchi). */
    private var windowShift = 0
    private var touchX = 0f
    private var touchY = 0f

    /** Testo e posizione del cursore mostrati nel display, per ridisegnarli quando il cursore lampeggia. */
    private var shownExpression: Pair<String, Int>? = null
    private var blinkOn: CharSequence? = null
    private var blinkOff: CharSequence? = null
    private var editorMarks: List<Pair<IntRange, Int>> = emptyList()
    private val blinker = CursorBlinker { visible ->
        shownExpression?.let { (text, cursor) ->
            val cached = if (visible) blinkOn else blinkOff
            val value = cached ?: displayText(text, cursor, operators = true, cursorVisible = visible)
            if (visible) blinkOn = value else blinkOff = value
            mainView.text = value
        }
    }

    /** Riquadro del display (LCD in Classica) e la cancellazione animata di AC. */
    private lateinit var displayFrame: FrameLayout
    private lateinit var displayContent: View
    private lateinit var wipeView: WipeView

    private lateinit var history: HistoryList
    private var inlineHistory: View? = null
    private var historyButton: KeyButton? = null
    private var historyOpen = false
    private var historyBack: android.window.OnBackInvokedCallback? = null

    /** Chip con i numeri copiati da un'altra app (vedi [offerCopied]). */
    private lateinit var copiedRow: HorizontalScrollView
    private lateinit var copiedChips: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        applyColorTheme()
        super.onCreate(savedInstanceState)
        setupEdgeToEdge()

        settings = Settings(this)
        palette = Palette(this)
        keys = KeyFactory(this)
        pad = KeyPad(this, palette, ::onAction)
        val symbols = DecimalFormatSymbols.getInstance(resources.configuration.locales[0])
        decimalSeparator = symbols.decimalSeparator
        formatter = DisplayFormatter(symbols.decimalSeparator, symbols.groupingSeparator, localFunctionNames())
        plainFormatter = DisplayFormatter(symbols.decimalSeparator, null, localFunctionNames(), scientificPowers = false)
        numberFormat = settings.numberFormat
        store = CalculatorStore(this, settings)
        asFraction = store.asFraction

        session = store.restore()
        session.deferredPreview = true
        fractionKey = !settings.divisionMakesFraction
        session.divisionMakesFraction = !fractionKey
        history = HistoryList(
            this, palette, session, { formatter }, { numberFormat }, ::spoken,
            onChanged = {
                saveHistory()
                render()
            },
            onUsed = { store.saveAngle(session.angleUnit); closeInlineHistory(); render() },
        )
        scientificExpanded = savedInstanceState?.getBoolean(KEY_SCIENTIFIC_EXPANDED) ?: false
        windowLayout = layoutPolicy()
        landscape = windowLayout.sideBySide

        val root = buildContent()
        setContentView(root)
        applyKeepScreenOn()
        render()
        if (savedInstanceState == null) openShortcut(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openShortcut(intent)
    }

    /** Le scorciatoie dell'icona aprono questa schermata, che passa a quella richiesta. */
    private fun openShortcut(intent: Intent?) {
        val target = when (intent?.action) {
            ACTION_EQUATIONS -> EquationActivity::class.java
            ACTION_GEOMETRY -> GeometryActivity::class.java
            ACTION_FUNCTIONS -> FunctionActivity::class.java
            ACTION_UNITS -> UnitActivity::class.java
            else -> return
        }
        startActivity(Intent(this, target))
    }

    override fun onResume() {
        super.onResume()
        previewActive = true
        previewScheduled = -1L
        // Le altre schermate possono aver salvato valori nelle variabili o cambiato il formato.
        session.setVariables(settings.variables, settings.variableExact)
        numberFormat = settings.numberFormat
        render()
    }

    override fun onPause() {
        closeInlineHistory()
        previewActive = false
        cancelCompletion()
        previewTask?.cancel(true)
        super.onPause()
        hideCopied()
        blinker.stop()
        saveState()
    }

    override fun onDestroy() {
        previewActive = false
        cancelCompletion()
        previewTask?.cancel(true)
        previewExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun schedulePreview() {
        if (!previewActive || pendingCompletion != null || previewScheduled == session.previewRevision) return
        val request = session.previewRequest()
        previewScheduled = request.revision
        previewTask?.cancel(true)
        if (request.state.justEvaluated || request.state.expression.isEmpty()) return
        previewTask = previewExecutor.submit {
            val result = request.compute()
            runOnUiThread {
                if (previewActive && pendingCompletion == null && session.acceptPreview(request, result)) render()
            }
        }
    }

    private fun cancelCompletion() {
        if (pendingCompletion == null) return
        pendingCompletion = null
        completionTask?.cancel(true)
        completionTask = null
        previewScheduled = -1L
    }

    private fun completeInBackground(after: (() -> Unit)? = null) {
        if (session.calc.justEvaluated || session.calc.expression.isEmpty()) {
            after?.invoke()
            render()
            return
        }
        cancelCompletion()
        previewTask?.cancel(true)
        val request = session.completionRequest()
        pendingCompletion = request
        hideCopied()
        render()
        completionTask = previewExecutor.submit {
            val result = request.compute()
            runOnUiThread {
                if (!previewActive || pendingCompletion !== request) return@runOnUiThread
                pendingCompletion = null
                completionTask = null
                previewScheduled = -1L
                val changed = session.acceptCompletion(request,result)
                if (changed != null) {
                    if (changed) saveHistory()
                    if (session.calc.justEvaluated) after?.invoke()
                    render()
                    announceChange(PadAction.Input(CalcKey.Equals),request.state)
                } else render()
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SCIENTIFIC_EXPANDED, scientificExpanded)
    }

    // ---------------------------------------------------------------- azioni

    private fun onAction(action: PadAction) {
        if (pendingCompletion != null) {
            cancelCompletion()
            if (action == PadAction.Input(CalcKey.Equals)) { render(); return }
        }
        if (action != PadAction.ShowHistory) closeInlineHistory()
        // La scomposizione in fattori primi resta finché non si tocca il calcolo.
        if (action is PadAction.Input || action is PadAction.MoveCursor || action == PadAction.EditLast) clearPrimeFactors()
        if (action == PadAction.Input(CalcKey.Clear) && (session.calc.expression.isNotEmpty() || session.calc.error != null)) {
            wipeView.wipe(displayContent)
        }
        val before = session.calc
        when (action) {
            PadAction.EditLast -> session.editLast()
            is PadAction.Input -> {
                if (action.key == CalcKey.Equals) { completeInBackground(); return }
                if (session.onKey(action.key)) saveHistory()
            }
            PadAction.ToggleInverse -> session.inverse = !session.inverse
            PadAction.ToggleAngle -> {
                session.toggleAngleUnit()
                store.saveAngle(session.angleUnit)
            }
            PadAction.ToggleScientific -> scientificExpanded = !scientificExpanded
            PadAction.ShowHistory -> toggleHistory()
            PadAction.ShowHelp -> showHelp(palette, HelpSection.CALCULATOR)
            PadAction.ShowMenu -> showMenu()
            PadAction.ShowTools -> showTools()
            PadAction.ShowVariables -> showVariables()
            PadAction.ShowMath -> showMathMenu(mathMenu(), palette) { onAction(it) }
            PadAction.PrimeFactors -> showPrimeFactors()
            is PadAction.MoveCursor -> session.moveCursor(action.delta)
            PadAction.ToggleFraction -> {
                asFraction = !asFraction
                store.asFraction = asFraction
            }
            // Azioni delle altre schermate.
            PadAction.Back, is PadAction.Sheet, is PadAction.SetEquationMode,
            is PadAction.SetFunctionTab, is PadAction.SetStatisticsTab -> Unit
        }
        if (action == PadAction.Input(CalcKey.Equals) || action == PadAction.Input(CalcKey.Clear)) hideCopied()
        render()
        announceChange(action, before)
    }

    // ---------------------------------------------------------------- TalkBack

    private fun contextualErrorMessage(state: CalculatorState): Int {
        val error = state.error ?: return R.string.error_undefined
        if (error != io.github.fparri.nojacalc.engine.CalcError.UNDEFINED) return errorMessage(error)
        val range=state.errorRange ?: return errorMessage(error)
        if(range.first<0 || range.last>=state.expression.length) return errorMessage(error)
        val text=state.expression.substring(range)
        return when {
            text.startsWith("√") -> R.string.error_sqrt_domain
            text.startsWith("log(") -> R.string.error_log_domain
            text.startsWith("ln(") -> R.string.error_ln_domain
            text.startsWith("asin(") || text.startsWith("acos(") -> R.string.error_inverse_domain
            else -> errorMessage(error)
        }
    }

    private fun talkBackOn() = getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true

    @Suppress("DEPRECATION")
    private fun announce(text: CharSequence) = mainView.announceForAccessibility(text)

    /**
     * Oltre all'anteprima (che TalkBack legge da sola) si annuncia cosa è cambiato: il carattere tolto da ⌫,
     * la cancellazione di tutto, il risultato dopo =, gradi o radianti.
     */
    private fun announceChange(action: PadAction, before: CalculatorState) {
        if (!talkBackOn()) return
        val after = session.calc
        when (action) {
            PadAction.Input(CalcKey.Backspace) -> removedText(before.expression, after.expression)?.let {
                announce(getString(R.string.announce_deleted, spoken(formatter.format(it))))
            }
            PadAction.Input(CalcKey.Clear) -> if (before.expression.isNotEmpty() || before.error != null) {
                announce(getString(R.string.announce_cleared))
            }
            PadAction.Input(CalcKey.Equals) -> if (after.error != null) {
                val location = after.errorRange?.let { range ->
                    after.expression.takeIf { range.first >= 0 && range.last < it.length }?.substring(range)
                }
                val error = getString(contextualErrorMessage(after))
                announce(if (location == null) error else getString(R.string.error_at_expression, error, spoken(formatter.format(after.ans?.let { ExpressionText.expandHistoryAns(location, after, it) } ?: location))))
            } else if (after.justEvaluated && !before.justEvaluated) {
                val approx = after.ans?.let { !SolutionFormatter(formatter, numberFormat).calculator(EvalResult.Success(it, after.ansExact, after.ansRootOf, after.ansPiMultiple), asFraction).second } == true
                val result = mainView.contentDescription ?: mainView.text
                announce(getString(R.string.announce_result, if (approx && after.remainder == null && session.lastExpression != null) spoken("≈") + " " + result else result))
            }
            PadAction.ToggleAngle -> announce(
                getString(if (session.angleUnit == AngleUnit.DEGREES) R.string.angle_degrees else R.string.angle_radians),
            )
            else -> Unit
        }
    }

    /** La parte tolta da un'espressione, confrontando l'inizio e la fine uguali. */
    private fun removedText(before: String, after: String): String? {
        if (after.length >= before.length) return null
        var start = 0
        while (start < after.length && before[start] == after[start]) start++
        var end = 0
        while (end < after.length - start && before[before.length - 1 - end] == after[after.length - 1 - end]) end++
        return before.substring(start, before.length - end).takeIf { it.isNotEmpty() }
    }

    // ---------------------------------------------------------------- numeri copiati

    /**
     * Se negli appunti c'è un testo copiato da meno di un minuto in un'altra app, i numeri e i calcoli che
     * contiene compaiono come chip in cima al display; toccandone uno entra nel calcolo. Prima si guarda solo
     * l'ora della copia (Android non mostra avvisi), e il testo si legge solo se è nuovo e recente.
     */
    private fun offerCopied() {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        val description = clipboard.primaryClipDescription ?: return
        val time = description.timestamp
        if (time == settings.lastClipTime) return
        settings.lastClipTime = time
        if (System.currentTimeMillis() - time > COPIED_WINDOW_MS) return
        if (!description.hasMimeType("text/*")) return
        val values = clipboardNumbers(clipboard)
        if (values.isNotEmpty()) showCopied(values)
    }

    /** I numeri e i calcoli del testo negli appunti (leggerlo fa comparire l'avviso di Android 12+). */
    private fun clipboardNumbers(clipboard: ClipboardManager): List<String> {
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this) ?: return emptyList()
        return ClipboardNumbers.extract(text, decimalSeparator)
    }

    /**
     * Incolla, quando si vuole: con un solo numero negli appunti entra subito nel calcolo, con più numeri
     * compaiono i chip da scegliere.
     */
    private fun paste() {
        val clipboard = getSystemService(ClipboardManager::class.java) ?: return
        settings.lastClipTime = clipboard.primaryClipDescription?.timestamp ?: 0L // niente chip doppi al ritorno
        val values = clipboardNumbers(clipboard)
        when (values.size) {
            0 -> Toast.makeText(this, R.string.paste_nothing, Toast.LENGTH_SHORT).show()
            1 -> insertCopied(values.single())
            else -> showCopied(values)
        }
    }

    private fun insertCopied(value: String) {
        clearPrimeFactors()
        session.insertCopied(value)
        hideCopied()
        render()
    }

    private fun showCopied(values: List<String>) {
        while (copiedChips.childCount > 1) copiedChips.removeViewAt(1) // la prima è la scritta "Copiati"
        for (value in values) {
            val shown = formatter.format(value)
            copiedChips.addView(
                Chip(this, palette, checkable = false).apply {
                    update(shown, false)
                    contentDescription = getString(R.string.copied_insert, spoken(shown))
                    setOnClickListener { insertCopied(value) }
                },
                LinearLayout.LayoutParams(WRAP_CONTENT, dp(48)).apply { marginStart = dp(8) },
            )
        }
        copiedRow.visibility = View.VISIBLE
        copiedRow.post { copiedRow.fullScroll(View.FOCUS_RIGHT) }
        if (talkBackOn()) announce(getString(R.string.copied_offered, values.joinToString("; ") { spoken(formatter.format(it)) }))
    }

    private fun hideCopied() {
        copiedRow.visibility = View.GONE
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Gli appunti si possono leggere solo quando la finestra ha il focus.
        if (hasFocus) offerCopied()
    }

    /**
     * Menu MATH: prima i fattori primi del risultato; con il tasto ▫/▫ nel tastierino anche x!
     * (il suo posto è andato a %).
     */
    private fun mathMenu(): List<MathEntry> {
        val factors = MathEntry("2³ × 3² × 5", getString(R.string.math_prime_factors), PadAction.PrimeFactors)
        val remainder = MathEntry("17 ${IntegerDivision.SYMBOL} 5", getString(R.string.math_remainder), CalcKey.Operator(IntegerDivision.OPERATOR))
        val factorial = MathEntry("x!", getString(R.string.key_factorial).replaceFirstChar { it.uppercase() }, CalcKey.Factorial)
        return listOf(factors, remainder) + (if (fractionKey) listOf(factorial) else emptyList()) + mathEntries(formatter)
    }

    /** Fattori primi del risultato mostrato (prima si calcola, se serve), come il tasto FACT delle Casio. */
    private fun showPrimeFactors() {
        if (!session.calc.justEvaluated && session.calc.expression.isNotEmpty()) {
            completeInBackground { showPrimeFactors() }
            return
        }
        val calc = session.calc
        val ans = calc.ans
        clearPrimeFactors()
        if (calc.error != null) return
        primeFactors = ans?.takeIf { calc.justEvaluated }?.let(PrimeFactors::of)
        primeFactorsUnavailable = primeFactors == null
    }

    private fun clearPrimeFactors() {
        primeFactors = null
        primeFactorsUnavailable = false
    }

    /** Tastiere fisiche: tablet, Chromebook, tastiere Bluetooth. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed || event.isMetaPressed) {
            when (keyCode) {
                KeyEvent.KEYCODE_C -> copyResult()
                KeyEvent.KEYCODE_V -> paste()
                else -> return super.onKeyDown(keyCode, event)
            }
            return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                session.moveCursor(if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) -1 else 1)
                render()
                return true
            }
            KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END -> {
                session.moveCursorTo(if (keyCode == KeyEvent.KEYCODE_MOVE_HOME) 0 else Int.MAX_VALUE)
                render()
                return true
            }
        }
        val key = hardwareKey(keyCode, event) ?: return super.onKeyDown(keyCode, event)
        onAction(PadAction.Input(key))
        return true
    }

    private fun hardwareKey(keyCode: Int, event: KeyEvent): CalcKey? = when (keyCode) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> CalcKey.Equals
        KeyEvent.KEYCODE_DEL -> CalcKey.Backspace
        KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_ESCAPE -> CalcKey.Clear
        else -> {
            val c = event.unicodeChar.toChar()
            HardwareKeys.basic(c) ?: scientificKey(c)
        }
    }

    private fun scientificKey(c: Char): CalcKey? = when (c) {
        // Lettere maiuscole: variabili (E = ×10ⁿ). Minuscole: funzioni scientifiche (rispettano il tasto INV).
        in VARIABLES -> CalcKey.Variable(c)
        'E' -> CalcKey.Exponent
        's' -> CalcKey.Function(if (session.inverse) "asin" else "sin")
        'c' -> CalcKey.Function(if (session.inverse) "acos" else "cos")
        't' -> CalcKey.Function(if (session.inverse) "atan" else "tan")
        'l' -> if (session.inverse) CalcKey.ExpE else CalcKey.Function("ln")
        'g' -> if (session.inverse) CalcKey.Exp10 else CalcKey.Function("log")
        'e' -> CalcKey.Constant('e')
        ';' -> CalcKey.Separator
        else -> null
    }

    private fun copyResult() {
        val calc = session.calc
        val ans = calc.ans
        val preview = session.preview
        val remainder = calc.remainder
        if (calc.justEvaluated && ans != null && remainder != null) {
            copyText(getString(R.string.app_name), getString(R.string.quotient_remainder, ans.toPlainString(), remainder.toString()))
            return
        }
        val value = when {
            calc.justEvaluated && ans != null -> ResultFormatter.toInternal(ans)
            preview != null -> ResultFormatter.toInternal(preview)
            else -> calc.expression.ifEmpty { "0" }
        }
        copyText(getString(R.string.app_name), plainFormatter.format(ans?.let { ExpressionText.expandHistoryAns(value, calc, it) } ?: value))
    }

    /** Tocco sul display: sposta il cursore nel punto toccato. */
    private fun placeCursorAtTouch() {
        clearPrimeFactors()
        val calc = session.calc
        if (calc.expression.isEmpty()) return
        val positions = displayPositions
        if (calc.justEvaluated || positions == null) {
            // Il risultato diventa testo modificabile, con il cursore in fondo.
            session.moveCursorTo(Int.MAX_VALUE)
            render()
            return
        }
        var offset = mainView.getOffsetForPosition(touchX, touchY)
        if (cursorGlyphAt in 0 until offset) offset-- // il cursore disegnato occupa un carattere
        // Con l'espressione accorciata la posizione si riporta al testo completo; toccare "…" porta oltre il bordo.
        val target = offset + windowShift
        val index = positions.indices.minByOrNull { kotlin.math.abs(positions[it] - target) } ?: return
        session.moveCursorTo(index)
        render()
    }

    // ---------------------------------------------------------------- disegno

    private fun render() {
        if (pendingCompletion?.revision?.let { it != session.previewRevision } == true) cancelCompletion()
        schedulePreview()
        val calc = session.calc
        val solutions = SolutionFormatter(formatter, numberFormat)
        val ans = calc.ans
        val showsResult = calc.justEvaluated && calc.expression == "@" && ans != null
        blinkOn = null; blinkOff = null; editorMarks = emptyList()
        displayPositions = null
        cursorGlyphAt = -1
        windowShift = 0
        val factors = primeFactors.takeIf { showsResult }
        val formatted = if (showsResult && calc.remainder == null && factors == null)
            solutions.calculator(EvalResult.Success(ans, calc.ansExact, calc.ansRootOf, calc.ansPiMultiple), asFraction) else null
        val main: CharSequence = when {
            factors != null -> {
                windowStart = 0
                displayText(PrimeFactors.text(factors) { formatter.format(it) }, cursorAt = null)
            }
            showsResult && calc.remainder != null -> {
                windowStart = 0
                val quotient = formatter.format(ResultFormatter.toInternal(ans))
                displayText(getString(R.string.quotient_remainder, quotient, formatter.format(calc.remainder.toString())), cursorAt = null)
            }
            showsResult -> {
                val value = formatted?.let { (text, exact) -> if (!exact && session.lastExpression == null) "≈ $text" else text } ?: ResultFormatter.toInternal(ans)
                windowStart = 0
                val shown = displayText(value, cursorAt = null)
                resultText(shown, asFraction)
            }
            calc.expression.isEmpty() -> {
                windowStart = 0
                "0"
            }
            else -> {
                val layout = formatter.layout(calc.expression, ans, calc.ansExact, calc.ansRootOf, calc.ansPiMultiple)
                displayPositions = layout.positions
                // Cursore visibile solo quando non è in fondo.
                val cursor = calc.cursor?.let {
                    val offsets = ExpressionText.expandedOffsets(calc.expression, ans, calc.ansExact, calc.ansRootOf, calc.ansPiMultiple)
                    layout.positions[offsets[it.coerceIn(0, offsets.lastIndex)]]
                }
                shownExpression = cursor?.let { layout.text to it }
                run {
                    val positions = layout.positions
                    val offsets = ExpressionText.expandedOffsets(calc.expression, ans, calc.ansExact, calc.ansRootOf, calc.ansPiMultiple)
                    fun mark(range: IntRange, color: Int) {
                        if (range.first >= 0 && range.last < offsets.lastIndex) {
                            val start = positions[offsets[range.first]]; val end = positions[offsets[range.last + 1]]
                            if (end > start) editorMarks = editorMarks + ((start until end) to color)
                        }
                    }
                    val pair = io.github.fparri.nojacalc.engine.EditorHints.parentheses(calc.expression, calc.cursor ?: calc.expression.length)
                    pair?.let { (a, b) ->
                        // Il token funzione mappa tutto il nome e la parentesi: evidenzia solo '('.
                        for (i in listOf(a, b)) {
                            val end = positions[offsets[i+1]]
                            if (end > 0 && layout.text[end-1] in "()") editorMarks = editorMarks + ((end-1..end-1) to palette.accent)
                        }
                    }
                    if (calc.error != null) calc.errorRange?.let { mark(it, palette.displayError) }
                }
                displayText(layout.text, cursor, operators = true, cursorVisible = true)
            }
        }
        if (calc.justEvaluated || calc.expression.isEmpty() || calc.cursor == null) shownExpression = null
        mainView.text = main
        blinkOn = main
        blinker.restart(shownExpression != null && !historyOpen)
        mainView.contentDescription = spoken(main.toString().replace(CURSOR, ""))

        val last = session.lastExpression
        // Anche la riga del calcolo precedente mostra le frazioni su due livelli.
        val relation = if (formatted?.second == false) "≈" else "="
        val previous = last?.let { formatter.layout(it).text + " " + relation }
        previousView.text = previous?.let { operatorSpans(mathSpans(it), palette.symbol) } ?: ""
        previousView.contentDescription = previous?.let(::spoken)
        previousView.visibility = if (previous == null) View.GONE else View.VISIBLE

        val error = calc.error?.let { getString(contextualErrorMessage(calc)) }
        val preview = session.previewResult
            ?.let { solutions.calculator(it, asFraction) }
            ?.takeIf { it.first != main.toString() }
            ?.let { (value, isExact) -> if (isExact) value else "≈ $value" }
        // Sotto i fattori: il numero scomposto, oppure "numero primo"; se non si può scomporre, perché.
        val factorsNote = when {
            factors != null && factors.size == 1 && factors[0].second == 1 -> getString(R.string.prime_number)
            factors != null && ans != null -> solutions.value(ans, asFraction = false)
            primeFactorsUnavailable -> getString(R.string.prime_factors_unavailable)
            else -> null
        }
        val busy = pendingCompletion != null
        secondaryView.text = if (busy) getString(R.string.calculation_cancel) else error ?: factorsNote ?: preview?.let { resultText(it, asFraction) } ?: ""
        secondaryView.setOnClickListener(if (busy) View.OnClickListener { cancelCompletion(); render() } else null)
        secondaryView.isClickable = busy
        secondaryView.isFocusable = busy
        secondaryView.setTextColor(if (error != null || primeFactorsUnavailable) palette.displayError else palette.onDisplayVariant)
        secondaryView.contentDescription = spoken(secondaryView.text)
        cursorKeys.visibility =
            if (!calc.justEvaluated && ExpressionText.hasFraction(calc.expression)) View.VISIBLE else View.GONE

        angleChip.showAngle(session.angleUnit)
        fractionChip.showFraction(asFraction)
        if (windowLayout.historyPane || historyOpen) history.renderPane()

        val specs = if (landscape) {
            keys.scientificLandscape(session.inverse, fractionKey)
        } else {
            keys.scientificPortrait(session.inverse, fractionKey)
        }
        scientificButtons.zip(specs).forEach { (buttons, row) ->
            buttons.zip(row).forEach { (button, key) -> if (button.key != key) button.bind(key, palette) }
        }

        if (!landscape) {
            val expandKey = keys.expandKey(scientificExpanded)
            expandButton?.let { if (it.key != expandKey) it.bind(expandKey, palette) }
            scientificExtraRows?.visibility = if (scientificExpanded) View.VISIBLE else View.GONE
            val params = mainGridView.layoutParams as LinearLayout.LayoutParams
            val weight = if (scientificExpanded) 1.6f else 2f
            if (params.weight != weight) {
                params.weight = weight
                mainGridView.layoutParams = params
            }
        }
    }

    /**
     * Testo del display principale, sempre su una riga: le cifre si rimpiccioliscono fino al minimo leggibile,
     * poi si mostra la parte attorno al cursore (o la fine), con "…" dove l'espressione è tagliata.
     */
    private fun displayText(text: String, cursorAt: Int?, operators: Boolean = false, cursorVisible: Boolean = blinker.visible): CharSequence {
        val focus = editorMarks.firstOrNull { it.second == palette.displayError }?.first?.first ?: cursorAt ?: text.length
        val window = mainView.fittingWindow(text, focus, windowStart, extra = if (cursorAt != null) CURSOR else "")
        // Il taglio non spezza mai una frazione su due livelli.
        val start = FractionText.outside(text, window?.start ?: 0, forward = false)
        val end = FractionText.outside(text, window?.end ?: text.length, forward = true)
        windowStart = start
        val prefix = if (start > 0) FitTextView.ELLIPSIS else ""
        val suffix = if (end < text.length) FitTextView.ELLIPSIS else ""
        windowShift = start - prefix.length
        val visible = prefix + text.substring(start, end) + suffix
        val builder = SpannableStringBuilder(visible)
        val at = cursorAt?.let { (it - start + prefix.length).coerceIn(prefix.length, prefix.length + end - start) }
        if (at != null) {
            cursorGlyphAt = at
            builder.insert(at, CURSOR)
            builder.setSpan(ForegroundColorSpan(if (cursorVisible) cursorColor() else Color.TRANSPARENT), at, at+1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (operators) {
            // Prima di mathSpans: le frazioni copiano gli span nei loro componenti.
            operatorSpans(builder, palette.symbol)
            for ((range, color) in editorMarks) {
                for (i in range) {
                    if (i !in start until end) continue
                    val index = i - start + prefix.length
                    val offset = if (at != null && index >= at) 1 else 0
                    val j = index + offset
                    builder.getSpans(j, j+1, ForegroundColorSpan::class.java).filter {
                        builder.getSpanStart(it) == j && builder.getSpanEnd(it) == j+1
                    }.forEach { builder.removeSpan(it) }
                    builder.setSpan(ForegroundColorSpan(color), j, j+1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    if (color == palette.displayError) builder.setSpan(android.text.style.UnderlineSpan(), j, j+1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    else builder.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), j, j+1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return mathSpans(builder)
    }

    /** Sul display LCD il cursore ha il colore degli operatori; altrove quello d'accento. */
    private fun cursorColor() = if (palette.displayOutline != null) palette.symbol else palette.accent

    private fun buildContent(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(palette.background) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val layout = windowLayout
        if (layout.historyPane) {
            // Schermi larghi (tablet, pieghevoli aperti): calcolatrice a sinistra, cronologia a destra.
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(column, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            row.addView(history.buildPane(), LinearLayout.LayoutParams(dp(io.github.fparri.nojacalc.engine.LayoutPolicy.HISTORY_WIDTH), MATCH_PARENT).apply { marginStart = dp(io.github.fparri.nojacalc.engine.LayoutPolicy.HISTORY_GAP) })
            root.addView(row, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        } else {
            // Su tablet in verticale il contenuto resta centrato con una larghezza comoda.
            val width = layout.contentWidth?.let { dp(it) } ?: MATCH_PARENT
            root.addView(column, FrameLayout.LayoutParams(width, MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
        }

        column.addView(buildTopBar(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(buildDisplay(), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        column.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(8)))

        if (landscape) {
            val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val panel = FrameLayout(this).apply {
                background = roundedDrawable(palette.panel, dp(28).toFloat())
                setPadding(dp(6), dp(6), dp(6), dp(6))
            }
            val (scientificGrid, buttons) = pad.grid(
                keys.scientificLandscape(session.inverse, fractionKey), dp(4), 18f,
            )
            scientificButtons = buttons
            panel.addView(scientificGrid, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            bottom.addView(panel, LinearLayout.LayoutParams(0, MATCH_PARENT, 4f))
            bottom.addView(View(this), LinearLayout.LayoutParams(dp(12), MATCH_PARENT))
            val (mainGrid, _) = pad.grid(keys.main(decimalSeparator, fractionKey, !fractionKey), dp(6), 22f)
            mainGridView = mainGrid
            bottom.addView(mainGrid, LinearLayout.LayoutParams(0, MATCH_PARENT, 4f))
            column.addView(bottom, LinearLayout.LayoutParams(MATCH_PARENT, 0, 2.2f))
        } else {
            column.addView(buildScientificPanel(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            column.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(12)))
            val (mainGrid, _) = pad.grid(keys.main(decimalSeparator, fractionKey, !fractionKey), dp(KEY_SPACING), 30f)
            mainGridView = mainGrid
            column.addView(mainGrid, LinearLayout.LayoutParams(MATCH_PARENT, 0, 2f))
        }

        // Edge-to-edge: il contenuto evita barre di sistema e notch.
        root.padForSystemBars(dp(16), dp(8))
        return root
    }

    /** Barra in alto: DEG/RAD e Frazioni come chip a sinistra, cronologia e menu a destra. */
    private fun buildTopBar(): View {
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        angleChip = angleChip(this, palette) { onAction(PadAction.ToggleAngle) }
        angleChip.showAngle(session.angleUnit)
        chips.addView(angleChip, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        fractionChip = fractionChip(this, palette) { onAction(PadAction.ToggleFraction) }
        // Misura il caso più largo (con spunta), anche se l'impostazione è spenta.
        fractionChip.showFraction(true)
        chips.addView(fractionChip, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(8) })
        val chipWidth = chips.naturalWidth()
        fractionChip.showFraction(asFraction)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun addAction(view: View) = actions.addView(view, LinearLayout.LayoutParams(dp(48), dp(48)))
        addAction(pad.button(keys.helpKey(), 16f))
        if (!windowLayout.historyPane) {
            historyButton = pad.button(keys.historyKey(), 16f).also { addAction(it) }
        }
        toolsButton = pad.button(keys.toolsKey(), 16f)
        addAction(toolsButton)
        menuButton = pad.button(keys.menuKey(), 16f)
        addAction(menuButton)
        val available = dp(minOf(windowLayout.calculatorWidth, windowLayout.contentWidth ?: Int.MAX_VALUE))
        val split = !io.github.fparri.nojacalc.engine.LayoutPolicy.toolbarFits(available, chipWidth, actions.childCount * dp(48), dp(8))
        val strip = settingsStrip(chips)
        if (!split) {
            bar.addView(strip, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            bar.addView(actions, LinearLayout.LayoutParams(WRAP_CONTENT, dp(48)).apply { marginStart = dp(8) })
            return bar.apply { minimumHeight = dp(56) }
        }
        // Su telefoni stretti: comandi e impostazioni in due righe, senza ritagliare Frazioni.
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(actions, LinearLayout.LayoutParams(WRAP_CONTENT, dp(48)).apply { gravity = Gravity.END })
            addView(strip, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(4) })
            setPadding(0, 0, 0, dp(8))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildDisplay(): View {
        val lcd = palette.displayOutline
        val display = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM or Gravity.END
            if (lcd != null) setPadding(dp(14), dp(8), dp(14), dp(6)) else setPadding(dp(8), 0, dp(8), 0)
            setOnLongClickListener { showClipboardMenu(it); true }
        }
        // Tocco sulla riga grigia: il calcolo precedente torna modificabile.
        previousView = TextView(this).apply {
            textSize = 22f
            setTextColor(palette.onDisplayVariant)
            gravity = Gravity.END
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            background = rippleDrawable(palette.onDisplay, dp(12).toFloat())
            setOnClickListener { onAction(PadAction.EditLast) }
            clickLabel(getString(R.string.edit_calculation))
        }
        mainView = FitTextView(this).apply {
            setTextColor(palette.onDisplay)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.END or Gravity.BOTTOM
            includeFontPadding = false
            // Altezza fissata dal layout: una frazione su due livelli rimpicciolisce il testo se non ci sta.
            fitsHeight = true
            // Riserva: se il testo superasse comunque la riga, si taglia all'inizio e la fine resta visibile.
            ellipsize = TextUtils.TruncateAt.START
            // Una sola riga: le cifre si rimpiccioliscono fino a questo minimo, ancora ben leggibile.
            if (landscape) setSizeRange(48f, 24f) else setSizeRange(72f, 30f)
            // La larghezza è nota solo dopo la prima misura: allora si ricalcola il testo.
            onWidthChanged = { post { render() } }
            // Tocco: sposta il cursore; pressione prolungata: Copia / Incolla.
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    touchX = event.x
                    touchY = event.y
                }
                false
            }
            setOnClickListener { placeCursorAtTouch() }
            setOnLongClickListener { showClipboardMenu(it); true }
        }
        secondaryView = FitTextView(this).apply {
            setSizeRange(26f, 16f)
            gravity = Gravity.END
            ellipsize = TextUtils.TruncateAt.END
            // TalkBack annuncia il risultato quando cambia.
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        // In cima: i numeri appena copiati in un'altra app, da toccare per inserirli.
        copiedChips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(this@MainActivity).apply {
                    setText(R.string.copied_label)
                    textSize = 13f
                    setTextColor(palette.onDisplayVariant)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
            )
        }
        copiedRow = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            visibility = View.GONE
            addView(copiedChips)
        }
        display.addView(copiedRow, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            gravity = Gravity.END
            bottomMargin = dp(4)
        })
        display.addView(previousView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        display.addView(mainView, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        // Riga dell'anteprima: a sinistra le frecce per muoversi dentro le frazioni.
        val previewRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cursorKeys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(pad.button(keys.cursorKey(left = true), 16f), LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(pad.button(keys.cursorKey(left = false), 16f), LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(8) })
            visibility = View.GONE
        }
        previewRow.addView(cursorKeys, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        previewRow.addView(secondaryView, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
        display.addView(previewRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        displayFrame = FrameLayout(this).apply {
            if (lcd != null) {
                // Classica: display LCD con il bordo, come su una calcolatrice vera.
                background = GradientDrawable().apply {
                    setColor(palette.display)
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(2), lcd)
                }
                clipToOutline = true
            }
        }
        displayContent = display
        wipeView = WipeView(this, palette.display, inset = if (lcd != null) dp(2).toFloat() else 0f)
        displayFrame.addView(display, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        displayFrame.addView(wipeView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        return displayFrame
    }

    /**
     * Pannello scientifico verticale: 6 colonne; la prima riga sempre visibile, le altre a scomparsa,
     * e in fondo una maniglia con la freccia per aprirlo e chiuderlo.
     */
    private fun buildScientificPanel(): View {
        val rows = keys.scientificPortrait(session.inverse, fractionKey)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            setPadding(dp(8), dp(8), dp(8), 0)
            layoutTransition = LayoutTransition()
        }
        fun addRow(container: LinearLayout, row: List<io.github.fparri.nojacalc.ui.PadKey>, top: Int): List<KeyButton> {
            val (rowView, buttons) = pad.row(row, dp(4), 17f)
            container.addView(rowView, LinearLayout.LayoutParams(MATCH_PARENT, dp(windowLayout.toolRowHeight)).apply { topMargin = top })
            return buttons
        }
        val firstButtons = addRow(panel, rows.first(), 0)
        val extra = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val extraButtons = rows.drop(1).map { addRow(extra, it, dp(4)) }
        panel.addView(extra, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val expand = pad.button(keys.expandKey(scientificExpanded), 16f)
        expandButton = expand
        panel.addView(expand, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)))
        scientificExtraRows = extra
        scientificButtons = listOf(firstButtons) + extraButtons
        return panel
    }

    /** Riutilizza la cronologia laterale nel display, solo se c'è spazio per un elenco leggibile. */
    private fun toggleHistory() {
        if (historyOpen) { closeInlineHistory(); return }
        if (windowLayout.historyPane || displayFrame.height < dp(220)) { history.showDialog(); return }
        val pane = inlineHistory ?: history.buildPane().also {
            inlineHistory = it
            displayFrame.addView(it, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        historyOpen = true
        blinker.stop()
        displayContent.visibility = View.INVISIBLE
        pane.visibility = View.VISIBLE
        historyButton?.bind(keys.historyKey().copy(description = getString(R.string.close), active = true,
            style = io.github.fparri.nojacalc.ui.KeyStyle.Toggle), palette)
        history.renderPane()
        pane.requestFocus()
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            val callback = android.window.OnBackInvokedCallback { closeInlineHistory(); render() }
            historyBack = callback
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
        }
    }

    private fun closeInlineHistory() {
        if (!historyOpen) return
        historyOpen = false
        inlineHistory?.visibility = View.GONE
        displayContent.visibility = View.VISIBLE
        historyButton?.bind(keys.historyKey(), palette)
        if (android.os.Build.VERSION.SDK_INT >= 33) historyBack?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
        historyBack = null
    }

    // Su API 33+ toggleHistory registra il callback nativo solo mentre il pannello è aperto.
    // Il dispatcher torna alla navigazione di sistema quando closeInlineHistory lo rimuove.
    // Lint non distingue questa migrazione dal fallback necessario su API 26–32.
    @SuppressLint("GestureBackNavigation")
    @Suppress("DEPRECATION")
    @Deprecated("Solo fallback per Android 8–12; da API 33 usare OnBackInvokedCallback")
    override fun onBackPressed() {
        if (android.os.Build.VERSION.SDK_INT < 33 && historyOpen) {
            closeInlineHistory()
            render()
        } else {
            super.onBackPressed()
        }
    }

    // ---------------------------------------------------------------- menu e dialoghi

    /** Pressione lunga sul display: Copia il risultato; Incolla se negli appunti c'è del testo. */
    private fun showClipboardMenu(anchor: View) {
        val clip = getSystemService(ClipboardManager::class.java)?.primaryClipDescription
        PopupMenu(this, anchor, Gravity.END).apply {
            menu.add(0, MENU_COPY, 0, R.string.copy)
            menu.add(0, MENU_PASTE, 1, R.string.paste).isEnabled = clip?.hasMimeType("text/*") == true
            setOnMenuItemClickListener { item ->
                if (item.itemId == MENU_COPY) copyResult() else paste()
                true
            }
            show()
        }
    }

    private fun showTools() {
        PopupMenu(this, toolsButton).apply {
            menu.add(0, MENU_EQUATIONS, 0, R.string.equations)
            menu.add(0, MENU_GEOMETRY, 1, R.string.geometry)
            menu.add(0, MENU_FUNCTIONS, 2, R.string.functions)
            menu.add(0, MENU_UNITS, 3, R.string.units)
            menu.add(0, MENU_STATISTICS, 4, R.string.statistics)
            setOnMenuItemClickListener { item ->
                val screen = when (item.itemId) {
                    MENU_EQUATIONS -> EquationActivity::class.java
                    MENU_GEOMETRY -> GeometryActivity::class.java
                    MENU_FUNCTIONS -> FunctionActivity::class.java
                    MENU_STATISTICS -> StatisticsActivity::class.java
                    else -> UnitActivity::class.java
                }
                startActivity(Intent(this@MainActivity, screen))
                true
            }
            show()
        }
    }

    private fun showMenu() {
        PopupMenu(this, menuButton).apply {
            menu.add(0, MENU_VARIABLES, 3, R.string.variables)
            menu.add(0, MENU_FORMAT, 4, R.string.number_format)
            menu.add(0, MENU_FRACTION_INPUT, 5, R.string.fraction_input)
            menu.add(0, MENU_COLORS, 6, R.string.colors)
            menu.add(0, MENU_SCREEN_ON, 7, R.string.keep_screen_on).apply {
                isCheckable = true
                isChecked = settings.keepScreenOn
            }
            menu.add(0, MENU_ABOUT, 9, R.string.about)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_VARIABLES -> showVariables()
                    MENU_FORMAT -> chooseFormat()
                    MENU_COLORS -> chooseColors()
                    MENU_FRACTION_INPUT -> chooseFractionInput()
                    MENU_SCREEN_ON -> {
                        settings.keepScreenOn = !settings.keepScreenOn
                        applyKeepScreenOn()
                    }
                    MENU_ABOUT -> showAbout()
                }
                true
            }
            show()
        }
    }

    /**
     * Colori dell'app: corallo, azzurro o Classica. L'icona sulla Home segue la scelta; poiché su
     * alcuni launcher l'icona sparisce e va riaggiunta, prima di cambiarla si chiede conferma.
     */
    private fun chooseColors() {
        val choices = ColorTheme.entries
        val labels = choices.map {
            getString(
                when (it) {
                    ColorTheme.CORAL -> R.string.colors_coral
                    ColorTheme.BLUE -> R.string.colors_blue
                    ColorTheme.CLASSIC -> R.string.colors_classic
                },
            )
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.colors)
            .setSingleChoiceItems(labels, choices.indexOf(palette.theme)) { dialog, which ->
                dialog.dismiss()
                val chosen = choices[which]
                if (chosen == palette.theme) return@setSingleChoiceItems
                if (LauncherIcon.changes(this, chosen)) {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.icon_change_title)
                        .setMessage(R.string.icon_change_message)
                        .setPositiveButton(R.string.icon_change_confirm) { _, _ -> applyColors(chosen) }
                        .setNegativeButton(android.R.string.cancel, null)
                        .show()
                } else {
                    applyColors(chosen)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Frazioni su due livelli: con il tasto ▫/▫ (÷ resta la divisione) oppure con ÷, come sulle Casio. */
    private fun chooseFractionInput() {
        val labels = arrayOf(getString(R.string.fraction_input_key), getString(R.string.fraction_input_division))
        AlertDialog.Builder(this)
            .setTitle(R.string.fraction_input)
            .setSingleChoiceItems(labels, if (fractionKey) 0 else 1) { dialog, which ->
                dialog.dismiss()
                val division = which == 1
                if (division == !fractionKey) return@setSingleChoiceItems
                saveState()
                settings.divisionMakesFraction = division
                // I tasti cambiano: si ricostruisce la schermata.
                recreate()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun applyColors(theme: ColorTheme) {
        saveState()
        settings.colorTheme = theme
        LauncherIcon.apply(this, theme)
        recreate()
    }

    /** Testo per TalkBack: le formule lette a parole ("3 quarti", "x al quadrato"). */
    private fun spoken(text: CharSequence): String =
        SpokenMath.describe(text, resources.configuration.locales[0].language)

    private fun chooseFormat() {
        showNumberFormatDialog(numberFormat) { format ->
            numberFormat = format
            settings.numberFormat = format
            render()
        }
    }

    /** Variabili e memoria: tocca una riga per inserire la variabile, STO per salvarci il risultato. */
    private fun showVariables() {
        var dialog: AlertDialog? = null
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, dp(8))
        }
        val canStore = session.canStore
        for (name in VARIABLES) {
            val value = SolutionFormatter(formatter, numberFormat).calculator(EvalResult.Success(session.variables[name] ?: BigDecimal.ZERO, session.variableExact[name]), asFraction).first
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(24), dp(4), dp(16), dp(4))
                background = rippleDrawable(palette.onBackground, 0f)
                isClickable = true
                isFocusable = true
                contentDescription = getString(R.string.insert_variable, name.toString(), value)
                setOnClickListener {
                    dialog?.dismiss()
                    onAction(PadAction.Input(CalcKey.Variable(name)))
                }
            }
            row.addView(
                TextView(this).apply {
                    text = name.toString()
                    textSize = 20f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(palette.accent)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LinearLayout.LayoutParams(dp(36), WRAP_CONTENT),
            )
            row.addView(
                TextView(this).apply {
                    text = value
                    textSize = 18f
                    setTextColor(palette.onBackground)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
            )
            row.addView(
                TextView(this).apply {
                    text = getString(R.string.store_short)
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(palette.accent)
                    gravity = Gravity.CENTER
                    background = rippleDrawable(palette.accent, dp(18).toFloat())
                    contentDescription = getString(R.string.store_description, name.toString())
                    isEnabled = canStore
                    alpha = if (canStore) 1f else 0.38f
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        dialog?.dismiss()
                        completeInBackground {
                            if (session.store(name)) saveHistory()
                            saveVariables()
                        }
                    }
                },
                LinearLayout.LayoutParams(dp(64), dp(48)),
            )
            list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.variables)
            .setView(ScrollView(this).apply { addView(list) })
            .setPositiveButton(R.string.close, null)
            .setNeutralButton(R.string.clear_variables) { _, _ ->
                session.clearVariables()
                saveVariables()
                render()
            }
            .show()
    }

    // ---------------------------------------------------------------- informazioni

    @Suppress("DEPRECATION")
    private fun showAbout() {
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.about_title, getString(R.string.app_name), version))
            .setMessage(R.string.about_text)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    // ---------------------------------------------------------------- salvataggio

    private fun saveState() = store.saveState(session)

    private fun saveVariables() = store.saveVariables(session)

    private fun saveHistory() = store.saveHistory(session)

    companion object {
        /** Azioni delle scorciatoie dell'icona (res/xml/shortcuts.xml). */
        const val ACTION_EQUATIONS = "io.github.fparri.nojacalc.action.EQUATIONS"
        const val ACTION_GEOMETRY = "io.github.fparri.nojacalc.action.GEOMETRY"
        const val ACTION_FUNCTIONS = "io.github.fparri.nojacalc.action.FUNCTIONS"
        const val ACTION_UNITS = "io.github.fparri.nojacalc.action.UNITS"

        private const val CURSOR = MathText.CURSOR.toString()

        /** Spazio tra i tasti del tastierino in verticale. */
        private const val KEY_SPACING = 10
        private const val KEY_SCIENTIFIC_EXPANDED = "scientific_expanded"

        /** Un testo copiato si propone se è negli appunti da meno di un minuto. */
        private const val COPIED_WINDOW_MS = 60_000L
        private const val MENU_EQUATIONS = 1
        private const val MENU_VARIABLES = 3
        private const val MENU_FORMAT = 4
        private const val MENU_FUNCTIONS = 5
        private const val MENU_COLORS = 6
        private const val MENU_FRACTION_INPUT = 7
        private const val MENU_UNITS = 8
        private const val MENU_SCREEN_ON = 9
        private const val MENU_ABOUT = 11
        private const val MENU_COPY = 12
        private const val MENU_PASTE = 13
        private const val MENU_GEOMETRY = 14
        private const val MENU_STATISTICS = 15

        /** Da questa larghezza (classe "expanded" di Material 3) la cronologia sta a fianco. */
    }
}
