package io.github.fparri.nojacalc.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import io.github.fparri.nojacalc.R
import io.github.fparri.nojacalc.engine.CalcError
import kotlin.math.max
import kotlin.math.roundToInt

/** Utilità di disegno e layout condivise dalle schermate (nessuna libreria). */

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

/** dp e sp in pixel con la virgola, per le viste disegnate a mano. */
fun Context.dpF(value: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

fun Context.spF(value: Float): Float = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

fun roundedDrawable(color: Int, radius: Float) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = radius
}

/** Effetto ripple del colore indicato (trasparente), senza sfondo. */
fun rippleDrawable(color: Int, radius: Float): Drawable =
    RippleDrawable(ColorStateList.valueOf(rippleColor(color)), null, roundedDrawable(Color.WHITE, radius))

fun rippleColor(color: Int): Int = Color.argb(40, Color.red(color), Color.green(color), Color.blue(color))

/** Edge-to-edge: il contenuto passa sotto le barre di sistema, che restano trasparenti. */
@Suppress("DEPRECATION")
fun Activity.setupEdgeToEdge() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        window.setDecorFitsSystemWindows(false)
    } else {
        // Icone scure sulle barre solo con i colori chiari (Classica è sempre scura).
        val light = Schemes.of(this, Settings(this).colorTheme).light
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (light) {
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags
    }
}

/** Schermo sempre acceso se scelto nel menu ⋮ (vale per tutte le schermate dell'app). */
fun Activity.applyKeepScreenOn() {
    if (Settings(this).keepScreenOn) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

/** Spazio occupato da barre di sistema e notch: sinistra, sopra, destra, sotto. */
@Suppress("DEPRECATION")
fun systemBarInsets(insets: WindowInsets): IntArray {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        return intArrayOf(i.left, i.top, i.right, i.bottom)
    }
    val result = intArrayOf(
        insets.systemWindowInsetLeft,
        insets.systemWindowInsetTop,
        insets.systemWindowInsetRight,
        insets.systemWindowInsetBottom,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        insets.displayCutout?.let { cutout ->
            result[0] = max(result[0], cutout.safeInsetLeft)
            result[1] = max(result[1], cutout.safeInsetTop)
            result[2] = max(result[2], cutout.safeInsetRight)
            result[3] = max(result[3], cutout.safeInsetBottom)
        }
    }
    return result
}

/** Imposta come padding lo spazio di barre e notch più un margine fisso. */
fun View.padForSystemBars(horizontal: Int, vertical: Int) {
    setOnApplyWindowInsetsListener { view, insets ->
        val bars = systemBarInsets(insets)
        view.setPadding(bars[0] + horizontal, bars[1] + vertical, bars[2] + horizontal, bars[3] + vertical)
        insets
    }
}

/** Nomi delle funzioni che cambiano con la lingua (MCD e mcm in italiano), per [io.github.fparri.nojacalc.engine.DisplayFormatter]. */
fun Context.localFunctionNames(): Map<String, String> = mapOf(
    "gcd" to getString(R.string.fn_gcd),
    "lcm" to getString(R.string.fn_lcm),
)

/** Copia [text] negli appunti; prima di Android 13 conferma con un messaggio (dopo lo fa il sistema). */
fun Activity.copyText(label: String, text: CharSequence) {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    // Quello che copiamo noi non va riproposto come chip quando si torna nella calcolatrice.
    clipboard.primaryClipDescription?.timestamp?.let { Settings(this).lastClipTime = it }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }
}

/** Messaggio da mostrare per un errore di calcolo. */
fun errorMessage(error: CalcError): Int = when (error) {
    CalcError.DIVISION_BY_ZERO -> R.string.error_division_by_zero
    CalcError.UNDEFINED -> R.string.error_undefined
    CalcError.OVERFLOW -> R.string.error_overflow
    CalcError.TOO_COMPLEX -> R.string.error_too_complex
    CalcError.NOT_RATIONAL -> R.string.error_not_rational
    CalcError.SYNTAX -> R.string.error_syntax
    CalcError.NO_SOLUTION -> R.string.error_no_solution
    CalcError.REMAINDER -> R.string.error_remainder
}

/**
 * Sfondo di una casella: tonale e arrotondata; se selezionata è evidenziata con il bordo d'accento,
 * se contiene un errore ha il bordo rosso.
 */
fun Context.cellBackground(palette: Palette, selected: Boolean, error: Boolean): Drawable {
    val shape = GradientDrawable().apply {
        setColor(if (selected) palette.selectedContainer else palette.container)
        cornerRadius = dp(16).toFloat()
        when {
            error -> setStroke(dp(2), palette.error)
            selected -> setStroke(dp(2), palette.accent)
        }
    }
    return RippleDrawable(ColorStateList.valueOf(rippleColor(palette.onBackground)), shape, null)
}

/** Intestazione per TalkBack: si può saltare da una all'altra (da Android 9). */
fun View.markAsHeading() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
}

/** Nome dell'azione del tocco letto da TalkBack ("tocca due volte per [label]"). */
fun View.clickLabel(label: String) {
    accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, label))
        }
    }
}

/** Piccola intestazione colorata di un gruppo in un elenco (giorni della cronologia, unità anglosassoni). */
fun Context.groupHeading(text: CharSequence, color: Int, sidePadding: Int): TextView = TextView(this).apply {
    this.text = text
    textSize = 13f
    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    setTextColor(color)
    setPadding(sidePadding, dp(12), sidePadding, dp(2))
    markAsHeading()
}

/** Finestra corrente, incluse le variazioni di multi-window; fallback alla configurazione su API 26–29. */
fun Activity.layoutPolicy(): io.github.fparri.nojacalc.engine.LayoutPolicy {
    val config = resources.configuration
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val metrics = windowManager.currentWindowMetrics
        val inset = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val density = resources.displayMetrics.density
        val w = ((metrics.bounds.width() - inset.left - inset.right) / density).roundToInt()
        val h = ((metrics.bounds.height() - inset.top - inset.bottom) / density).roundToInt()
        if (w > 0 && h > 0) return io.github.fparri.nojacalc.engine.LayoutPolicy(w, h)
    }
    return io.github.fparri.nojacalc.engine.LayoutPolicy(config.screenWidthDp, config.screenHeightDp)
}

/** Spazi e testo dei campi comuni: pochi valori, non un nuovo framework. */
object UiMetrics {
    const val GAP = 8
    const val SECTION = 16
    const val CONTROL = 48
    const val FIELD_SP = 18f
    const val LABEL_SP = 16f
}

/** Misura naturale di un controllo prima del layout (incluse icone, padding e font di sistema). */
fun View.naturalWidth(): Int {
    measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
    return measuredWidth
}

/** Su finestre eccezionalmente strette consente comunque di raggiungere tutti i chip. */
fun Context.settingsStrip(content: View): android.widget.HorizontalScrollView = android.widget.HorizontalScrollView(this).apply {
    isFillViewport = false
    isHorizontalScrollBarEnabled = true
    isScrollbarFadingEnabled = false
    addView(content, android.widget.FrameLayout.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
        android.view.ViewGroup.LayoutParams.WRAP_CONTENT))
}
