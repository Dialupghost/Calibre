package com.calibre.launcher.platform.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.calibre.launcher.data.prefs.HapticLevel

/**
 * Ultra-subtle, velocity-throttled mechanical haptic engine.
 * - API 31+: Uses PRIMITIVE_LOW_TICK at very low amplitudes (0.12f / 0.24f)
 *   for a whisper-light Swiss watch escapement feel rather than a heavy buzz.
 * - API 29-30: Uses EFFECT_TICK.
 * Throttled to >= 40ms between ticks so fast flings remain silky and refined.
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
        if (now - lastTickAtMs < 40L) return
        lastTickAtMs = now

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scale = if (level == HapticLevel.SUBTLE) 0.12f else 0.24f
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale)
                .compose()
            v.vibrate(effect)
        } else {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        }
    }

    fun performDoubleClickLatch(level: HapticLevel) {
        if (level == HapticLevel.OFF) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val primary = if (level == HapticLevel.SUBTLE) 0.18f else 0.32f
            val secondary = if (level == HapticLevel.SUBTLE) 0.10f else 0.18f
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, primary)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, secondary, 42)
                .compose()
            v.vibrate(effect)
        } else {
            v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        }
    }
}
