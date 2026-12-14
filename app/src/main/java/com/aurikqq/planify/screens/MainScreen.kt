package com.aurikqq.planify.screens

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.aurikqq.planify.CHANGELOG
import com.aurikqq.planify.LocalSeasonalEffects
import com.aurikqq.planify.snowfall
import com.aurikqq.planify.PlanifyApp
import com.aurikqq.planify.PREFERENCES_NAME
import com.aurikqq.planify.R
import com.aurikqq.planify.Repository
import com.aurikqq.planify.RequestNotificationsPermission
import com.aurikqq.planify.TabsBar
import com.aurikqq.planify.checkUpdates
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTextButton
import com.aurikqq.planify.components.AnimatedTonalButton
import com.aurikqq.planify.downloadApk
import com.aurikqq.planify.installApk
import com.aurikqq.planify.isTablet
import com.aurikqq.planify.mainScreenTabs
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
fun MainScreen(
    context: Context,
    viewModel: PlansScreenViewModel,
    uiState: PlansScreenUiState,
    drawerState: DrawerState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
    //setDrawerContent: @Composable (@Composable () -> Unit) -> Unit,
    //onPlansRendered: (Rect) -> Unit
) {
    var showUpdateDialog by remember { mutableStateOf(false) }

    val chosenDates = mutableListOf<String>()
    for (date in uiState.days) { chosenDates.add(date.second) }

    var isHistoryShown by rememberSaveable { mutableStateOf(false) }
    val pagerState = rememberPagerState(pageCount = { mainScreenTabs.size })

    val datePickerState = rememberDatePickerState(
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val selectedDate = Instant.ofEpochMilli(utcTimeMillis)
                    .atZone(java.time.ZoneOffset.UTC)
                    .toLocalDate()
                val today = LocalDate.now()

                val isFuture = selectedDate.isAfter(today)
                val isChosen = chosenDates.contains(selectedDate.format(
                    DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault())
                ))

                return isFuture && !isChosen
            }
        }
    )

    val app = context.applicationContext as PlanifyApp
    val repository = app.repository
    LaunchedEffect(uiState.loaded, uiState.isUpdatePopupShown) {
        if (uiState.loaded && !uiState.isUpdatePopupShown) {
            showUpdateDialog = true
        }
    }

//    LaunchedEffect(uiState.days) {
//        setDrawerContent {
//            DrawerContent(uiState, viewModel, drawerState, scope)
//        }
//    }

    if (showUpdateDialog) {
        UpdateDialog {
            viewModel.updatePopupShown(true)
            showUpdateDialog = false
        }
    }

    if (uiState.isDatePickerShown) {
        val selectedDate = datePickerState.selectedDateMillis?.let {
            Instant.ofEpochMilli(it)
                .atZone(java.time.ZoneOffset.UTC)
                .toLocalDate()
        }
        DatePickerDialog(
            onDismissRequest = { viewModel.hideDatePicker() },
            confirmButton = {
                val isEnabled = if (uiState.days.isNotEmpty()) { !chosenDates.any {
                    LocalDate.parse(it, DateTimeFormatter.ofPattern("dd_MM_yyyy", LocalLocale.current.platformLocale)) == selectedDate } }
                    else true

                AnimatedElevatedButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(java.time.ZoneOffset.UTC)
                                .toLocalDate()

                            val dayDate = date.format(
                                DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault())
                            )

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
            DatePicker(state = datePickerState)
        }
    }

    Row(modifier.fillMaxSize()) {
        if (isTablet(context)) {
            Column(Modifier.width(272.dp)) {
                PlanifyDrawerTitle()
                LazyColumn(Modifier.weight(1f)) {
                    item {
                        DaysList(viewModel) {
                            viewModel.selectDate(it)
                            scope.launch {
                                drawerState.close()
                                viewModel.setIsDaysListEditing(false)
                            }
                        }
                    }
                }
                DrawerActions(uiState, viewModel)
            }
        }

        Column(Modifier.weight(1f)) {
            TopBar(uiState, drawerState, scope, isHistoryShown) {
                isHistoryShown = !isHistoryShown
            }

            Surface(color = Color.Transparent) {
                AnimatedContent(
                    targetState = isHistoryShown,
                    transitionSpec = {
                        if (targetState) {
                            (slideInHorizontally { it } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it } + fadeOut())
                        } else {
                            (slideInHorizontally { -it } + fadeIn()) togetherWith
                                (slideOutHorizontally { it } + fadeOut())
                        }
                    },
                    label = "HistoryTransition"
                ) { showHistory ->
                    if (showHistory) HistoryScreen()
                    else TabsBar(context, viewModel, uiState, pagerState)
                }
            }
        }
    }
}

@Composable
fun DrawerContent(
    uiState: PlansScreenUiState,
    viewModel: PlansScreenViewModel,
    drawerState: DrawerState,
    scope: CoroutineScope
) {
    LaunchedEffect(drawerState, viewModel) {
        snapshotFlow { drawerState.currentValue to drawerState.targetValue }.collect { (_, target) ->
            if (target == androidx.compose.material3.DrawerValue.Closed) {
                viewModel.setIsDaysListEditing(false)
            }
        }
    }
    var drawerWidth by remember { mutableIntStateOf(0) }
    val visible by remember(drawerState) {
        derivedStateOf {
            drawerState.currentValue != androidx.compose.material3.DrawerValue.Closed ||
                drawerState.targetValue != androidx.compose.material3.DrawerValue.Closed ||
                (drawerWidth > 0 && drawerState.currentOffset > -drawerWidth + 1f)
        }
    }
    Column(modifier = Modifier
        .fillMaxHeight()
        .background(MaterialTheme.colorScheme.surface)
        .then(if (visible) Modifier.snowfall() else Modifier)
        .onSizeChanged { drawerWidth = it.width }
        .systemBarsPadding()
        .width(272.dp)
    ) {
        if (!visible) return@Column
        PlanifyDrawerTitle()

        LazyColumn(
            modifier = Modifier.weight(1f)
        ) {
            item {
                DaysList(
                    viewModel,
                    {
                        scope.launch {
                            if (!uiState.isDaysListEditing) {
                                viewModel.selectDate(it)
                                drawerState.close()
                            }
                        }
                    }
                )
            }
        }

        DrawerActions(uiState, viewModel)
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
                modifier = Modifier.size(20.dp).align(Alignment.TopCenter).offset(2.dp, (-5).dp)
                    .graphicsLayer { scaleX = -1f }.rotate(-20f)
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
        title = { ChangelogTitle() },
        text = { ChangelogContent() },
        confirmButton = {
            AnimatedTextButton(onClick = onClickOrDismiss) {
                Text(stringResource(R.string.button_got_it))
            }
        }
    )
}

@Composable
internal fun ChangelogTitle() {
    val title = stringResource(R.string.changelog_dialog_title)
    Text(if (LocalSeasonalEffects.current) "🎄 $title" else title)
}

@Composable
internal fun ChangelogContent() {
    val seasonal = LocalSeasonalEffects.current
    LazyColumn {
        item { Text(CHANGELOG) }
        if (seasonal) item {
            AsyncImage(
                model = "https://i.pinimg.com/736x/26/90/2d/26902dc92d66500f3bab3f602d3fe4f2.jpg",
                contentDescription = null,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun UpdateLabel() {
    val context = LocalContext.current
    val updateDownloadedMessage = stringResource(R.string.toast_update_downloaded)
    var isUpdateAvailable by rememberSaveable { mutableStateOf(false) }
    val updateScope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    var dlProgress by remember { mutableIntStateOf(0) }
    var apk by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(800)
        isUpdateAvailable = checkUpdates(context)
    }

    if (isUpdateAvailable) {
        Column {
            AnimatedTonalButton(
                onClick = {
                    if (dlProgress < 100f && !isDownloading) {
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
                    } else if (dlProgress >= 100f && !isDownloading) {
                        installApk(context, apk)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .padding(
                        horizontal = animateDpAsState(if (isDownloading) 32.dp else 16.dp).value,
                        vertical = 0.dp
                    )
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                AnimatedVisibility(
                    visible = dlProgress < 100f && !isDownloading,
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(stringResource(R.string.button_download_update))
                    }
                }
                AnimatedVisibility(
                    visible = dlProgress >= 100f && !isDownloading,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Text(stringResource(R.string.button_click_to_update))
                    }
                }
                AnimatedVisibility(
                    visible = isDownloading,
                    enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                    exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            stringResource(R.string.label_downloading),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.size(32.dp))
                        Text(
                            "$dlProgress%",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        CircularProgressIndicator(
                            progress = { dlProgress / 100f },
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            trackColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}