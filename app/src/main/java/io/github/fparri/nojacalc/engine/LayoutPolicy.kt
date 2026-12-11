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
    /** Larghezza del pannello di uno strumento (senza la cronologia della calcolatrice). */
    val sheetSideBySide = width > height && width - CONTENT_MARGINS >= 600
    val sheetWidth = if (sheetSideBySide) (width - CONTENT_MARGINS - 16) / 2 else
        minOf(width - CONTENT_MARGINS, 600).coerceAtLeast(0)

    companion object {
        const val CONTENT_MARGINS = 32; const val HISTORY_WIDTH = 340; const val HISTORY_GAP = 24
        /** Tutte le larghezze nella stessa unità, incluse le spaziature. */
        fun toolbarFits(available: Int, vararg widths: Int): Boolean = widths.sum() <= available
        /** Riserva una tastiera utilizzabile, senza esaurire l'editor. Finestra molto bassa: fallback compatto. */
        fun sheetKeyboardHeight(available: Int, preferred: Int): Int =
            minOf(preferred, available * 53 / 100).coerceAtLeast(0)
    }
}
