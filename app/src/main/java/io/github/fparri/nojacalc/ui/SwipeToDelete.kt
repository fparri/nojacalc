package io.github.fparri.nojacalc.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Contenitore di una voce che si elimina trascinandola verso sinistra (come nelle notifiche).
 * Oltre un terzo della larghezza la voce esce e si chiama [onDelete]; altrimenti torna al suo posto.
 * Il trascinamento verticale resta allo scorrimento dell'elenco; tocchi e pressioni lunghe passano alla voce.
 */
class SwipeToDelete(context: Context, private val onDelete: () -> Unit) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false

    private val content: View? get() = if (childCount > 0) getChildAt(0) else null

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (dx < -slop && abs(dx) > abs(dy) * 1.5f) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    content?.cancelLongPress()
                    return true
                }
            }
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val view = content ?: return false
        if (!dragging) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                downX = event.x
                downY = event.y
                return true
            }
            if (event.actionMasked == MotionEvent.ACTION_MOVE && event.x - downX < -slop && abs(event.x - downX) > abs(event.y - downY) * 1.5f) {
                dragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
            } else {
                return true
            }
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.x - downX).coerceAtMost(0f)
                view.translationX = dx
                view.alpha = 1f - (abs(dx) / width).coerceIn(0f, 0.7f)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                if (event.actionMasked == MotionEvent.ACTION_UP && -view.translationX > width / 3f) {
                    view.animate().translationX(-width.toFloat()).alpha(0f).setDuration(150).withEndAction(onDelete).start()
                } else {
                    view.animate().translationX(0f).alpha(1f).setDuration(200).start()
                }
            }
        }
        return true
    }
}
