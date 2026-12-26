package com.aurikqq.planify.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Transition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.LocalSeasonalEffects
import com.aurikqq.planify.PlanifyApp
import com.aurikqq.planify.PREFERENCES_NAME
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.RequestNotificationsPermission
import com.aurikqq.planify.ScreenTransitionMillis
import com.aurikqq.planify.MainPager
import com.aurikqq.planify.PlanifyDrawerWidth
import com.aurikqq.planify.SwipeAction
import com.aurikqq.planify.screenSwipe
import com.aurikqq.planify.checkUpdates
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTextButton
import com.aurikqq.planify.components.AnimatedTonalButton
import com.aurikqq.planify.downloadApk
import com.aurikqq.planify.findDownloadedUpdate
import com.aurikqq.planify.installApk
import com.aurikqq.planify.mainScreenTabs
import com.aurikqq.planify.rememberDatePickerLabelFormatter
import com.aurikqq.planify.viewmodels.HistoryScreenViewModel
import com.aurikqq.planify.viewmodels.HistoryScreenViewModelFactory
import com.aurikqq.planify.viewmodels.NotesScreenViewModel
import com.aurikqq.planify.viewmodels.NotesScreenViewModelFactory
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import com.aurikqq.planify.viewmodels.PlansScreenViewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainScreen(
    context: Context,
    viewModel: PlansScreenViewModel,
    uiState: PlansScreenUiState,
    scope: CoroutineScope,
    pagerState: PagerState,
    isHistoryShown: Boolean,
    historyTransition: Transition<Boolean>,
    onStartDrawerSwipe: () -> SwipeAction?,
    onStartActivitiesSwipe: () -> SwipeAction?,
    modifier: Modifier = Modifier,
    isActive: Boolean = true
) {
    var showUpdateDialog by remember { mutableStateOf(false) }


    val boundarySwipe: (Boolean, Float) -> SwipeAction? = { left, _ ->
        if (left) onStartActivitiesSwipe() else onStartDrawerSwipe()
    }
    val screenGestures = if (isActive && !isHistoryShown) {
        Modifier.screenSwipe(isHistoryShown) { left, width ->
            val start = pagerState.settledPage
            val direction = if (left) 1 else -1
            val adjacentTab = start + direction
            when {
                pagerState.isScrollInProgress || width <= 0f -> null
                adjacentTab in mainScreenTabs.indices -> {
                    var applied = 0f
                    SwipeAction(
                        width,
                        move = { distance ->
                            applied += pagerState.dispatchRawDelta(direction * distance - applied)
                        },
                        finish = { complete, _ ->
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    if (complete) adjacentTab else start,
                                    animationSpec = tween(ScreenTransitionMillis)
                                )
                            }
                        }
                    )
                }
                else -> boundarySwipe(left, width)
            }
        }
    } else Modifier

    LaunchedEffect(uiState.loaded, uiState.isUpdatePopupShown) {
        if (uiState.loaded && !uiState.isUpdatePopupShown) {
            showUpdateDialog = true
        }
    }

    if (showUpdateDialog) {
        UpdateDialog {
            viewModel.updatePopupShown(true)
            showUpdateDialog = false
        }
    }

    if (uiState.isDatePickerShown) {
        val format = remember { DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT) }
        val chosenDates = remember(uiState.days) { uiState.days.mapTo(hashSetOf()) { it.second } }
        val currentDates by androidx.compose.runtime.rememberUpdatedState(chosenDates)
        val selectable = remember {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val date = Instant.ofEpochMilli(utcTimeMillis).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                    return date.isAfter(LocalDate.now()) && date.format(format) !in currentDates
                }
            }
        }
        val datePickerState = rememberDatePickerState(selectableDates = selectable)
        DatePickerDialog(
            onDismissRequest = { viewModel.hideDatePicker() },
            confirmButton = {
                val isEnabled = datePickerState.selectedDateMillis?.let(selectable::isSelectableDate) == true

                AnimatedElevatedButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(java.time.ZoneOffset.UTC)
                                .toLocalDate()

                            val dayDate = date.format(format)
                            viewModel.selectDate(dayDate)
                            viewModel.getDateFromPicker(dayDate)
                            viewModel.hideDatePicker()
                        }
                    },
                    enabled = isEnabled
                ) {
                    Text(stringResource(R.string.button_done))
                }
            },

            dismissButton = {
                TextButton(
                    onClick = { viewModel.hideDatePicker() }
                ) {
                    Text(stringResource(R.string.button_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState, dateFormatter = rememberDatePickerLabelFormatter())
        }
    }

    Box(modifier.fillMaxSize().then(screenGestures)) {
        val progress = historyTransition.animateFloat(
            transitionSpec = { tween(ScreenTransitionMillis) }, label = "history"
        ) { if (it) 1f else 0f }
        val showPager = !historyTransition.currentState || !historyTransition.targetState
        val focusManager = LocalFocusManager.current
        LaunchedEffect(isHistoryShown) {
            if (isHistoryShown) focusManager.clearFocus()
        }
        // Keep the pager composed, but never place it behind the settled history.
        Box(Modifier.fillMaxSize()
            .then(if (showPager) Modifier else Modifier.clearAndSetSemantics {})
            .layout { measurable, constraints ->
                val pager = if (showPager) measurable.measure(constraints) else null
                layout(constraints.maxWidth, constraints.maxHeight) {
                    pager?.placeWithLayer(0, 0) {
                        translationX = -progress.value * (size.width / 7f)
                        alpha = 1f - progress.value
                    }
                }
            }) {
            MainPager(context, viewModel, pagerState, isActive && !isHistoryShown, boundarySwipe)
        }
        if (historyTransition.currentState || historyTransition.targetState) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                translationX = (1f - progress.value) * (size.width / 7f)
                alpha = progress.value
            }) {
                HistoryScreen()
            }
        }
    }
}

@Composable
internal fun TabletDaysPanel(uiState: PlansScreenUiState, viewModel: PlansScreenViewModel) {
    Column(Modifier.width(PlanifyDrawerWidth).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
        PlanifyDrawerTitle()
        DaysList(uiState, Modifier.weight(1f), onRemoveDay = { viewModel.removeDay(it) }) {
            viewModel.selectDate(it)
            viewModel.setIsDaysListEditing(false)
        }
        DrawerActions(uiState, viewModel)
    }
}

@Composable
internal fun DrawerContent(
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel,
    drawerState: AnchoredDraggableState<DrawerValue>,
    onClose: () -> Unit
) {
    LaunchedEffect(drawerState, viewModel) {
        snapshotFlow { drawerState.settledValue == DrawerValue.Closed && !drawerState.isAnimationRunning }
            .collect { closed -> if (closed) viewModel.setIsDaysListEditing(false) }
    }
    val visible by remember(drawerState) {
        derivedStateOf { drawerState.offset.isFinite() && drawerState.offset > drawerState.anchors.positionOf(DrawerValue.Closed) }
    }
    // Build the title, controls and list on separate frames. A gesture
    // always wins, even if it starts before data has loaded.
    var prepared by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible, uiState.loaded) {
        if (visible) prepared = 3
        if (!uiState.loaded) return@LaunchedEffect
        while (prepared < 3) {
            androidx.compose.runtime.withFrameNanos { }
            prepared++
        }
    }
    ModalDrawerSheet(
        modifier = Modifier.width(PlanifyDrawerWidth),
        drawerShape = androidx.compose.ui.graphics.RectangleShape,
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerTonalElevation = 0.dp,
        windowInsets = WindowInsets.systemBars
    ) {
        if (!visible && prepared == 0) return@ModalDrawerSheet
        PlanifyDrawerTitle()

        if (!visible && prepared < 3) Spacer(Modifier.weight(1f))
        else DaysList(uiState, Modifier.weight(1f), onRemoveDay = { viewModel.removeDay(it) }) {
            if (!uiState.isDaysListEditing) {
                viewModel.selectDate(it)
                onClose()
            }
        }

        if (visible || prepared >= 2) DrawerActions(uiState, viewModel)
    }
}

@Composable
private fun PlanifyDrawerTitle() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 16.dp, top = 8.dp, bottom = 16.dp)
            .height(32.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_planify_mark),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.size(8.dp))
        PlanifyTitle()
    }
}

@Composable
private fun DrawerActions(uiState: PlansScreenUiState, viewModel: PlansScreenViewModel) {
    Column(Modifier.padding(top = 12.dp, bottom = 12.dp)) {
        TextButton(
            onClick = viewModel::showDatePicker,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.button_add_day))
            Spacer(Modifier.weight(1f))
        }
        AnimatedTextButton(
            onClick = { viewModel.setIsDaysListEditing(!uiState.isDaysListEditing) },
            modifier = Modifier.fillMaxWidth(),
            enabled = uiState.days.isNotEmpty()
        ) {
            Icon(Icons.Default.EditCalendar, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.button_edit_list))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun PlanifyTitle() {
    val color = MaterialTheme.colorScheme.primary
    if (!LocalSeasonalEffects.current) {
        Text("Planify", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
        return
    }

    val hat = InlineTextContent(Placeholder(20.sp, 26.sp, PlaceholderVerticalAlign.TextTop)) {
        Box {
            Text("y", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = color)
            Image(
                painterResource(R.drawable.christmas_hat), contentDescription = null,
                modifier = Modifier.size(20.dp).align(Alignment.TopCenter).offset(y = (-4).dp)
                    .graphicsLayer {
                        scaleX = -1f
                        rotationZ = 20f
                    }
            )
        }
    }
    Text(
        text = buildAnnotatedString {
            append("Planif")
            appendInlineContent("hat", "y")
        },
        inlineContent = mapOf("hat" to hat),
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = color
    )
}

@Composable
fun UpdateDialog(onClickOrDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClickOrDismiss,
        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(0.92f),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            val title = stringResource(R.string.changelog_dialog_title)
            Text(if (LocalSeasonalEffects.current) "🎄 $title" else title)
        },
        text = {
            Text(
                text = stringResource(R.string.changelog_body),
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            AnimatedTextButton(onClick = onClickOrDismiss) {
                Text(stringResource(R.string.button_got_it))
            }
        }
    )
}

private enum class UpdateButtonStage { DOWNLOAD, PROGRESS, INSTALL }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UpdateLabel(fullWidth: Boolean = false) {
    val context = LocalContext.current
    val updateDownloadedMessage = stringResource(R.string.toast_update_downloaded)
    var isUpdateAvailable by remember { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var dlProgress by remember { mutableIntStateOf(0) }
    var apk by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(800)
        val downloaded = findDownloadedUpdate(context)
        if (downloaded != null) {
            apk = downloaded
            dlProgress = 100
            isUpdateAvailable = true
        } else {
            isUpdateAvailable = checkUpdates(context)
        }
    }

    val stage = when {
        isDownloading -> UpdateButtonStage.PROGRESS
        dlProgress >= 100 -> UpdateButtonStage.INSTALL
        else -> UpdateButtonStage.DOWNLOAD
    }

    AnimatedVisibility(visible = isUpdateAvailable, enter = fadeIn(tween(120)), exit = fadeOut()) {
        Column {
            AnimatedTonalButton(
                onClick = {
                    if (dlProgress < 100 && !isDownloading) {
                        isDownloading = true
                        updateScope.launch {
                            try {
                                val downloaded = downloadApk(context) { dlProgress = it.toInt() }
                                withContext(Dispatchers.Main) {
                                    apk = downloaded
                                    dlProgress = 100
                                    isDownloading = false
                                    Toast.makeText(context, updateDownloadedMessage, Toast.LENGTH_LONG).show()
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    dlProgress = 0
                                    isDownloading = false
                                    Toast.makeText(context, if (e is com.aurikqq.planify.IncompatibleUpdateException)
                                        R.string.updater_incompatible else R.string.updater_fail, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    } else if (dlProgress >= 100 && !isDownloading) {
                        installApk(context, apk)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .padding(
                        horizontal = if (fullWidth) 0.dp else animateDpAsState(if (isDownloading) 32.dp else 16.dp).value,
                        vertical = 0.dp
                    )
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                AnimatedContent(
                    targetState = stage,
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    transitionSpec = {
                        val fadeSpec = tween<Float>(ScreenTransitionMillis)
                        val incoming = slideInVertically(tween(ScreenTransitionMillis)) { it } + fadeIn(fadeSpec)
                        val outgoing = slideOutVertically(tween(ScreenTransitionMillis)) { -it } + fadeOut(fadeSpec)
                        (incoming togetherWith outgoing).using(null)
                    },
                    label = "updateButtonStage"
                ) { currentStage ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when (currentStage) {
                            UpdateButtonStage.DOWNLOAD -> Text(stringResource(R.string.button_download_update))
                            UpdateButtonStage.INSTALL -> Text(stringResource(R.string.button_click_to_update))
                            UpdateButtonStage.PROGRESS -> UpdateProgress(dlProgress)
                        }
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UpdateProgress(progress: Int) {
    val textMeasurer = rememberTextMeasurer()
    val percentStyle = LocalTextStyle.current.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    val percentWidth = with(LocalDensity.current) {
        textMeasurer.measure("100%", style = percentStyle, maxLines = 1).size.width.toDp()
    }
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.label_downloading), color = color)
        Spacer(Modifier.width(32.dp))
        Text(
            "$progress%",
            modifier = Modifier.width(percentWidth),
            color = color,
            style = percentStyle,
            textAlign = TextAlign.End,
            maxLines = 1
        )
        Spacer(Modifier.width(8.dp))
        CircularWavyProgressIndicator(
            progress = { progress / 100f },
            color = color,
            trackColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(32.dp)
        )
    }
}
