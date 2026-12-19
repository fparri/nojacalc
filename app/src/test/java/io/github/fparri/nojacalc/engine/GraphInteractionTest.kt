package io.github.fparri.nojacalc.engine

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class GraphInteractionTest {
    @Test fun findsVisibleParabolaNearFinger() {
        val hit = GraphInteraction.nearestVisibleCurvePoint(
            -5.0, 5.0, -5.0, 5.0, 1000, 1000,
            600.0, 400.0, 12.0, listOf({ x -> x * x }),
        )
        assertNotNull(hit)
        assertEquals(1.0, hit!!.x, 0.02)
        assertEquals(1.0, hit.y, 0.05)
        assertTrue(hit.distancePx <= 12.0)
    }

    @Test fun ignoresTouchesFarFromCurve() {
        val hit = GraphInteraction.nearestVisibleCurvePoint(
            -5.0, 5.0, -5.0, 5.0, 1000, 1000,
            500.0, 100.0, 12.0, listOf({ x -> x * x }),
        )
        assertNull(hit)
    }

    @Test fun doesNotSelectInvisibleBranchNearPole() {
        val hit = GraphInteraction.nearestVisibleCurvePoint(
            -1.0, 1.0, -10.0, 10.0, 1000, 1000,
            500.0, 500.0, 14.0, listOf({ x -> 1.0 / x }),
        )
        assertNull(hit)
    }

    @Test fun choosesNearestOfTwoFunctions() {
        val hit = GraphInteraction.nearestVisibleCurvePoint(
            -5.0, 5.0, -5.0, 5.0, 1000, 1000,
            500.0, 500.0, 10.0, listOf({ 4.0 }, { x -> x }),
        )
        assertNotNull(hit)
        assertEquals(0.0, hit!!.x, 0.02)
        assertEquals(0.0, hit.y, 0.05)
    }

    @Test fun tableSelectionDistinguishesExactAndNearestRows() {
        val values = listOf(BigDecimal("-5"), BigDecimal("-4.0"), BigDecimal("-3"), BigDecimal("-2"))
        assertEquals(1, GraphInteraction.exactTableRow(values, BigDecimal("-4")))
        assertNull(GraphInteraction.exactTableRow(values, BigDecimal("-3.6")))
        assertEquals(1, GraphInteraction.nearestTableRow(values, BigDecimal("-3.6")))
        assertEquals(2, GraphInteraction.nearestTableRow(values, BigDecimal("-3.4")))
        assertNull(GraphInteraction.nearestTableRow(emptyList(), BigDecimal.ZERO))
    }

    @Test fun invalidViewportAndNonFiniteCurvesAreIgnored() {
        assertNull(GraphInteraction.nearestVisibleCurvePoint(
            -1.0, 1.0, -1.0, 1.0, 0, 100,
            50.0, 50.0, 10.0, listOf({ 0.0 }),
        ))
        assertNull(GraphInteraction.nearestVisibleCurvePoint(
            -1.0, 1.0, -1.0, 1.0, 100, 100,
            50.0, 50.0, 10.0, listOf({ Double.NaN }),
        ))
    }
}
