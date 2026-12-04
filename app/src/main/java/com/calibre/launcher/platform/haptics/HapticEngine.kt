package com.calibre.launcher.platform.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.calibre.launcher.data.prefs.HapticLevel

/**
 * Velocity-throttled mechanical haptic engine.
 * - API 31+: VibrationEffect.Composition micro-detents
 * - API 29-30: VibrationEffect.createPredefined(EFFECT_TICK / EFFECT_CLICK)
 * Throttled to >= 28ms between ticks so fast flings feel crisp rather than buzzy.
 */
class HapticEngine(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var lastTickAtMs: Long = 0L

    fun performDetentTick(level: HapticLevel) {
        if (level == HapticLevel.OFF) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastTickAtMs < 28L) return
        lastTickAtMs = now

        val scale = if (level == HapticLevel.SUBTLE) 0.45f else 0.85f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale)
                .compose()
            v.vibrate(effect)
        } else {
            val predefined = if (level == HapticLevel.SUBTLE) {
                VibrationEffect.EFFECT_TICK
            } else {
                VibrationEffect.EFFECT_CLICK
            }
            v.vibrate(VibrationEffect.createPredefined(predefined))
        }
    }

    fun performDoubleClickLatch(level: HapticLevel) {
        if (level == HapticLevel.OFF) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val scale = if (level == HapticLevel.SUBTLE) 0.55f else 0.95f
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.7f, 38)
                .compose()
            v.vibrate(effect)
        } else {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
        }
    }
}
