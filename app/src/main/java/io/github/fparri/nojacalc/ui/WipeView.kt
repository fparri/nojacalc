package io.github.fparri.nojacalc.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * Cancellazione di AC come su una lavagnetta magnetica: il vecchio contenuto del display sparisce da sinistra
 * a destra. Sta sopra il display e ne mostra una "fotografia" presa prima di cancellare, tagliata sempre più
 * a destra; dove è già passata si vede il display vuoto.
 */
class WipeView(
    context: Context,
    /** Colore sotto la fotografia (lo sfondo del display), così il display nuovo non si vede in trasparenza. */
    private val background: Int,
    /** Margine da lasciare scoperto (il bordo del display LCD). */
    private val inset: Float,
) : View(context) {
    private var snapshot: Bitmap? = null
    private var x = 0f
    private val fill = Paint().apply { color = background }
    private var animator: ValueAnimator? = null

    init {
        visibility = INVISIBLE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Fotografa [source] (che ha le stesse dimensioni) e fa partire la cancellazione. */
    fun wipe(source: View) {
        if (!ValueAnimator.areAnimatorsEnabled() || source.width == 0 || source.height == 0 || width == 0) return
        animator?.cancel()
        snapshot = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also { source.draw(Canvas(it)) }
        x = 0f
        visibility = VISIBLE
        animator = ValueAnimator.ofFloat(0f, width.toFloat()).apply {
            duration = 450
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener {
                x = it.animatedValue as Float
                invalidate()
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        visibility = INVISIBLE
                        snapshot?.recycle()
                        snapshot = null
                    }
                },
            )
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val image = snapshot ?: return
        // A destra del punto raggiunto: il vecchio contenuto, ancora da cancellare.
        canvas.save()
        canvas.clipRect(x, inset, width - inset, height - inset)
        canvas.drawRect(x, inset, width - inset, height - inset, fill)
        canvas.drawBitmap(image, 0f, 0f, null)
        canvas.restore()
    }
}
