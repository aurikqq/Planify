package com.aurikqq.planify.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aurikqq.planify.ActivityDefinition
import com.aurikqq.planify.ActivityPlanInput
import com.aurikqq.planify.AlarmScheduler
import com.aurikqq.planify.LocalSeasonalEffects
import com.aurikqq.planify.R
import com.aurikqq.planify.components.AnimatedNoteActionButton
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.PlanRow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import com.aurikqq.planify.components.CardMotionMillis
import com.aurikqq.planify.components.cardCollapse
import com.aurikqq.planify.components.cardExpand
import com.aurikqq.planify.createNotificationChannel
import com.aurikqq.planify.formatDateLabel
import com.aurikqq.planify.isKeyboardOpen
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration

data class PlansScreenUiState(
    val loaded: Boolean = false,
    val days: List<Pair<String, String>> = emptyList(),
    val activities: List<ActivityDefinition> = emptyList(),
    val currentDate: String = "",
    val selectedDate: String = "",
    val selectedPickerDate: String = "",
    val plansForSelectedDate: String = "",
    val havePlans: Boolean = false,
    val isDaysListEditing: Boolean = false,
    val isDatePickerShown: Boolean = false,
    val isPlanEditing: Boolean = false,
    val tempPlanInput: String = "",
    val isFirstLaunch: Boolean = true,
    val isUpdatePopupShown: Boolean = true,
    val plansNotificationsEnabled: Boolean = true,
    val resetNotificationsEnabled: Boolean = true,
    val isSignedIn: Boolean = false,
    val email: String = "null",
    val plansPrefix: String = "",
    val isPermissionDialogShown: Boolean = false
)

internal class PlansEditorFocus {
    var focusedDay by mutableStateOf<Pair<String, String>?>(null)
    var restoreDay by mutableStateOf<Pair<String, String>?>(null)
    var drawerOpening by mutableStateOf(false)
    var bounds: LayoutCoordinates? = null
}

internal val LocalPlansEditorFocus = compositionLocalOf { PlansEditorFocus() }

@Composable
fun DaysListItem(
    hasDays: Boolean,
    date: String,
    isSelected: Boolean = false,
    isDaysListEditing: Boolean = false,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val removeSpace = 64.dp
    val duration = 220
    val edgePadding = if (isSelected) 8.dp else 0.dp
    val endPadding by animateDpAsState(
        targetValue = edgePadding + if (isDaysListEditing) removeSpace else 0.dp,
        animationSpec = tween(duration),
        label = "SelectedDayInset"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .height(64.dp)
            .fillMaxWidth()
            .clipToBounds()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = endPadding)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                    else Color.Transparent
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(36.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                )
            }

            Text(
                text = date,
                color = if (hasDays)
                    MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onBackground,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.padding(start = if (isSelected) 16.dp else 0.dp)
            )
        }

        if (isSelected && LocalSeasonalEffects.current) {
            Image(
                painterResource(R.drawable.snowflake),
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(end = endPadding + 12.dp).size(32.dp).rotate(15f)
            )
        }

        if (onRemove != null) {
            val removal = remember { androidx.compose.animation.core.MutableTransitionState(isDaysListEditing) }
            removal.targetState = isDaysListEditing
            if (removal.currentState || removal.targetState || !removal.isIdle) AnimatedVisibility(
                visibleState = removal,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally(tween(duration)) { it } + fadeIn(tween(duration)),
                exit = slideOutHorizontally(tween(duration)) { it } + fadeOut(tween(duration))
            ) {
                TextButton(
                    onClick = onRemove,
                    enabled = isDaysListEditing,
                    modifier = Modifier.width(removeSpace)
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.a11y_delete))
                }
            }
        }
    }
}

@Composable
fun DaysList(
    uiState: PlansScreenUiState,
    modifier: Modifier,
    onRemoveDay: (Pair<String, String>) -> Unit,
    onDateSelected: (String) -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val tomorrow = stringResource(R.string.label_tomorrow)
    val format = remember { DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT) }
    val current = remember(uiState.currentDate) {
        runCatching { LocalDate.parse(uiState.currentDate, format) }.getOrDefault(LocalDate.now())
    }
    val output = remember(locale) { mutableMapOf<String, DateTimeFormatter>() }
    val days = remember(uiState.days) { uiState.days.distinctBy { it.second } }
    var pendingRemoval by remember(uiState.email, uiState.isDaysListEditing) {
        mutableStateOf<Pair<String, String>?>(null)
    }

    pendingRemoval?.let { day ->
        val date = remember(day.second, locale) {
            val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)
            LocalDate.parse(day.second, format).formatDateLabel(dateFormat)
        }
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(stringResource(R.string.day_delete_title)) },
            text = { Text(stringResource(R.string.day_delete_confirm, date)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRemoval = null
                    if (days.any { it.second == day.second }) onRemoveDay(day)
                }) { Text(stringResource(R.string.a11y_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text(stringResource(R.string.button_cancel)) }
            }
        )
    }

    LazyColumn(modifier) {
        item("today") {
            DaysListItem(days.isNotEmpty(), stringResource(R.string.label_today),
                uiState.currentDate == uiState.selectedPickerDate, uiState.isDaysListEditing,
                onClick = { onDateSelected(uiState.currentDate) })
        }
        items(days.size, key = { days[it].second }) { index ->
            val day = days[index]
            val label = remember(day.second, current, locale, tomorrow) {
                val date = runCatching { LocalDate.parse(day.second, format) }.getOrNull() ?: return@remember null
                val difference = ChronoUnit.DAYS.between(current, date)
                val pattern = if (difference in 2..7) "dMMMM E"
                    else if (current.year == date.year) "dMMMM" else "dMMMM yyyy"
                if (difference == 1L) tomorrow else date.formatDateLabel(output.getOrPut(pattern) {
                    DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, pattern), locale)
                })
            }
            if (label != null) DaysListItem(true, label, day.second == uiState.selectedPickerDate, uiState.isDaysListEditing,
                onRemove = { pendingRemoval = day },
                modifier = Modifier.animateItem(
                    fadeOutSpec = tween(CardMotionMillis),
                    placementSpec = tween(CardMotionMillis)
                ),
                onClick = { onDateSelected(day.second) })
        }
    }
}

@Composable
private fun PlanBlock(
    lines: List<String>, start: Int, end: Int, first: Boolean, last: Boolean,
    prefix: String, active: Boolean, onToggle: (Int) -> Unit, modifier: Modifier = Modifier
) {
    val top = if (first) 12.dp else 0.dp
    val bottom = if (last) 12.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    Column(modifier) {
        Card(
            shape = shape,
            elevation = CardDefaults.cardElevation(0.dp),
            modifier = Modifier.padding(8.dp, if (first) 8.dp else 0.dp, 8.dp, if (last) 8.dp else 0.dp)
                .widthIn(max = 800.dp).fillMaxWidth()
                .then(if (first && last) Modifier else Modifier.drawWithContent {
                    val margin = 12.dp.toPx()
                    clipRect(-margin, if (first) -margin else 0f, size.width + margin,
                        size.height + if (last) margin else 0f) { this@drawWithContent.drawContent() }
                })
                .shadow(4.dp, shape, clip = false)
        ) {
            Column(Modifier.padding(16.dp, if (first) 16.dp else 0.dp, 16.dp, if (last) 16.dp else 0.dp)
                .animateContentSize(tween(CardMotionMillis))) {
                if (first) Text(stringResource(R.string.plans_card_title), fontSize = 18.sp,
                    fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 8.dp))
                for (index in start until end) {
                    PlanRow(lines[index], prefix, active) { onToggle(index) }
                }
            }
        }
        if (last) Spacer(Modifier.size(24.dp))
    }
}

@Composable
fun DailyPlansScreen(
    context: Context,
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel = viewModel(),
    canRestoreFocus: Boolean = true,
    //onPlansRendered: (Rect) -> Unit
) {
    if (!uiState.loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    val selected = uiState.email to uiState.selectedPickerDate
    val editorFocus = LocalPlansEditorFocus.current
    LaunchedEffect(uiState.email) {
        if (editorFocus.restoreDay?.first != uiState.email) editorFocus.restoreDay = null
    }
    var visible by remember { mutableStateOf(selected) }
    var previousDay by remember { mutableStateOf(uiState) }
    val opacity = remember { Animatable(1f) }
    SideEffect {
        if (visible == selected) previousDay = uiState
    }
    LaunchedEffect(selected) {
        if (selected != visible) {
            if (selected.first != visible.first) opacity.snapTo(0f)
            else opacity.animateTo(0.18f, tween(100))
            visible = selected
        }
        opacity.animateTo(1f, tween(160))
    }
    key(visible) {
        val active = visible == selected
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value }) {
            DailyPlansContent(context, if (active) uiState else previousDay, viewModel, active, canRestoreFocus)
        }
    }

}

@Composable
private fun DailyPlansContent(
    context: Context,
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel,
    active: Boolean,
    canRestoreFocus: Boolean
) {
    var planInput by remember(uiState.selectedPickerDate, uiState.isPlanEditing) {
        mutableStateOf(TextFieldValue(uiState.tempPlanInput, TextRange(uiState.tempPlanInput.length)))
    }
    LaunchedEffect(uiState.tempPlanInput) {
        if (planInput.text != uiState.tempPlanInput) {
            planInput = TextFieldValue(uiState.tempPlanInput, TextRange(uiState.tempPlanInput.length))
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                context.startActivity(intent)
            }
        }
        viewModel.hidePermissionDialog()
    }

    val checkPermissions = {
        val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true

        val hasAlarmPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.canScheduleExactAlarms()
        } else true

        hasNotificationPermission && hasAlarmPermission
    }

    if (active && uiState.isPermissionDialogShown) {
        AlertDialog(
            onDismissRequest = { viewModel.hidePermissionDialog() },
            title = { Text(stringResource(R.string.permission_dialog_title)) },
            text = { Text(stringResource(R.string.permission_dialog_text)) },
            confirmButton = {
                TextButton(onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                            if (!alarmManager.canScheduleExactAlarms()) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                context.startActivity(intent)
                            }
                        }
                        viewModel.hidePermissionDialog()
                    }
                }) {
                    Text(stringResource(R.string.permission_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.hidePermissionDialog() }) {
                    Text(stringResource(R.string.permission_dialog_dismiss))
                }
            }
        )
    }

    val top by animateDpAsState(if (uiState.havePlans) 24.dp else 48.dp, tween())
    val verticalBias by animateFloatAsState(if (uiState.havePlans) -1f else 0f, tween(240), label = "planListAlignment")
    val bottomLabels = listOf(
        stringResource(R.string.bottom_text_no_plans_0),
        stringResource(R.string.bottom_text_no_plans_1),
        stringResource(R.string.bottom_text_no_plans_2)
    ) + if (LocalSeasonalEffects.current) {
        listOf(
            stringResource(R.string.bottom_text_no_plans_xmas),
            stringResource(R.string.bottom_text_no_plans_xmas_2),
            stringResource(R.string.bottom_text_no_plans_xmas_3),
            stringResource(R.string.bottom_text_no_plans_xmas_4),
            stringResource(R.string.bottom_text_no_plans_xmas_5)
        )
    } else emptyList()

    val labelText = remember(bottomLabels) { bottomLabels.random() }

    val lines = remember(uiState.plansForSelectedDate) { uiState.plansForSelectedDate.lines() }
    val showPlan = uiState.havePlans && !uiState.isPlanEditing && uiState.plansForSelectedDate.isNotBlank()
    val onToggle = remember(active, viewModel) { { index: Int -> if (active) viewModel.togglePlanCompletion(index) } }
    val listState = rememberLazyListState()
    val editorFocus = LocalPlansEditorFocus.current
    val day = uiState.email to uiState.selectedPickerDate
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val editorIndex = if (lines.size > 64 && showPlan) (lines.size + 7) / 8 else 1
    val restoreFocus = active && canRestoreFocus && !editorFocus.drawerOpening && editorFocus.restoreDay == day
    LaunchedEffect(restoreFocus) {
        if (restoreFocus) {
            if (listState.layoutInfo.visibleItemsInfo.none { it.key == "editor" }) {
                listState.scrollToItem(editorIndex)
            }
            if (focusRequester.requestFocus()) {
                keyboard?.show()
            }
        }
    }

    val keyboardOpen = isKeyboardOpen()
    var viewportHeight by remember { mutableStateOf(0) }
    val maximumInputHeight = if (keyboardOpen && viewportHeight > 0) {
        with(LocalDensity.current) { (viewportHeight.toDp() - 64.dp).coerceIn(120.dp, 600.dp) }
    } else 600.dp

    LazyColumn(
        state = listState,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp, BiasAlignment.Vertical(verticalBias)),
        contentPadding = PaddingValues(
            start = 8.dp, top = top, end = 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 80.dp + 32.dp
        ),
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .onSizeChanged { viewportHeight = it.height }
    ) {
        if (lines.size > 64 && showPlan) {
            // A long plan still looks like one card. Compose only the visible groups.
            val blocks = (lines.size + 7) / 8
            items(blocks, key = { "plan-block-$it" }, contentType = { "plan-block" }) { block ->
                val first = block == 0
                val last = block == blocks - 1
                val start = block * 8
                PlanBlock(lines, start, minOf(start + 8, lines.size), first, last,
                    uiState.plansPrefix, active, onToggle, Modifier.animateItem())
            }
        } else {
            item("plans") {
                AnimatedVisibility(visible = showPlan, enter = cardExpand, exit = cardCollapse) {
                    PlanBlock(lines, 0, lines.size, true, true, uiState.plansPrefix, active, onToggle)
                }
            }
        }
        item("editor") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val onInputChange: (TextFieldValue) -> Unit = {
                    if (active) {
                        val textChanged = planInput.text != it.text
                        planInput = it
                        if (textChanged) viewModel.onTempPlanInputChange(it.text)
                    }
                }
                val inputLabel = when {
                    uiState.isPlanEditing -> R.string.label_edit_plans
                    uiState.havePlans -> R.string.label_add_plans
                    else -> R.string.label_set_plans
                }
                val cardCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
                Card(
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(8.dp)
                        .onGloballyPositioned {
                            cardCoordinates[0] = it
                            if (editorFocus.focusedDay == day) editorFocus.bounds = it
                        }
                        .then(if (keyboardOpen) Modifier else Modifier.animateContentSize(tween(CardMotionMillis)))
                ) {
                    ActivityPlanInput(planInput, onInputChange, stringResource(inputLabel),
                        uiState.activities, uiState.plansPrefix,
                        Modifier.padding(16.dp).heightIn(max = maximumInputHeight),
                        enabled = active,
                        fieldModifier = Modifier.focusRequester(focusRequester).onFocusChanged {
                            if (it.isFocused) {
                                editorFocus.focusedDay = day
                                editorFocus.bounds = cardCoordinates[0]
                                editorFocus.restoreDay = null
                            } else if (editorFocus.focusedDay == day) {
                                editorFocus.focusedDay = null
                                editorFocus.bounds = null
                            }
                        })
                }
                Spacer(modifier = Modifier.size(16.dp))
                AnimatedContent(
                    targetState = uiState.havePlans,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) },
                    label = "planActions"
                ) { hasPlans ->
                    if (!hasPlans) {
                        val isEnabled = active && uiState.tempPlanInput.isNotBlank()

                        AnimatedButton(
                            onClick = {
                                viewModel.updateAccount()
                                viewModel.saveNewPlans()
                                AlarmScheduler.refreshReminders(context, createChannel = true)
                                if (!checkPermissions()) viewModel.showPermissionDialog()
                            },
                            enabled = isEnabled
                        ) {
                            Text(text = stringResource(R.string.button_set_plans))
                        }
                    } else {
                        Row {
                            AnimatedNoteActionButton(
                                onClick = viewModel::addPlans,
                                enabled = active && uiState.tempPlanInput.isNotBlank() && !uiState.isPlanEditing,
                                keepElevationWhenDisabled = true
                            ) {
                                Text(stringResource(R.string.button_add_plans))
                            }
                            Spacer(Modifier.size(32.dp))
                            AnimatedContent(
                                targetState = uiState.isPlanEditing,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) },
                                label = "editPlanAction"
                            ) { editing ->
                                if (editing) {
                                    AnimatedElevatedButton(
                                        onClick = viewModel::endEditingPlans,
                                        enabled = active && uiState.isPlanEditing && uiState.tempPlanInput.isNotBlank()
                                    ) {
                                        Text(stringResource(R.string.button_finish_editing))
                                    }
                                } else {
                                    AnimatedNoteActionButton(
                                        onClick = viewModel::startEditingPlans,
                                        enabled = active && !uiState.isPlanEditing
                                    ) {
                                        Text(stringResource(R.string.button_edit_plans))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item("hint") {
            Column {
                Spacer(modifier = Modifier.size(32.dp))

                Text(
                    text = if (uiState.havePlans)
                        stringResource(R.string.bottom_text_have_plans)
                    else if (uiState.isFirstLaunch)
                        stringResource(R.string.bottom_text_first_launch)
                    else {
                        labelText
                    }
                        ,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier
                        .padding(8.dp)
                )
            }
        }
    }
}
