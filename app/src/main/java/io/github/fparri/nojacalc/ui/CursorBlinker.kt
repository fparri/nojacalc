package io.github.fparri.nojacalc.ui

import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper

/**
 * Fa lampeggiare il cursore: [redraw] ridisegna il testo con il cursore visibile o no.
 * Mentre si scrive il cursore resta fermo e acceso; riparte a lampeggiare dopo mezzo secondo.
 * Con le animazioni di Android disattivate (accessibilità) resta sempre acceso.
 */
class CursorBlinker(private val redraw: (visible: Boolean) -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private var active = false

    /** Il cursore in questo momento: acceso o spento. */
    var visible = true
        private set

    private val tick = object : Runnable {
        override fun run() {
            visible = !visible
            redraw(visible)
            handler.postDelayed(this, BLINK_MS)
        }
    }

    /** Il testo è cambiato: [hasCursor] dice se c'è un cursore da far lampeggiare. */
    fun restart(hasCursor: Boolean) {
        handler.removeCallbacks(tick)
        visible = true
        active = hasCursor && ValueAnimator.areAnimatorsEnabled()
        if (active) handler.postDelayed(tick, PAUSE_MS)
    }

    fun stop() {
        handler.removeCallbacks(tick)
        if (!visible) {
            visible = true
            redraw(true)
        }
        active = false
    }

    private companion object {
        const val BLINK_MS = 530L
        const val PAUSE_MS = 500L
    }
}
