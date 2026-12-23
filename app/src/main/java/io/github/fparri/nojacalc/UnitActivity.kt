package io.github.fparri.nojacalc

import android.graphics.Typeface
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.fparri.nojacalc.engine.CalcKey
import io.github.fparri.nojacalc.engine.CellInput
import io.github.fparri.nojacalc.engine.Conversion
import io.github.fparri.nojacalc.engine.EvalResult
import io.github.fparri.nojacalc.engine.MeasureUnit
import io.github.fparri.nojacalc.engine.Quantity
import io.github.fparri.nojacalc.engine.Units
import io.github.fparri.nojacalc.engine.evaluate
import io.github.fparri.nojacalc.ui.Chip
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.cellBackground
import io.github.fparri.nojacalc.ui.clickLabel
import io.github.fparri.nojacalc.ui.groupHeading
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.errorMessage
import io.github.fparri.nojacalc.ui.operatorSpans
import io.github.fparri.nojacalc.ui.periodSpans
import io.github.fparri.nojacalc.ui.replaceableText
import io.github.fparri.nojacalc.ui.rippleDrawable
import io.github.fparri.nojacalc.ui.roundedDrawable
import java.math.BigDecimal

/**
 * Convertitore di unità: si sceglie la grandezza, si scrive il valore (anche un'espressione, come 3/4 o 2+0,5)
 * e la tabella mostra subito tutte le unità. Un tocco su un'unità la fa diventare quella di partenza.
 */
class UnitActivity : SheetActivity() {
    override val helpSection = HelpSection.UNITS
    override val prefsName = "units"
    override val clipboardLabel = R.string.units

    private var quantity = Quantity.LENGTH
    private lateinit var from: MeasureUnit
    private var expression = "1"

    /** Il valore non è ancora stato toccato: il primo numero scritto ne prende il posto. */
    private var fresh = true
    private val language get() = resources.configuration.locales[0].language

    private lateinit var chips: List<Chip>
    private lateinit var chipScroll: HorizontalScrollView
    private lateinit var valueView: TextView
    private lateinit var unitView: TextView
    private lateinit var noteView: TextView
    private lateinit var table: LinearLayout
    private data class UnitRow(val unit: MeasureUnit, val row: View, val value: TextView, val label: TextView)
    private var rows: List<UnitRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quantity = Quantity.entries.firstOrNull { it.name == prefs.getString(PREF_QUANTITY, null) } ?: Quantity.LENGTH
        expression = prefs.getString(PREF_VALUE, null) ?: "1"
        from = savedUnit(quantity)
        setContentView(buildContent())
        buildTable()
        render()
    }

    override fun onPause() {
        super.onPause()
        prefs.edit()
            .putString(PREF_QUANTITY, quantity.name)
            .putString(PREF_VALUE, expression)
            .putString(PREF_FROM + quantity.name, from.id)
            .apply()
    }

    private fun savedUnit(q: Quantity) = Units.find(q, prefs.getString(PREF_FROM + q.name, null)) ?: Units.default(q)

    override fun onAction(action: PadAction) {
        when (action) {
            is PadAction.Input -> when (action.key) {
                // = sostituisce l'espressione con il suo valore.
                CalcKey.Equals -> {
                    value()?.let { expression = it.stripTrailingZeros().toString().replace("E+", "E") }
                    fresh = true
                }
                CalcKey.Clear -> expression = ""
                else -> {
                    expression = CellInput.apply(expression, action.key, fresh)
                    fresh = false
                }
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
        val v = value() ?: return null
        return Units.of(quantity).joinToString("\n") { unit ->
            "${converted(v, unit)?.let(::numberText) ?: "—"} ${unit.symbol(language)}"
        }
    }

    // ---------------------------------------------------------------- calcolo

    /** Il valore scritto, oppure null se manca o non è valido. */
    private var evaluatedExpression: String? = null
    private var evaluatedValue: EvalResult? = null
    private fun evaluation(): EvalResult? {
        if (evaluatedExpression != expression) {
            evaluatedExpression = expression
            evaluatedValue = expression.takeIf { it.isNotEmpty() }?.let { evaluate(it) }
        }
        return evaluatedValue
    }
    private fun value(): BigDecimal? = (evaluation() as? EvalResult.Success)?.value

    private fun converted(v: BigDecimal, to: MeasureUnit): BigDecimal? =
        (Units.convert(quantity, v, from, to) as? Conversion.Value)?.value

    private fun numberText(x: BigDecimal): String = solutions.value(x, asFraction = false)

    // ---------------------------------------------------------------- disegno

    private fun render() {
        chips.forEachIndexed { i, chip -> chip.update(quantityName(Quantity.entries[i]), Quantity.entries[i] == quantity) }
        val shown = if (expression.isEmpty()) "" else if (fresh && expression.toBigDecimalOrNull() != null) {
            val value = expression.toBigDecimal()
            val rounded = io.github.fparri.nojacalc.engine.ResultFormatter.toInternal(value)
            (if (rounded.toBigDecimalOrNull()?.compareTo(value) == 0) "" else "≈ ") + display.format(rounded)
        } else display.format(expression)
        valueView.text = when {
            shown.isEmpty() -> getString(R.string.unit_value_hint)
            fresh -> replaceableText(operatorSpans(periodSpans(shown), palette.symbol), palette.accent)
            else -> operatorSpans(periodSpans(shown), palette.symbol)
        }
        valueView.setTextColor(if (shown.isEmpty()) palette.onBackgroundVariant else palette.onBackground)
        unitView.text = from.symbol(language)
        valueView.contentDescription = getString(R.string.unit_value_description, spoken(shown.ifEmpty { "0" }), from.name(language))

        val evaluation = evaluation()
        val v = (evaluation as? EvalResult.Success)?.value
        val below = v != null && Units.convert(quantity, v, from, from) == Conversion.BelowAbsoluteZero
        valueView.background = cellBackground(palette, selected = true, error = evaluation is EvalResult.Failure || below)
        noteView.text = when {
            evaluation is EvalResult.Failure -> getString(errorMessage(evaluation.error))
            below -> getString(R.string.unit_below_absolute_zero)
            v != null -> clockNote(v).orEmpty()
            else -> ""
        }
        noteView.setTextColor(if (evaluation is EvalResult.Failure || below) palette.error else palette.onBackgroundVariant)
        noteView.visibility = if (noteView.text.isEmpty()) View.GONE else View.VISIBLE

        for ((unit, row, view, label) in rows) {
            val result = v?.takeIf { !below }?.let { converted(it, unit) }
            val text = result?.let(::numberText) ?: "—"
            view.text = periodSpans(text)
            val isFrom = unit === from
            row.background = if (isFrom) roundedDrawable(palette.selectedContainer, dp(16).toFloat()) else rippleDrawable(palette.onBackground, dp(16).toFloat())
            view.setTextColor(if (isFrom) palette.onSelectedContainer else palette.onBackground)
            label.text = if (isFrom) unit.name(language) + " · " + getString(R.string.unit_source) else unit.name(language)
            label.setTextColor(if (isFrom) palette.onSelectedContainer else palette.onBackgroundVariant)
            row.contentDescription = getString(R.string.unit_row_description, label.text, spoken(text))
            row.isSelected = isFrom
        }
    }

    /** Durate scritte come sull'orologio (1 h 2 min 5 s) e angoli in gradi, primi e secondi (12° 30′ 15″). */
    private fun clockNote(v: BigDecimal): String? {
        val (base, parts) = when (quantity) {
            Quantity.TIME -> Units.find(quantity, "s") to Units::hoursMinutesSeconds
            Quantity.ANGLE -> Units.find(quantity, "arcsec") to Units::degreesMinutesSeconds
            else -> return null
        }
        val total = converted(v, base!!) ?: return null
        val (big, minutes, seconds) = parts(total) ?: return null
        if (big.signum() == 0 && minutes == 0) return null
        val number = { x: String -> display.format(x) }
        val text = if (quantity == Quantity.TIME) {
            listOfNotNull(
                big.takeIf { it.signum() > 0 }?.let { "${number(it.toString())} h" },
                minutes.takeIf { it > 0 }?.let { "$it min" },
                seconds.takeIf { it.signum() > 0 }?.let { "${number(it.toPlainString())} s" },
            ).joinToString(" ")
        } else {
            // Solo se l'angolo non è un numero intero di gradi.
            if (minutes == 0 && seconds.signum() == 0) return null
            "${number(big.toString())}° ${minutes}′ ${number(seconds.toPlainString())}″"
        }
        return "= $text"
    }

    private fun quantityName(q: Quantity): String = getString(
        when (q) {
            Quantity.LENGTH -> R.string.quantity_length
            Quantity.AREA -> R.string.quantity_area
            Quantity.VOLUME -> R.string.quantity_volume
            Quantity.MASS -> R.string.quantity_mass
            Quantity.TIME -> R.string.quantity_time
            Quantity.SPEED -> R.string.quantity_speed
            Quantity.TEMPERATURE -> R.string.quantity_temperature
            Quantity.ANGLE -> R.string.quantity_angle
            Quantity.DENSITY -> R.string.quantity_density
            Quantity.PRESSURE -> R.string.quantity_pressure
            Quantity.ENERGY -> R.string.quantity_energy
            Quantity.POWER -> R.string.quantity_power
            Quantity.PREFIX -> R.string.quantity_prefix
        },
    )

    // ---------------------------------------------------------------- layout

    private fun buildContent(): View {
        val editor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        editor.addView(topBar(titleView(getString(R.string.units))), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chips = Quantity.entries.mapIndexed { i, q ->
            Chip(this, palette, checkable = false).apply {
                setOnClickListener { chooseQuantity(q) }
                chipRow.addView(this, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { if (i > 0) marginStart = dp(8) })
            }
        }
        chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            addView(chipRow)
        }
        editor.addView(chipScroll, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // Il valore da convertire, con l'unità di partenza accanto.
        val valueRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        valueView = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            minHeight = dp(48)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        unitView = TextView(this).apply {
            textSize = 18f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(palette.accent)
            setPadding(dp(12), 0, dp(4), 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        valueRow.addView(valueView, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        valueRow.addView(unitView, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        editor.addView(valueRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
        noteView = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.END
            setPadding(dp(16), dp(4), dp(16), 0)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        editor.addView(noteView, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        table = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val scroll = ScrollView(this).apply {
            addView(table)
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            clipToOutline = true
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        editor.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f).apply { topMargin = dp(12) })

        val keypad = keypad(listOf(keys.unitTools()), keys.unitMain(decimalSeparator), 24f)
        return scaffold(editor, keypad)
    }

    private fun chooseQuantity(q: Quantity) {
        if (q == quantity) return
        prefs.edit().putString(PREF_FROM + quantity.name, from.id).apply()
        quantity = q
        from = savedUnit(q)
        fresh = true
        buildTable()
        render()
        table.parent?.let { (it as ScrollView).scrollTo(0, 0) }
    }

    /** Tocco su un'unità: diventa quella di partenza e il valore si riscrive in quella unità. */
    private fun chooseUnit(unit: MeasureUnit) {
        if (unit === from) return
        val v = value()
        val result = v?.let { converted(it, unit) }
        if (result != null) expression = result.stripTrailingZeros().toString().replace("E+", "E")
        from = unit
        fresh = true
        render()
    }

    /** Una riga per unità: valore e simbolo sopra, il nome sotto; le unità anglosassoni in fondo, separate. */
    private fun buildTable() {
        table.removeAllViews()
        var imperialShown = false
        rows = Units.of(quantity).map { unit ->
            if (unit.imperial && !imperialShown) {
                imperialShown = true
                table.addView(groupHeading(getString(R.string.unit_imperial), palette.accent, dp(16)))
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(8))
                minimumHeight = dp(48)
                isClickable = true
                isFocusable = true
                setOnClickListener { chooseUnit(unit) }
                clickLabel(getString(R.string.unit_choose))
            }
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val valueText = TextView(this).apply {
                textSize = 18f
                maxLines = 2
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            line.addView(valueText, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            line.addView(
                TextView(this).apply {
                    text = unit.symbol(language)
                    textSize = 18f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(palette.accent)
                    setPadding(dp(12), 0, 0, 0)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
            )
            row.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            val label = TextView(this).apply {
                text = unit.name(language)
                textSize = 16f
                setTextColor(palette.onBackgroundVariant)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                setPadding(0,dp(4),0,0)
            }
            row.addView(label, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            table.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) })
            UnitRow(unit, row, valueText, label)
        }
        // La grandezza scelta resta visibile nella fila delle chip.
        chipScroll.post { chipScroll.smoothScrollTo((chips[quantity.ordinal].left - dp(16)).coerceAtLeast(0), 0) }
    }

    private companion object {
        const val PREF_QUANTITY = "quantity"
        const val PREF_VALUE = "value"
        const val PREF_FROM = "from_"
    }
}
