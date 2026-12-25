package com.happypuppy.simplesnake.ui

import kotlin.math.cos

/** Receives the primitives of a tessellated rounded rectangle. */
interface RoundedRectSink {
    /** Axis-aligned rectangle spanning [x1, x2] x [y1, y2]. */
    fun rect(x1: Float, y1: Float, x2: Float, y2: Float)

    fun triangle(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float)
}

/**
 * Tessellates a rounded rectangle into pieces that never overlap: a full-height center rect, two
 * side rects between the corners, and four quarter-circle triangle fans confined to their corner
 * squares. Every covered pixel is therefore blended exactly once, so translucent fills render as
 * a uniform tint (no darker or brighter end caps on pills). Pure Kotlin and allocation-free.
 */
object RoundedRectGeometry {
    const val CORNER_SEGMENTS = 8

    // Unit quarter-circle from 0 to 90 degrees with exact endpoints so fan edges meet the rects.
    private val quarterCos = FloatArray(CORNER_SEGMENTS + 1) { i ->
        when (i) {
            0 -> 1f
            CORNER_SEGMENTS -> 0f
            else -> cos(i * (Math.PI / 2.0) / CORNER_SEGMENTS).toFloat()
        }
    }
    private val quarterSin = FloatArray(CORNER_SEGMENTS + 1) { i -> quarterCos[CORNER_SEGMENTS - i] }

    fun emit(x: Float, y: Float, w: Float, h: Float, radius: Float, sink: RoundedRectSink) {
        if (w <= 0f || h <= 0f) return
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f).coerceAtLeast(0f)
        if (r <= 0.5f) {
            sink.rect(x, y, x + w, y + h)
            return
        }
        val left = x + r
        val right = x + w - r
        val bottom = y + r
        val top = y + h - r
        if (right > left) sink.rect(left, y, right, y + h)
        if (top > bottom) {
            sink.rect(x, bottom, left, top)
            sink.rect(right, bottom, x + w, top)
        }
        emitCorner(left, bottom, r, -1f, -1f, sink)
        emitCorner(right, bottom, r, 1f, -1f, sink)
        emitCorner(right, top, r, 1f, 1f, sink)
        emitCorner(left, top, r, -1f, 1f, sink)
    }

    private fun emitCorner(cx: Float, cy: Float, r: Float, sx: Float, sy: Float, sink: RoundedRectSink) {
        var px = cx + sx * r * quarterCos[0]
        var py = cy + sy * r * quarterSin[0]
        for (i in 1..CORNER_SEGMENTS) {
            val nx = cx + sx * r * quarterCos[i]
            val ny = cy + sy * r * quarterSin[i]
            sink.triangle(cx, cy, px, py, nx, ny)
            px = nx
            py = ny
        }
    }
}
