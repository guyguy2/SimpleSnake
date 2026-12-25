package com.happypuppy.simplesnake.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

class RoundedRectGeometryTest {

    private data class RectPiece(val x1: Float, val y1: Float, val x2: Float, val y2: Float) {
        fun area(): Double = (x2 - x1).toDouble() * (y2 - y1).toDouble()
        fun containsStrict(px: Double, py: Double): Boolean =
            px > x1 && px < x2 && py > y1 && py < y2
    }

    private data class TriPiece(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val x3: Float,
        val y3: Float,
    ) {
        fun area(): Double =
            0.5 * abs(
                (x2 - x1).toDouble() * (y3 - y1).toDouble() -
                    (x3 - x1).toDouble() * (y2 - y1).toDouble(),
            )

        fun containsStrict(px: Double, py: Double): Boolean {
            val d1 = cross(x1, y1, x2, y2, px, py)
            val d2 = cross(x2, y2, x3, y3, px, py)
            val d3 = cross(x3, y3, x1, y1, px, py)
            val allPos = d1 > 0.0 && d2 > 0.0 && d3 > 0.0
            val allNeg = d1 < 0.0 && d2 < 0.0 && d3 < 0.0
            return allPos || allNeg
        }

        private fun cross(ax: Float, ay: Float, bx: Float, by: Float, px: Double, py: Double): Double =
            (bx - ax).toDouble() * (py - ay) - (by - ay).toDouble() * (px - ax)
    }

    private class RecordingSink : RoundedRectSink {
        val rects = ArrayList<RectPiece>()
        val tris = ArrayList<TriPiece>()

        override fun rect(x1: Float, y1: Float, x2: Float, y2: Float) {
            assertTrue("Non-positive rect width: $x1..$x2", x2 > x1)
            assertTrue("Non-positive rect height: $y1..$y2", y2 > y1)
            rects += RectPiece(x1, y1, x2, y2)
        }

        override fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
            tris += TriPiece(x1, y1, x2, y2, x3, y3)
        }

        fun totalArea(): Double = rects.sumOf { it.area() } + tris.sumOf { it.area() }

        fun strictHitCount(px: Double, py: Double): Int {
            var count = 0
            for (r in rects) if (r.containsStrict(px, py)) count++
            for (t in tris) if (t.containsStrict(px, py)) count++
            return count
        }

        fun assertWithinBounds(x: Float, y: Float, w: Float, h: Float) {
            val eps = 1e-4f
            for (r in rects) {
                assertTrue(r.x1 >= x - eps && r.x2 <= x + w + eps)
                assertTrue(r.y1 >= y - eps && r.y2 <= y + h + eps)
            }
            for (t in tris) {
                for (tx in listOf(t.x1, t.x2, t.x3)) assertTrue(tx >= x - eps && tx <= x + w + eps)
                for (ty in listOf(t.y1, t.y2, t.y3)) assertTrue(ty >= y - eps && ty <= y + h + eps)
            }
        }
    }

    private fun expectedTessellatedArea(w: Float, h: Float, r: Float): Double {
        val clampedR = r.coerceAtMost(minOf(w, h) * 0.5f).coerceAtLeast(0f).toDouble()
        if (clampedR <= 0.5) return w.toDouble() * h.toDouble()
        val n = RoundedRectGeometry.CORNER_SEGMENTS
        val segAngle = (Math.PI / 2.0) / n
        val fourCornerFanArea = 4.0 * n * 0.5 * clampedR * clampedR * sin(segAngle)
        return w.toDouble() * h.toDouble() - 4.0 * clampedR * clampedR + fourCornerFanArea
    }

    private fun isSafelyInsideRoundedRect(
        px: Double,
        py: Double,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        r: Float,
        margin: Double,
    ): Boolean {
        val left = x + r
        val right = x + w - r
        val bottom = y + r
        val top = y + h - r
        if (px < x + margin || px > x + w - margin || py < y + margin || py > y + h - margin) {
            return false
        }
        val dx = when {
            px < left -> left - px
            px > right -> px - right
            else -> 0.0
        }
        val dy = when {
            py < bottom -> bottom - py
            py > top -> py - top
            else -> 0.0
        }
        return hypot(dx, dy) <= r - margin
    }

    @Test
    fun trustPillTessellationHasZeroOverlapAndUniformEndCaps() {
        val x = 60f
        val y = 632f
        val w = UiLayoutState.ABOUT_TRUST_PILL_W
        val h = UiLayoutState.ABOUT_TRUST_PILL_H
        val r = h * 0.5f
        val sink = RecordingSink()

        RoundedRectGeometry.emit(x, y, w, h, r, sink)

        assertEquals(1, sink.rects.size)
        assertEquals(4 * RoundedRectGeometry.CORNER_SEGMENTS, sink.tris.size)
        sink.assertWithinBounds(x, y, w, h)
        assertEquals(expectedTessellatedArea(w, h, r), sink.totalArea(), 1e-2)

        var interiorCoveredCount = 0
        for (ix in 0..84) {
            for (iy in 0..22) {
                val px = x + (ix + 0.37) * (w / 85.0)
                val py = y + (iy + 0.41) * (h / 23.0)
                val hits = sink.strictHitCount(px, py)
                assertTrue("Overdraw ($hits hits) at ($px, $py) causes translucent end-cap seam", hits <= 1)
                if (isSafelyInsideRoundedRect(px, py, x, y, w, h, r, margin = 1.5)) {
                    assertEquals("Expected interior coverage at ($px, $py)", 1, hits)
                    interiorCoveredCount++
                }
            }
        }
        assertTrue("Expected substantial interior samples", interiorCoveredCount > 500)
    }

    @Test
    fun standardRoundedCardHasZeroOverlapAndExactArea() {
        val x = 30f
        val y = 80f
        val w = 480f
        val h = 200f
        val r = 16f
        val sink = RecordingSink()

        RoundedRectGeometry.emit(x, y, w, h, r, sink)

        assertEquals(3, sink.rects.size)
        assertEquals(4 * RoundedRectGeometry.CORNER_SEGMENTS, sink.tris.size)
        sink.assertWithinBounds(x, y, w, h)
        assertEquals(expectedTessellatedArea(w, h, r), sink.totalArea(), 1e-2)
    }

    @Test
    fun sharpAndDegenerateRectsAreHandledCleanly() {
        val sharp = RecordingSink()
        RoundedRectGeometry.emit(5f, 10f, 100f, 50f, 0.5f, sharp)
        assertEquals(1, sharp.rects.size)
        assertEquals(0, sharp.tris.size)

        val empty = RecordingSink()
        RoundedRectGeometry.emit(0f, 0f, 0f, 50f, 10f, empty)
        RoundedRectGeometry.emit(0f, 0f, 50f, -1f, 10f, empty)
        assertEquals(0, empty.rects.size)
        assertEquals(0, empty.tris.size)
    }
}
