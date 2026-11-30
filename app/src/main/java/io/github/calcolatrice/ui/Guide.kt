package io.github.calcolatrice.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.calcolatrice.R
import kotlin.math.min

/** Un passo della guida: il fumetto indica [target] e spiega che cosa fa. */
class GuideStep(val target: View, val text: String)

/**
 * Guida al primo avvio: lo schermo si scurisce tranne il comando spiegato, con un fumetto sopra o sotto.
 * "Salta" la chiude subito; "Avanti" passa al passo successivo. Con TalkBack si legge solo il fumetto.
 */
@SuppressLint("ViewConstructor")
class GuideOverlay(
    context: Context,
    private val palette: Palette,
    private val steps: List<GuideStep>,
    /** Il resto della schermata, nascosto a TalkBack mentre la guida è aperta. */
    private val behind: View,
    private val onClose: () -> Unit,
) : FrameLayout(context) {
    private var index = 0
    private val hole = RectF()
    private val scrim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 0, 0, 0) }
    private val bubbleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.panel }
    private val path = Path()
    private val radius = context.dp(16).toFloat()

    private val message = TextView(context).apply {
        textSize = 17f
        setTextColor(palette.onBackground)
        setLineSpacing(0f, 1.15f)
    }
    private val counter = TextView(context).apply {
        textSize = 14f
        setTextColor(palette.onBackgroundVariant)
        gravity = Gravity.CENTER
    }
    private val next = textButton(context.getString(R.string.guide_next)) { advance() }
    private val bubble = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedDrawable(palette.panel, context.dp(20).toFloat())
        elevation = context.dp(6).toFloat()
        val pad = context.dp(20)
        setPadding(pad, pad, pad, context.dp(8))
        addView(message, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        buttons.addView(textButton(context.getString(R.string.guide_skip)) { close() }, LinearLayout.LayoutParams(WRAP_CONTENT, context.dp(48)))
        buttons.addView(counter, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        buttons.addView(next, LinearLayout.LayoutParams(WRAP_CONTENT, context.dp(48)))
        addView(buttons, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(8) })
    }

    init {
        isClickable = true // i tocchi non arrivano alla calcolatrice sotto
        setWillNotDraw(false)
        addView(bubble, LayoutParams(LayoutParams.MATCH_PARENT, WRAP_CONTENT))
        behind.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        show()
    }

    private fun textButton(text: String, onClick: () -> Unit) = TextView(context).apply {
        this.text = text
        textSize = 15f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(palette.accent)
        gravity = Gravity.CENTER
        setPadding(context.dp(16), 0, context.dp(16), 0)
        background = rippleDrawable(palette.accent, context.dp(24).toFloat())
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun advance() {
        if (index + 1 >= steps.size) close() else {
            index++
            show()
        }
    }

    private fun close() {
        behind.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_AUTO
        (parent as? android.view.ViewGroup)?.removeView(this)
        onClose()
    }

    private fun show() {
        val step = steps[index]
        message.text = step.text
        counter.text = context.getString(R.string.guide_counter, index + 1, steps.size)
        next.setText(if (index + 1 == steps.size) R.string.guide_done else R.string.guide_next)
        requestLayout()
        invalidate()
        post {
            message.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
            message.announceForAccessibility(step.text)
        }
    }

    /** Il riquadro del comando spiegato, nelle coordinate della guida. */
    private fun targetRect(): RectF {
        val target = steps[index].target
        val mine = IntArray(2).also(::getLocationInWindow)
        val its = IntArray(2).also(target::getLocationInWindow)
        val margin = context.dp(6).toFloat()
        val left = (its[0] - mine[0]).toFloat()
        val top = (its[1] - mine[1]).toFloat()
        return RectF(left - margin, top - margin, left + target.width + margin, top + target.height + margin)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        hole.set(targetRect())
        val side = context.dp(24)
        val maxWidth = context.dp(420)
        val width = min(r - l - 2 * side, maxWidth)
        bubble.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(b - t, MeasureSpec.AT_MOST))
        val gap = context.dp(14)
        val below = hole.centerY() < (b - t) / 2f
        val top = if (below) hole.bottom.toInt() + gap else hole.top.toInt() - gap - bubble.measuredHeight
        val left = ((r - l) - width) / 2
        val clampedTop = top.coerceIn(context.dp(8), (b - t) - bubble.measuredHeight - context.dp(8))
        bubble.layout(left, clampedTop, left + width, clampedTop + bubble.measuredHeight)
    }

    override fun onDraw(canvas: Canvas) {
        path.reset()
        path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        path.addRoundRect(hole, radius, radius, Path.Direction.CW)
        canvas.drawPath(path, scrim)
        // Punta del fumetto verso il comando.
        val x = hole.centerX().coerceIn(bubble.left + radius * 2, bubble.right - radius * 2)
        val size = context.dp(10).toFloat()
        path.reset()
        if (bubble.top > hole.bottom) {
            path.moveTo(x - size, bubble.top + 1f)
            path.lineTo(x, bubble.top - size)
            path.lineTo(x + size, bubble.top + 1f)
        } else {
            path.moveTo(x - size, bubble.bottom - 1f)
            path.lineTo(x, bubble.bottom + size)
            path.lineTo(x + size, bubble.bottom - 1f)
        }
        path.close()
        canvas.drawPath(path, bubbleFill)
    }
}
