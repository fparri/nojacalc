package io.github.fparri.nojacalc

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.fparri.nojacalc.engine.Statistics
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.ui.HelpSection
import io.github.fparri.nojacalc.ui.KeyButton
import io.github.fparri.nojacalc.ui.PadKey
import io.github.fparri.nojacalc.ui.KeyStyle
import io.github.fparri.nojacalc.ui.cellBackground
import io.github.fparri.nojacalc.ui.PadAction
import io.github.fparri.nojacalc.ui.dp
import io.github.fparri.nojacalc.ui.UiMetrics
import io.github.fparri.nojacalc.ui.roundedDrawable
import io.github.fparri.nojacalc.ui.rippleColor
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import io.github.fparri.nojacalc.ui.systemBarInsets
import java.math.BigDecimal
import org.json.JSONArray

/** Dati singoli o tabella di frequenze; tutte le elaborazioni sono locali. */
class StatisticsActivity : SheetActivity() {
    override val prefsName = "statistics_v1"
    override val clipboardLabel = R.string.statistics
    override val helpSection = HelpSection.STATISTICS
    override fun helpTopic() = when(section) {
        1 -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.stats_frequencies,R.array.help_topic_stats_frequencies)
        2 -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.stats_graph,R.array.help_topic_stats_graph)
        else -> io.github.fparri.nojacalc.ui.HelpTopic(R.string.stats_results,R.array.help_topic_stats_results)
    }
    private data class Row(val value: EditText, val frequency: EditText)
    private val rows = mutableListOf<Row>()
    private lateinit var inputs: LinearLayout
    private lateinit var output: LinearLayout
    private lateinit var status: TextView
    private var result: Statistics.Result? = null
    private var section = 0
    private lateinit var add: Button
    private var tabs: List<KeyButton> = emptyList()
    private val tabIds = listOf(R.string.stats_results, R.string.stats_frequencies, R.string.stats_graph)
    private fun tabKey(i: Int) = PadKey(getString(tabIds[i]), PadAction.SetStatisticsTab(i), KeyStyle.Toggle, active = section == i)
    private lateinit var copy: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = column().apply { setBackgroundColor(palette.background) }
        // Da API 30 gli inset IME qui sotto sostituiscono adjustResize, mantenuto per API 26–29.
        if (android.os.Build.VERSION.SDK_INT < 30) {
            @Suppress("DEPRECATION")
            val legacyResize = android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            window.setSoftInputMode(legacyResize)
        }
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = systemBarInsets(insets)
            if (android.os.Build.VERSION.SDK_INT >= 30) bars[3] = maxOf(bars[3], insets.getInsets(android.view.WindowInsets.Type.ime()).bottom)
            view.setPadding(bars[0]+dp(16), bars[1]+dp(8), bars[2]+dp(16), bars[3]+dp(8))
            insets
        }
        root.addView(topBar(titleView(getString(R.string.statistics))), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val content = column()
        root.addView(ScrollView(this).apply { isFillViewport = true; addView(content) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val headings = line()
        headings.addView(label(getString(R.string.stats_value)), weight())
        headings.addView(label(getString(R.string.stats_frequency)), weight(gap = true))
        headings.addView(View(this), LinearLayout.LayoutParams(dp(48), 1).apply { marginStart = dp(UiMetrics.GAP) })
        content.addView(headings)
        inputs = column(); content.addView(inputs)
        add = button(R.string.stats_add) { append("", "1") }
        val controls = line(); controls.addView(add, weight())
        controls.addView(button(R.string.stats_clear) { rows.clear(); inputs.removeAllViews(); append("", "1"); invalidateResult() }, weight(gap = true))
        content.addView(controls, sectionParams())
        content.addView(button(R.string.stats_calculate) { calculate(dismissKeyboard = true) }, sectionParams(UiMetrics.GAP))
        status = label("").apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE; visibility = View.GONE }
        content.addView(status, sectionParams(UiMetrics.GAP))
        val (tabBar, buttons) = pad.row(tabIds.indices.map(::tabKey), dp(UiMetrics.GAP), 16f, uniformText = true)
        tabs = buttons
        content.addView(tabBar, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { topMargin = dp(UiMetrics.GAP) })
        output = column(); content.addView(output, sectionParams())
        copy = button(R.string.copy) { copyResults() }; content.addView(copy, sectionParams().apply { bottomMargin = dp(UiMetrics.SECTION) })
        setContentView(root)
        val saved = try { JSONArray(savedInstanceState?.getString("rows") ?: prefs.getString("rows", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
        for (i in 0 until minOf(saved.length(), Statistics.MAX_ROWS)) {
            val item = saved.optJSONArray(i) ?: continue
            append(item.optString(0), item.optString(1, "1"))
        }
        if (rows.isEmpty()) append("", "1")
        root.isFocusableInTouchMode = true; root.requestFocus()
        section = savedInstanceState?.getInt("section")?.coerceIn(0, 2) ?: 0
        if (savedInstanceState?.getBoolean("calculated") == true) calculate() else render()
    }
    private fun savedRows(): String = JSONArray().apply {
        rows.forEach { put(JSONArray().put(it.value.text.toString()).put(it.frequency.text.toString())) }
    }.toString()
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("rows", savedRows()); outState.putInt("section", section); outState.putBoolean("calculated", result != null)
        super.onSaveInstanceState(outState)
    }
    override fun onPause() {
        prefs.edit().putString("rows", savedRows()).apply()
        super.onPause()
    }
    override fun onAction(action: PadAction) {
        when (action) {
            PadAction.Back -> finish()
            is PadAction.SetStatisticsTab -> { section = action.index; render() }
            else -> Unit
        }
    }
    // Native EditText owns the keyboard (including physical keyboard and selection/copy).
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (currentFocus is EditText) return false
        return super.onKeyDown(keyCode, event)
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun weight(gap: Boolean = false) = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { if (gap) marginStart = dp(UiMetrics.GAP) }
    private fun sectionParams(gap: Int = UiMetrics.SECTION) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(gap) }
    private fun label(s: CharSequence) = TextView(this).apply { text = s; textSize = 16f; setTextColor(palette.onBackground); setPadding(dp(4), dp(8), dp(4), dp(8)) }
    private fun button(id: Int, action: () -> Unit) = Button(this).apply {
        setText(id); isAllCaps = false; minHeight = dp(48); textSize = 16f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        val primary = id == R.string.stats_calculate
        val states = arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf())
        val colors = StateListDrawable().apply {
            addState(states[0], roundedDrawable(palette.panel, dp(16).toFloat()))
            addState(states[1], roundedDrawable(if (primary) palette.accent else palette.container, dp(16).toFloat()))
        }
        backgroundTintList = null
        background = RippleDrawable(ColorStateList.valueOf(rippleColor(palette.onBackground)), colors, null)
        stateListAnimator = null
        minimumWidth = 0; minWidth = 0
        setPadding(dp(8), dp(8), dp(8), dp(8))
        setTextColor(ColorStateList(states, intArrayOf(palette.onBackgroundVariant, if (primary) palette.onAccent else palette.onBackground)))
        setOnClickListener { action() }
    }
    private fun field(value: String, frequency: Boolean) = EditText(this).apply {
        setSingleLine(true); textSize = UiMetrics.FIELD_SP; minHeight = dp(UiMetrics.CONTROL)
        setTextColor(palette.onBackground)
        background = cellBackground(palette, false, false)
        setOnFocusChangeListener { _, focused -> background = cellBackground(palette, focused, error != null) }
        setPadding(dp(12), dp(4), dp(12), dp(4))
        inputType = if (frequency) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        filters = arrayOf(InputFilter.LengthFilter(if (frequency) 10 else 100))
        setText(value)
        contentDescription = getString(if (frequency) R.string.stats_frequency else R.string.stats_value)
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { invalidateResult() }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }
    private fun append(x: String, f: String) {
        if (rows.size >= Statistics.MAX_ROWS) return
        val row = line(); val value = field(x, false); val frequency = field(f, true)
        val entry = Row(value, frequency)
        row.addView(value, weight()); row.addView(frequency, weight(gap = true))
        row.addView(button(R.string.stats_remove) {
            rows.remove(entry); inputs.removeView(row)
            if (rows.isEmpty()) append("", "1")
            add.isEnabled = rows.size < Statistics.MAX_ROWS; invalidateResult()
        }.apply { contentDescription = getString(R.string.stats_remove_description) }, LinearLayout.LayoutParams(dp(48), WRAP_CONTENT).apply { marginStart = dp(UiMetrics.GAP) })
        rows += entry; inputs.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(UiMetrics.GAP) }); add.isEnabled = rows.size < Statistics.MAX_ROWS
        invalidateResult()
    }
    private fun invalidateResult() {
        val hadResult = result != null
        result = null
        if (hadResult && ::output.isInitialized) render()
        if (::status.isInitialized) { status.text = ""; status.visibility = View.GONE }
    }
    private fun calculate(dismissKeyboard: Boolean = false) {
        invalidateResult()
        val values = ArrayList<Statistics.Observation>()
        for (r in rows) {
            r.value.error = null; r.frequency.error = null
            if (r.value.text.isBlank() && r.frequency.text.toString() == "1") continue
            val x = Statistics.parseValue(r.value.text.toString())
            val f = r.frequency.text.toString().toLongOrNull()?.takeIf { it in 0..Statistics.MAX_FREQUENCY }
            if (x == null || f == null) {
                if (x == null) r.value.error = getString(R.string.stats_invalid)
                if (f == null) r.frequency.error = getString(R.string.stats_invalid_frequency)
                status.visibility = View.VISIBLE; status.setText(R.string.stats_invalid); return
            }
            values += Statistics.Observation(x, f)
        }
        result = try { Statistics.calculate(values) } catch (_: IllegalArgumentException) { null }
        status.visibility = View.VISIBLE
        if (result == null) { status.setText(R.string.stats_empty); return }
        status.setText(R.string.stats_ready); render()
        if (dismissKeyboard) {
            currentFocus?.windowToken?.let { token ->
                getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.hideSoftInputFromWindow(token, 0)
            }
        }
    }
    private fun number(x: BigDecimal) = display.format(ResultFormatter.format(x, settings.numberFormat))
    private fun dataValue(x: BigDecimal) = display.format(x.stripTrailingZeros().toString())
    private fun resultLines(r: Statistics.Result) = listOf(
        R.string.stats_count to r.count.toString(), R.string.stats_sum to number(r.sum),
        R.string.stats_mean to number(r.mean), R.string.stats_median to number(r.median),
        R.string.stats_mode to r.modes.joinToString("; ", transform = ::number).ifEmpty { getString(R.string.stats_no_mode) },
        R.string.stats_min to number(r.minimum), R.string.stats_max to number(r.maximum),
        R.string.stats_range to number(r.range), R.string.stats_variance to number(r.variance),
        R.string.stats_deviation to number(r.deviation))
    private fun frequencyLine(f: Statistics.Frequency) = getString(R.string.stats_frequency_line,
        dataValue(f.value), f.count.toString(), number(f.relative), number(f.percent), f.cumulative.toString())
    override fun resultsText(): CharSequence? = result?.let { r ->
        resultLines(r).joinToString("\n") { (id, value) -> "${getString(id)}: $value" } + "\n" +
            r.frequencies.joinToString("\n", transform = ::frequencyLine)
    }
    /** Tabella con colonne allineate e scorrimento orizzontale: nessuna cifra tagliata a font grandi. */
    private fun frequencyTable(r: Statistics.Result): View {
        val headers = listOf(R.string.stats_value, R.string.stats_absolute, R.string.stats_relative,
            R.string.stats_percent, R.string.stats_cumulative)
        val short = listOf("xᵢ", "nᵢ", "fᵢ", "%", "Nᵢ")
        val table = TableLayout(this).apply { isStretchAllColumns = true }
        fun row(values: List<String>, heading: Boolean = false) {
            val tr = TableRow(this)
            if (heading) tr.setBackgroundColor(palette.panel)
            values.forEachIndexed { i, value ->
                tr.addView(label(value).apply {
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                    minWidth = dp(48)
                    setPadding(dp(6), dp(10), dp(6), dp(10))
                    if (heading) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    contentDescription = if (heading) getString(headers[i]) else "${getString(headers[i])}: $value"
                    if (heading && android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
                }, TableRow.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            }
            table.addView(tr)
        }
        row(short, true)
        r.frequencies.forEach { f -> row(listOf(dataValue(f.value), f.count.toString(), number(f.relative),
            number(f.percent), f.cumulative.toString())) }
        row(listOf(getString(R.string.stats_total), r.count.toString(), "1", "100", r.count.toString()))
        return HorizontalScrollView(this).apply {
            isFillViewport = true
            isHorizontalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            addView(table, android.widget.FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        }
    }
    private fun render() {
        output.removeAllViews()
        tabs.forEachIndexed { i, b ->
            val key = tabKey(i)
            if (b.key != key) b.bind(key, palette)
            b.isEnabled = result != null
            b.alpha = if (b.isEnabled) 1f else 0.5f
        }
        if (::copy.isInitialized) copy.isEnabled = result != null
        val r = result ?: return
        when (section) {
            0 -> resultLines(r).forEach { (id, value) -> output.addView(label("${getString(id)}: $value")) }
            1 -> output.addView(frequencyTable(r))
            else -> {
                output.addView(label(getString(R.string.stats_bars)))
                val max = r.frequencies.maxOf { it.count }
                r.frequencies.forEach { f ->
                    output.addView(label("${dataValue(f.value)}: ${f.count}"))
                    output.addView(object : View(this) {
                        private val paint = Paint().apply { color = palette.accent }
                        override fun onDraw(canvas: Canvas) { canvas.drawRect(0f, 0f, width * (f.count.toDouble()/max).toFloat(), height.toFloat(), paint) }
                    }.apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(MATCH_PARENT, dp(12)))
                }
                output.addView(label(getString(R.string.stats_pie)), sectionParams())
                if (r.frequencies.size > 12) { output.addView(label(getString(R.string.stats_pie_limit))); return }
                val colors = intArrayOf(0xff0072b2.toInt(),0xffe69f00.toInt(),0xff009e73.toInt(),0xffcc79a7.toInt(),0xffd55e00.toInt(),0xff56b4e9.toInt(),0xff8a6bb8.toInt(),0xff827717.toInt(),0xff616161.toInt(),0xffa6366b.toInt(),0xff29796b.toInt(),0xffa05d32.toInt())
                output.addView(object : View(this) {
                    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                    override fun onDraw(canvas: Canvas) {
                        val size = minOf(width, height).toFloat() - dp(8)
                        val left = (width-size)/2; val top = (height-size)/2
                        val bounds = RectF(left, top, left+size, top+size)
                        var start = -90f
                        r.frequencies.forEachIndexed { i, f ->
                            val sweep = if (i == r.frequencies.lastIndex) 270f-start else 360f*(f.count.toDouble()/r.count).toFloat()
                            paint.color = colors[i]; canvas.drawArc(bounds,start,sweep,true,paint); start += sweep
                        }
                    }
                }.apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(MATCH_PARENT, dp(220)))
                r.frequencies.forEachIndexed { i, f ->
                    val legend = line(); legend.addView(View(this).apply { setBackgroundColor(colors[i]); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(dp(18), dp(18)))
                    legend.addView(label("${dataValue(f.value)}: ${number(f.percent)} %"), weight(gap = true)); output.addView(legend)
                }
            }
        }
    }
}
