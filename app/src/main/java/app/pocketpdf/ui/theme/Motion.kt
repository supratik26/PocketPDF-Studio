package app.pocketpdf.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset

/** Global reduced-motion flag (app toggle or Android animator scale == 0). */
val LocalReduceMotion = staticCompositionLocalOf { false }

/**
 * Studio Paper motion tokens tuned per ui-animation standards:
 * - Press feedback responds on frame 0 (`snap()` down), releases cleanly (`150ms` ease-out-quint).
 * - Asymmetric overlays/panels enter deliberately (`220ms`) and exit fast (`130ms`).
 * - Reduced motion flattens spatial travel to immediate/restrained state flips.
 */
object Motion {
    const val Instant = 90
    const val Quick = 130
    const val PressRelease = 150
    const val Standard = 200
    const val PanelOpen = 220
    const val Emphasized = 260

    /** Fast start, smooth settled landing (ease-out-quint feel). */
    val EaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    /** Smooth horizontal/sheet movement curve. */
    val Move = CubicBezierEasing(0.25f, 1f, 0.5f, 1f)

    /** Fast, clean exit acceleration. */
    val EaseIn = FastOutLinearInEasing

    fun <T> quick(): TweenSpec<T> = tween(durationMillis = Quick, easing = EaseOut)
    fun <T> pressReleaseTween(): TweenSpec<T> = tween(durationMillis = PressRelease, easing = EaseOut)
    fun <T> standard(): TweenSpec<T> = tween(durationMillis = Standard, easing = EaseOut)
    fun <T> panelOpen(): TweenSpec<T> = tween(durationMillis = PanelOpen, easing = EaseOut)
    fun <T> emphasized(): TweenSpec<T> = tween(durationMillis = Emphasized, easing = Move)
    fun <T> exit(): TweenSpec<T> = tween(durationMillis = Quick, easing = EaseIn)

    /** Instant tactile press-in (`0ms` snap on pointer down so buttons never feel sluggish). */
    fun <T> pressDownImmediate(): AnimationSpec<T> = snap()

    /** Critically damped press-in spring for smooth position tracking. */
    fun <T> pressDown(): SpringSpec<T> = spring(dampingRatio = 0.92f, stiffness = 2600f)

    /** Release: crisp, quiet spring with subtle organic settle. */
    fun <T> pressUp(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = 1200f)

    /** Dock pill glide & toggle pop. */
    fun <T> pop(): SpringSpec<T> = spring(dampingRatio = 0.78f, stiffness = 850f)

    /** Sliding indicator / reorder spring that settles with zero bounce. */
    fun <T> slide(): SpringSpec<T> = spring(dampingRatio = 0.88f, stiffness = 750f)

    @Composable
    fun <T> maybeInstant(reduce: Boolean = LocalReduceMotion.current, spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reduce) snap() else spec
}

/**
 * First-frame pointer press observer that never intercepts scrolling or clicks.
 */
fun Modifier.trackPress(onPressedChange: (Boolean) -> Unit): Modifier = composed {
    val callback by rememberUpdatedState(onPressedChange)
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            callback(true)
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val stillHeld = event.changes.any { it.pressed && !it.isConsumed }
                } while (stillHeld)
            } finally {
                callback(false)
            }
        }
    }
}

/** Calm reorder/insert/remove motion for LazyVerticalGrid cards. */
fun LazyGridItemScope.snappyItem(): Modifier = Modifier.animateItem(
    fadeInSpec = tween(durationMillis = Motion.Quick, easing = Motion.EaseOut),
    placementSpec = spring(
        dampingRatio = 0.88f,
        stiffness = 750f,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    ),
    fadeOutSpec = tween(durationMillis = Motion.Instant, easing = Motion.EaseIn),
)
