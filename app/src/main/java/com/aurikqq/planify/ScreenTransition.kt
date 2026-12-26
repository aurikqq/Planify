package com.aurikqq.planify

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import kotlin.coroutines.coroutineContext

internal const val ScreenTransitionMillis = 300

internal suspend fun <T> SeekableTransitionState<T>.animateScreenTo(target: T) {
    if (target != currentState || target == targetState) {
        animateTo(target)
        return
    }

    // Keep the outgoing segment until its fraction has returned to the starting screen.
    val initial = fraction
    val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val duration = (initial * ScreenTransitionMillis * scale * 1_000_000L).toLong()
    if (duration > 0) {
        val start = withFrameNanos { it }
        while (true) {
            val elapsed = withFrameNanos { it } - start
            if (elapsed >= duration) break
            val progress = FastOutSlowInEasing.transform(elapsed.toFloat() / duration)
            seekTo(initial * (1f - progress))
        }
    }
    snapTo(target)
}

@Composable
internal fun rememberScreenTransition(
    isSecondaryScreen: Boolean,
    backEnabled: Boolean,
    snap: Boolean = false,
    state: SeekableTransitionState<Boolean> = remember { SeekableTransitionState(isSecondaryScreen) },
    onBack: () -> Unit
): Transition<Boolean> {
    val transition = rememberTransition(state)
    var seekingBack by remember { mutableStateOf(false) }

    LaunchedEffect(isSecondaryScreen, seekingBack, snap) {
        if (seekingBack) return@LaunchedEffect
        if (snap) {
            state.snapTo(isSecondaryScreen)
        } else {
            state.animateScreenTo(isSecondaryScreen)
        }
    }

    PredictiveBackHandler(enabled = isSecondaryScreen && backEnabled) { events ->
        seekingBack = true
        try {
            events.collect { event -> state.seekTo(event.progress, targetState = false) }
            onBack()
        } finally {
            seekingBack = false
        }
    }

    return transition
}
