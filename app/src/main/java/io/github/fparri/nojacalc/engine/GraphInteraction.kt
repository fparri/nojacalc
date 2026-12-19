package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Punto della curva più vicino al dito, espresso sia nel piano sia in pixel. */
data class GraphPointHit(val x: Double, val y: Double, val distancePx: Double)

/** Calcoli geometrici indipendenti da Android per l'interazione con il grafico. */
object GraphInteraction {
    /**
     * Cerca il punto visibile più vicino al tocco, campionando soltanto la fascia orizzontale
     * entro [radiusPx]. Le funzioni non definite o fuori dalla finestra non sono selezionabili.
     * Il costo è limitato a circa 2·r·numeroFunzioni valutazioni e viene usato solo all'inizio
     * di un gesto, non a ogni fotogramma.
     */
    fun nearestVisibleCurvePoint(
        xMin: Double,
        xMax: Double,
        yMin: Double,
        yMax: Double,
        width: Int,
        height: Int,
        touchX: Double,
        touchY: Double,
        radiusPx: Double,
        functions: List<(Double) -> Double>,
    ): GraphPointHit? {
        if (width <= 0 || height <= 0 || functions.isEmpty() ||
            !xMin.isFinite() || !xMax.isFinite() || xMin >= xMax ||
            !yMin.isFinite() || !yMax.isFinite() || yMin >= yMax ||
            !touchX.isFinite() || !touchY.isFinite() || !radiusPx.isFinite() || radiusPx < 0.0
        ) return null

        val first = ceil(max(0.0, touchX - radiusPx)).toInt()
        val last = floor(min(width.toDouble(), touchX + radiusPx)).toInt()
        if (first > last) return null

        val radiusSquared = radiusPx * radiusPx
        var best: GraphPointHit? = null
        var bestSquared = Double.POSITIVE_INFINITY
        for (pixelX in first..last) {
            val x = xMin + pixelX.toDouble() / width * (xMax - xMin)
            val dx = pixelX - touchX
            for (function in functions) {
                val y = try {
                    function(x)
                } catch (_: RuntimeException) {
                    Double.NaN
                }
                if (!y.isFinite() || y < yMin || y > yMax) continue
                val pixelY = height.toDouble() - (y - yMin) / (yMax - yMin) * height
                if (!pixelY.isFinite()) continue
                val dy = pixelY - touchY
                val distanceSquared = dx * dx + dy * dy
                if (distanceSquared < bestSquared) {
                    bestSquared = distanceSquared
                    best = GraphPointHit(x, y, kotlin.math.sqrt(distanceSquared))
                }
            }
        }
        return best?.takeIf { bestSquared <= radiusSquared }
    }

    /** Indice della riga esatta; BigDecimal.compareTo ignora gli zeri decimali finali. */
    fun exactTableRow(values: List<BigDecimal>, x: BigDecimal): Int? =
        values.indexOfFirst { it.compareTo(x) == 0 }.takeIf { it >= 0 }

    /** Riga campionata più vicina a x; non implica che x coincida con il valore della riga. */
    fun nearestTableRow(values: List<BigDecimal>, x: BigDecimal): Int? {
        if (values.isEmpty()) return null
        var bestIndex = 0
        var bestDistance = values[0].subtract(x).abs()
        for (index in 1 until values.size) {
            val distance = values[index].subtract(x).abs()
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return bestIndex
    }
}
