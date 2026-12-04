package com.calibre.launcher.domain.gesture

import com.calibre.launcher.data.prefs.Handedness
import kotlin.math.abs

/**
 * Arbitrates gestures across all 3 renderers while preserving Android 10+ edge Back safety.
 *
 * Locked rules:
 * - Single tap on a solo app launches it.
 * - Single tap on a folder ALWAYS opens the folder (never launches a primary app).
 * - Hold-and-slide inward over a folder performs a 1-stroke nested app selection & launch on release.
 * - Horizontal swipe-and-hold (~300ms) in the safe bottom strip above navigationBarsPadding()
 *   triggers the secret Sticky handedness flip with tick-charge progress.
 */
object GestureArbitrator {

    const val EDGE_BACK_EXCLUSION_DP = 24f
    const val HANDEDNESS_FLIP_HOLD_MS = 300L
    const val HANDEDNESS_FLIP_MIN_DRAG_PX = 72f
    const val INWARD_SLIDE_THRESHOLD_PX = 56f

    /**
     * Returns true if a horizontal drag starting at [startX] is moving inward
     * away from the active thumb edge.
     */
    fun isInwardSlide(handedness: Handedness, totalDragX: Float): Boolean {
        return when (handedness) {
            Handedness.RIGHT -> totalDragX <= -INWARD_SLIDE_THRESHOLD_PX
            Handedness.LEFT -> totalDragX >= INWARD_SLIDE_THRESHOLD_PX
        }
    }

    /**
     * Returns true if the horizontal drag in the safe bottom strip is moving toward
     * the opposite hand edge to trigger a Sticky handedness flip.
     */
    fun isFlipDirection(handedness: Handedness, totalDragX: Float): Boolean {
        return when (handedness) {
            Handedness.RIGHT -> totalDragX <= -HANDEDNESS_FLIP_MIN_DRAG_PX
            Handedness.LEFT -> totalDragX >= HANDEDNESS_FLIP_MIN_DRAG_PX
        }
    }

    /**
     * Computes normalized tick-charge progress [0f..1f] for the secret handedness flip.
     */
    fun flipChargeProgress(elapsedHoldMs: Long): Float {
        return (elapsedHoldMs.toFloat() / HANDEDNESS_FLIP_HOLD_MS.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Guards against accidental conflict with Android 10+ system edge-back gesture.
     */
    fun isInsideSafeHorizontalZone(xPx: Float, screenWidthPx: Float, exclusionPx: Float): Boolean {
        return xPx > exclusionPx && xPx < (screenWidthPx - exclusionPx)
    }

    /**
     * Maps vertical finger offset during 1-stroke folder hold-and-slide to a member index.
     */
    fun resolveSlideMemberIndex(
        deltaYPx: Float,
        memberCount: Int,
        rowHeightPx: Float = 72f
    ): Int {
        if (memberCount <= 0) return -1
        val raw = (deltaYPx / rowHeightPx).toInt()
        return raw.coerceIn(0, memberCount - 1)
    }

    fun isVerticalSpinDominant(dx: Float, dy: Float): Boolean {
        return abs(dy) >= abs(dx) * 1.15f
    }
}
