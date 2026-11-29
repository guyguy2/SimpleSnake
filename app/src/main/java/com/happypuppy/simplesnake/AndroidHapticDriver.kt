package com.happypuppy.simplesnake

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.happypuppy.simplesnake.audio.HapticDriver
import com.happypuppy.simplesnake.audio.HapticKind

class AndroidHapticDriver(
    context: Context,
) : HapticDriver {
    private val vibrator: Vibrator? = try {
        val manager = context.getSystemService(VibratorManager::class.java)
        manager?.defaultVibrator?.takeIf { it.hasVibrator() }
    } catch (_: Throwable) {
        null
    }

    override fun trigger(kind: HapticKind) {
        val vib = vibrator ?: return
        val (durationMs, amplitude) = when (kind) {
            HapticKind.UI_TAP -> 12L to 80
            HapticKind.TURN -> 8L to 55
            HapticKind.FOOD_EATEN -> 20L to 130
            HapticKind.BONUS_EATEN -> 36L to 210
            HapticKind.SPEED_UP -> 26L to 160
            HapticKind.GAME_OVER -> 55L to 255
        }
        try {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        } catch (_: Throwable) {
            // Ignore hardware/permission vibration failures.
        }
    }
}
