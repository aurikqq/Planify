package com.aurikqq.planify.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset

internal const val CardMotionMillis = 220

internal val cardExpand = expandVertically(tween(CardMotionMillis), expandFrom = Alignment.Top) +
    fadeIn(tween(CardMotionMillis))

internal val cardCollapse = shrinkVertically(tween(CardMotionMillis), shrinkTowards = Alignment.Top) +
    fadeOut(tween(CardMotionMillis))

internal class CardPlacement {
    private val cards = mutableStateMapOf<MutableTransitionState<Boolean>, Unit>()
    private val move = tween<IntOffset>(CardMotionMillis)

    // During a resize, the measured card heights already animate every neighboring position.
    val spec get() = if (cards.keys.any { !it.isIdle }) null else move

    @Composable
    fun Track(expanded: MutableTransitionState<Boolean>) {
        DisposableEffect(this, expanded) {
            cards[expanded] = Unit
            onDispose { cards.remove(expanded) }
        }
    }
}
