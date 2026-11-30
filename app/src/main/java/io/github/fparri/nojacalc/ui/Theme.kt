package io.github.fparri.nojacalc.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import io.github.fparri.nojacalc.R

/**
 * Colori dell'app scelti dal menu ⋮ → Colori. Corallo e azzurro hanno una versione chiara e una scura;
 * "Classica" imita una calcolatrice vera (corpo grafite, display LCD) ed è sempre uguale.
 */
enum class ColorTheme(val code: String) {
    CORAL("coral"),
    BLUE("blue"),
    CLASSIC("classic");

    companion object {
        val DEFAULT = CORAL

        /** "system" (i colori dinamici delle versioni precedenti) diventa Classica, con la stessa icona grafite. */
        fun parse(code: String?): ColorTheme = when (code) {
            "system" -> CLASSIC
            else -> entries.firstOrNull { it.code == code } ?: DEFAULT
        }
    }
}

/**
 * Ruoli di colore nello stile di Material 3: sfondo, testo, contenitori e colore d'accento,
 * con il colore del contenuto per ogni contenitore.
 */
data class ColorScheme(
    val background: Int,
    val onBackground: Int,
    val onBackgroundVariant: Int,
    /** Contenitori: pannello scientifico, schede dei risultati, caselle. */
    val panel: Int,
    val accent: Int,
    val onAccent: Int,
    val error: Int,
    /** Bordi sottili (chip, separatori). */
    val outline: Int,
    val number: Int,
    val operator: Int,
    val onOperator: Int,
    val clear: Int,
    val onClear: Int,
    /** + − × ÷ nelle espressioni scritte (display, cronologia). */
    val symbol: Int = accent,
    val equals: Int = accent,
    val onEquals: Int = onAccent,
    /** ⌫ colorato come AC (Classica) invece che come le cifre. */
    val backspaceAsClear: Boolean = false,
    /** Display: senza [displayOutline] è lo sfondo stesso; con il bordo è un riquadro (LCD). */
    val display: Int = background,
    val onDisplay: Int = onBackground,
    val onDisplayVariant: Int = onBackgroundVariant,
    val displayError: Int = error,
    val displayOutline: Int? = null,
    /** Barre di sistema con icone scure. */
    val light: Boolean = true,
)

/** Le tavolozze: corallo e azzurro chiare e scure, Classica unica. */
object Schemes {
    private fun c(hex: Long) = hex.toInt()

    val coralLight = ColorScheme(
        background = c(0xFFFFF8F6), onBackground = c(0xFF231917), onBackgroundVariant = c(0xFF534341),
        panel = c(0xFFFCEAE5), accent = c(0xFFB8432E), onAccent = c(0xFFFFFFFF), error = c(0xFFBA1A1A),
        outline = c(0xFFD8C2BD), number = c(0xFFF3E1DC), operator = c(0xFFFFDAD0), onOperator = c(0xFF5A1C0F),
        clear = c(0xFFFFE58A), onClear = c(0xFF3D2D00),
    )
    val coralDark = ColorScheme(
        background = c(0xFF1A110F), onBackground = c(0xFFF1DFDA), onBackgroundVariant = c(0xFFD8C2BD),
        panel = c(0xFF271D1B), accent = c(0xFFFFB4A3), onAccent = c(0xFF5F1608), error = c(0xFFFFB4AB),
        outline = c(0xFF534341), number = c(0xFF3A2E2B), operator = c(0xFF5D3F37), onOperator = c(0xFFFFDAD0),
        clear = c(0xFF574400), onClear = c(0xFFFFE08A), light = false,
    )
    val blueLight = ColorScheme(
        background = c(0xFFF7F9FF), onBackground = c(0xFF181C22), onBackgroundVariant = c(0xFF43474E),
        panel = c(0xFFE9EEF7), accent = c(0xFF1F63B8), onAccent = c(0xFFFFFFFF), error = c(0xFFBA1A1A),
        outline = c(0xFFC3C6CF), number = c(0xFFDFE3EC), operator = c(0xFFD3E4FF), onOperator = c(0xFF0B3A66),
        clear = c(0xFFFFE07A), onClear = c(0xFF3D2D00),
    )
    val blueDark = ColorScheme(
        background = c(0xFF10141A), onBackground = c(0xFFE0E2EA), onBackgroundVariant = c(0xFFC3C6CF),
        panel = c(0xFF1C2026), accent = c(0xFFA2C9FF), onAccent = c(0xFF00315C), error = c(0xFFFFB4AB),
        outline = c(0xFF43474E), number = c(0xFF31353C), operator = c(0xFF2B4A6F), onOperator = c(0xFFD3E4FF),
        clear = c(0xFF574400), onClear = c(0xFFFFE08A), light = false,
    )

    /** Calcolatrice vera: corpo grafite, display LCD verde-grigio, AC e ⌫ arancioni, = chiaro, INV giallo. */
    val classic = ColorScheme(
        background = c(0xFF2A2C30), onBackground = c(0xFFF2F2F0), onBackgroundVariant = c(0xFFB4B7BC),
        panel = c(0xFF33363B), accent = c(0xFFF2C230), onAccent = c(0xFF3A2C00), error = c(0xFFFFB4AB),
        outline = c(0xFF5A5E66), number = c(0xFF3B3E44), operator = c(0xFF50545B), onOperator = c(0xFFFFFFFF),
        clear = c(0xFFE2702D), onClear = c(0xFFFFFFFF), symbol = c(0xFF9A4A1C),
        equals = c(0xFFD9DAD4), onEquals = c(0xFF1E1F22), backspaceAsClear = true,
        display = c(0xFFC7CFBD), onDisplay = c(0xFF1F2419), onDisplayVariant = c(0xFF4A5242),
        displayError = c(0xFF8C1D18), displayOutline = c(0xFF8E9784), light = false,
    )

    fun of(context: Context, theme: ColorTheme): ColorScheme {
        val night = context.isNightMode()
        return when (theme) {
            ColorTheme.CORAL -> if (night) coralDark else coralLight
            ColorTheme.BLUE -> if (night) blueDark else blueLight
            ColorTheme.CLASSIC -> classic
        }
    }
}

fun Context.isNightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

/** I colori in uso, presi dalla scelta salvata nelle impostazioni. */
class Palette(context: Context, val theme: ColorTheme = Settings(context).colorTheme) {
    private val scheme = Schemes.of(context, theme)
    val background = scheme.background
    val onBackground = scheme.onBackground
    val onBackgroundVariant = scheme.onBackgroundVariant
    val panel = scheme.panel
    val accent = scheme.accent
    val onAccent = scheme.onAccent
    val error = scheme.error
    val outline = scheme.outline
    val symbol = scheme.symbol
    val display = scheme.display
    val onDisplay = scheme.onDisplay
    val onDisplayVariant = scheme.onDisplayVariant
    val displayError = scheme.displayError
    val displayOutline = scheme.displayOutline

    /** Contenitore tonale (tasti numerici, caselle) e contenitore evidenziato (operatori, selezione). */
    val container = scheme.number
    val selectedContainer = scheme.operator
    val onSelectedContainer = scheme.onOperator

    /** Colore di sfondo e colore del contenuto per un tasto. */
    fun forKey(key: PadKey): Pair<Int, Int> = when (key.style) {
        KeyStyle.Number -> scheme.number to onBackground
        KeyStyle.Operator -> scheme.operator to scheme.onOperator
        KeyStyle.Clear -> scheme.clear to scheme.onClear
        KeyStyle.Equals -> scheme.equals to scheme.onEquals
        KeyStyle.Backspace -> if (scheme.backspaceAsClear) scheme.clear to scheme.onClear else scheme.number to onBackground
        KeyStyle.Function -> android.graphics.Color.TRANSPARENT to onBackground
        // Interruttori e schede: pieni con il colore d'accento se attivi, tonali se no.
        KeyStyle.Toggle -> if (key.active) accent to onAccent else scheme.number to onBackgroundVariant
    }
}

/**
 * Tema della finestra corrispondente ai colori scelti (sfondo, accento dei dialoghi e dei menu).
 * Va chiamato prima di super.onCreate().
 */
fun Activity.applyColorTheme() {
    setTheme(
        when (Settings(this).colorTheme) {
            ColorTheme.CORAL -> R.style.Theme_Calcolatrice_Coral
            ColorTheme.BLUE -> R.style.Theme_Calcolatrice_Blue
            ColorTheme.CLASSIC -> R.style.Theme_Calcolatrice_Classic
        },
    )
}

/**
 * Icona dell'app sulla schermata Home: corallo, azzurra o grafite (Classica). Il manifest
 * dichiara un activity-alias della stessa schermata per ogni icona; se ne tiene attivo uno solo.
 */
object LauncherIcon {
    private const val CORAL = "io.github.fparri.nojacalc.IconCoral"
    private const val BLUE = "io.github.fparri.nojacalc.IconBlue"
    private const val GRAPHITE = "io.github.fparri.nojacalc.IconGraphite"
    private val ALL = listOf(CORAL, BLUE, GRAPHITE)

    private fun aliasFor(theme: ColorTheme) = when (theme) {
        ColorTheme.CORAL -> CORAL
        ColorTheme.BLUE -> BLUE
        ColorTheme.CLASSIC -> GRAPHITE
    }

    /** True se scegliendo [theme] l'icona sulla Home cambierebbe. */
    fun changes(context: Context, theme: ColorTheme): Boolean = !isEnabled(context, aliasFor(theme))

    /** Attiva l'icona di [theme] e spegne le altre (prima si accende la nuova: non resta mai senza icona). */
    fun apply(context: Context, theme: ColorTheme) {
        val wanted = aliasFor(theme)
        set(context, wanted, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        ALL.filter { it != wanted }.forEach { set(context, it, PackageManager.COMPONENT_ENABLED_STATE_DISABLED) }
    }

    private fun isEnabled(context: Context, alias: String): Boolean {
        val state = context.packageManager.getComponentEnabledSetting(ComponentName(context, alias))
        // Stato predefinito: quello del manifest (attiva solo l'icona corallo).
        return when (state) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> alias == CORAL
            else -> false
        }
    }

    private fun set(context: Context, alias: String, state: Int) {
        val component = ComponentName(context, alias)
        if (context.packageManager.getComponentEnabledSetting(component) == state) return
        context.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
}
