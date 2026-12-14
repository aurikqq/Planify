package com.aurikqq.planify.screens

import android.Manifest
import android.annotation.SuppressLint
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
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
import com.aurikqq.planify.snowfall
import com.aurikqq.planify.components.AnimatedNoteActionButton
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.PlansUnit
import com.aurikqq.planify.createNotificationChannel
import com.aurikqq.planify.isTablet
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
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

@Composable
fun DaysListItem(
    uiState: PlansScreenUiState,
    date: String,
    isSelected: Boolean = false,
    isDaysListEditing: Boolean = false,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val removeSpace = 64.dp
    val duration = 220
    val endPadding by animateDpAsState(
        targetValue = if (isDaysListEditing) removeSpace else 0.dp,
        animationSpec = tween(duration),
        label = "SelectedDayInset"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .height(64.dp)
            .fillMaxWidth()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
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
                color = if (uiState.days.isNotEmpty())
                    MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onBackground,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.padding(start = if (isSelected) 16.dp else 0.dp)
            )
        }

        if (isSelected && LocalSeasonalEffects.current) {
            Image(
                painterResource(R.drawable.snowflake), contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(end = endPadding + 12.dp).size(32.dp).rotate(15f)
            )
        }

        if (onRemove != null) {
            AnimatedVisibility(
                visible = isDaysListEditing,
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
    viewModel: PlansScreenViewModel = viewModel(),
    onDateSelected: (String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    val locale = LocalLocale.current.platformLocale
    val tomorrow = stringResource(R.string.label_tomorrow)
    val dateLabels = remember(uiState.days, uiState.currentDate, locale, tomorrow) {
        val format = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
        val current = runCatching { LocalDate.parse(uiState.currentDate, format) }.getOrDefault(LocalDate.now())
        val output = mutableMapOf<String, DateTimeFormatter>()
        uiState.days.mapNotNull { day ->
            val date = runCatching { LocalDate.parse(day.second, format) }.getOrNull() ?: return@mapNotNull null
            val difference = ChronoUnit.DAYS.between(current, date)
            val pattern = if (difference in 2..7) "dMMMM E"
                else if (current.year == date.year) "dMMMM" else "dMMMM yyyy"
            val label = if (difference == 1L) tomorrow else date.format(output.getOrPut(pattern) {
                DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, pattern), locale)
            })
            day to label
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Row {
            Column {
                DaysListItem(
                    uiState, stringResource(R.string.label_today), uiState.currentDate == uiState.selectedPickerDate,
                    isDaysListEditing = uiState.isDaysListEditing,
                    onClick = { onDateSelected(uiState.currentDate) }
                )

                for ((day, date) in dateLabels) {
                    val selected = day.second == uiState.selectedPickerDate
                    DaysListItem(uiState, date, selected, uiState.isDaysListEditing,
                        {
                            if (uiState.days.size != 1) {
                                if (uiState.selectedPickerDate == day.second) {
                                    onDateSelected(uiState.days.getOrNull(uiState.days.indexOf(day) - 1)?.second ?: uiState.currentDate)
                                }
                            }
                            else {
                                onDateSelected(uiState.currentDate)
                                viewModel.setIsDaysListEditing(false)
                            }
                            viewModel.removeDay(day)
                        },
                        { onDateSelected(day.second) }
                    )
                }
            }
        }
    }
}

@Composable
fun DailyPlansScreen(
    context: Context,
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel = viewModel(),
    //onPlansRendered: (Rect) -> Unit
) {
    if (!uiState.loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    val selected = uiState.email to uiState.selectedPickerDate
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
            DailyPlansContent(context, if (active) uiState else previousDay, viewModel, active)
        }
    }

}

@Composable
private fun DailyPlansContent(
    context: Context,
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel,
    active: Boolean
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

    LazyColumn(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp, BiasAlignment.Vertical(verticalBias)),
        contentPadding = PaddingValues(
            start = 8.dp, top = top, end = 8.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 80.dp + 32.dp
        ),
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .snowfall()
    ) {
        item("plans") {
            AnimatedVisibility(
                visible = uiState.havePlans && uiState.plansForSelectedDate.isNotBlank() && !uiState.isPlanEditing,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    Card(
                        elevation = CardDefaults.cardElevation(0.dp),
                        modifier = Modifier
                            .padding(8.dp)
                            .widthIn(max = 800.dp)
                            .fillMaxWidth()
                            .shadow(
                                elevation = 4.dp,
                                shape = RoundedCornerShape(12.dp),
                                clip = false
                            )
    //                        .onGloballyPositioned { coords ->
    //                            val position = coords.positionInRoot()
    //                            val size = coords.size
    //
    //                            val rect = Rect(
    //                                position.x.toInt(),
    //                                position.y.toInt(),
    //                                (position.x + size.width).toInt(),
    //                                (position.y + size.height).toInt()
    //                            )
    //                            onPlansRendered(rect)
    //                        }
                    ) {
                        Column(modifier = Modifier.padding(16.dp).animateContentSize()) {
                            Text(
                                text = stringResource(R.string.plans_card_title),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                            )
                            uiState.plansForSelectedDate.lines().forEachIndexed { index, str ->
                                if (str.isNotBlank()) {
                                    if (str.trimStart().startsWith(uiState.plansPrefix)) {
                                        val prefix = uiState.plansPrefix
                                        val isDone = str.trimStart().startsWith("$prefix*")
                                        val cleanText = if (isDone) {
                                            str.replaceFirst("$prefix*", "").trim()
                                        } else {
                                            str.replaceFirst(prefix, "").trim()
                                        }

                                        PlansUnit(
                                            isDone = isDone,
                                            text = cleanText,
                                            onClick = { if (active) viewModel.togglePlanCompletion(index) },
                                            enabled = active
                                        )
                                    } else {
                                        Text(
                                            text = str,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.size(24.dp))
                }
            }
        }
        item("editor") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val onInputChange: (TextFieldValue) -> Unit = {
                    if (active) {
                        planInput = it
                        viewModel.onTempPlanInputChange(it.text)
                    }
                }
                val inputLabel = when {
                    uiState.isPlanEditing -> R.string.label_edit_plans
                    uiState.havePlans -> R.string.label_add_plans
                    else -> R.string.label_set_plans
                }
                Card(
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(8.dp).animateContentSize()
                ) {
                    ActivityPlanInput(planInput, onInputChange, stringResource(inputLabel),
                        uiState.activities, uiState.plansPrefix,
                        Modifier.padding(16.dp).heightIn(max = 600.dp), enabled = active)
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
                                createNotificationChannel(context)
                                val repo = (context.applicationContext as com.aurikqq.planify.PlanifyApp).repository
                                if (repo.getPlansNotificationsEnabled()) AlarmScheduler.scheduleRepeatingAlarm(context)
                                if (repo.getResetNotificationsEnabled()) AlarmScheduler.schedulePlansReset(context)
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

@SuppressLint("NonObservableLocale")
@Composable
fun TopBar(
    uiState: PlansScreenUiState,
    drawerState: DrawerState,
    scope: CoroutineScope,
    isHistoryShown: Boolean,
    onHistoryClick: () -> Unit
) {
    var day: String
    try {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "dMMMM")
        day = LocalDate.parse(uiState.selectedPickerDate,
            DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault()))
            .format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
    }
    catch (_: Exception) {
        day = uiState.selectedPickerDate
    }

    val color = ButtonDefaults.textButtonColors().contentColor

    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp)
    ) {
        if (!isTablet()) {
            TextButton(onClick = { scope.launch { drawerState.open() } }
            ) {
                Icon(Icons.Default.Menu, null)
                Spacer(modifier = Modifier.size(16.dp))
                Text(
                    text = day,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .drawBehind {
                            drawRoundRect(
                                color,
                                topLeft = Offset(0f, size.height + 4.dp.toPx()),
                                size = Size(size.width, 3.dp.toPx()),
                                cornerRadius = CornerRadius(50f, 50f)
                            )
                        }
                )
            }
        }
        else {
            Text(
                text = day,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                modifier = Modifier
                    .drawBehind {
                        drawRoundRect(
                            color,
                            topLeft = Offset(0f, size.height + 4.dp.toPx()),
                            size = Size(size.width, 3.dp.toPx()),
                            cornerRadius = CornerRadius(50f, 50f)
                        )
                    }
            )
        }

        IconButton(
            onClick = {
                onHistoryClick()
            },
            shape = RoundedCornerShape(12.dp),
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.padding(end = 16.dp)
        ) {
            AnimatedVisibility(visible = !isHistoryShown,
                enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
                exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start)
            ) {
                Icon(
                    Icons.Default.History,
                    null,
                )
            }
            AnimatedVisibility(visible = isHistoryShown) {
                Icon(
                    Icons.Default.ArrowBackIosNew,
                    null,
                )
            }
        }
    }
}