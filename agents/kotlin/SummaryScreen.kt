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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.aurikqq.planify.components.PlansUnit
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
fun SummaryScreen(repo: Repository, plansViewModel: PlansScreenViewModel) {
    val historyViewModel: HistoryScreenViewModel = viewModel(factory = HistoryScreenViewModelFactory(repo))
    val historyState by historyViewModel.uiState.collectAsState()
    val plansState by plansViewModel.uiState.collectAsState()
    val anchor = remember { LocalDate.now() }
    val today = remember(plansState.currentDate) {
        runCatching { LocalDate.parse(plansState.currentDate, DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault())) }.getOrDefault(LocalDate.now())
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = SUMMARY_TODAY_INDEX)
    val scope = rememberCoroutineScope()
    val storageFormatter = remember { DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault()) }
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
    var revision by remember { mutableIntStateOf(0) }
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    val history by produceState(emptyMap<LocalDate, Pair<String, String>>(), historyState.plansList) {
        value = withContext(Dispatchers.Default) {
            historyState.plansList.mapNotNull { entry ->
                runCatching { LocalDate.parse(repo.reformatHistoryDate(entry.second), storageFormatter) to entry }.getOrNull()
            }.asReversed().toMap()
        }
    }
    val listedPlans = remember(plansState.days) { plansState.days.associate { it.second to it.first } }
    LaunchedEffect(repo) {
        repo.plansUpdatedFlow.collect { revision++ }
    }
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

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.summary_title)) {
            IconButton(onClick = { showDatePicker = true }) {
                Icon(Icons.Default.DateRange, stringResource(R.string.summary_choose_date))
            }
            TextButton(onClick = {
                val target = (SUMMARY_TODAY_INDEX.toLong() + ChronoUnit.DAYS.between(anchor, today)).toInt()
                val dotOffset = with(density) { 23.dp.toPx() }
                val centerOffset = (viewportTop + dotOffset - screenHeight / 2f).toInt()
                scope.launch { listState.animateScrollToItem(target, scrollOffset = centerOffset) }
            }) {
                Text(stringResource(R.string.summary_today))
            }
        }
        val lineColor = MaterialTheme.colorScheme.primary
        Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().nestedScroll(curveScroll).onGloballyPositioned {
            viewportTop = it.positionInRoot().y
            screenHeight = it.findRootCoordinates().size.height.toFloat()
        },
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 112.dp)) {
            items(count = Int.MAX_VALUE, key = { it }) { index ->
                val date = summaryDate(anchor, index)
                val formattedDate = date.format(storageFormatter)
                val archived = history[date]
                val stored = remember(formattedDate, revision, listedPlans) {
                    val localPlans = repo.getPlansForDate(formattedDate)
                    if (!repo.havePlansForDate(formattedDate)) localPlans.ifBlank { listedPlans[formattedDate] ?: "" } else localPlans
                }
                val plans = summaryPlans(date, today, stored, archived?.first)
                val prefix = plansState.plansPrefix.ifEmpty { repo.getPlansPrefix() }
                val textColor = when {
                    date == today -> MaterialTheme.colorScheme.primary
                    date.isBefore(today) || plans.isBlank() -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurface
                }
                Row(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(64.dp))
                    Column(Modifier.weight(1f).padding(start = 4.dp, bottom = 16.dp)) {
                        val formatted = date.format(if (date.year == today.year) dateFormatter else dateFormatterWithYear)
                        val dateLabel = when (date) {
                            today -> stringResource(R.string.summary_today_date, formatted)
                            today.minusDays(1) -> stringResource(R.string.summary_yesterday_date, formatted)
                            today.plusDays(1) -> stringResource(R.string.summary_tomorrow_date, formatted)
                            else -> formatted
                        }
                        Text(dateLabel, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (date == today) FontWeight.Bold else FontWeight.Medium,
                            color = textColor)
                        if (plans.isBlank()) {
                            Text(stringResource(R.string.summary_no_plans), modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp)) {
                                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    plans.lines().forEachIndexed { lineIndex, line ->
                                        val trimmed = line.trimStart()
                                        if (trimmed.isNotBlank()) {
                                            if (prefix.isNotEmpty() && trimmed.startsWith(prefix)) {
                                                val done = trimmed.startsWith("$prefix*")
                                                val text = trimmed.removePrefix(if (done) "$prefix*" else prefix).trim()
                                                PlansUnit(isDone = done, text = text, onClick = {
                                                    if ((date.isBefore(today) || stored.isBlank()) && archived != null)
                                                        historyViewModel.toggleHistoryPlanCompletion(archived.second, lineIndex)
                                                    else plansViewModel.toggleSummaryPlanCompletion(formattedDate, lineIndex, stored)
                                                })
                                            } else Text(line, color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
            Canvas(Modifier.matchParentSize()) {
                val layout = listState.layoutInfo
                if (layout.visibleItemsInfo.isEmpty()) return@Canvas
                val baseX = 30.dp.toPx()
                val amplitude = 28.dp.toPx()
                val lag = curveLag
                fun lineX(y: Float): Float = baseX + summaryCurveOffset(viewportTop + y, screenHeight, lag, amplitude)
                val path = Path()
                path.moveTo(lineX(0f), 0f)
                val step = 4.dp.toPx()
                var y = step
                while (y < size.height) {
                    path.lineTo(lineX(y), y)
                    y += step
                }
                path.lineTo(lineX(size.height), size.height)
                drawPath(path, lineColor, style = Stroke(2.dp.toPx()))
                val dotOffset = 23.dp.toPx()
                layout.visibleItemsInfo.forEach { item ->
                    val dotY = item.offset - layout.viewportStartOffset + dotOffset
                    if (dotY in 0f..size.height) {
                        drawCircle(lineColor, 5.dp.toPx(), Offset(lineX(dotY), dotY))
                    }
                }
            }
        }
    }
    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        val days = ChronoUnit.DAYS.between(anchor, date)
                        val target = (SUMMARY_TODAY_INDEX.toLong() + days).coerceIn(0, Int.MAX_VALUE.toLong() - 1).toInt()
                        scope.launch { listState.scrollToItem(target) }
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.button_done)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.button_cancel)) } }
        ) { DatePicker(state = datePickerState) }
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
