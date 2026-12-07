package com.happypuppy.simplesnake

import com.happypuppy.simplesnake.audio.HapticDriver
import com.happypuppy.simplesnake.audio.HapticKind
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.uikit.UIImpactFeedbackGenerator
import org.robovm.apple.uikit.UIImpactFeedbackStyle
import org.robovm.apple.uikit.UINotificationFeedbackGenerator
import org.robovm.apple.uikit.UINotificationFeedbackType

class IosHapticDriver : HapticDriver {
    private var lightImpact: UIImpactFeedbackGenerator? = null
    private var softImpact: UIImpactFeedbackGenerator? = null
    private var mediumImpact: UIImpactFeedbackGenerator? = null
    private var rigidImpact: UIImpactFeedbackGenerator? = null
    private var notificationGenerator: UINotificationFeedbackGenerator? = null

    override fun trigger(kind: HapticKind) {
        if (NSThread.isCurrentThreadMainThread()) {
            triggerOnMainThread(kind)
        } else {
            try {
                DispatchQueue.getMainQueue().async {
                    triggerOnMainThread(kind)
                }
            } catch (_: Throwable) {
                // Ignore dispatch failures when main queue is unavailable.
            }
        }
    }

    private fun triggerOnMainThread(kind: HapticKind) {
        try {
            when (kind) {
                HapticKind.UI_TAP -> {
                    val generator = lightImpact
                        ?: createImpactGenerator(UIImpactFeedbackStyle.Light).also { lightImpact = it }
                    generator.prepare()
                    generator.impactOccurred()
                }

                HapticKind.TURN -> {
                    val generator = softImpact
                        ?: createImpactGenerator(UIImpactFeedbackStyle.Soft).also { softImpact = it }
                    generator.prepare()
                    generator.impactOccurred(0.55)
                }

                HapticKind.FOOD_EATEN -> {
                    val generator = mediumImpact
                        ?: createImpactGenerator(UIImpactFeedbackStyle.Medium).also { mediumImpact = it }
                    generator.prepare()
                    generator.impactOccurred()
                }

                HapticKind.BONUS_EATEN -> {
                    val generator = notificationGenerator
                        ?: UINotificationFeedbackGenerator().also { notificationGenerator = it }
                    generator.prepare()
                    generator.notificationOccurred(UINotificationFeedbackType.Success)
                }

                HapticKind.SPEED_UP -> {
                    val generator = rigidImpact
                        ?: createImpactGenerator(UIImpactFeedbackStyle.Rigid).also { rigidImpact = it }
                    generator.prepare()
                    generator.impactOccurred()
                }

                HapticKind.GAME_OVER -> {
                    val generator = notificationGenerator
                        ?: UINotificationFeedbackGenerator().also { notificationGenerator = it }
                    generator.prepare()
                    generator.notificationOccurred(UINotificationFeedbackType.Error)
                }
            }
        } catch (_: Throwable) {
            // Ignore hardware/simulator haptic failures.
        }
    }

    // View-less constructor works on iOS 14+; feedbackGeneratorForView requires iOS 17.5+.
    @Suppress("DEPRECATION")
    private fun createImpactGenerator(style: UIImpactFeedbackStyle): UIImpactFeedbackGenerator =
        UIImpactFeedbackGenerator(style)
}
