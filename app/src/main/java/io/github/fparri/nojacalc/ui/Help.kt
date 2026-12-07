package io.github.fparri.nojacalc.ui

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.github.fparri.nojacalc.R

/** Le sezioni della guida, una per schermata; i testi sono nei file help.xml delle risorse (tools/help_content.py). */
enum class HelpSection(val title: Int, val texts: Int) {
    CALCULATOR(R.string.calculator, R.array.help_calculator),
    EQUATIONS(R.string.equations, R.array.help_equations),
    GEOMETRY(R.string.geometry, R.array.help_geometry),
    FUNCTIONS(R.string.functions, R.array.help_functions),
    UNITS(R.string.units, R.array.help_units),
    STATISTICS(R.string.statistics, R.array.help_statistics),
}

/**
 * Guida dell'icona "?": tutte le sezioni in un solo elenco da scorrere, che comincia da quella della
 * schermata da cui la si chiede. I titoli sono intestazioni per TalkBack, così si salta da una all'altra.
 */
fun Activity.showHelp(palette: Palette, current: HelpSection) {
    val list = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(4), dp(24), dp(16))
    }
    for (section in listOf(current) + HelpSection.entries.filter { it != current }) {
        val heading = TextView(this).apply {
            setText(section.title)
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(palette.accent)
            setPadding(0, if (list.childCount == 0) 0 else dp(28), 0, dp(4))
            markAsHeading()
        }
        list.addView(heading, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        resources.getStringArray(section.texts).toList().chunked(2).forEach { (title, text) ->
            list.addView(
                TextView(this).apply {
                    this.text = title
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(palette.onBackground)
                    setPadding(0, dp(12), 0, dp(2))
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
            )
            list.addView(
                TextView(this).apply {
                    this.text = text
                    textSize = 15f
                    setTextColor(palette.onBackgroundVariant)
                    setLineSpacing(0f, 1.15f)
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
            )
        }
    }
    AlertDialog.Builder(this)
        .setTitle(R.string.help)
        .setView(ScrollView(this).apply { addView(list) })
        .setPositiveButton(R.string.close, null)
        .show()
}
