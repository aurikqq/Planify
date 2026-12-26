package com.aurikqq.planify

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal val SwipeSettleSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = 0.001f
)

internal class SwipeAction(
    val extent: Float,
    val move: (distance: Float) -> Unit,
    val finish: (complete: Boolean, velocity: Float) -> Unit
)

internal class SectionSwipe(val from: String, val to: String, val previousMainPage: Int) {
    var progress by mutableFloatStateOf(0f)
    var releaseVelocity = 0f
    var complete by mutableStateOf<Boolean?>(null)
}

internal fun adjacentSection(route: String, swipeLeft: Boolean): String? = when (route) {
    ACTIVITIES_SCREEN -> if (swipeLeft) SUMMARY_SCREEN else MAIN_SCREEN
    SUMMARY_SCREEN -> if (swipeLeft) SETTINGS_SCREEN else ACTIVITIES_SCREEN
    SETTINGS_SCREEN -> if (swipeLeft) null else SUMMARY_SCREEN
    else -> null
}

internal fun shouldCompleteSwipe(distance: Float, extent: Float, velocity: Float, minimum: Float, fling: Float): Boolean =
    if (velocity <= -fling) false else distance >= extent * 0.35f || distance >= minimum && velocity >= fling

@Composable
internal fun Modifier.screenSwipe(
    key: Any?,
    pagerBoundary: PagerState? = null,
    onStart: (left: Boolean, extent: Float) -> SwipeAction?
): Modifier {
    val start by rememberUpdatedState(onStart)
    return pointerInput(key, pagerBoundary) {
        // Only the pager's outward gestures need to be claimed before its own detector.
        val pass = if (pagerBoundary == null) PointerEventPass.Main else PointerEventPass.Initial
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
            if (pagerBoundary?.isScrollInProgress == true) return@awaitEachGesture
            val tab = pagerBoundary?.settledPage
            val velocity = VelocityTracker()
            velocity.addPosition(down.uptimeMillis, Offset.Zero)
            var delta = Offset.Zero
            val slop = viewConfiguration.touchSlop
            var action: SwipeAction? = null
            var direction = 0
            var completed = false
            var releaseVelocity = 0f
            var lastMoveTime = down.uptimeMillis
            try {
                while (true) {
                    val event = awaitPointerEvent(pass)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                    delta += change.positionChange()
                    if (!change.pressed) {
                        action?.let {
                            change.consume()
                            val distance = (delta.x * direction - slop).coerceIn(0f, it.extent)
                            it.move(distance)
                            if (change.uptimeMillis - lastMoveTime <= 40L) {
                                releaseVelocity = velocity.calculateVelocity().x * direction
                            }
                            completed = shouldCompleteSwipe(
                                distance, it.extent, releaseVelocity,
                                16.dp.toPx(), 420.dp.toPx()
                            )
                        }
                        break
                    }
                    velocity.addPosition(change.uptimeMillis, delta)
                    lastMoveTime = change.uptimeMillis
                    if (action == null) {
                        if (abs(delta.y) > slop && abs(delta.y) >= abs(delta.x)) break
                        if (abs(delta.x) <= slop) {
                            if (pass == PointerEventPass.Main && awaitPointerEvent(PointerEventPass.Final)
                                    .changes.any { it.id == down.id && it.isConsumed }) break
                            continue
                        }
                        val left = delta.x < 0f
                        if (pagerBoundary != null && tab != if (left) pagerBoundary.pageCount - 1 else 0) break
                        direction = if (left) -1 else 1
                        action = start(left, size.width.toFloat()) ?: break
                    }
                    change.consume()
                    action.move((delta.x * direction - slop).coerceIn(0f, action.extent))
                }
            } finally {
                action?.finish?.invoke(completed, releaseVelocity)
            }
        }
    }
}
