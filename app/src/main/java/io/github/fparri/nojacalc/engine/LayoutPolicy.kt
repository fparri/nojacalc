package io.github.fparri.nojacalc.engine

/** Dimensioni in dp della finestra utilizzabile, non del dispositivo fisico. */
class LayoutPolicy(val width: Int, val height: Int) {
    val historyPane = width >= 840 && height >= 360 &&
        (width <= height || width - CONTENT_MARGINS - HISTORY_WIDTH - HISTORY_GAP >= 600)
    val calculatorWidth = (width - CONTENT_MARGINS - if (historyPane) HISTORY_WIDTH + HISTORY_GAP else 0).coerceAtLeast(0)
    val sideBySide = calculatorWidth >= 600 && width > height
    val contentWidth = if (!sideBySide && width > 600) 600 else null
    val compactHeight = height < 600
    val toolRowHeight = if (sideBySide && height < 480 || !sideBySide && compactHeight) 40 else 48
    val keypadGap = if (compactHeight) 6 else 8
    companion object { const val CONTENT_MARGINS = 32; const val HISTORY_WIDTH = 340; const val HISTORY_GAP = 24 }
}
