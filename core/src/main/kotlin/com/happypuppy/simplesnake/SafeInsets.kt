package com.happypuppy.simplesnake

/**
 * Reusable mutable holder for platform safe-area insets (top, bottom, left, right)
 * so the 60-120 Hz render loop reads insets without per-frame heap allocations.
 */
class SafeInsets(
    var top: Float = 0f,
    var bottom: Float = 0f,
    var left: Float = 0f,
    var right: Float = 0f,
) {
    fun set(top: Float, bottom: Float, left: Float = 0f, right: Float = 0f) {
        this.top = top
        this.bottom = bottom
        this.left = left
        this.right = right
    }
}
