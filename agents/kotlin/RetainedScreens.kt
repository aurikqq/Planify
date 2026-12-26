package com.aurikqq.planify

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException

private val destinations = listOf(MAIN_SCREEN, ACTIVITIES_SCREEN, SUMMARY_SCREEN, SETTINGS_SCREEN)

/** The top-level stack has only two levels: plans and the most recently selected section. */
@Composable
internal fun RetainedScreens(
    route: String,
    vertical: Boolean,
    onBack: () -> Unit,
    prepareActivities: Boolean = false,
    prepareSettings: Boolean = false,
    modifier: Modifier = Modifier,
    swipe: SectionSwipe? = null,
    topBar: @Composable (SeekableTransitionState<String>) -> Unit = {},
    onSwipeEnd: (SectionSwipe, Boolean) -> Unit = { _, _ -> },
    content: @Composable (String) -> Unit
) {
    val state = remember { SeekableTransitionState(route) }
    val transition = rememberTransition(state, label = "sections")
    var seeking by remember { mutableStateOf(false) }
    LaunchedEffect(route, seeking, swipe == null) {
        if (!seeking && swipe == null) state.animateTo(route)
    }
    val completion = swipe?.complete
    LaunchedEffect(swipe, completion, route) {
        if (swipe != null && completion != null && route == swipe.from) {
            val target = if (completion) 1f else 0f
            if (swipe.progress != target) {
                animate(swipe.progress, target, initialVelocity = swipe.releaseVelocity, animationSpec = SwipeSettleSpec) { value, _ ->
                    swipe.progress = value.coerceIn(0f, 1f)
                }
            }
            if (completion) state.snapTo(swipe.to)
            onSwipeEnd(swipe, completion)
        }
    }
    PredictiveBackHandler(enabled = route != MAIN_SCREEN && swipe == null) { events ->
        seeking = true
        try {
            events.collect { state.seekTo(it.progress, MAIN_SCREEN) }
            onBack()
        } catch (_: CancellationException) {
            // The effect below animates back to the selected section on cancellation.
        } finally {
            seeking = false
        }
    }
    val moveVertically = vertical && swipe == null
    fun offsetFor(page: String, transitionOffset: Float): Float {
        if (swipe == null) return transitionOffset
        val direction = bottomNavigationDirection(swipe.from, swipe.to)
        return direction * (if (page == swipe.to) 1f - swipe.progress else -swipe.progress)
    }

    Column(modifier.fillMaxSize()) {
        topBar(state)
        Box(Modifier.weight(1f).fillMaxSize().clipToBounds()) {
            for (page in destinations) key(page) {
                val position = transition.animateFloat({ tween(ScreenTransitionMillis) }, label = page) {
                    if (page == it) 0f else bottomNavigationDirection(it, page).toFloat()
                }
                val visible = if (swipe != null) page == swipe.from || page == swipe.to
                else page == state.currentState || page == state.targetState
                var visited by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(visible) { if (visible) visited = true }
                val previewHeight = remember { mutableIntStateOf(0) }
                // Pausing preparation for the drawer or history must not discard existing rows.
                val previewStarted by remember { derivedStateOf { previewHeight.intValue > 0 } }
                val settings = page == SETTINGS_SCREEN && prepareSettings
                val activities = page == ACTIVITIES_SCREEN && prepareActivities
                val preparing = !visited && !visible && swipe == null &&
                    ((activities && route == MAIN_SCREEN) ||
                        (settings && (route == MAIN_SCREEN || route == SUMMARY_SCREEN) &&
                            state.currentState == route && state.targetState == route))
                if (preparing) {
                    val screenHeight = LocalConfiguration.current.screenHeightDp
                    LaunchedEffect(screenHeight, route) {
                        // Finish the drawer, notes and activities before preparing settings.
                        // A navigation request cancels this work and uses full constraints.
                        if (settings && route == MAIN_SCREEN) {
                            repeat(6 + (screenHeight + 127) / 128) { withFrameNanos { } }
                        } else if (activities) {
                            repeat(4) { withFrameNanos { } }
                        }
                        while (previewHeight.intValue < screenHeight) {
                            withFrameNanos { }
                            previewHeight.intValue += 128
                        }
                    }
                }
                if (visible || visited || activities || previewStarted) {
                    // After the first visit inactive pages only retain their composition.
                    Box(Modifier.fillMaxSize().then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
                        .layout { measurable, constraints ->
                            if (preparing && previewHeight.intValue > 0) {
                                val height = minOf(constraints.maxHeight, previewHeight.intValue.dp.roundToPx())
                                measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                            }
                            val child = if (visible) measurable.measure(constraints) else null
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                if (child != null) {
                                    child.placeWithLayer(0, 0) {
                                        val offset = offsetFor(page, position.value)
                                        if (moveVertically) translationY = offset * size.height
                                        else translationX = offset * size.width
                                    }
                                }
                            }
                        }) {
                        Box(Modifier.fillMaxSize()) { content(page) }
                    }
                }
            }
        }
    }
}
