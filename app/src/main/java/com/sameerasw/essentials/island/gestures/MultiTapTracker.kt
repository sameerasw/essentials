package com.sameerasw.essentials.island.gestures

import kotlin.math.hypot

/**
 * Tracks consecutive tap completions for single, double, and triple tap gestures.
 */
class MultiTapTracker {
    sealed interface Resolution {
        /** Dispatch [count] immediately (no higher-count tap gesture can follow). */
        data class Commit(val count: Int) : Resolution

        /** Wait for the multi-tap timeout before dispatching [count]. */
        data class Wait(val count: Int) : Resolution
    }

    var tapCount: Int = 0
        private set
    private var lastTapX: Float = 0f
    private var lastTapY: Float = 0f

    fun onDown(x: Float, y: Float, slop: Float, hasPending: Boolean): Boolean {
        if (!hasPending) {
            tapCount = 0
            return false
        }
        val withinSlop = hypot(x - lastTapX, y - lastTapY) <= slop
        if (!withinSlop) {
            tapCount = 0
        }
        return true
    }

    fun onUp(x: Float, y: Float, hasDoubleTap: Boolean, hasTripleTap: Boolean): Resolution {
        tapCount = (tapCount + 1).coerceAtMost(3)
        lastTapX = x
        lastTapY = y
        return when (tapCount) {
            1 -> if (!hasDoubleTap && !hasTripleTap) {
                tapCount = 0
                Resolution.Commit(1)
            } else {
                Resolution.Wait(1)
            }
            2 -> if (!hasTripleTap) {
                tapCount = 0
                Resolution.Commit(2)
            } else {
                Resolution.Wait(2)
            }
            else -> {
                tapCount = 0
                Resolution.Commit(3)
            }
        }
    }

    fun onTimeout(): Int {
        val count = tapCount
        tapCount = 0
        return count
    }

    fun reset() {
        tapCount = 0
    }
}
