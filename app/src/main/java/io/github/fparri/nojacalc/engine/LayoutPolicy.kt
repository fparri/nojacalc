package io.github.fparri.nojacalc.engine

/** Dimensioni in dp della finestra utilizzabile, non del dispositivo fisico. */
class LayoutPolicy(val width: Int, val height: Int) {
    val sideBySide = width >= 600 && width > height
    val historyPane = width >= 840 && height >= 360
    val contentWidth = if (!sideBySide && width > 600) 600 else null
    val compactHeight = height < 600
    val toolRowHeight = if (sideBySide && height < 480 || !sideBySide && compactHeight) 40 else 48
    val keypadGap = if (compactHeight) 6 else 8
    companion object { const val HISTORY_WIDTH = 340 }
}
