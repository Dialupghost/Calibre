package com.calibre.launcher.domain.rotary

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure Kotlin rotary physics engine driving all 3 pluggable renderers.
 * Models a machined cylinder with continuous loop wrapping, velocity inertia,
 * and crisp detent snapping.
 */
class RotaryPhysicsEngine(
    private val detentSpacingPx: Float = 96f,
    private val frictionPerFrame: Float = 0.88f,
    private val snapStrength: Float = 0.28f
) {
    /** Continuous offset in "slot units" (e.g. 2.35 means 35% past slot 2). */
    var offsetSlots: Float = 0f
        private set

    /** Velocity in slots per frame (~60fps normalized). */
    var velocitySlots: Float = 0f
        private set

    var lastActiveIndex: Int = 0
        private set

    fun wrapIndex(rawIndex: Int, itemCount: Int): Int {
        if (itemCount <= 0) return 0
        val mod = rawIndex % itemCount
        return if (mod < 0) mod + itemCount else mod
    }

    fun activeIndex(itemCount: Int): Int {
        if (itemCount <= 0) return 0
        return wrapIndex(offsetSlots.roundToInt(), itemCount)
    }

    /**
     * Apply vertical drag delta in pixels.
     * Returns the new active index if a detent boundary was crossed, else null.
     */
    fun onDragDelta(deltaYPx: Float, itemCount: Int): Int? {
        if (itemCount <= 0) return null
        val deltaSlots = -deltaYPx / detentSpacingPx
        offsetSlots += deltaSlots
        velocitySlots = deltaSlots
        return checkDetentCrossing(itemCount)
    }

    /**
     * Trigger inertia fling from vertical velocity in px/sec.
     */
    fun onFling(velocityYPxPerSec: Float) {
        velocitySlots = (-velocityYPxPerSec / 60f) / detentSpacingPx
    }

    /**
     * Advance one animation frame (~16ms).
     * Returns Pair(stillMoving, crossedDetentIndexOrNull).
     */
    fun stepFrame(itemCount: Int): Pair<Boolean, Int?> {
        if (itemCount <= 0) return false to null

        if (abs(velocitySlots) > 0.015f) {
            offsetSlots += velocitySlots
            velocitySlots *= frictionPerFrame
            val crossed = checkDetentCrossing(itemCount)
            return true to crossed
        }

        // Snap to nearest detent
        val target = offsetSlots.roundToInt().toFloat()
        val diff = target - offsetSlots
        if (abs(diff) < 0.004f) {
            offsetSlots = target
            velocitySlots = 0f
            return false to checkDetentCrossing(itemCount)
        }
        offsetSlots += diff * snapStrength
        return true to checkDetentCrossing(itemCount)
    }

    /**
     * Jump immediately to a specific slot index.
     */
    fun snapTo(index: Int, itemCount: Int) {
        if (itemCount <= 0) return
        val wrapped = wrapIndex(index, itemCount)
        offsetSlots = wrapped.toFloat()
        velocitySlots = 0f
        lastActiveIndex = wrapped
    }

    /**
     * Signed shortest distance in slot units from current offset to a given item index
     * on the continuous loop.
     */
    fun signedDistanceTo(index: Int, itemCount: Int): Float {
        if (itemCount <= 0) return 0f
        val currentWrapped = ((offsetSlots % itemCount) + itemCount) % itemCount
        var diff = index - currentWrapped
        val half = itemCount / 2f
        if (diff > half) diff -= itemCount
        if (diff < -half) diff += itemCount
        return diff
    }

    /**
     * Fractional progress [0f..1f) through the continuous loop for chambered edge dots.
     */
    fun loopProgress(itemCount: Int): Float {
        if (itemCount <= 0) return 0f
        val wrapped = ((offsetSlots % itemCount) + itemCount) % itemCount
        return wrapped / itemCount.toFloat()
    }

    private fun checkDetentCrossing(itemCount: Int): Int? {
        val current = activeIndex(itemCount)
        return if (current != lastActiveIndex) {
            lastActiveIndex = current
            current
        } else {
            null
        }
    }
}
