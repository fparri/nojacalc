package io.github.fparri.nojacalc.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import io.github.fparri.nojacalc.R
import io.github.fparri.nojacalc.engine.CalculatorSession
import io.github.fparri.nojacalc.engine.DisplayFormatter
import io.github.fparri.nojacalc.engine.HistoryDays
import io.github.fparri.nojacalc.engine.HistoryEntry
import io.github.fparri.nojacalc.engine.NumberFormat
import io.github.fparri.nojacalc.engine.ResultFormatter
import io.github.fparri.nojacalc.engine.EvalResult
import io.github.fparri.nojacalc.engine.SolutionFormatter
import java.text.DateFormat
import java.util.Date

/**
 * Cronologia della calcolatrice: il dialogo (telefoni) e il pannello fisso (schermi larghi), con le voci divise
 * per giorno. [onChanged] salva e ridisegna dopo un'eliminazione; [onUsed] ridisegna dopo che una voce è stata
 * ripresa o inserita nel calcolo.
 */
class HistoryList(
    private val activity: Activity,
    private val palette: Palette,
    private val session: CalculatorSession,
    private val formatter: () -> DisplayFormatter,
    private val numberFormat: () -> NumberFormat,
    private val spoken: (CharSequence) -> String,
    private val onChanged: () -> Unit,
    private val onUsed: () -> Unit,
) {
    /** Elenco del pannello fisso (solo sugli schermi larghi) e la cronologia che mostra. */
    private var pane: LinearLayout? = null
    private var shownHistory: List<HistoryEntry>? = null
    private var shownFormat: NumberFormat? = null
    private var shownDay: java.time.LocalDate? = null

    /** Elenco nel dialogo aperto, per aggiornarlo dopo un'eliminazione. */
    private var dialogList: LinearLayout? = null
    private var dialogClose: () -> Unit = {}

    private fun dp(value: Int) = activity.dp(value)

    @Suppress("DEPRECATION")
    private fun announceCleared() = activity.window.decorView.announceForAccessibility(getString(R.string.announce_history_cleared))

    private fun getString(id: Int, vararg args: Any): String = activity.getString(id, *args)

    fun showDialog() {
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, dp(8))
        }
        var dialog: AlertDialog? = null
        dialogClose = { dialog?.dismiss() }
        dialogList = list
        fillHistory(list)
        val builder = AlertDialog.Builder(activity)
            .setTitle(R.string.history)
            .setView(ScrollView(activity).apply { addView(list) })
            .setPositiveButton(R.string.close, null)
        if (session.history.isNotEmpty()) {
            builder.setNeutralButton(R.string.clear_history) { _, _ ->
                session.clearHistory()
                announceCleared()
                onChanged()
            }
        }
        dialog = builder.show()
        dialog.setOnDismissListener {
            dialogList = null
            dialogClose = {}
        }
    }

    /** Pannello della cronologia per gli schermi larghi: titolo, "Cancella" e l'elenco dei calcoli. */
    fun buildPane(): View {
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(palette.panel, dp(28).toFloat())
            setPadding(0, dp(12), 0, dp(12))
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), 0, dp(12), 0)
        }
        header.addView(
            TextView(activity).apply {
                setText(R.string.history)
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.onBackground)
                isFocusable = true
                markAsHeading()
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
        )
        header.addView(
            TextView(activity).apply {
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
                    announceCleared()
                    onChanged()
                }
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, dp(48)),
        )
        box.addView(header, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        box.addView(ScrollView(activity).apply { addView(list) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        pane = list
        shownHistory = null
        box.isFocusable = true
        return box
    }

    /** Aggiorna il pannello della cronologia solo quando la cronologia cambia. */
    fun renderPane() {
        val list = pane ?: return
        val history = session.history
        val format = numberFormat()
        val day = java.time.LocalDate.now()
        if (history === shownHistory && format == shownFormat && day == shownDay) return
        shownHistory = history
        shownFormat = format
        shownDay = day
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
                TextView(activity).apply {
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
        else -> DateFormat.getDateInstance(DateFormat.MEDIUM, activity.resources.configuration.locales[0]).format(Date(time))
    }

    private fun dayHeader(text: String) = activity.groupHeading(text, palette.accent, dp(24))

    /** Il risultato di una voce come si mostra: nel formato scelto, oppure "3 resto 2". */
    private fun historyResult(entry: HistoryEntry): String {
        val remainder = entry.remainder
        if (remainder != null) return getString(R.string.quotient_remainder, formatter().format(entry.result), formatter().format(remainder))
        entry.raw?.toBigDecimalOrNull()?.let { value ->
            return SolutionFormatter(formatter(), numberFormat()).calculator(EvalResult.Success(value, entry.exact, entry.rootOf, entry.piMultiple), false).first
        }
        if (numberFormat() == NumberFormat.Normal) return formatter().format(entry.result)
        val value = entry.result.toBigDecimalOrNull() ?: return formatter().format(entry.result)
        return formatter().format(ResultFormatter.format(value, numberFormat()))
    }

    private fun relation(entry: HistoryEntry): String {
        if (entry.remainder != null) return "="
        val raw = entry.raw?.toBigDecimalOrNull() ?: return "≈"
        return if (SolutionFormatter(formatter(), numberFormat()).calculator(EvalResult.Success(raw, entry.exact, entry.rootOf, entry.piMultiple), false).second) "=" else "≈"
    }

    private fun historyItem(entry: HistoryEntry): View {
        val expressionText = formatter().format(entry.expression)
        val angleLabel = entry.angle?.takeIf { entry.usesAngle }?.let {
            if (it == io.github.fparri.nojacalc.engine.AngleUnit.DEGREES) "DEG" else "RAD"
        }
        val resultText = historyResult(entry)
        val item = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            setPadding(dp(12), dp(4), dp(12), dp(4))
            setBackgroundColor(palette.panel)
        }
        fun part(text: CharSequence, size: Float, color: Int, label: Int, spokenText: String, onClick: () -> Unit) = TextView(activity).apply {
            this.text = text
            textSize = size
            minHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            setTextColor(color)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = rippleDrawable(palette.onBackground, dp(12).toFloat())
            contentDescription = spokenText
            setOnClickListener {
                onClick()
                onUsed()
                dialogClose()
            }
            setOnLongClickListener {
                showHistoryMenu(this, entry, expressionText, resultText)
                true
            }
            accessibilityDelegate = historyActions(getString(label), entry, expressionText, resultText)
        }
        item.addView(
            part(
                operatorSpans(periodSpans(listOfNotNull(angleLabel, expressionText).joinToString(" · ")), palette.symbol), 15f, palette.onBackgroundVariant,
                R.string.edit_calculation, listOfNotNull(angleLabel,spoken(expressionText)).joinToString(" "),
            ) { session.editHistory(entry) },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
        item.addView(
            part(periodSpans("${relation(entry)} $resultText"), 24f, palette.onBackground, R.string.insert_result, spoken("${relation(entry)} $resultText")) {
                session.useHistoryValue(entry)
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
        )
        return SwipeToDelete(activity) { deleteHistory(entry) }.apply { addView(item) }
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
                R.id.action_copy -> true.also { activity.copyText(getString(R.string.app_name), "$expression ${relation(entry)} $result") }
                R.id.action_share -> true.also { share("$expression ${relation(entry)} $result") }
                R.id.action_delete -> true.also { deleteHistory(entry) }
                else -> super.performAccessibilityAction(host, action, args)
            }
        }

    private fun showHistoryMenu(anchor: View, entry: HistoryEntry, expression: String, result: String) {
        PopupMenu(activity, anchor).apply {
            menu.add(0, 1, 0, R.string.copy)
            menu.add(0, 2, 1, R.string.share)
            menu.add(0, 3, 2, R.string.delete)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> activity.copyText(getString(R.string.app_name), "$expression ${relation(entry)} $result")
                    2 -> share("$expression ${relation(entry)} $result")
                    else -> deleteHistory(entry)
                }
                true
            }
            show()
        }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        activity.startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun deleteHistory(entry: HistoryEntry) {
        session.removeHistory(entry)
        dialogList?.let(::fillHistory)
        onChanged()
    }
}
