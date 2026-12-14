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
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aurikqq.planify.screens.DailyPlansScreen
import com.aurikqq.planify.screens.DrawerContent
import com.aurikqq.planify.screens.MainScreen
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
fun isKeyboardOpen() : Boolean {
    val ime = WindowInsets.ime.getBottom(LocalDensity.current)
    return ime > 0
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
    val navController = rememberNavController()
    val navigationRequests = remember { Channel<String>(Channel.CONFLATED) }
    LaunchedEffect(navController, navigationRequests) {
        for (route in navigationRequests) {
            if (navController.currentDestination?.route != route) {
                navController.navigateTopLevel(route)
                navController.currentBackStackEntry?.lifecycle?.currentStateFlow?.first {
                    it == Lifecycle.State.RESUMED || it == Lifecycle.State.DESTROYED
                }
            }
        }
    }

    val viewModel: PlansScreenViewModel = viewModel(
        factory = PlansScreenViewModelFactory(repository)
    )
    val settingsViewModel: SettingsScreenViewModel = viewModel(
        factory = SettingsScreenViewModelFactory(repository, initialDarkTheme)
    )

    val uiState by viewModel.uiState.collectAsState()
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val account by repository.accountChanged.collectAsState()
    val activityRevision by repository.activitiesUpdatedFlow.collectAsState()
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(uiState.loaded, account) {
        if (!uiState.loaded) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        AlarmScheduler.restoreMissingReminders(context, repository)
    }
    LaunchedEffect(uiState.loaded, account, activityRevision) {
        if (!uiState.loaded) return@LaunchedEffect
        val scheduled = kotlinx.coroutines.withContext(Dispatchers.IO) { repository.getActivities().any { it.hasSchedule } }
        if (scheduled) AlarmScheduler.scheduleAlarm(context) else AlarmScheduler.cancelActivityAlarm(context)
        viewModel.refreshActivities()
    }
    LaunchedEffect(uiState.loaded, account, lifecycle) {
        if (!uiState.loaded || account.isBlank()) return@LaunchedEffect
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

    val drawerState = remember{ DrawerState(DrawerValue.Closed) }
    val scope = rememberCoroutineScope()

    val navBackStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry.value?.destination?.route
    val gesturesEnabled = currentRoute == MAIN_SCREEN

    LaunchedEffect(settingsUiState.isDarkThemeOn) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !settingsUiState.isDarkThemeOn
        controller.isAppearanceLightNavigationBars = !settingsUiState.isDarkThemeOn
    }
    PlanifyTheme(
        darkTheme = settingsUiState.isDarkThemeOn,
        seasonalEffectsVisible = settingsUiState.seasonalEffectsEnabled && isHolidaySeason(localDate)
    ) {
        if (!tabletMode) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = { DrawerContent(uiState, viewModel, drawerState, scope) },
                gesturesEnabled = gesturesEnabled,
                modifier = Modifier
                    .fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).snowfall()) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .padding(
                                    start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                                    top = innerPadding.calculateTopPadding(),
                                    end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                                    bottom = if (isKeyboardOpen()) 0.dp else innerPadding.calculateBottomPadding()
                                )
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = MAIN_SCREEN,
                                enterTransition = { slideInHorizontally(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) it else -it } },
                                exitTransition = { slideOutHorizontally(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) -it else it } },
                                popEnterTransition = { slideInHorizontally(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) it else -it } },
                                popExitTransition = { slideOutHorizontally(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) -it else it } },
                                modifier = Modifier
                                    .fillMaxSize()
                            ) {
                                composable(route = MAIN_SCREEN) {
                                    MainScreen(
                                        context,
                                        viewModel,
                                        uiState,
                                        drawerState = drawerState,
                                        scope = scope,
                                        modifier = Modifier,
//                                        { drawerContent =
//                                            { DrawerContent(uiState, viewModel, drawerState, scope) }
//                                        },
                                        //{ plansCardRect = it }
                                    )
                                }
                                composable(route = ACTIVITIES_SCREEN) {
                                    ActivitiesScreen(settingsUiState.isNotesButtonAtEnd)
                                }
                                composable(route = SUMMARY_SCREEN) {
                                    SummaryScreen(repository, viewModel)
                                }
                                composable(route = SETTINGS_SCREEN) {
                                    SettingsScreen(settingsViewModel)
                                }
                            }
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
                        if (!tabletMode) BottomBar(navController) { navigationRequests.trySend(it) }
                    }
                }
            }
        }
        else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).snowfall()) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) { innerPadding ->
                    Row {
                        NavRail(navController) { navigationRequests.trySend(it) }

                        Column(
                            modifier = Modifier
                                .padding(
                                    start = innerPadding.calculateStartPadding(LayoutDirection.Ltr),
                                    top = innerPadding.calculateTopPadding(),
                                    end = innerPadding.calculateEndPadding(LayoutDirection.Ltr),
                                    bottom = if (isKeyboardOpen()) 0.dp else innerPadding.calculateBottomPadding()
                                )
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = MAIN_SCREEN,
                                enterTransition = { slideInVertically(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) it else -it } },
                                exitTransition = { slideOutVertically(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) -it else it } },
                                popEnterTransition = { slideInVertically(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) it else -it } },
                                popExitTransition = { slideOutVertically(tween(300)) { if (bottomNavigationDirection(initialState.destination.route, targetState.destination.route) >= 0) -it else it } },
                                modifier = Modifier
                                    .fillMaxSize()
                            ) {
                                composable(route = MAIN_SCREEN) {
                                    MainScreen(
                                        context,
                                        viewModel,
                                        uiState,
                                        drawerState = drawerState,
                                        scope = scope,
                                        modifier = Modifier,
//                                        { drawerContent =
//                                            { DrawerContent(uiState, viewModel, drawerState, scope) }
//                                        },
                                        //{ plansCardRect = it }
                                    )
                                }
                                composable(route = ACTIVITIES_SCREEN) {
                                    ActivitiesScreen(settingsUiState.isNotesButtonAtEnd)
                                }
                                composable(route = SUMMARY_SCREEN) {
                                    SummaryScreen(repository, viewModel)
                                }
                                composable(route = SETTINGS_SCREEN) {
                                    SettingsScreen(settingsViewModel)
                                }
                            }
                        }
                    }
                }

                Column(
                    Modifier
                        .background(Color.Transparent)
                        .align(Alignment.BottomCenter)
                ) {
                    UpdateLabel()
                    if (!tabletMode) BottomBar(navController) { navigationRequests.trySend(it) }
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

private fun NavController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@SuppressLint("SuspiciousIndentation")
@Composable
fun BottomBar(navController: NavController, onNavigate: (String) -> Unit) {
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
            val navBackStackEntry = navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry.value?.destination?.route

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
fun NavRail(navController: NavController, onNavigate: (String) -> Unit) {
    val navBackStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry.value?.destination?.route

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabsBar(
    context: Context,
    viewModel: PlansScreenViewModel,
    uiState: PlansScreenUiState,
    pagerState: PagerState
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val tabRequests = remember { Channel<Int>(Channel.CONFLATED) }

    LaunchedEffect(pagerState, tabRequests) {
        tabRequests.receiveAsFlow().collectLatest { page ->
            pagerState.animateScrollToPage(page)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        keyboardController?.hide()
    }

    Column {
        Row {
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                contentColor = TabRowDefaults.secondaryContentColor,
                indicator = {
                    TabRowDefaults.PrimaryIndicator(
                        width = 64.dp,
                        modifier = Modifier
                            .tabIndicatorOffset(pagerState.currentPage)
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Tab(
                    selected = pagerState.currentPage == mainScreenTabs.indexOf(PLANS_SCREEN),
                    onClick = {
                        tabRequests.trySend(mainScreenTabs.indexOf(PLANS_SCREEN))
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Checklist, null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.label_daily))
                        }
                    },
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                )
                Tab(
                    selected = pagerState.currentPage == mainScreenTabs.indexOf(NOTES_SCREEN),
                    onClick = {
                        tabRequests.trySend(mainScreenTabs.indexOf(NOTES_SCREEN))
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EditNote, null)
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.label_notes))
                        }
                    },
                    modifier = Modifier.clip(RoundedCornerShape(16.dp))
                )
            }
        }

            HorizontalPager(state = pagerState) { page ->
                when (mainScreenTabs[page]) {
                    PLANS_SCREEN -> {
                        DailyPlansScreen(context, uiState, viewModel /*onPlansRendered*/)
                    }
                    NOTES_SCREEN -> NotesScreen()
                }
            }
    }
}

suspend fun checkUpdates(context: Context): Boolean {
    val current = getCurrentVersion(context) ?: return false
    return try {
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