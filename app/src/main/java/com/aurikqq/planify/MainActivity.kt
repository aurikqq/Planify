package com.aurikqq.planify

import android.annotation.SuppressLint
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import com.aurikqq.planify.screens.DailyPlansScreen
import com.aurikqq.planify.screens.LocalPlansEditorFocus
import com.aurikqq.planify.screens.PlansEditorFocus
import com.aurikqq.planify.screens.DrawerContent
import com.aurikqq.planify.screens.MainScreen
import com.aurikqq.planify.screens.TabletDaysPanel
import com.aurikqq.planify.screens.NotesScreen
import com.aurikqq.planify.screens.PlansScreenUiState
import com.aurikqq.planify.screens.SettingsScreen
import com.aurikqq.planify.screens.UpdateLabel
import com.aurikqq.planify.ui.theme.PlanifyTheme
import com.aurikqq.planify.viewmodels.PlansScreenViewModel
import com.aurikqq.planify.viewmodels.PlansScreenViewModelFactory
import com.aurikqq.planify.viewmodels.SettingsScreenViewModel
import com.aurikqq.planify.viewmodels.SettingsScreenViewModelFactory
//import com.aurikqq.planify.widgets.textwidget.Widget
//import com.aurikqq.planify.widgets.textwidget.WidgetReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
//    fun isSystemInDarkMode() : Boolean {
//        return (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
//                Configuration.UI_MODE_NIGHT_YES
//    }

    override fun onCreate(savedInstanceState: Bundle?) {
//        setTheme(
//            if (isSystemInDarkMode())
//                R.style.Theme_App_Starting_Dark
//            else
//                R.style.Theme_App_Starting_Light
//        )

//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
//            lifecycleScope.launch(Dispatchers.Default) {
//                //GlanceAppWidgetManager(this@MainActivity)
//                    //.setWidgetPreviews(WidgetReceiver::class)
//            }
//        }

        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = applicationContext as PlanifyApp
        SessionLogRecorder.start(app)
        enableEdgeToEdge()
        var ready = false
        splash.setKeepOnScreenCondition { !ready }
        lifecycleScope.launch {
            val dark = kotlinx.coroutines.withContext(Dispatchers.IO) { app.repository.getIsInDarkTheme() }
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.isAppearanceLightStatusBars = !dark
            insetsController.isAppearanceLightNavigationBars = !dark
            setContent { AppActivity(dark) }
            ready = true
        }
    }

    override fun onStart() {
        super.onStart()
        SessionLogRecorder.setActive(true)
    }

    override fun onStop() {
        SessionLogRecorder.setActive(false)
        super.onStop()
    }

    //val intent = (applicationContext as Activity).intent

//    val widgetId = intent?.extras?.getInt(
//        AppWidgetManager.EXTRA_APPWIDGET_ID,
//        AppWidgetManager.INVALID_APPWIDGET_ID
//    ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

    //////fuck it
//
//    private fun saveTextWidgetState(id: String) = lifecycleScope.launch(Dispatchers.IO) {
//        val repo = Repository(
//            applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE),
//            applicationContext
//        )
//        val glanceId = GlanceAppWidgetManager(applicationContext).getGlanceIdBy(widgetId)
//        val note = repo.getNotesList().find { it.id == id } ?: return@launch
//        updateAppWidgetState(applicationContext, glanceId) { prefs ->
//            prefs[Widget().noteId] = id
//            prefs[Widget().noteTitle] = note.title
//            prefs[Widget().noteText] = note.text
//        }
//        Widget().update(applicationContext, glanceId)
//    }
}

@Composable
fun isKeyboardOpen(): Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }.value
}

//@Composable
//fun launchScreen(plansCardRect: Rect?, onExit: () -> Unit) {
//    var isIconVisible by remember { mutableStateOf(true) }
//    var isBoxExpanding by remember { mutableStateOf(false) }
//
//    val sizeX = plansCardRect?.width()
//    val sizeY = plansCardRect?.height()
//    val posY = plansCardRect?.centerY()
//
//    val transition = remember {
//        MutableTransitionState(true).apply {
//            targetState = isIconVisible
//        }
//    }
//
//    LaunchedEffect(transition.isIdle, transition.currentState) {
//        isIconVisible = false
//
//        if (transition.isIdle && !transition.currentState) {
//            delay(500L)
//            isBoxExpanding = true
//            delay(1000L)
//            onExit()
//        }
//    }
//
//    Box(
//        contentAlignment = Alignment.Center,
//        modifier = Modifier
//            .fillMaxSize()
//            .background(MaterialTheme.colorScheme.background)
//    ) {
//        Box(modifier = Modifier
//            .size(
//                animateDpAsState(if (isBoxExpanding) sizeX!!.dp else 200.dp).value,
//                animateDpAsState(if (isBoxExpanding) sizeY!!.dp else 200.dp).value
//            )
//            .clip(CircleShape)
//            .background(CardDefaults.cardColors().containerColor)
//            .align(Alignment.Center)
//            .offset(
//                0.dp,
//                animateDpAsState(
//                    if (isBoxExpanding) posY!!.dp else 0.dp,
//                ).value
//            )
//        )
//
//        AnimatedVisibility(visibleState = transition, exit = fadeOut()) {
//            Image(
//                painterResource(R.drawable.ic_launcher_foreground),
//                null,
//                contentScale = ContentScale.Fit,
//                modifier = Modifier.align(Alignment.Center).size(300.dp)
//            )
//        }
//    }
//}

@Composable
fun AppActivity(initialDarkTheme: Boolean = isSystemInDarkTheme()) {
    val context = LocalContext.current
    val app = context.applicationContext as PlanifyApp
    val repository = app.repository
    var currentRoute by rememberSaveable { mutableStateOf(MAIN_SCREEN) }
    val focus = LocalFocusManager.current
    val navigate: (String) -> Unit = { route ->
        if (route != currentRoute) {
            focus.clearFocus(force = true)
            currentRoute = route
        }
    }

    val viewModel: PlansScreenViewModel = viewModel(
        factory = PlansScreenViewModelFactory(repository)
    )
    val settingsViewModel: SettingsScreenViewModel = viewModel(
        factory = SettingsScreenViewModelFactory(repository, initialDarkTheme)
    )

    val loaded by remember(viewModel) {
        viewModel.uiState.map { it.loaded }.distinctUntilChanged()
    }.collectAsState(initial = viewModel.uiState.value.loaded)
    // A non-empty list is published only after maintenance has loaded the account.
    val activitiesReady by remember(viewModel) {
        viewModel.uiState.map { it.loaded }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val account by repository.accountChanged.collectAsState()
    val activityRevision by repository.activitiesUpdatedFlow.collectAsState()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(loaded, account) {
        if (!loaded) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        AlarmScheduler.refreshReminders(context, restore = true)
    }
    LaunchedEffect(loaded, account, activityRevision) {
        if (!loaded) return@LaunchedEffect
        AlarmScheduler.refreshActivityAlarm(context)
        viewModel.refreshActivities()
    }
    LaunchedEffect(loaded, account, lifecycle) {
        if (!loaded || account.isBlank()) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            repository.observeConnectivity().collectLatest { online ->
                if (online) repository.synchronizeAccount(account)
            }
        }
    }

    var localDate by remember { mutableStateOf(java.time.LocalDate.now()) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = java.time.ZonedDateTime.now()
                localDate = now.toLocalDate()
                val nextDay = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                kotlinx.coroutines.delay(java.time.Duration.between(now, nextDay).toMillis().coerceIn(1000L, 60_000L))
                viewModel.refreshCurrentDay()
            }
        }
    }
    val tabletMode = isTablet(context)

    val drawerState = remember { AnchoredDraggableState(DrawerValue.Closed) }
    val scope = rememberCoroutineScope()

    val mainPager = rememberPagerState(pageCount = { mainScreenTabs.size })
    var isHistoryShown by rememberSaveable { mutableStateOf(false) }
    val drawerInUse = drawerState.settledValue == DrawerValue.Open || drawerState.isAnimationRunning
    val editorFocus = remember { PlansEditorFocus() }
    val keyboard = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val showingPlans = currentRoute == MAIN_SCREEN && !isHistoryShown &&
        mainScreenTabs[mainPager.currentPage] == PLANS_SCREEN
    LaunchedEffect(showingPlans) {
        if (!showingPlans) {
            if (editorFocus.focusedDay != null) focus.clearFocus(force = true)
            editorFocus.restoreDay = null
        }
    }
    val dismissEditorOutside = Modifier.dismissPlansEditorOnOutsideTap(editorFocus) {
        focus.clearFocus(force = true)
        keyboard?.hide()
    }
    var sectionSwipe by remember { mutableStateOf<SectionSwipe?>(null) }
    var sectionWidth by remember { mutableIntStateOf(0) }
    val startSectionSwipe: (String) -> SwipeAction? = { target ->
        val width = sectionWidth.toFloat()
        if (drawerInUse || width <= 0f || sectionSwipe != null) null else {
            val swipe = SectionSwipe(currentRoute, target, mainPager.settledPage)
            if (target == MAIN_SCREEN) mainPager.requestScrollToPage(mainScreenTabs.lastIndex)
            sectionSwipe = swipe
            SwipeAction(width, { swipe.progress = it / width }) { complete, velocity ->
                swipe.releaseVelocity = (velocity / width).coerceIn(-3f, 3f)
                swipe.complete = complete
            }
        }
    }
    val sectionGestures = if ((currentRoute != MAIN_SCREEN || isHistoryShown) && !drawerInUse) {
        Modifier.screenSwipe(currentRoute to isHistoryShown) { left, _ ->
            val destination = if (currentRoute == MAIN_SCREEN) ACTIVITIES_SCREEN.takeIf { left }
            else adjacentSection(currentRoute, left)
            destination?.let(startSectionSwipe)
        }
    } else Modifier
    val cancelSectionSwipe = {
        sectionSwipe?.takeIf { it.to == MAIN_SCREEN }?.let {
            mainPager.requestScrollToPage(it.previousMainPage)
        }
        sectionSwipe = null
    }
    val navigateFromBar: (String) -> Unit = { target ->
        cancelSectionSwipe()
        navigate(target)
    }
    val openDrawer: () -> Unit = {
        editorFocus.drawerOpening = true
        editorFocus.focusedDay?.let { day ->
            editorFocus.restoreDay = day.takeIf { ime.getBottom(density) > 0 }
            focus.clearFocus(force = true)
        }
        keyboard?.hide()
        scope.launch {
            try {
                drawerState.animateTo(DrawerValue.Open, DrawerMotionSpec)
            } finally {
                editorFocus.drawerOpening = false
            }
        }
    }
    val closeDrawer: () -> Unit = { scope.launch { drawerState.animateTo(DrawerValue.Closed, DrawerMotionSpec) } }
    val startDrawerSwipe: () -> SwipeAction? = {
        val width = -drawerState.anchors.positionOf(DrawerValue.Closed)
        if (tabletMode || drawerInUse || ime.getBottom(density) > 0 || !width.isFinite() || width <= 0f) null else {
            if (editorFocus.focusedDay != null) focus.clearFocus(force = true)
            SwipeAction(
                width,
                move = { distance -> drawerState.dispatchRawDelta(distance - width - drawerState.requireOffset()) },
                finish = { open, _ -> if (open) openDrawer() else closeDrawer() }
            )
        }
    }

    LaunchedEffect(settingsUiState.isDarkThemeOn) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !settingsUiState.isDarkThemeOn
        controller.isAppearanceLightNavigationBars = !settingsUiState.isDarkThemeOn
    }
    val summaryControls = remember { SummaryControls() }
    val screens: @Composable () -> Unit = {
        val mainUiState by viewModel.navigationState.collectAsState(viewModel.uiState.value)
        val previewingNotes = sectionSwipe?.to == MAIN_SCREEN
        val historyShown = isHistoryShown && !previewingNotes
        val mainActive = currentRoute == MAIN_SCREEN && !drawerInUse
        val historyState = remember { SeekableTransitionState(historyShown) }
        val historyTransition = rememberScreenTransition(
            isSecondaryScreen = historyShown,
            backEnabled = mainActive,
            snap = previewingNotes,
            state = historyState,
            onBack = { isHistoryShown = false }
        )
        Row(Modifier.fillMaxSize()) {
            if (tabletMode) {
                AnimatedVisibility(
                    visible = showingPlans,
                    enter = slideInHorizontally(tween(160)) { -it } +
                        expandHorizontally(tween(160), expandFrom = Alignment.Start),
                    exit = slideOutHorizontally(tween(160)) { -it } +
                        shrinkHorizontally(tween(160), shrinkTowards = Alignment.Start)
                ) {
                    TabletDaysPanel(mainUiState, viewModel)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                RetainedScreens(
                    currentRoute, tabletMode, onBack = { navigate(MAIN_SCREEN) },
                    prepareActivities = activitiesReady,
                    prepareSettings = loaded && !isHistoryShown && !drawerInUse,
                    modifier = Modifier.weight(1f).onSizeChanged { sectionWidth = it.width }.then(sectionGestures),
                    swipe = sectionSwipe,
                    topBar = { sections ->
                        val toolbar = rememberToolbarTransition(
                            currentRoute, historyShown,
                            historyState, sections, sectionSwipe
                        )
                        AppTopBar(
                            toolbar, mainUiState.selectedPickerDate, mainPager, tabletMode, summaryControls,
                            onOpenDrawer = openDrawer, onHistoryClick = { isHistoryShown = !isHistoryShown }
                        )
                    },
                    onSwipeEnd = { swipe, complete ->
                        if (complete) {
                            if (swipe.to == MAIN_SCREEN) isHistoryShown = false
                            sectionSwipe = null
                            navigate(swipe.to)
                        } else cancelSectionSwipe()
                    }
                ) { route ->
                    when (route) {
                        MAIN_SCREEN -> CompositionLocalProvider(LocalPlansEditorFocus provides editorFocus) {
                            MainScreen(
                                context, viewModel, mainUiState, scope, mainPager, historyShown, historyTransition,
                                onStartDrawerSwipe = startDrawerSwipe,
                                onStartActivitiesSwipe = { startSectionSwipe(ACTIVITIES_SCREEN) },
                                isActive = mainActive
                            )
                        }
                        ACTIVITIES_SCREEN -> ActivitiesScreen(settingsUiState.isNotesButtonAtEnd, viewModel, showTopBar = false)
                        SUMMARY_SCREEN -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.fillMaxWidth(if (tabletMode) 0.6f else 1f)) {
                                SummaryScreen(repository, viewModel, summaryControls)
                            }
                        }
                        SETTINGS_SCREEN -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Box(Modifier.fillMaxWidth(if (tabletMode) 0.6f else 1f)) {
                                SettingsScreen(settingsViewModel, active = currentRoute == SETTINGS_SCREEN, showTopBar = false)
                            }
                        }
                    }
                }
                if (tabletMode) UpdateLabel(fullWidth = true)
            }
        }
    }
    PlanifyTheme(
        darkTheme = settingsUiState.isDarkThemeOn,
        seasonalEffectsVisible = settingsUiState.seasonalEffectsEnabled && isHolidaySeason(localDate)
    ) {
        if (!tabletMode) {
            PlanifyDrawer(
                state = drawerState,
                drawerContent = {
                    DrawerContent(viewModel.navigationState.collectAsState(viewModel.uiState.value).value, viewModel, drawerState, closeDrawer)
                }
            ) {
                Box(Modifier.fillMaxSize().then(dismissEditorOutside).background(MaterialTheme.colorScheme.background)) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) { innerPadding ->
                        SnowfallBackground(
                            Modifier.fillMaxSize(), topClearance = innerPadding.calculateTopPadding() + ScreenTopBarHeight
                        )
                        Column(
                            modifier = Modifier
                                .padding(
                                    start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                                    top = innerPadding.calculateTopPadding(),
                                    end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                                    bottom = if (isKeyboardOpen()) 0.dp else innerPadding.calculateBottomPadding()
                                )
                        ) {
                            screens()
                        }
                        Column {
                            Spacer(modifier = Modifier.size(64.dp))
                        }
                    }

                    Column(
                        Modifier
                            .background(Color.Transparent)
                            .align(Alignment.BottomCenter)
                    ) {
                        UpdateLabel()
                        BottomBar(currentRoute, navigateFromBar)
                    }
                }
            }
        }
        else {
            Box(Modifier.fillMaxSize().then(dismissEditorOutside).background(MaterialTheme.colorScheme.background)) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) { innerPadding ->
                    SnowfallBackground(
                        Modifier.fillMaxSize(), topClearance = innerPadding.calculateTopPadding() + ScreenTopBarHeight
                    )
                    Row {
                        NavRail(currentRoute, navigateFromBar)

                        Column(
                            modifier = Modifier
                                .padding(
                                    start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                                    top = innerPadding.calculateTopPadding(),
                                    end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                                    bottom = if (isKeyboardOpen()) 0.dp else innerPadding.calculateBottomPadding()
                                )
                        ) {
                            screens()
                        }
                    }
                }

            }
        }

//        if (launchAnimationPlaying) {
//            println("launched")
//            launchScreen(plansCardRect) { launchAnimationPlaying = false }
//        }
//        else {
//            println("stopped")
//        }
    }
}

@Composable
private fun Modifier.dismissPlansEditorOnOutsideTap(
    editorFocus: PlansEditorFocus,
    onDismiss: () -> Unit
): Modifier {
    val dismiss by rememberUpdatedState(onDismiss)
    val root = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onGloballyPositioned { root[0] = it }.pointerInput(editorFocus) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val day = editorFocus.focusedDay ?: return@awaitEachGesture
            val editor = editorFocus.bounds?.takeIf { it.isAttached } ?: return@awaitEachGesture
            val coordinates = root[0]?.takeIf { it.isAttached } ?: return@awaitEachGesture
            if (editor.boundsInRoot().contains(coordinates.localToRoot(down.position))) return@awaitEachGesture

            // Observe after child controls have handled the tap, without consuming it.
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.singleOrNull { it.id == down.id } ?: break
                if (event.changes.size != 1 || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                if (!change.pressed) {
                    if (editorFocus.focusedDay == day) dismiss()
                    break
                }
            }
        }
    }
}

@SuppressLint("SuspiciousIndentation")
@Composable
fun BottomBar(currentRoute: String, onNavigate: (String) -> Unit) {
    Box {
        if (LocalSeasonalEffects.current) {
            Image(
                painterResource(R.drawable.christmas_tree), contentDescription = null,
                modifier = Modifier.size(48.dp).offset(44.dp, (-43).dp)
            )
        }

        BottomAppBar(
            windowInsets = BottomAppBarDefaults.windowInsets,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(topEnd = 16.dp, topStart = 16.dp))
        ) {

            NavigationBarItem(
                selected = currentRoute == MAIN_SCREEN,
                onClick = {
                    onNavigate(MAIN_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Checklist,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_plans)) }
            )
            NavigationBarItem(
                selected = currentRoute == ACTIVITIES_SCREEN,
                onClick = {
                    onNavigate(ACTIVITIES_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Work,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_activities)) }
            )
            NavigationBarItem(
                selected = currentRoute == SUMMARY_SCREEN,
                onClick = {
                    onNavigate(SUMMARY_SCREEN)
                },
                icon = { Icon(Icons.Default.Timeline, null) },
                label = { Text(stringResource(R.string.summary_title)) }
            )
            NavigationBarItem(
                selected = currentRoute == SETTINGS_SCREEN,
                onClick = {
                    onNavigate(SETTINGS_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Settings,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_settings)) }
            )
        }
    }
}

@Composable
fun NavRail(currentRoute: String, onNavigate: (String) -> Unit) {

    NavigationRail(
        windowInsets = BottomAppBarDefaults.windowInsets,
        modifier = Modifier.fillMaxHeight()
    ) {
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxHeight()) {
            NavigationRailItem(
                selected = currentRoute == MAIN_SCREEN,
                onClick = {
                    onNavigate(MAIN_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Checklist,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_plans)) }
            )
            Spacer(modifier = Modifier.size(64.dp))

            NavigationRailItem(
                selected = currentRoute == ACTIVITIES_SCREEN,
                onClick = {
                    onNavigate(ACTIVITIES_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Work,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_activities)) }
            )
            Spacer(modifier = Modifier.size(64.dp))

            NavigationRailItem(
                selected = currentRoute == SUMMARY_SCREEN,
                onClick = {
                    onNavigate(SUMMARY_SCREEN)
                },
                icon = { Icon(Icons.Default.Timeline, null) },
                label = { Text(stringResource(R.string.summary_title)) }
            )
            Spacer(modifier = Modifier.size(64.dp))

            NavigationRailItem(
                selected = currentRoute == SETTINGS_SCREEN,
                onClick = {
                    onNavigate(SETTINGS_SCREEN)
                },
                icon = {
                    Icon(
                        Icons.Default.Settings,
                        null
                    )
                },
                label = { Text(stringResource(R.string.label_settings)) }
            )
        }
    }
}

internal val MainTabsHeight = 48.dp
internal val EmptyListTopPadding = 48.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainTabs(pagerState: PagerState) {
    val tabRequests = remember { Channel<Int>(Channel.CONFLATED) }
    LaunchedEffect(pagerState, tabRequests) {
        tabRequests.receiveAsFlow().collectLatest { page ->
            pagerState.animateScrollToPage(page, animationSpec = tween(ScreenTransitionMillis))
        }
    }

    PrimaryTabRow(
        selectedTabIndex = pagerState.currentPage,
        contentColor = TabRowDefaults.secondaryContentColor,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                width = 64.dp,
                modifier = Modifier.tabIndicatorOffset(pagerState.currentPage)
            )
        },
        divider = {},
        modifier = Modifier.height(MainTabsHeight)
    ) {
        for ((page, screen) in mainScreenTabs.withIndex()) {
            val plans = screen == PLANS_SCREEN
            Tab(
                selected = pagerState.currentPage == page,
                onClick = { tabRequests.trySend(page) },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (plans) Icons.Default.Checklist else Icons.Default.EditNote, null)
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(stringResource(if (plans) R.string.label_daily else R.string.label_notes))
                    }
                },
                modifier = Modifier.clip(RoundedCornerShape(16.dp))
            )
        }
    }
}

@Composable
internal fun MainPager(
    context: Context,
    viewModel: PlansScreenViewModel,
    pagerState: PagerState,
    isActive: Boolean,
    onBoundarySwipe: (left: Boolean, extent: Float) -> SwipeAction?
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(pagerState.currentPage) {
        keyboardController?.hide()
    }

    var retainNeighbor by remember(pagerState) { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        repeat(2) { withFrameNanos { } }
        androidx.compose.runtime.snapshotFlow { pagerState.isScrollInProgress }.first { !it }
        retainNeighbor = true
    }
    val swipe = if (isActive) Modifier.screenSwipe(pagerState, pagerState, onBoundarySwipe) else Modifier
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().then(swipe),
        reverseLayout = LocalLayoutDirection.current == LayoutDirection.Rtl,
        userScrollEnabled = isActive,
        beyondViewportPageCount = if (retainNeighbor) 1 else 0
    ) { page ->
        when (mainScreenTabs[page]) {
            PLANS_SCREEN -> DailyPlansScreen(
                context, viewModel.uiState.collectAsState().value, viewModel,
                canRestoreFocus = isActive && pagerState.settledPage == page
            )
            NOTES_SCREEN -> NotesScreen(
                modifier = noteViewport(pagerState, page),
                isCurrent = isActive && pagerState.settledPage == page
            )
        }
    }
}

/** Limit work for the offscreen neighbor only. A drag or a restored notes tab
 * always measures the full viewport, including during the very first frame. */
@Composable
internal fun noteViewport(pager: PagerState, page: Int): Modifier {
    val height = LocalConfiguration.current.screenHeightDp
    val prepared = remember(pager, page) { mutableIntStateOf(96) }
    LaunchedEffect(pager, page, height) {
        while (prepared.intValue < height) {
            withFrameNanos { }
            if (pager.currentPage == page || pager.isScrollInProgress) {
                prepared.intValue = height
            } else {
                prepared.intValue += 128
            }
        }
    }
    return Modifier.layout { measurable, constraints ->
        val available = if (prepared.intValue >= height || pager.currentPage == page || pager.isScrollInProgress)
            constraints.maxHeight else minOf(constraints.maxHeight, prepared.intValue.dp.roundToPx())
        val child = measurable.measure(constraints.copy(minHeight = available, maxHeight = available))
        layout(child.width, constraints.maxHeight) { child.place(0, 0) }
    }
}

suspend fun checkUpdates(context: Context): Boolean = kotlinx.coroutines.withContext(Dispatchers.IO) {
    val current = getCurrentVersion(context) ?: return@withContext false
    try {
        isNewVersionAvailable(current, getLatestVersion(isPrereleaseVersion(current)))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Updater", "Could not check for an update", e)
        false
    }
}

/*
enum class TextWidgetDataTypes {
    PLANS,
    NOTE
}
*/

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun isTablet(context: Context = LocalContext.current) : Boolean {
    val windowSizeClass = calculateWindowSizeClass(context as Activity)
    return windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium
}

@Preview(showSystemUi = false, showBackground = false)
@Composable
fun Preview() {
    PlanifyTheme { MainActivity() }
}
