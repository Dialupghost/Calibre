package com.calibre.launcher.domain.rotary

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Pure Kotlin frame-rate-independent rotary physics engine driving all 3 pluggable renderers.
 * Models a machined cylinder with continuous fractional scrolling, smooth fling inertia,
 * and critically-damped detent snapping.
 */
class RotaryPhysicsEngine(
    private val detentSpacingPx: Float = 112f,
    private val dampingPerSec: Float = 4.6f,
    private val snapStiffness: Float = 24f
) {
    /** Continuous offset in "slot units" (e.g. 2.35 means 35% past slot 2). */
    var offsetSlots: Float = 0f
        private set

    /** Velocity in slots per second. */
    var velocitySlotsPerSec: Float = 0f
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
        velocitySlotsPerSec = 0f
        return checkDetentCrossing(itemCount)
    }

    /**
     * Trigger inertia fling from vertical velocity in px/sec.
     */
    fun onFling(velocityYPxPerSec: Float) {
        // Clamp extreme fling speeds so the cylinder stays controllable
        val rawSlotsPerSec = -velocityYPxPerSec / detentSpacingPx
        velocitySlotsPerSec = rawSlotsPerSec.coerceIn(-28f, 28f)
    }

    /**
     * Advance animation by [dtSec] seconds (clamped for stability).
     * Returns Pair(stillMoving, crossedDetentIndexOrNull).
     */
    fun stepFrame(itemCount: Int, dtSec: Float = 1f / 60f): Pair<Boolean, Int?> {
        if (itemCount <= 0) return false to null
        val dt = dtSec.coerceIn(0.001f, 0.05f)

        if (abs(velocitySlotsPerSec) > 0.35f) {
            offsetSlots += velocitySlotsPerSec * dt
            velocitySlotsPerSec *= exp(-dampingPerSec * dt)
            val crossed = checkDetentCrossing(itemCount)
            return true to crossed
        }

        // Smoothly settle to nearest detent
        velocitySlotsPerSec = 0f
        val target = offsetSlots.roundToInt().toFloat()
        val diff = target - offsetSlots
        if (abs(diff) < 0.002f) {
            offsetSlots = target
            return false to checkDetentCrossing(itemCount)
        }
        val factor = 1f - exp(-snapStiffness * dt)
        offsetSlots += diff * factor
        return true to checkDetentCrossing(itemCount)
    }

    /**
     * Jump immediately to a specific slot index.
     */
    fun snapTo(index: Int, itemCount: Int) {
        if (itemCount <= 0) return
        val wrapped = wrapIndex(index, itemCount)
        offsetSlots = wrapped.toFloat()
        velocitySlotsPerSec = 0f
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
