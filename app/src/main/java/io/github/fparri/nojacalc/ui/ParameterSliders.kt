package io.github.fparri.nojacalc.ui

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Build
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import io.github.fparri.nojacalc.R
import io.github.fparri.nojacalc.engine.DisplayFormatter
import io.github.fparri.nojacalc.engine.EvalResult
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.engine.evaluate
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Un cursore per ogni parametro (A–D) usato nelle funzioni del grafico.
 * L'intervallo parte da −10…10 a passi di 0,1; scrivendo un valore più grande si allarga di una potenza di 10.
 * [onChange] riceve final = false mentre si trascina (ridisegno veloce) e true al rilascio.
 */
class ParameterSliders(
    context: Context,
    private val palette: Palette,
    private val display: DisplayFormatter,
    private val onChange: (name: Char, value: BigDecimal, final: Boolean) -> Unit,
) : LinearLayout(context) {
    private var names: List<Char> = emptyList()
    private val limits = mutableMapOf<Char, BigDecimal>()

    init {
        orientation = VERTICAL
    }

    /** Ricostruisce le righe solo se cambiano i parametri usati; altrimenti aggiorna i valori. */
    fun show(used: List<Char>, values: Map<Char, BigDecimal>) {
        if (used != names) {
            names = used
            removeAllViews()
            used.forEach { addView(row(it), LayoutParams(MATCH_PARENT, context.dp(44))) }
        }
        used.forEachIndexed { i, name -> (getChildAt(i).tag as Row).set(values[name] ?: BigDecimal.ZERO) }
        visibility = if (used.isEmpty()) GONE else VISIBLE
    }

    private inner class Row(val name: Char, val bar: SeekBar, val value: TextView) {
        val limit get() = limits[name] ?: TEN
        private val step get() = limit.divide(HUNDRED)

        fun set(number: BigDecimal) {
            while (number.abs() > limit) limits[name] = limit.multiply(BigDecimal.TEN)
            bar.progress = number.add(limit).divide(step, 0, RoundingMode.HALF_EVEN).toInt()
            label(number)
        }

        fun fromProgress(progress: Int): BigDecimal =
            step.multiply(BigDecimal(progress)).subtract(limit).stripTrailingZeros().let { if (it.signum() == 0) BigDecimal.ZERO else it }

        fun label(number: BigDecimal) {
            val text = display.format(ResultFormatter.toInternal(number))
            value.text = text
            val spoken = "$name = $text"
            bar.contentDescription = context.getString(R.string.parameter_slider, name.toString())
            if (Build.VERSION.SDK_INT >= 30) bar.stateDescription = spoken
            value.contentDescription = context.getString(R.string.parameter_value_edit, spoken)
        }
    }

    private fun row(name: Char): FrameLayout {
        val line = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(context).apply {
            text = name.toString()
            textSize = 17f
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            setTextColor(palette.onBackgroundVariant)
            gravity = Gravity.CENTER
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val bar = SeekBar(context).apply {
            max = 200
            val tint = ColorStateList.valueOf(palette.accent)
            progressTintList = tint
            thumbTintList = tint
            progressBackgroundTintList = ColorStateList.valueOf(palette.outline)
        }
        val value = TextView(context).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            minWidth = context.dp(64)
            setTextColor(palette.onBackground)
            background = context.cellBackground(palette, selected = false, error = false)
            setPadding(context.dp(8), 0, context.dp(8), 0)
        }
        line.addView(label, LayoutParams(context.dp(24), MATCH_PARENT))
        line.addView(bar, LayoutParams(0, WRAP_CONTENT, 1f))
        line.addView(value, LayoutParams(WRAP_CONTENT, context.dp(36)))
        val row = Row(name, bar, value)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            private var dragging = false
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                val number = row.fromProgress(progress)
                row.label(number)
                // Con TalkBack o con la tastiera non c'è un "rilascio": ogni passo è definitivo.
                onChange(name, number, !dragging)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {
                dragging = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar) {
                dragging = false
                onChange(name, row.fromProgress(seekBar.progress), true)
            }
        })
        value.setOnClickListener { editValue(row) }
        return FrameLayout(context).apply {
            tag = row
            addView(line, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
    }

    /** Toccando il valore lo si scrive a mano (anche un'espressione, come 2/3 o √2). */
    private fun editValue(row: Row) {
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL
            keyListener = DigitsKeyListener.getInstance("0123456789-.,")
            setText(row.value.text)
            selectAll()
        }
        val box = FrameLayout(context).apply {
            setPadding(context.dp(24), context.dp(8), context.dp(24), 0)
            addView(input)
        }
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.parameter_slider, row.name.toString()))
            .setView(box)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val text = input.text.toString().replace(',', '.').replace('−', '-')
                val number = (evaluate(text) as? EvalResult.Success)?.value ?: return@setPositiveButton
                limits[row.name] = TEN
                row.set(number)
                onChange(row.name, number, true)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
        input.requestFocus()
    }

    private companion object {
        val TEN: BigDecimal = BigDecimal.TEN
        val HUNDRED = BigDecimal(100)
    }
}
