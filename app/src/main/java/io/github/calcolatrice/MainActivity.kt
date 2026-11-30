package io.github.calcolatrice

import android.animation.LayoutTransition
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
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
import android.view.ViewAnimationUtils
import android.view.accessibility.AccessibilityNodeInfo
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import io.github.calcolatrice.engine.CalcKey
import io.github.calcolatrice.engine.CalculatorSession
import io.github.calcolatrice.engine.DisplayFormatter
import io.github.calcolatrice.engine.HistoryEntry
import io.github.calcolatrice.engine.NumberFormat
import io.github.calcolatrice.engine.ResultFormatter
import io.github.calcolatrice.engine.SolutionFormatter
import io.github.calcolatrice.engine.VARIABLES
import io.github.calcolatrice.engine.ExpressionText
import io.github.calcolatrice.engine.PrimeFactors
import io.github.calcolatrice.engine.FractionText
import io.github.calcolatrice.engine.HistoryDays
import io.github.calcolatrice.engine.IntegerDivision
import io.github.calcolatrice.engine.SpokenMath
import io.github.calcolatrice.ui.MathEntry
import io.github.calcolatrice.ui.MathText
import io.github.calcolatrice.ui.mathSpans
import io.github.calcolatrice.ui.operatorSpans
import io.github.calcolatrice.ui.CursorBlinker
import io.github.calcolatrice.ui.GuideOverlay
import io.github.calcolatrice.ui.GuideStep
import io.github.calcolatrice.ui.SwipeToDelete
import io.github.calcolatrice.ui.applyKeepScreenOn
import io.github.calcolatrice.ui.CalculatorStore
import io.github.calcolatrice.ui.Chip
import io.github.calcolatrice.ui.angleChip
import io.github.calcolatrice.ui.fractionChip
import io.github.calcolatrice.ui.showAngle
import io.github.calcolatrice.ui.showFraction
import io.github.calcolatrice.ui.ColorTheme
import io.github.calcolatrice.ui.FitTextView
import io.github.calcolatrice.ui.LauncherIcon
import io.github.calcolatrice.ui.applyColorTheme
import io.github.calcolatrice.ui.periodSpans
import io.github.calcolatrice.ui.resultText
import io.github.calcolatrice.ui.HardwareKeys
import io.github.calcolatrice.ui.KeyButton
import io.github.calcolatrice.ui.KeyFactory
import io.github.calcolatrice.ui.KeyPad
import io.github.calcolatrice.ui.PadAction
import io.github.calcolatrice.ui.Palette
import io.github.calcolatrice.ui.Settings
import io.github.calcolatrice.ui.copyText
import io.github.calcolatrice.ui.dp
import io.github.calcolatrice.ui.errorMessage
import io.github.calcolatrice.ui.localFunctionNames
import io.github.calcolatrice.ui.mathEntries
import io.github.calcolatrice.ui.showMathMenu
import io.github.calcolatrice.ui.padForSystemBars
import io.github.calcolatrice.ui.rippleDrawable
import io.github.calcolatrice.ui.roundedDrawable
import io.github.calcolatrice.ui.setupEdgeToEdge
import io.github.calcolatrice.ui.showNumberFormatDialog
import java.math.BigDecimal
import java.text.DateFormat
import java.text.DecimalFormatSymbols
import java.util.Date

/**
 * Schermata principale, costruita solo con le View del sistema Android (nessuna libreria).
 * In verticale: display, pannello scientifico a scomparsa e tastierino.
 * In orizzontale (e su tablet ruotati): pannello scientifico e tastierino affiancati.
 */
class MainActivity : Activity() {

    private lateinit var settings: Settings
    private lateinit var store: CalculatorStore
    private lateinit var session: CalculatorSession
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
    private var historyPane: LinearLayout? = null
    private var shownHistory: List<HistoryEntry>? = null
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
    private val blinker = CursorBlinker { visible ->
        shownExpression?.let { (text, cursor) -> mainView.text = displayText(text, cursor, operators = true, cursorVisible = visible) }
    }

    /** Riquadro del display (LCD in Classica) e il velo che si allarga da AC. */
    private lateinit var displayFrame: FrameLayout
    private lateinit var revealView: View
    private lateinit var content: View
    private var mainButtons: List<KeyButton> = emptyList()

    /** Elenco della cronologia nel dialogo aperto (per aggiornarlo dopo un'eliminazione). */
    private var historyDialogList: LinearLayout? = null
    private var historyDialogClose: () -> Unit = {}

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
        // La schermata Statistica non c'è più: i suoi dati salvati non servono.
        if (savedInstanceState == null) deleteSharedPreferences("statistics")
        asFraction = store.asFraction

        session = store.restore()
        fractionKey = !settings.divisionMakesFraction
        session.divisionMakesFraction = !fractionKey
        scientificExpanded = savedInstanceState?.getBoolean(KEY_SCIENTIFIC_EXPANDED) ?: false
        val config = resources.configuration
        landscape = config.screenWidthDp > config.screenHeightDp

        val root = buildContent()
        setContentView(root)
        applyKeepScreenOn()
        render()
        if (savedInstanceState == null) openShortcut(intent)
        if (!settings.guideShown && savedInstanceState == null && intent?.action !in listOf(ACTION_EQUATIONS, ACTION_FUNCTIONS, ACTION_UNITS)) {
            root.post { startGuide() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openShortcut(intent)
    }

    /** Le scorciatoie dell'icona aprono questa schermata, che passa a quella richiesta. */
    private fun openShortcut(intent: Intent?) {
        val target = when (intent?.action) {
            ACTION_EQUATIONS -> EquationActivity::class.java
            ACTION_FUNCTIONS -> FunctionActivity::class.java
            ACTION_UNITS -> UnitActivity::class.java
            else -> return
        }
        startActivity(Intent(this, target))
    }

    override fun onResume() {
        super.onResume()
        // Le altre schermate possono aver salvato valori nelle variabili o cambiato il formato.
        session.setVariables(settings.variables)
        numberFormat = settings.numberFormat
        render()
    }

    override fun onPause() {
        super.onPause()
        blinker.stop()
        saveState()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SCIENTIFIC_EXPANDED, scientificExpanded)
    }

    // ---------------------------------------------------------------- azioni

    private fun onAction(action: PadAction) {
        // La scomposizione in fattori primi resta finché non si tocca il calcolo.
        if (action is PadAction.Input || action is PadAction.MoveCursor || action == PadAction.EditLast) clearPrimeFactors()
        if (action == PadAction.Input(CalcKey.Clear) && (session.calc.expression.isNotEmpty() || session.calc.error != null)) revealClear()
        when (action) {
            PadAction.EditLast -> session.editLast()
            is PadAction.Input -> if (session.onKey(action.key)) saveHistory()
            PadAction.ToggleInverse -> session.inverse = !session.inverse
            PadAction.ToggleAngle -> {
                session.toggleAngleUnit()
                store.saveAngle(session.angleUnit)
            }
            PadAction.ToggleScientific -> scientificExpanded = !scientificExpanded
            PadAction.ShowHistory -> showHistory()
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
            is PadAction.SetFunctionTab -> Unit
        }
        render()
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
        if (!session.calc.justEvaluated && session.onKey(CalcKey.Equals)) saveHistory()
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
            if (keyCode != KeyEvent.KEYCODE_C) return super.onKeyDown(keyCode, event)
            copyResult()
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
        copyText(getString(R.string.app_name), plainFormatter.format(value, ans))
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
        val calc = session.calc
        val solutions = SolutionFormatter(formatter, numberFormat)
        val ans = calc.ans
        val showsResult = calc.justEvaluated && calc.expression == "@" && ans != null
        displayPositions = null
        cursorGlyphAt = -1
        windowShift = 0
        val factors = primeFactors.takeIf { showsResult }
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
                val value = solutions.value(ans, asFraction)
                windowStart = 0
                val shown = displayText(value, cursorAt = null)
                resultText(shown, asFraction)
            }
            calc.expression.isEmpty() -> {
                windowStart = 0
                "0"
            }
            else -> {
                val layout = formatter.layout(calc.expression, ans)
                displayPositions = layout.positions
                // Cursore visibile solo quando non è in fondo.
                val cursor = calc.cursor?.let { layout.positions[it.coerceIn(0, layout.positions.size - 1)] }
                shownExpression = cursor?.let { layout.text to it }
                displayText(layout.text, cursor, operators = true, cursorVisible = true)
            }
        }
        if (calc.justEvaluated || calc.expression.isEmpty() || calc.cursor == null) shownExpression = null
        mainView.text = main
        blinker.restart(shownExpression != null)
        mainView.contentDescription = spoken(main.toString().replace(CURSOR, ""))

        val last = session.lastExpression
        // Anche la riga del calcolo precedente mostra le frazioni su due livelli.
        val previous = last?.let { formatter.layout(it).text + " =" }
        previousView.text = previous?.let { operatorSpans(mathSpans(it), palette.symbol) } ?: ""
        previousView.contentDescription = previous?.let(::spoken)
        previousView.visibility = if (previous == null) View.GONE else View.VISIBLE

        val error = calc.error?.let { getString(errorMessage(it)) }
        val preview = session.preview
            ?.let { solutions.value(it, asFraction) }
            ?.takeIf { it != main.toString() }
        // Sotto i fattori: il numero scomposto, oppure "numero primo"; se non si può scomporre, perché.
        val factorsNote = when {
            factors != null && factors.size == 1 && factors[0].second == 1 -> getString(R.string.prime_number)
            factors != null && ans != null -> solutions.value(ans, asFraction = false)
            primeFactorsUnavailable -> getString(R.string.prime_factors_unavailable)
            else -> null
        }
        secondaryView.text = error ?: factorsNote ?: preview?.let { resultText(it, asFraction) } ?: ""
        secondaryView.setTextColor(if (error != null || primeFactorsUnavailable) palette.displayError else palette.onDisplayVariant)
        secondaryView.contentDescription = spoken(secondaryView.text)
        cursorKeys.visibility =
            if (!calc.justEvaluated && ExpressionText.hasFraction(calc.expression)) View.VISIBLE else View.GONE

        angleChip.showAngle(session.angleUnit)
        fractionChip.showFraction(asFraction)
        renderHistoryPane()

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
        val focus = cursorAt ?: text.length
        val window = mainView.fittingWindow(text, focus, windowStart, extra = if (cursorAt != null) CURSOR else "")
        // Il taglio non spezza mai una frazione su due livelli.
        val start = FractionText.outside(text, window?.start ?: 0, forward = false)
        val end = FractionText.outside(text, window?.end ?: text.length, forward = true)
        windowStart = start
        val prefix = if (start > 0) FitTextView.ELLIPSIS else ""
        val suffix = if (end < text.length) FitTextView.ELLIPSIS else ""
        windowShift = start - prefix.length
        val visible = prefix + text.substring(start, end) + suffix
        fun colored(t: CharSequence) = if (operators) operatorSpans(t, palette.symbol) else t
        if (cursorAt == null) return colored(mathSpans(visible))
        val at = (cursorAt - start + prefix.length).coerceIn(prefix.length, prefix.length + end - start)
        cursorGlyphAt = at
        val cursorColor = if (cursorVisible) cursorColor() else Color.TRANSPARENT
        return colored(
            mathSpans(
                SpannableStringBuilder(visible).apply {
                    insert(at, CURSOR)
                    setSpan(ForegroundColorSpan(cursorColor), at, at + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                },
            ),
        )
    }

    /** Sul display LCD il cursore ha il colore degli operatori; altrove quello d'accento. */
    private fun cursorColor() = if (palette.displayOutline != null) palette.symbol else palette.accent

    /** AC: un velo colorato si allarga dal tasto premuto sul display e poi svanisce. */
    private fun revealClear() {
        if (!ValueAnimator.areAnimatorsEnabled() || !revealView.isAttachedToWindow) return
        val button = pad.lastButton ?: return
        val frame = IntArray(2).also(displayFrame::getLocationInWindow)
        val key = IntArray(2).also(button::getLocationInWindow)
        val cx = key[0] - frame[0] + button.width / 2
        val cy = key[1] - frame[1] + button.height / 2
        val w = displayFrame.width.toDouble()
        val h = displayFrame.height.toDouble()
        val radius = listOf(0.0 to 0.0, w to 0.0, 0.0 to h, w to h).maxOf { (x, y) -> Math.hypot(x - cx, y - cy) }.toFloat()
        revealView.animate().cancel()
        revealView.alpha = 1f
        revealView.visibility = View.VISIBLE
        ViewAnimationUtils.createCircularReveal(revealView, cx, cy, 0f, radius).apply {
            duration = 280
            doOnEnd { revealView.animate().alpha(0f).setDuration(220).withEndAction { revealView.visibility = View.INVISIBLE }.start() }
            start()
        }
    }

    private fun android.animation.Animator.doOnEnd(action: () -> Unit) = addListener(
        object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = action()
        },
    )

    private fun buildContent(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(palette.background) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content = column
        val config = resources.configuration
        if (config.screenWidthDp >= WIDE_SCREEN_DP) {
            // Schermi larghi (tablet, pieghevoli aperti): calcolatrice a sinistra, cronologia a destra.
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(column, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            row.addView(buildHistoryPane(), LinearLayout.LayoutParams(dp(HISTORY_PANE_DP), MATCH_PARENT).apply { marginStart = dp(24) })
            root.addView(row, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            content = row
        } else {
            // Su tablet in verticale il contenuto resta centrato con una larghezza comoda.
            val width = if (!landscape && config.screenWidthDp > 600) dp(600) else MATCH_PARENT
            root.addView(column, FrameLayout.LayoutParams(width, MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
        }

        column.addView(buildTopBar(), LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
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
            val (mainGrid, gridButtons) = pad.grid(keys.main(decimalSeparator, fractionKey, !fractionKey), dp(6), 22f)
            mainGridView = mainGrid
            mainButtons = gridButtons.flatten()
            bottom.addView(mainGrid, LinearLayout.LayoutParams(0, MATCH_PARENT, 4f))
            column.addView(bottom, LinearLayout.LayoutParams(MATCH_PARENT, 0, 2.2f))
        } else {
            column.addView(buildScientificPanel(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            column.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(12)))
            val (mainGrid, gridButtons) = pad.grid(keys.main(decimalSeparator, fractionKey, !fractionKey), dp(KEY_SPACING), 30f)
            mainGridView = mainGrid
            mainButtons = gridButtons.flatten()
            column.addView(mainGrid, LinearLayout.LayoutParams(MATCH_PARENT, 0, 2f))
        }

        // Edge-to-edge: il contenuto evita barre di sistema e notch.
        root.padForSystemBars(dp(16), dp(8))
        return root
    }

    /** Barra in alto: DEG/RAD e Frazioni come chip a sinistra, cronologia e menu a destra. */
    private fun buildTopBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        angleChip = angleChip(this, palette) { onAction(PadAction.ToggleAngle) }
        bar.addView(angleChip, LinearLayout.LayoutParams(WRAP_CONTENT, dp(32)))
        fractionChip = fractionChip(this, palette) { onAction(PadAction.ToggleFraction) }
        bar.addView(fractionChip, LinearLayout.LayoutParams(WRAP_CONTENT, dp(32)).apply { marginStart = dp(8) })
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        // Sugli schermi larghi la cronologia è già a fianco.
        if (resources.configuration.screenWidthDp < WIDE_SCREEN_DP) {
            bar.addView(pad.button(keys.historyKey(), 16f), LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        // Strumenti (equazioni, funzioni) a portata di pollice; nel menu ⋮ restano le impostazioni.
        toolsButton = pad.button(keys.toolsKey(), 16f)
        bar.addView(toolsButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        menuButton = pad.button(keys.menuKey(), 16f)
        bar.addView(menuButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        return bar
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildDisplay(): View {
        val lcd = palette.displayOutline
        val display = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM or Gravity.END
            if (lcd != null) setPadding(dp(14), dp(8), dp(14), dp(6)) else setPadding(dp(8), 0, dp(8), 0)
            setOnLongClickListener {
                copyResult()
                true
            }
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
            // Tocco: sposta il cursore; pressione prolungata: copia il risultato.
            setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    touchX = event.x
                    touchY = event.y
                }
                false
            }
            setOnClickListener { placeCursorAtTouch() }
            setOnLongClickListener {
                copyResult()
                true
            }
        }
        secondaryView = FitTextView(this).apply {
            setSizeRange(26f, 16f)
            gravity = Gravity.END
            ellipsize = TextUtils.TruncateAt.END
            // TalkBack annuncia il risultato quando cambia.
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        display.addView(previousView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        display.addView(mainView, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        // Riga dell'anteprima: a sinistra le frecce per muoversi dentro le frazioni.
        val previewRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        cursorKeys = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(pad.button(keys.cursorKey(left = true), 16f), LinearLayout.LayoutParams(dp(48), dp(40)))
            addView(pad.button(keys.cursorKey(left = false), 16f), LinearLayout.LayoutParams(dp(48), dp(40)).apply { marginStart = dp(8) })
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
        revealView = View(this).apply {
            setBackgroundColor(palette.symbol)
            visibility = View.INVISIBLE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        displayFrame.addView(revealView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        displayFrame.addView(display, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        return displayFrame
    }

    /** Nome dell'azione letto da TalkBack per il tocco ("tocca due volte per …"). */
    private fun View.clickLabel(label: String) {
        accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, label))
            }
        }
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
        fun addRow(container: LinearLayout, row: List<io.github.calcolatrice.ui.PadKey>, top: Int): List<KeyButton> {
            val (rowView, buttons) = pad.row(row, dp(4), 17f)
            container.addView(rowView, LinearLayout.LayoutParams(MATCH_PARENT, dp(44)).apply { topMargin = top })
            return buttons
        }
        val firstButtons = addRow(panel, rows.first(), 0)
        val extra = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val extraButtons = rows.drop(1).map { addRow(extra, it, dp(4)) }
        panel.addView(extra, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val expand = pad.button(keys.expandKey(scientificExpanded), 16f)
        expandButton = expand
        panel.addView(expand, LinearLayout.LayoutParams(MATCH_PARENT, dp(28)))
        scientificExtraRows = extra
        scientificButtons = listOf(firstButtons) + extraButtons
        return panel
    }

    // ---------------------------------------------------------------- menu e dialoghi

    private fun showTools() {
        PopupMenu(this, toolsButton).apply {
            menu.add(0, MENU_EQUATIONS, 0, R.string.equations)
            menu.add(0, MENU_FUNCTIONS, 1, R.string.functions)
            menu.add(0, MENU_UNITS, 2, R.string.units)
            setOnMenuItemClickListener { item ->
                val screen = when (item.itemId) {
                    MENU_EQUATIONS -> EquationActivity::class.java
                    MENU_FUNCTIONS -> FunctionActivity::class.java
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
            menu.add(0, MENU_GUIDE, 8, R.string.guide)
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
                    MENU_GUIDE -> startGuide()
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
            val value = formatter.format(ResultFormatter.toInternal(session.variables[name] ?: BigDecimal.ZERO))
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
                        if (session.store(name)) saveHistory()
                        saveVariables()
                        render()
                    }
                },
                LinearLayout.LayoutParams(dp(64), dp(44)),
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

    // ---------------------------------------------------------------- cronologia

    private fun showHistory() {
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(8))
        }
        var dialog: AlertDialog? = null
        historyDialogClose = { dialog?.dismiss() }
        historyDialogList = list
        fillHistory(list)
        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.history)
            .setView(ScrollView(this).apply { addView(list) })
            .setPositiveButton(R.string.close, null)
        if (session.history.isNotEmpty()) {
            builder.setNeutralButton(R.string.clear_history) { _, _ ->
                session.clearHistory()
                saveHistory()
                render()
            }
        }
        dialog = builder.show()
        dialog.setOnDismissListener {
            historyDialogList = null
            historyDialogClose = {}
        }
    }

    /** Pannello della cronologia per gli schermi larghi: titolo, "Cancella" e l'elenco dei calcoli. */
    private fun buildHistoryPane(): View {
        val pane = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            setPadding(0, dp(12), 0, dp(12))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), 0, dp(12), 0)
        }
        header.addView(
            TextView(this).apply {
                setText(R.string.history)
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.onBackground)
                isFocusable = true
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) isAccessibilityHeading = true
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
        )
        header.addView(
            TextView(this).apply {
                setText(R.string.clear_history)
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.accent)
                gravity = Gravity.CENTER
                setPadding(dp(12), 0, dp(12), 0)
                background = rippleDrawable(palette.accent, dp(20).toFloat())
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    session.clearHistory()
                    saveHistory()
                    render()
                }
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, dp(40)),
        )
        pane.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pane.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        historyPane = list
        return pane
    }

    /** Aggiorna il pannello della cronologia solo quando la cronologia cambia. */
    private fun renderHistoryPane() {
        val list = historyPane ?: return
        val history = session.history
        if (history === shownHistory) return
        shownHistory = history
        fillHistory(list)
    }

    /**
     * L'elenco dei calcoli, dal più recente, diviso per giorno (Oggi, Ieri, 3 giorni fa…).
     * Tocco sull'espressione: torna in modifica; tocco sul risultato: lo inserisce; pressione lunga: Copia,
     * Condividi, Elimina; trascinando verso sinistra la voce si elimina.
     */
    private fun fillHistory(list: LinearLayout) {
        list.removeAllViews()
        val history = session.history
        if (history.isEmpty()) {
            list.addView(
                TextView(this).apply {
                    setText(R.string.history_empty)
                    textSize = 16f
                    setTextColor(palette.onBackgroundVariant)
                    setPadding(dp(24), dp(16), dp(24), dp(16))
                },
            )
            return
        }
        val now = System.currentTimeMillis()
        var lastDay: String? = null
        for (entry in history) {
            val day = dayLabel(entry.time, now)
            if (day != lastDay) {
                list.addView(dayHeader(day), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
                lastDay = day
            }
            list.addView(historyItem(entry), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
    }

    private fun dayLabel(time: Long, now: Long): String = when (val days = HistoryDays.ago(time, now)) {
        null -> getString(R.string.history_earlier)
        0 -> getString(R.string.history_today)
        1 -> getString(R.string.history_yesterday)
        in 2..6 -> getString(R.string.history_days_ago, days)
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM, resources.configuration.locales[0]).format(Date(time))
    }

    private fun dayHeader(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(palette.accent)
        setPadding(dp(24), dp(12), dp(24), dp(2))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    /** Il risultato di una voce come si mostra: nel formato scelto, oppure "3 resto 2". */
    private fun historyResult(entry: HistoryEntry): String {
        val remainder = entry.remainder
        if (remainder != null) return getString(R.string.quotient_remainder, formatter.format(entry.result), formatter.format(remainder))
        if (numberFormat == NumberFormat.Normal) return formatter.format(entry.result)
        val value = entry.result.toBigDecimalOrNull() ?: return formatter.format(entry.result)
        return formatter.format(ResultFormatter.format(value, numberFormat))
    }

    private fun historyItem(entry: HistoryEntry): View {
        val expressionText = formatter.format(entry.expression)
        val resultText = historyResult(entry)
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            setPadding(dp(12), dp(4), dp(12), dp(4))
            setBackgroundColor(palette.panel)
        }
        fun part(text: CharSequence, size: Float, color: Int, label: Int, spokenText: String, onClick: () -> Unit) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            gravity = Gravity.END
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = rippleDrawable(palette.onBackground, dp(12).toFloat())
            contentDescription = spokenText
            setOnClickListener {
                onClick()
                render()
                historyDialogClose()
            }
            setOnLongClickListener {
                showHistoryMenu(this, entry, expressionText, resultText)
                true
            }
            accessibilityDelegate = historyActions(getString(label), entry, expressionText, resultText)
        }
        item.addView(
            part(
                operatorSpans(periodSpans(expressionText), palette.symbol), 15f, palette.onBackgroundVariant,
                R.string.edit_calculation, spoken(expressionText),
            ) { session.editExpression(entry.expression) },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
        item.addView(
            part(periodSpans("= $resultText"), 24f, palette.onBackground, R.string.insert_result, spoken("= $resultText")) {
                session.useHistoryValue(entry)
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
        return SwipeToDelete(this) { deleteHistory(entry) }.apply { addView(item) }
    }

    /** Con TalkBack le azioni della pressione lunga sono anche nel menu delle azioni. */
    private fun historyActions(clickLabel: String, entry: HistoryEntry, expression: String, result: String) =
        object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, clickLabel))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.action_copy, getString(R.string.copy)))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.action_share, getString(R.string.share)))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R.id.action_delete, getString(R.string.delete)))
            }

            override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean = when (action) {
                R.id.action_copy -> true.also { copyText(getString(R.string.app_name), "$expression = $result") }
                R.id.action_share -> true.also { share("$expression = $result") }
                R.id.action_delete -> true.also { deleteHistory(entry) }
                else -> super.performAccessibilityAction(host, action, args)
            }
        }

    private fun showHistoryMenu(anchor: View, entry: HistoryEntry, expression: String, result: String) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, R.string.copy)
            menu.add(0, 2, 1, R.string.share)
            menu.add(0, 3, 2, R.string.delete)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> copyText(getString(R.string.app_name), "$expression = $result")
                    2 -> share("$expression = $result")
                    else -> deleteHistory(entry)
                }
                true
            }
            show()
        }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun deleteHistory(entry: HistoryEntry) {
        session.removeHistory(entry)
        saveHistory()
        historyDialogList?.let(::fillHistory)
        render()
    }

    // ---------------------------------------------------------------- guida e informazioni

    /** Guida in 5 passi sui comandi meno evidenti; si mostra al primo avvio e dal menu ⋮. */
    private fun startGuide() {
        settings.guideShown = true
        val root = content.parent as? FrameLayout ?: return
        val backspace = mainButtons.firstOrNull { it.key?.action == PadAction.Input(CalcKey.Backspace) }
        val math = scientificButtons.flatten().firstOrNull { it.key?.action == PadAction.ShowMath }
        val steps = listOfNotNull(
            GuideStep(toolsButton, getString(R.string.guide_tools)),
            GuideStep(mainView, getString(R.string.guide_display)),
            backspace?.let { GuideStep(it, getString(R.string.guide_backspace)) },
            GuideStep(fractionChip, getString(R.string.guide_fraction)),
            math?.takeIf { it.isShown }?.let { GuideStep(it, getString(R.string.guide_math)) },
        )
        root.addView(GuideOverlay(this, palette, steps, content) {}, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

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
        const val ACTION_EQUATIONS = "io.github.calcolatrice.action.EQUATIONS"
        const val ACTION_FUNCTIONS = "io.github.calcolatrice.action.FUNCTIONS"
        const val ACTION_UNITS = "io.github.calcolatrice.action.UNITS"

        private const val CURSOR = MathText.CURSOR.toString()

        /** Spazio tra i tasti del tastierino in verticale. */
        private const val KEY_SPACING = 10
        private const val KEY_SCIENTIFIC_EXPANDED = "scientific_expanded"
        private const val MENU_EQUATIONS = 1
        private const val MENU_VARIABLES = 3
        private const val MENU_FORMAT = 4
        private const val MENU_FUNCTIONS = 5
        private const val MENU_COLORS = 6
        private const val MENU_FRACTION_INPUT = 7
        private const val MENU_UNITS = 8
        private const val MENU_SCREEN_ON = 9
        private const val MENU_GUIDE = 10
        private const val MENU_ABOUT = 11

        /** Da questa larghezza (classe "expanded" di Material 3) la cronologia sta a fianco. */
        private const val WIDE_SCREEN_DP = 840
        private const val HISTORY_PANE_DP = 340
    }
}
