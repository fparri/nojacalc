package io.github.fparri.nojacalc.ui

import android.content.Context
import io.github.fparri.nojacalc.engine.AngleUnit
import io.github.fparri.nojacalc.engine.CalculatorSession
import io.github.fparri.nojacalc.engine.CalculatorState
import io.github.fparri.nojacalc.engine.HistoryEntry
import io.github.fparri.nojacalc.engine.RationalMath
import org.json.JSONArray
import org.json.JSONObject

/**
 * Salvataggio della calcolatrice nelle SharedPreferences: il calcolo in corso, la cronologia, l'unità degli
 * angoli, le variabili e la scelta "Frazioni". Resta tutto anche chiudendo l'app, come sulle calcolatrici.
 */
class CalculatorStore(context: Context, private val settings: Settings) {
    private val prefs = settings.prefs

    /** La cronologia sta in un file a parte (calculator_history), separato dalle impostazioni. */
    private val historyPrefs = context.getSharedPreferences(HISTORY_FILE, Context.MODE_PRIVATE)

    var asFraction: Boolean
        get() = prefs.getBoolean(PREF_FRACTION, false)
        set(value) = prefs.edit().putBoolean(PREF_FRACTION, value).apply()

    fun restore(): CalculatorSession {
        val saved = runCatching { JSONObject(prefs.getString(PREF_STATE, null) ?: "{}") }.getOrDefault(JSONObject())
        val expression = saved.optString("expression", "")
        val ans = saved.optString("ans", "").toBigDecimalOrNull()
        val calc = CalculatorState(
            expression = expression,
            ans = ans,
            ansExact = RationalMath.restore(saved.optString("ansExact", ""), ans),
            ansRootOf = RationalMath.restoreRoot(saved.optString("ansRootOf", ""), ans),
            ansPiMultiple = RationalMath.restorePi(saved.optString("ansPiMultiple", ""), ans),
            justEvaluated = saved.optBoolean("justEvaluated", false),
            remainder = saved.optString("remainder", "").toBigIntegerOrNull(),
            cursor = saved.optInt("cursor", -1).takeIf { it in 0 until expression.length },
        )
        val angleUnit = prefs.getString(PREF_ANGLE, null)
            ?.let { name -> AngleUnit.entries.firstOrNull { it.name == name } }
            ?: AngleUnit.DEGREES
        return CalculatorSession(
            calc = calc,
            angleUnit = angleUnit,
            inverse = saved.optBoolean("inverse", false),
            history = decodeHistory(loadHistory()),
            lastExpression = saved.optString("lastExpression", "").ifEmpty { null },
            variables = settings.variables,
            variableExact = settings.variableExact,
            deferredPreview = true,
        )
    }

    fun saveState(session: CalculatorSession) {
        val calc = session.calc
        val state = JSONObject()
            .put("expression", calc.expression)
            .put("ans", calc.ans?.toString().orEmpty())
            .put("ansExact", RationalMath.encode(calc.ansExact))
            .put("ansRootOf", RationalMath.encode(calc.ansRootOf))
            .put("ansPiMultiple", RationalMath.encode(calc.ansPiMultiple))
            .put("justEvaluated", calc.justEvaluated)
            .put("cursor", calc.cursor ?: -1)
            .put("remainder", calc.remainder?.toString().orEmpty())
            .put("inverse", session.inverse)
            .put("lastExpression", session.lastExpression.orEmpty())
        prefs.edit().putString(PREF_STATE, state.toString()).apply()
        saveVariables(session)
    }

    fun saveVariables(session: CalculatorSession) {
        settings.saveVariables(session.variables, session.variableExact)
    }

    fun saveHistory(session: CalculatorSession) {
        val array = JSONArray()
        session.history.forEach { entry ->
            val item = JSONObject().put("e", entry.expression).put("r", entry.result).put("t", entry.time)
            entry.remainder?.let { item.put("m", it) }
            entry.raw?.let { item.put("v", it) }
            entry.exact?.let { item.put("q", RationalMath.encode(it)) }
            entry.angle?.let { item.put("a", it.name) }
            entry.rootOf?.let { item.put("root", RationalMath.encode(it)) }
            entry.piMultiple?.let { item.put("pi", RationalMath.encode(it)) }
            array.put(item)
        }
        historyPrefs.edit().putString(PREF_HISTORY, array.toString()).apply()
    }

    /** Cronologia salvata; quella delle versioni precedenti (nel file delle impostazioni) si sposta una volta. */
    private fun loadHistory(): String? {
        historyPrefs.getString(PREF_HISTORY, null)?.let { return it }
        val old = prefs.getString(PREF_HISTORY, null) ?: return null
        historyPrefs.edit().putString(PREF_HISTORY, old).apply()
        prefs.edit().remove(PREF_HISTORY).apply()
        return old
    }

    fun saveAngle(unit: AngleUnit) {
        prefs.edit().putString(PREF_ANGLE, unit.name).apply()
    }

    private fun decodeHistory(json: String?): List<HistoryEntry> {
        if (json == null) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                runCatching {
                    val item = array.getJSONObject(i)
                    val raw = item.optString("v", "").takeIf { it.toBigDecimalOrNull() != null }
                    val value=raw?.toBigDecimalOrNull()
                    HistoryEntry(item.getString("e"), item.getString("r"), item.optLong("t", 0),
                        item.optString("m", "").ifEmpty { null },
                        RationalMath.restore(item.optString("q", ""), value), raw,
                        AngleUnit.entries.firstOrNull { it.name == item.optString("a") },
                        RationalMath.restoreRoot(item.optString("root"),value),
                        RationalMath.restorePi(item.optString("pi"),value))
                }.getOrNull()
            }.take(CalculatorSession.MAX_HISTORY)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREF_ANGLE = "angle_unit"
        const val PREF_HISTORY = "history"
        const val PREF_STATE = "state"
        const val PREF_FRACTION = "fraction_main"
        const val HISTORY_FILE = "calculator_history"
    }
}
