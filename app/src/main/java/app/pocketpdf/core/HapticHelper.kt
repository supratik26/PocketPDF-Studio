package app.pocketpdf.core

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Wrapper for subtle page-flip haptic feedback.
 *
 * Uses the single-argument [View.performHapticFeedback] overload so no extra `VIBRATE` permission
 * is required and the platform's global touch-feedback preferences are strictly respected.
 */
object HapticHelper {

    @Volatile
    private var lastHapticMs: Long = 0L

    /** Fires a subtle confirmation tick if the short cooldown has elapsed. */
    fun performFlipHaptic(view: View) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHapticMs < MIN_INTERVAL_MS) return
        lastHapticMs = now
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        runCatching { view.performHapticFeedback(type) }
    }

    private const val MIN_INTERVAL_MS = 140L
}
