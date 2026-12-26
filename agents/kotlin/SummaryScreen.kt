package com.aurikqq.planify

import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.viewmodels.HistoryScreenViewModel
import com.aurikqq.planify.viewmodels.HistoryScreenViewModelFactory
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SummaryScreen(repo: Repository, plansViewModel: PlansScreenViewModel, controls: SummaryControls? = null) {
    val historyViewModel: HistoryScreenViewModel = viewModel(factory = HistoryScreenViewModelFactory(repo))
    val historyState by historyViewModel.uiState.collectAsState()
    val plansState by plansViewModel.navigationState.collectAsState(plansViewModel.uiState.value)
    val anchor = remember { LocalDate.now() }
    val today = remember(plansState.currentDate) {
        runCatching { LocalDate.parse(plansState.currentDate, DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)) }.getOrDefault(LocalDate.now())
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = SUMMARY_TODAY_INDEX)
    val scope = rememberCoroutineScope()
    val storageFormatter = remember { DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT) }
    val locale = LocalLocale.current.platformLocale
    val dateFormatter = remember(locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val dateFormatterWithYear = remember(locale) {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMMy")
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val density = LocalDensity.current
    var curveLag by remember { mutableFloatStateOf(0f) }
    var pendingScroll by remember { mutableFloatStateOf(0f) }
    val maxLag = with(density) { 120.dp.toPx() }
    val curveScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed.y != 0f) pendingScroll += consumed.y
                return Offset.Zero
            }
        }
    }
    var viewportTop by remember { mutableStateOf(0f) }
    var screenHeight by remember { mutableStateOf(0f) }
    val owner by repo.accountChanged.collectAsState()
    if (owner != plansState.email) return
    val visiblePlans = remember(repo, owner) { mutableMapOf<String, MutableSet<MutableState<String>>>() }
    DisposableEffect(repo, owner) {
        val stop = repo.observePlanDates(owner) { date ->
            visiblePlans[date]?.let { subscribers ->
                val updated = repo.getPlansForDate(date)
                subscribers.forEach { it.value = updated }
            }
        }
        onDispose { stop() }
    }
    var extra by rememberSaveable(owner) { mutableStateOf(emptyMap<Int, Int>()) }
    val sections = remember(extra) { CardSections(Int.MAX_VALUE, extra) }
    val cache = remember(owner) { android.util.LruCache<String, CardLines>(8) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pickedMillis by remember { mutableStateOf<Long?>(null) }
    val history = if (historyState.email == plansState.email) historyState.byDate else emptyMap()
    val listedPlans = remember(plansState.days) { plansState.days.associate { it.second to it.first } }
    LaunchedEffect(maxLag) {
        val spring = SummaryCurveSpring(maxLag)
        while (true) {
            snapshotFlow { pendingScroll }.first { it != 0f }
            var lastFrame = withFrameNanos { it }

            // Advance the same spring through drag, fling and the return to center.
            do {
                val frame = withFrameNanos { it }
                val scroll = pendingScroll
                pendingScroll = 0f
                curveLag = spring.advance(frame - lastFrame, scroll)
                lastFrame = frame
            } while (!spring.isAtRest || pendingScroll != 0f)
        }
    }

    val chooseDate = { showDatePicker = true }
    val goToToday: () -> Unit = {
        val target = (SUMMARY_TODAY_INDEX.toLong() + ChronoUnit.DAYS.between(anchor, today)).toInt()
        val dotOffset = with(density) { 23.dp.toPx() }
        val centerOffset = (viewportTop + dotOffset - screenHeight / 2f).toInt()
        scope.launch { listState.animateScrollToItem(sections.start(target), scrollOffset = centerOffset) }
    }
    val latestToday = androidx.compose.runtime.rememberUpdatedState(goToToday)
    DisposableEffect(controls) {
        controls?.chooseDate = chooseDate
        controls?.goToToday = { latestToday.value() }
        onDispose {
            controls?.chooseDate = null
            controls?.goToToday = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (controls == null) ScreenTopBar(stringResource(R.string.summary_title)) {
            SummaryToolbarActions(chooseDate, goToToday)
        }
        val lineColor = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().nestedScroll(curveScroll).onGloballyPositioned {
            viewportTop = it.positionInRoot().y
            screenHeight = it.findRootCoordinates().size.height.toFloat()
        },
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 112.dp)) {
            items(count = sections.size, key = { slot ->
                val index = sections.index(slot)
                (index.toLong() shl 32) + (slot - sections.start(index))
            }) { slot ->
                val index = sections.index(slot)
                val part = slot - sections.start(index)
                val date = remember(anchor, index) { summaryDate(anchor, index) }
                val formattedDate = remember(date, storageFormatter) { date.format(storageFormatter) }
                val archived = history[date]
                val local = remember(visiblePlans, owner, formattedDate) {
                    mutableStateOf(repo.getPlansForDate(formattedDate))
                }
                DisposableEffect(owner, formattedDate, local) {
                    val subscribers = visiblePlans.getOrPut(formattedDate) { mutableSetOf() }
                    subscribers.add(local)
                    onDispose {
                        subscribers.remove(local)
                        if (subscribers.isEmpty()) visiblePlans.remove(formattedDate)
                    }
                }
                val stored = local.value.ifBlank { listedPlans[formattedDate].orEmpty() }
                val plans = summaryPlans(date, today, stored, archived?.first)
                val lines = remember(plans, cache) {
                    cache.get(plans) ?: CardLines(plans).also { cache.put(plans, it) }
                }
                if ((extra[index] ?: 0) != lines.extra) SideEffect {
                    extra = if (lines.extra == 0) extra - index else extra + (index to lines.extra)
                }
                if (part > lines.extra) return@items
                val last = part == lines.extra
                val prefix = plansState.plansPrefix.ifEmpty { repo.getPlansPrefix() }
                val textColor = when {
                    date == today -> MaterialTheme.colorScheme.primary
                    date.isBefore(today) || plans.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(64.dp))
                    Column(Modifier.weight(1f).padding(start = 4.dp, bottom = if (last) 16.dp else 0.dp)) {
                        val formatted = remember(date, today.year, locale) {
                            date.formatDateLabel(if (date.year == today.year) dateFormatter else dateFormatterWithYear)
                        }
                        val dateLabel = when (date) {
                            today -> stringResource(R.string.summary_today_date, formatted)
                            today.minusDays(1) -> stringResource(R.string.summary_yesterday_date, formatted)
                            today.plusDays(1) -> stringResource(R.string.summary_tomorrow_date, formatted)
                            else -> formatted
                        }
                        if (part == 0) Text(dateLabel, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (date == today) FontWeight.Bold else FontWeight.Medium,
                            color = textColor)
                        if (plans.isBlank()) {
                            Text(stringResource(R.string.summary_no_plans), modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            CardSection(part == 0, last, summary = true) {
                                lines.Rows(part, prefix, plainWhenEmpty = true) { lineIndex ->
                                    if ((date.isBefore(today) || stored.isBlank()) && archived != null)
                                        historyViewModel.toggleHistoryPlanCompletion(archived.second, lineIndex)
                                    else plansViewModel.toggleSummaryPlanCompletion(formattedDate, lineIndex, stored)
                                }
                            }
                        }
                    }
                }
            }
        }
            val path = remember { Path() }
            val stroke = remember(density) { Stroke(with(density) { 2.dp.toPx() }) }
            Canvas(Modifier.matchParentSize()) {
                val layout = listState.layoutInfo
                if (layout.visibleItemsInfo.isEmpty()) return@Canvas
                val baseX = 30.dp.toPx()
                val amplitude = 28.dp.toPx()
                val lag = curveLag
                fun lineX(y: Float): Float = baseX + summaryCurveOffset(viewportTop + y, screenHeight, lag, amplitude)
                path.reset()
                path.moveTo(lineX(0f), 0f)
                val step = 4.dp.toPx()
                var y = step
                while (y < size.height) {
                    path.lineTo(lineX(y), y)
                    y += step
                }
                path.lineTo(lineX(size.height), size.height)
                drawPath(path, lineColor, style = stroke)
                val dotOffset = 23.dp.toPx()
                layout.visibleItemsInfo.forEach { item ->
                    if (item.index != sections.start(sections.index(item.index))) return@forEach
                    val dotY = item.offset - layout.viewportStartOffset + dotOffset
                    if (dotY in 0f..size.height) {
                        drawCircle(lineColor, 5.dp.toPx(), Offset(lineX(dotY), dotY))
                    }
                }
            }
        }
    }
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = pickedMillis ?: today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DisposableEffect(datePickerState) {
            onDispose { pickedMillis = datePickerState.selectedDateMillis }
        }
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        val days = ChronoUnit.DAYS.between(anchor, date)
                        val target = (SUMMARY_TODAY_INDEX.toLong() + days).coerceIn(0, Int.MAX_VALUE.toLong() - 1).toInt()
                        scope.launch { listState.scrollToItem(sections.start(target)) }
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.button_done)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.button_cancel)) } }
        ) { DatePicker(state = datePickerState, dateFormatter = rememberDatePickerLabelFormatter()) }
    }

}

internal class SummaryCurveSpring(private val maxLag: Float) {
    private val spring = FloatSpringSpec(dampingRatio = 0.55f, stiffness = 140f)
    private var lag = 0f
    private var velocity = 0f

    val isAtRest: Boolean get() = lag == 0f && velocity == 0f

    fun advance(elapsedNanos: Long, scroll: Float): Float {
        val displacedLag = (lag + scroll * 0.3f).coerceIn(-maxLag, maxLag)
        lag = spring.getValueFromNanos(elapsedNanos, displacedLag, 0f, velocity)
        velocity = spring.getVelocityFromNanos(elapsedNanos, displacedLag, 0f, velocity)

        if (scroll == 0f && abs(lag) <= 0.5f && abs(velocity) <= 1f) {
            lag = 0f
            velocity = 0f
        }
        return lag
    }
}
