package com.aurikqq.planify

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animateInt
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Constraints
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest

private val compactTopBarHeight = 48.dp
internal val ScreenTopBarHeight = compactTopBarHeight + 4.dp
private val titleUnderlineGap = 4.dp
private val titleUnderlineThickness = 3.dp
private val titleUnderlineSpace = titleUnderlineGap + titleUnderlineThickness

private fun toolbarEnter() =
    fadeIn(tween(ScreenTransitionMillis)) + slideInVertically(tween(ScreenTransitionMillis)) { it / 3 }

private fun toolbarExit() =
    fadeOut(tween(ScreenTransitionMillis)) + slideOutVertically(tween(ScreenTransitionMillis)) { -it / 3 }

@Composable
fun ScreenTopBar(title: String, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().height(ScreenTopBarHeight).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val titleColor = MaterialTheme.colorScheme.primary
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = title,
                    transitionSpec = { toolbarEnter() togetherWith toolbarExit() },
                    label = "sectionTitle"
                ) { text ->
                    Text(
                        text,
                        color = titleColor,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                actions()
            }
        }
        HorizontalDivider()
    }
}

internal class SummaryControls {
    var chooseDate by mutableStateOf<(() -> Unit)?>(null)
    var goToToday by mutableStateOf<(() -> Unit)?>(null)
}

@Composable
internal fun rememberToolbarTransition(
    route: String,
    historyShown: Boolean,
    history: SeekableTransitionState<Boolean>,
    sections: SeekableTransitionState<String>,
    swipe: SectionSwipe?
): Transition<String> {
    fun screen(section: String) = when {
        section != MAIN_SCREEN -> section
        historyShown -> HISTORY_SCREEN
        else -> PLANS_SCREEN
    }

    val target = screen(route)
    val state = remember { SeekableTransitionState(target) }
    val seekingHistory = route == MAIN_SCREEN && historyShown && history.currentState && !history.targetState
    val seekingSection = route != MAIN_SCREEN && sections.currentState == route && sections.targetState == MAIN_SCREEN
    val gestureTarget = when {
        swipe != null -> screen(swipe.to)
        seekingHistory -> PLANS_SCREEN
        seekingSection -> screen(MAIN_SCREEN)
        else -> null
    }
    LaunchedEffect(target, gestureTarget, swipe, seekingHistory, seekingSection) {
        if (gestureTarget != null) {
            if (state.currentState != target) state.snapTo(target)
            snapshotFlow {
                when {
                    swipe != null -> swipe.progress
                    seekingHistory -> history.fraction
                    else -> sections.fraction
                }
            }.collectLatest { state.seekTo(it, gestureTarget) }
        } else {
            state.animateScreenTo(target)
        }
    }
    return rememberTransition(state, label = "toolbar")
}

@SuppressLint("NonObservableLocale")
@Composable
internal fun AppTopBar(
    transition: Transition<String>,
    selectedDate: String,
    pager: PagerState,
    tablet: Boolean,
    controls: SummaryControls,
    onOpenDrawer: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val day = remember(selectedDate, locale) {
        runCatching {
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMM")
            LocalDate.parse(selectedDate, DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT))
                .format(DateTimeFormatter.ofPattern(pattern, locale))
        }.getOrDefault(selectedDate)
    }
    val density = LocalDensity.current
    val compactHeight = with(density) { compactTopBarHeight.roundToPx() }
    val plansHeight = with(density) { ScreenTopBarHeight.roundToPx() }
    val tabsHeight = with(density) { MainTabsHeight.roundToPx() }
    val rowHeight by transition.animateInt({ tween(ScreenTransitionMillis) }, label = "toolbarRowHeight") {
        if (it == PLANS_SCREEN) plansHeight else compactHeight
    }
    val totalHeight by transition.animateInt({ tween(ScreenTransitionMillis) }, label = "toolbarHeight") {
        if (it == PLANS_SCREEN) plansHeight + tabsHeight else compactHeight
    }
    val color = MaterialTheme.colorScheme.primary
    val towardStart = if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1 else 1
    val actionInset = with(density) { 16.dp.roundToPx() }

    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Layout(
            modifier = Modifier.fillMaxWidth().clipToBounds(),
            content = {
                Row(
                    Modifier.fillMaxWidth().padding(end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    transition.AnimatedVisibility(
                        visible = { !tablet && it == PLANS_SCREEN },
                        enter = slideInHorizontally(tween(ScreenTransitionMillis)) { towardStart * it } +
                            expandHorizontally(tween(ScreenTransitionMillis), expandFrom = Alignment.Start, clip = false),
                        exit = slideOutHorizontally(tween(ScreenTransitionMillis)) { towardStart * it } +
                            shrinkHorizontally(tween(ScreenTransitionMillis), shrinkTowards = Alignment.Start, clip = false)
                    ) {
                        IconButton(onClick = onOpenDrawer, enabled = transition.targetState == PLANS_SCREEN) {
                            Icon(Icons.Default.Menu, stringResource(R.string.a11y_open_drawer), tint = color)
                        }
                    }
                    Box(Modifier.weight(1f).padding(start = 16.dp)) {
                        transition.AnimatedContent(
                            modifier = Modifier.offset(y = titleUnderlineSpace / 2),
                            transitionSpec = { (toolbarEnter() togetherWith toolbarExit()).using(null) }
                        ) { screen ->
                            val title = when (screen) {
                                HISTORY_SCREEN -> stringResource(R.string.account_history)
                                ACTIVITIES_SCREEN -> stringResource(R.string.label_activities)
                                SUMMARY_SCREEN -> stringResource(R.string.summary_title)
                                SETTINGS_SCREEN -> stringResource(R.string.label_settings)
                                else -> day
                            }
                            Text(
                                title, color = color, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = titleUnderlineSpace)
                                    .then(if (screen == PLANS_SCREEN) Modifier.screenTitleUnderline(color) else Modifier)
                            )
                        }
                    }
                    transition.AnimatedContent(
                        modifier = Modifier.align(Alignment.Top).height(compactTopBarHeight),
                        contentAlignment = Alignment.CenterEnd,
                        transitionSpec = {
                            val fromHistoryAction = initialState == PLANS_SCREEN || initialState == HISTORY_SCREEN
                            val toHistoryAction = targetState == PLANS_SCREEN || targetState == HISTORY_SCREEN
                            val swappingIcons = fromHistoryAction && toHistoryAction
                            val towardEnd = -towardStart
                            val direction = if (swappingIcons && targetState == PLANS_SCREEN) towardStart else towardEnd
                            val enter = when {
                                toHistoryAction -> slideInHorizontally(tween(ScreenTransitionMillis)) {
                                    direction * (it + if (swappingIcons) 0 else actionInset)
                                } + fadeIn(tween(ScreenTransitionMillis))
                                targetState == SUMMARY_SCREEN -> toolbarEnter()
                                else -> EnterTransition.None
                            }
                            val exit = when {
                                fromHistoryAction -> slideOutHorizontally(tween(ScreenTransitionMillis)) {
                                    if (swappingIcons) -direction * it else towardEnd * (it + actionInset)
                                } + fadeOut(tween(ScreenTransitionMillis))
                                initialState == SUMMARY_SCREEN -> toolbarExit()
                                else -> ExitTransition.None
                            }
                            (enter togetherWith exit).using(null)
                        },
                        contentKey = { screen ->
                            when (screen) {
                                PLANS_SCREEN, HISTORY_SCREEN, SUMMARY_SCREEN -> screen
                                else -> Unit
                            }
                        }
                    ) { screen ->
                        when (screen) {
                            PLANS_SCREEN, HISTORY_SCREEN -> {
                                val history = screen == HISTORY_SCREEN
                                IconButton(
                                    onClick = onHistoryClick,
                                    enabled = screen == transition.targetState,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        if (history) Icons.Default.ArrowBackIosNew else Icons.Default.History,
                                        stringResource(if (history) R.string.a11y_back_to_plans else R.string.account_history),
                                        tint = color
                                    )
                                }
                            }
                            SUMMARY_SCREEN -> CompositionLocalProvider(LocalContentColor provides color) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val active = transition.targetState == SUMMARY_SCREEN
                                    SummaryToolbarActions(
                                        controls.chooseDate.takeIf { active },
                                        controls.goToToday.takeIf { active }
                                    )
                                }
                            }
                        }
                    }
                }
                Box { MainTabs(pager) }
            }
        ) { (row, tabs), constraints ->
            val width = constraints.maxWidth
            val headerHeight = totalHeight.coerceAtMost(constraints.maxHeight)
            val measuredRowHeight = rowHeight.coerceAtMost(headerHeight)
            val titleRow = row.measure(Constraints.fixed(width, measuredRowHeight))
            val tabRow = if (headerHeight > measuredRowHeight)
                tabs.measure(Constraints.fixed(width, tabsHeight))
            else null
            layout(width, headerHeight) {
                titleRow.placeRelative(0, 0)
                tabRow?.placeRelative(0, measuredRowHeight)
            }
        }
        HorizontalDivider()
    }
}

@Composable
internal fun SummaryToolbarActions(chooseDate: (() -> Unit)?, goToToday: (() -> Unit)?) {
    IconButton(onClick = { chooseDate?.invoke() }, enabled = chooseDate != null) {
        Icon(Icons.Default.DateRange, stringResource(R.string.summary_choose_date))
    }
    TextButton(onClick = { goToToday?.invoke() }, enabled = goToToday != null) {
        Text(stringResource(R.string.summary_today))
    }
}

private fun Modifier.screenTitleUnderline(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, size.height + titleUnderlineGap.toPx()),
        size = Size(size.width, titleUnderlineThickness.toPx()),
        cornerRadius = CornerRadius(50f, 50f)
    )
}
