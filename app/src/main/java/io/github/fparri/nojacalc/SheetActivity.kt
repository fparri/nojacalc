package io.github.fparri.nojacalc

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.fparri.nojacalc.engine.CalcKey
import io.github.fparri.nojacalc.engine.DisplayFormatter
import io.github.fparri.nojacalc.engine.SolutionFormatter
import io.github.fparri.nojacalc.engine.SpokenMath
import io.github.fparri.nojacalc.ui.Chip
import io.github.fparri.nojacalc.ui.HardwareKeys
import io.github.fparri.nojacalc.ui.applyColorTheme
import io.github.fparri.nojacalc.ui.applyKeepScreenOn
import io.github.fparri.nojacalc.ui.KeyFactory
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.KeyPad
import io.github.fparri.nojacalc.ui.showHelp
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.PadKey
import io.github.fparri.nojacalc.ui.Palette
import io.github.fparri.nojacalc.ui.Settings
import io.github.fparri.nojacalc.ui.SheetCommand
import io.github.fparri.nojacalc.ui.copyText
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.layoutPolicy
import io.github.fparri.nojacalc.ui.localFunctionNames
import io.github.fparri.nojacalc.ui.padForSystemBars
import io.github.fparri.nojacalc.ui.roundedDrawable
import io.github.fparri.nojacalc.ui.setupEdgeToEdge
import java.text.DecimalFormatSymbols

/**
 * Base delle schermate con caselle da compilare (equazioni e funzioni): impostazioni
 * condivise, barra in alto, disposizione in verticale e in orizzontale, pannelli di strumenti,
 * copia dei risultati e tastiera fisica. Solo View di sistema, nessuna libreria.
 */
abstract class SheetActivity : Activity() {

    protected lateinit var prefs: SharedPreferences
    protected lateinit var settings: Settings
    protected lateinit var palette: Palette
    protected lateinit var keys: KeyFactory
    protected lateinit var pad: KeyPad
    protected lateinit var display: DisplayFormatter
    protected lateinit var solutions: SolutionFormatter
    protected var decimalSeparator = '.'
    protected var landscape = false
    protected lateinit var windowLayout: io.github.fparri.nojacalc.engine.LayoutPolicy

    /** File SharedPreferences della schermata. */
    protected abstract val prefsName: String

    /** Titolo usato negli appunti quando si copiano i risultati. */
    protected abstract val clipboardLabel: Int

    protected abstract fun onAction(action: PadAction)

    /** La sezione della guida che si apre con l'icona "?" in alto a destra. */
    protected abstract val helpSection: HelpSection

    /** Testo da copiare (Ctrl+C o pressione prolungata sui risultati); null se non c'è nulla. */
    protected abstract fun resultsText(): CharSequence?

    override fun onCreate(savedInstanceState: Bundle?) {
        applyColorTheme()
        super.onCreate(savedInstanceState)
        setupEdgeToEdge()
        prefs = getSharedPreferences(prefsName, MODE_PRIVATE)
        settings = Settings(this)
        palette = Palette(this)
        keys = KeyFactory(this)
        pad = KeyPad(this, palette) { if (it == PadAction.ShowHelp) showHelp(palette, helpSection) else onAction(it) }
        val symbols = DecimalFormatSymbols.getInstance(resources.configuration.locales[0])
        decimalSeparator = symbols.decimalSeparator
        display = DisplayFormatter(symbols.decimalSeparator, symbols.groupingSeparator, localFunctionNames())
        solutions = SolutionFormatter(display, settings.numberFormat)
        windowLayout = layoutPolicy()
        landscape = windowLayout.sideBySide
        applyKeepScreenOn()
    }

    protected fun copyResults() {
        val text = resultsText()?.takeIf { it.isNotEmpty() } ?: return
        copyText(getString(clipboardLabel), text)
    }

    // ---------------------------------------------------------------- layout

    /**
     * Schermata completa: [editor] sopra e [keypad] sotto, oppure affiancati in orizzontale.
     * Su tablet in verticale il contenuto resta centrato con una larghezza comoda.
     */
    protected fun scaffold(editor: View, keypad: View, editorWeight: Float = 1f): View {
        val root = FrameLayout(this).apply { setBackgroundColor(palette.background) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val width = windowLayout.contentWidth?.let { dp(it) } ?: MATCH_PARENT
        root.addView(column, FrameLayout.LayoutParams(width, MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
        if (landscape) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(editor, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
            row.addView(keypad, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { marginStart = dp(16) })
            column.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        } else {
            column.addView(editor, LinearLayout.LayoutParams(MATCH_PARENT, 0, editorWeight))
            column.addView(keypad, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        }
        // Edge-to-edge: il contenuto evita barre di sistema e notch.
        root.padForSystemBars(dp(16), dp(8))
        return root
    }

    /** Barra in alto: tasto indietro, titolo e, a destra, eventuali chip (Frazioni, DEG/RAD) e la guida. */
    protected fun topBar(title: View, vararg trailing: View): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bar.addView(pad.button(keys.backKey(), 16f), LinearLayout.LayoutParams(dp(48), dp(48)))
        bar.addView(title, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        trailing.forEach { bar.addView(it, LinearLayout.LayoutParams(WRAP_CONTENT, dp(48)).apply { marginStart = dp(8) }) }
        bar.addView(pad.button(keys.helpKey(), 16f), LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(4) })
        return bar
    }

    /** Chip "Frazioni" della barra in alto. */
    protected fun fractionChip(): Chip = io.github.fparri.nojacalc.ui.fractionChip(this, palette) { onAction(PadAction.ToggleFraction) }

    /** Testo per TalkBack: le formule lette a parole. */
    protected fun spoken(text: CharSequence): String =
        SpokenMath.describe(text, resources.configuration.locales[0].language)

    /**
     * Titolo della barra in alto: si rimpicciolisce (da 22 a 12 sp) quando i chip e la guida lasciano poco
     * spazio, per esempio su un telefono stretto o con i caratteri ingranditi; solo sotto i 12 sp si accorcia con "…".
     */
    protected fun titleView(text: CharSequence = "") = TextView(this).apply {
        this.text = text
        setTextColor(palette.onBackground)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(4), 0, dp(4), 0)
        gravity = Gravity.CENTER_VERTICAL
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setAutoSizeTextTypeUniformWithConfiguration(12, 22, 1, TypedValue.COMPLEX_UNIT_SP)
    }

    /**
     * Tastiera: una o più righe di strumenti su fondo arrotondato, poi il tastierino principale.
     */
    protected fun keypad(toolRows: List<List<PadKey>>, main: List<List<PadKey>>, mainTextSp: Float = 28f): View {
        val keypad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (toolRows.isNotEmpty()) {
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundedDrawable(palette.panel, dp(24).toFloat())
                setPadding(dp(4), 0, dp(4), 0)
            }
            toolRows.forEach { row ->
                val (rowView, _) = pad.row(row, dp(4), 17f)
                panel.addView(rowView, LinearLayout.LayoutParams(MATCH_PARENT, dp(windowLayout.toolRowHeight)))
            }
            keypad.addView(panel, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        val (grid, _) = pad.grid(main, dp(windowLayout.keypadGap), if (landscape) 22f else mainTextSp)
        keypad.addView(grid, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(8) })
        return keypad
    }

    // ---------------------------------------------------------------- tastiera fisica

    /** Tab passa alla casella successiva (Maiusc+Tab alla precedente), Invio calcola, Ctrl+C copia. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed || event.isMetaPressed) {
            if (keyCode != KeyEvent.KEYCODE_C) return super.onKeyDown(keyCode, event)
            copyResults()
            return true
        }
        val action = when (keyCode) {
            KeyEvent.KEYCODE_TAB -> PadAction.Sheet(
                if (event.isShiftPressed) SheetCommand.PREVIOUS_CELL else SheetCommand.NEXT_CELL,
            )
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> PadAction.Input(CalcKey.Equals)
            KeyEvent.KEYCODE_DEL -> PadAction.Input(CalcKey.Backspace)
            KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_ESCAPE -> PadAction.Input(CalcKey.Clear)
            else -> characterKey(event.unicodeChar.toChar())?.let { PadAction.Input(it) }
        } ?: return super.onKeyDown(keyCode, event)
        onAction(action)
        return true
    }

    /** Tasto per un carattere digitato sulla tastiera fisica. */
    protected open fun characterKey(c: Char): CalcKey? = HardwareKeys.basic(c)

    private companion object {
    }
}
