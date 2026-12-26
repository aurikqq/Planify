package com.aurikqq.planify

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DrawerDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val PlanifyDrawerWidth = 272.dp
internal val DrawerMotionSpec = tween<Float>(ScreenTransitionMillis)

@Composable
internal fun PlanifyDrawer(
    state: AnchoredDraggableState<DrawerValue>,
    drawerContent: @Composable () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    val open = state.settledValue == DrawerValue.Open
    val showing by remember(state) {
        derivedStateOf { state.offset.isFinite() && state.offset > state.anchors.positionOf(DrawerValue.Closed) }
    }
    val closeLabel = stringResource(R.string.a11y_close_drawer)
    val scrim = DrawerDefaults.scrimColor
    PredictiveBackHandler(enabled = open) { events ->
        try {
            events.collect { event ->
                val position = state.anchors.positionOf(DrawerValue.Closed) * event.progress
                state.dispatchRawDelta(position - state.requireOffset())
            }
            state.animateTo(DrawerValue.Closed, DrawerMotionSpec)
        } catch (_: CancellationException) {
            scope.launch { state.animateTo(DrawerValue.Open, DrawerMotionSpec) }
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds()
            .anchoredDraggable(state, Orientation.Horizontal, enabled = open)
    ) {
        Box(Modifier.fillMaxSize(), content = content)
        if (showing) {
            Box(
                Modifier.matchParentSize()
                    .drawBehind {
                        val closedPosition = state.anchors.positionOf(DrawerValue.Closed)
                        val fraction = (1f - state.requireOffset() / closedPosition).coerceIn(0f, 1f)
                        drawRect(scrim.copy(alpha = scrim.alpha * fraction))
                    }
                    .semantics { contentDescription = closeLabel }
                    .clickable(interactionSource = null, indication = null, role = Role.Button) {
                        scope.launch { state.animateTo(DrawerValue.Closed, DrawerMotionSpec) }
                    }
            )
        }
        Box(
            Modifier
                .offset { IntOffset(state.offset.takeIf(Float::isFinite)?.roundToInt() ?: -PlanifyDrawerWidth.roundToPx(), 0) }
                .onSizeChanged { size ->
                    state.updateAnchors(DraggableAnchors {
                        DrawerValue.Closed at -size.width.toFloat()
                        DrawerValue.Open at 0f
                    })
                }
                .then(if (showing) Modifier else Modifier.clearAndSetSemantics {})
        ) {
            drawerContent()
        }
    }
}
