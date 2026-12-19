package io.github.fparri.nojacalc.ui

import android.content.Context
import android.content.SharedPreferences
import io.github.fparri.nojacalc.engine.NumberFormat
import io.github.fparri.nojacalc.engine.Fraction
import io.github.fparri.nojacalc.engine.RationalMath
import io.github.fparri.nojacalc.engine.VARIABLES
import org.json.JSONObject
import java.math.BigDecimal

/**
 * Impostazioni e dati condivisi tra le schermate: colori, formato dei numeri e variabili.
 * Stanno nelle SharedPreferences della calcolatrice, quindi restano tra un avvio e l'altro.
 */
class Settings(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var numberFormat: NumberFormat
        get() = NumberFormat.parse(prefs.getString(KEY_FORMAT, null))
        set(value) = prefs.edit().putString(KEY_FORMAT, value.code).apply()

    /** Colori dell'app (menu ⋮ → Colori). */
    var colorTheme: ColorTheme
        get() = ColorTheme.parse(prefs.getString(KEY_COLORS, null))
        set(value) = prefs.edit().putString(KEY_COLORS, value.code).apply()

    /** Come si scrivono le frazioni su due livelli nella calcolatrice (menu ⋮ → Scrittura delle frazioni). */
    var divisionMakesFraction: Boolean
        get() = prefs.getBoolean(KEY_FRACTION_INPUT, false)
        set(value) = prefs.edit().putBoolean(KEY_FRACTION_INPUT, value).apply()

    /** Schermo sempre acceso finché l'app è aperta (menu ⋮); spento all'inizio. */
    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_ON, value).apply()


    /**
     * Ora (della copia) dell'ultimo testo negli appunti già visto: proposto come chip, troppo vecchio o copiato
     * da questa app. Così ogni testo copiato si propone una volta sola.
     */
    var lastClipTime: Long
        get() = prefs.getLong(KEY_CLIP, 0)
        set(value) = prefs.edit().putLong(KEY_CLIP, value).apply()

    /** Variabili A, B, C, D, X, Y (assenti = 0). */
    var variables: Map<Char, BigDecimal>
        get() = runCatching {
            val json = JSONObject(prefs.getString(KEY_VARIABLES, null) ?: return emptyMap())
            VARIABLES.mapNotNull { name ->
                json.optString(name.toString(), "").toBigDecimalOrNull()?.let { name to it }
            }.toMap()
        }.getOrDefault(emptyMap())
        set(value) { saveVariables(value, emptyMap()) }

    /** Metadati opzionali nello stesso JSON: gli aggiornamenti precedenti leggono ancora A...Y. */
    val variableExact: Map<Char, Fraction>
        get() = runCatching {
            val json = JSONObject(prefs.getString(KEY_VARIABLES, null) ?: return emptyMap())
            val exact = json.optJSONObject("_exact") ?: return emptyMap()
            val values = variables
            VARIABLES.mapNotNull { name ->
                RationalMath.restore(exact.optString(name.toString(), ""), values[name])?.let { name to it }
            }.toMap()
        }.getOrDefault(emptyMap())

    fun saveVariables(values: Map<Char, BigDecimal>, exact: Map<Char, Fraction>) {
        val json = JSONObject()
        val metadata = JSONObject()
        values.forEach { (name, number) ->
            json.put(name.toString(), number.toString())
            exact[name]?.let { metadata.put(name.toString(), RationalMath.encode(it)) }
        }
        json.put("_exact", metadata)
        prefs.edit().putString(KEY_VARIABLES, json.toString()).apply()
    }

    fun storeVariable(name: Char, value: BigDecimal) {
        saveVariables(variables + (name to value), variableExact - name)
    }

    companion object {
        const val NAME = "calculator"
        private const val KEY_FORMAT = "number_format"
        private const val KEY_VARIABLES = "variables"
        private const val KEY_SCREEN_ON = "keep_screen_on"
        private const val KEY_CLIP = "last_clip_time"
        private const val KEY_COLORS = "color_theme"
        private const val KEY_FRACTION_INPUT = "division_makes_fraction"
    }
}
