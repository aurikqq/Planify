package com.aurikqq.planify.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InvertColors
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Start
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.aurikqq.planify.AlarmScheduler
import com.aurikqq.planify.CHANGELOG
import com.aurikqq.planify.MAX_PLANS_NOTIFICATION_HOURS
import com.aurikqq.planify.ScreenTopBar
import com.aurikqq.planify.R
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTextButton
import com.aurikqq.planify.components.PlansUnit
import com.aurikqq.planify.isTablet
import com.aurikqq.planify.ui.theme.PlanifyTheme
import com.aurikqq.planify.viewmodels.SettingsScreenViewModel
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.delay
import java.security.SecureRandom
import java.util.Base64
import kotlin.time.Duration.Companion.milliseconds

data class SettingsScreenUiState (
    val plansNotificationsEnabled: Boolean = true,
    val plansNotificationsCooldown: Float = 2f,
    val resetNotificationsEnabled: Boolean = true,
    val isDarkThemeOn: Boolean = false,
    val isSignedIn: Boolean = false,
    val email: String = "null",
    val plansPrefix: String = "--",
    val isPrefixHintShown: Boolean = true,
    val isNotesButtonAtEnd: Boolean = true
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("NewApi")
@Composable
fun SettingsScreen(viewModel: SettingsScreenViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var isChangelogShown by remember { mutableStateOf(false) }
    var isThemeModalSheetShown by remember { mutableStateOf(false) }
    var isSignInBottomSheetShown by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    val syncConflicts by viewModel.syncConflicts.collectAsState()
    var showSyncConflicts by remember { mutableStateOf(false) }
    var isSyncAlertModalShown by remember { mutableStateOf(false) }
    var isPrefixInputShown by remember { mutableStateOf(false) }
    var isPrefixInfoBottomSheetShown by remember { mutableStateOf(false) }

    var tempPlansNotificationsEnabled by remember(uiState.plansNotificationsEnabled) { mutableStateOf(uiState.plansNotificationsEnabled) }
    var tempPlansNotificationsCooldown by remember(uiState.plansNotificationsCooldown) { mutableFloatStateOf(uiState.plansNotificationsCooldown) }
    var tempResetNotificationsEnabled by remember(uiState.resetNotificationsEnabled) { mutableStateOf(uiState.resetNotificationsEnabled) }

    if (confirmLogout && uiState.isSignedIn) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout_confirm_title)) },
            text = { Text(stringResource(R.string.logout_confirm_text)) },
            confirmButton = { TextButton(onClick = {
                confirmLogout = false
                viewModel.logOut()
            }) { Text(stringResource(R.string.button_log_out)) } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) {
                Text(stringResource(R.string.button_cancel))
            } }
        )
    }

    if (showSyncConflicts && uiState.isSignedIn && syncConflicts > 0) {
        AlertDialog(
            onDismissRequest = { showSyncConflicts = false },
            title = { Text(stringResource(R.string.sync_conflict_title)) },
            text = { Text(stringResource(R.string.sync_conflict_description)) },
            confirmButton = { TextButton(onClick = {
                showSyncConflicts = false
                viewModel.resolveCloudConflicts(true)
            }) { Text(stringResource(R.string.sync_conflict_keep_local)) } },
            dismissButton = { TextButton(onClick = {
                showSyncConflicts = false
                viewModel.resolveCloudConflicts(false)
            }) { Text(stringResource(R.string.sync_conflict_use_cloud)) } }
        )
    }

    Scaffold(topBar = { SettingsTopBar() }) { innerPadding ->
        if (isChangelogShown) {
            AlertDialog(
                onDismissRequest = { isChangelogShown = false },
                title = {
                    Text(stringResource(R.string.changelog_dialog_title))
                },
                text = {
                LazyColumn {
                    item {
                        Text(CHANGELOG)
                    } }
                },
                confirmButton = {
                    AnimatedTextButton(onClick = { isChangelogShown = false }) {
                        Text(stringResource(R.string.button_got_it))
                    }
                }
            )
        }

        if (isThemeModalSheetShown) {
            ThemeModalSheet(uiState, viewModel) { isThemeModalSheetShown = false }
        }

        if (isSignInBottomSheetShown) {
            SignInBottomSheet(viewModel, stringResource(R.string.default_web_client_id)) { isSignInBottomSheetShown = false }
        }

        if (isSyncAlertModalShown) {
            SyncAlertModal(onClick = {
                isSignInBottomSheetShown = true
                isSyncAlertModalShown = false
            },
            onDismiss = { isSyncAlertModalShown = false })
        }

        if (isPrefixInputShown) {
            PrefixInputModal(
                currentPrefix = uiState.plansPrefix,
                onClick = {
                    isPrefixInputShown = false
                    viewModel.setPlansPrefix(it)
                },
                onDismiss = { isPrefixInputShown = false }
            )
        }

        if (isPrefixInfoBottomSheetShown) {
            PrefixInfoBottomSheet(uiState.plansPrefix) { isPrefixInfoBottomSheetShown = false }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(
                    start = if (isTablet(context)) 64.dp else 0.dp,
                    end = if (isTablet(context)) 64.dp else 0.dp,
                    bottom = if (isTablet(context)) 0.dp else 80.dp)
        ) {
            item("account") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    AnimatedContent(
                        targetState = uiState.email.takeIf { uiState.isSignedIn },
                        contentKey = { it != null },
                        transitionSpec = {
                            fadeIn(tween(180, delayMillis = 70)) togetherWith fadeOut(tween(120))
                        },
                        label = "accountCard"
                    ) { email ->
                        if (email == null) {
                            SignInOffer(enabled = !uiState.isSignedIn) { isSyncAlertModalShown = true }
                        } else {
                            AccountInfo(email, enabled = uiState.isSignedIn) { confirmLogout = true }
                        }
                    }
                }
            }

            if (uiState.isSignedIn && syncConflicts > 0) item("syncConflicts") {
                TextButton(onClick = { showSyncConflicts = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(stringResource(R.string.sync_conflict_title))
                }
            }

            item {
                SettingsCategory(stringResource(R.string.settings_category_notifications)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_plans_notifications)) },
                        trailingContent = {
                            Switch(
                                checked = tempPlansNotificationsEnabled,
                                onCheckedChange = {
                                    tempPlansNotificationsEnabled = it
                                    viewModel.setPlansNotificationsEnabled(tempPlansNotificationsEnabled)
                                    viewModel.setPlansNotificationCooldown(tempPlansNotificationsCooldown)
                                    if (tempPlansNotificationsEnabled) {
                                        //createNotificationChannel(context)
                                        AlarmScheduler.scheduleRepeatingAlarm(context)
                                    } else {
                                        AlarmScheduler.cancelNotifications(context)
                                    }
                                }
                            )
                        },
                        leadingContent = { Icon(Icons.Default.Notifications, null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )

                    Row {
                        Spacer(Modifier.size(40.dp))
                        ListItem(
                            headlineContent = {
                                var hours by remember(tempPlansNotificationsCooldown) { mutableFloatStateOf(tempPlansNotificationsCooldown) }
                                Column {
                                    Row {
                                        RollingNumberText(hours.toInt())
                                    }
                                    Spacer(Modifier.size(8.dp))

                                    Slider(
                                        value = hours,
                                        onValueChange = { hours = it },
                                        onValueChangeFinished = {
                                            viewModel.setPlansNotificationCooldown(hours)
                                            tempPlansNotificationsCooldown = hours
                                            //createNotificationChannel(context)
                                            AlarmScheduler.scheduleRepeatingAlarm(context)
                                        },
                                        valueRange = 1f..MAX_PLANS_NOTIFICATION_HOURS,
                                        modifier = Modifier.height(24.dp)
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    }
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_reset_notifications)) },
                        trailingContent = {
                            Switch(
                                checked = tempResetNotificationsEnabled,
                                onCheckedChange = {
                                    tempResetNotificationsEnabled = it

                                    viewModel.setResetNotificationsEnabled(tempResetNotificationsEnabled)
                                    if (tempResetNotificationsEnabled) {
                                        //createNotificationChannel(context)
                                        AlarmScheduler.schedulePlansReset(context)
                                    } else {
                                        AlarmScheduler.cancelResetNotifications(context)
                                    }
                                }
                            )
                        },
                        leadingContent = { Icon(Icons.Default.NotificationsNone, null) },
                        supportingContent = { Text(stringResource(R.string.setting_reset_notifications_desc)) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }

            item {
                SettingsCategory(stringResource(R.string.settings_category_behavior)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_notes_button_placement)) },
                        supportingContent = { Text(stringResource(R.string.setting_notes_button_placement_desc)) },
                        trailingContent = {
                            Switch(
                                checked = uiState.isNotesButtonAtEnd,
                                onCheckedChange = { viewModel.setNotesButtonPlacement(it) }
                            )
                        },
                        leadingContent = { Icon(Icons.Default.ArrowDownward, null) },
                        modifier = Modifier.clickable {
                            viewModel.setNotesButtonPlacement(!uiState.isNotesButtonAtEnd)
                        }
                    )

                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_plans_prefix)) },
                        trailingContent = {
                            Text(
                                uiState.plansPrefix,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingContent = { Icon(Icons.Default.Start, null) },
                        supportingContent = {
                            Text(
                                stringResource(R.string.setting_plans_prefix_desc)
                            )
                        },
                        modifier = Modifier.combinedClickable(
                            enabled = true,
                            onClick = {
                                isPrefixInputShown = true
                            },
                            onLongClick = {
                                isPrefixInfoBottomSheetShown = true
                                viewModel.hidePrefixHint()
                            },
                            interactionSource = null,
                            indication = ripple(bounded = true)
                        )
                    )
                }
                AnimatedVisibility(visible = uiState.isPrefixHintShown) {
                    Column {
                        Text(
                            stringResource(R.string.setting_plans_prefix_hint),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            item {
                SettingsCategory(stringResource(R.string.settings_category_appearance)) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_app_theme)) },
                        trailingContent = {
                            Box(
                                modifier = Modifier
                                    .background(Color.White)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        },
                        leadingContent = { Icon(Icons.Default.InvertColors, null) },
                        supportingContent = { Text(
                            text = when(uiState.isDarkThemeOn) {
                                true -> stringResource(R.string.theme_dark)
                                false -> stringResource(R.string.theme_light)
                            }
                        ) },
                        modifier = Modifier.clickable(
                            enabled = true,
                            onClick = { isThemeModalSheetShown = true },
                            interactionSource = null,
                            indication = ripple(bounded = true)
                        )
                    )
                }
            }

            item {
                SettingsCategory(stringResource(R.string.settings_category_misc), false) {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.setting_changelog)) },
                        leadingContent = { Icon(Icons.Default.Info, null) },
                        modifier = Modifier.clickable(
                            enabled = true,
                            onClick = { isChangelogShown = true },
                            interactionSource = null,
                            indication = ripple(bounded = true)
                        )
                    )

                    ListItem(
                        headlineContent = { Text(stringResource(R.string.github)) },
                        leadingContent = { Icon(Icons.Default.Code, null) },
                        modifier = Modifier.clickable(
                            enabled = true,
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/aurikqq/Planify")))
                            },
                            interactionSource = null,
                            indication = ripple(bounded = true)
                        )
                    )

//                    ListItem(
//                        headlineContent = { Text("Проверить обновления") },
//                        leadingContent = { Icon(Icons.Default.Update, null) },
//                        modifier = Modifier.clickable(
//                            enabled = true,
//                            onClick = {
//                                scope.launch {
//                                    val whaaatIsItAnUpdate = checkUpdates(context)
//                                    val text = when (whaaatIsItAnUpdate) {
//                                        false -> "Обновлений не нашлось..."
//                                        true -> "Обновления нашлись! Перезайди в Planify, чтобы скачать"
//                                    }
//                                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
//                                }
//                            },
//                            interactionSource = null,
//                            indication = ripple(bounded = true)
//                        )
//                    )
                }
            }
        }
    }
}

@Composable
fun RollingNumberText(targetValue: Int) {
    var currentValue by remember { mutableIntStateOf(targetValue) }
    var direction by remember { mutableIntStateOf(0) }

    LaunchedEffect(targetValue) {
        if (targetValue != currentValue) {
            direction = if (targetValue > currentValue) 1 else -1
            currentValue = targetValue
        }
    }

    Text(stringResource(R.string.setting_notifications_cooldown_prefix) + ' ')

    AnimatedContent(
        targetState = currentValue,
        transitionSpec = {
            if (direction > 0) {
                (slideInVertically(
                    animationSpec = tween(durationMillis = 300),
                    initialOffsetY = { fullHeight -> fullHeight }
                ) + fadeIn()).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 300),
                        targetOffsetY = { fullHeight -> -fullHeight }
                    ) + fadeOut())
            } else {
                (slideInVertically(
                    animationSpec = tween(durationMillis = 300),
                    initialOffsetY = { fullHeight -> -fullHeight }
                ) + fadeIn()).togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 300),
                        targetOffsetY = { fullHeight -> fullHeight }
                    ) + fadeOut())
            }
        },
        label = "rollingNumber"
    ) { value ->
        if (value != 1) {
            Text(
                "$value ",
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    Text(
        text = when (targetValue) {
            1, 21 -> stringResource(R.string.hour_1)
            in 2..4, 22, 23 -> stringResource(R.string.hour_2_4)
            else -> stringResource(R.string.hour_many)
        },
        color = if (targetValue == 1) MaterialTheme.colorScheme.primary
        else Color.Unspecified
    )
}

@Composable
private fun SignInOffer(enabled: Boolean, onClick: () -> Unit) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        Text(
            stringResource(R.string.google_sync_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.google_sync_desc)
            )

            Spacer(Modifier.size(24.dp))

            Box(Modifier.padding(bottom = 8.dp)) {
                AnimatedButton(
                    onClick = onClick,
                        enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    containerColor = Color(0xFFFFFFFF),
                    contentColor = Color(0xFF1F1F1F),
                    disabledContainerColor = Color(0xFFFFFFFF),
                    disabledContentColor = Color(0xFF1F1F1F),
                    modifier = Modifier
                        .height(40.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(R.drawable.g_logo), null)
                        Spacer(Modifier.size(10.dp))
                        Text(
                            stringResource(R.string.button_sign_in_google),
                            fontFamily = FontFamily(Font(R.font.roboto_medium)),
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountInfo(email: String, enabled: Boolean, onLogout: () -> Unit) {
    Column(modifier = Modifier.padding(top = 16.dp)) {
        Text(
            stringResource(R.string.account_info_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                Icon(
                    Icons.Default.AccountCircle,
                    null,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(Modifier.size(8.dp))
                Text(email, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.size(12.dp))
            Text(stringResource(R.string.account_info_desc))
            Spacer(Modifier.size(12.dp))

            Box(contentAlignment = Alignment.CenterEnd, modifier = Modifier.fillMaxWidth()) {
                AnimatedTextButton(onClick = onLogout, enabled = enabled) {
                    Text(stringResource(R.string.button_log_out))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeModalSheet(uiState: SettingsScreenUiState, viewModel: SettingsScreenViewModel, onDismiss: () -> Unit) {
    val pics = listOf(R.drawable.heart)

    val isInDarkTheme = uiState.isDarkThemeOn
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(modifier = Modifier.height(240.dp)) {
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceAround,
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    PlanifyTheme(darkTheme = false) {
                        ThemeBox(stringResource(R.string.theme_light), !isInDarkTheme) {
                            viewModel.setIsInDarkTheme(false)
                        }
                    }

                    PlanifyTheme(darkTheme = true) {
                        ThemeBox(stringResource(R.string.theme_dark), isInDarkTheme) {
                            viewModel.setIsInDarkTheme(true)
                        }
                    }
                }

                Spacer(Modifier.size(24.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                    Image(painterResource(pics.random()), null, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.size(8.dp))
            }
        }
    }
}

@Composable
fun ThemeBox(title: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(140.dp, 180.dp)
                .border(
                    animateDpAsState(if (isSelected) 4.dp else 0.dp).value,
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(16.dp)
                )
                .clip(RoundedCornerShape(16.dp))
                .padding(animateDpAsState(if (isSelected) 4.dp else 0.dp).value)
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
        ) {
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .fillMaxWidth()
                            .height(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.size(8.dp))
                        Box(
                            modifier = Modifier
                                .size(32.dp, 6.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )

                    }
                    HorizontalDivider()
                }

                Box(
                    modifier = Modifier
                        .size(80.dp, 88.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardDefaults.cardColors().containerColor)
                )
                Spacer(Modifier.size(8.dp))

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(BottomAppBarDefaults.containerColor)
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text = title,
            color = animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primary else Color.Unspecified).value,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncAlertModal(onClick: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.sync_alert_title))
        },
        text = {
            Text(stringResource(R.string.sync_alert_desc))
        },
        confirmButton = {
            AnimatedElevatedButton(onClick = onClick) {
                Text(stringResource(R.string.button_continue))
            }
        },
        dismissButton = {
            AnimatedTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel_sync))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrefixInputModal(currentPrefix: String, onClick: (String) -> Unit, onDismiss: () -> Unit) {
    var tempPrefix by remember { mutableStateOf(currentPrefix) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.prefix_dialog_title)) },
        text = { OutlinedTextField(value = tempPrefix, onValueChange = { tempPrefix = it }) },
        confirmButton = { AnimatedElevatedButton(onClick = { onClick(tempPrefix) }, enabled = tempPrefix.isNotBlank()) { Text(stringResource(R.string.button_save)) } },
        dismissButton = { AnimatedTextButton(onClick = onDismiss) { Text(stringResource(R.string.button_cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrefixInfoBottomSheet(prefix: String, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                stringResource(R.string.prefix_info_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.size(16.dp))
            Text(
                stringResource(R.string.prefix_info_desc)
            )

            Spacer(Modifier.size(24.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = prefix + stringResource(R.string.prefix_example_text),
                    onValueChange = {},
                    enabled = false,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                    )
                )

                Icon(
                    Icons.Default.ArrowDownward,
                    null,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                Card(
                    elevation = CardDefaults.cardElevation(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        PlansUnit(
                            isDone = false,
                            text = stringResource(R.string.prefix_example_text),
                            enabled = false,
                            onClick = {}
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar() {
    ScreenTopBar(stringResource(R.string.label_settings))
}

@Composable
private fun SettingsCategory(titleText: String, isElevated: Boolean = true, content: @Composable () -> Unit) {
    if (isElevated) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            tonalElevation = if (isSystemInDarkTheme()) 1.dp else 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
                Text(
                    titleText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                content()
            }
        }
    }
    else {
        Surface(color = Color.Transparent, modifier = Modifier.padding(horizontal = 16.dp)) {
            Column(modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) {
                Text(
                    titleText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                content()
            }
        }
    }
}

@Composable
fun SignInBottomSheet(viewModel: SettingsScreenViewModel, webClientId: String, onFinished: () -> Unit) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        val googleIdOption = GetSignInWithGoogleOption.Builder(webClientId)
            .setNonce(generateSecureRandomNonce())
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        signIn(viewModel, request, context)
        onFinished()
    }
}

suspend fun signIn(viewModel: SettingsScreenViewModel,request: GetCredentialRequest, context: Context): Exception? {
    val credentialManager = CredentialManager.create(context)
    val failureMessage = "Unable to sign in"
    val e: Exception? = null
    val TAG = "Sign In"

    delay(250.milliseconds)
    try {
        val result = credentialManager.getCredential(
            request = request,
            context = context,
        )

        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
            FirebaseAuth.getInstance().signInWithCredential(firebaseCredential)
                .addOnSuccessListener { result ->
                    val email = result.user?.email
                    if (!email.isNullOrBlank()) {
                        viewModel.logIn(email)
                        Toast.makeText(context, context.getString(R.string.toast_sign_in_success), Toast.LENGTH_SHORT).show()
                    } else {
                        FirebaseAuth.getInstance().signOut()
                        Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener { error ->
                    Log.e(TAG, "Firebase sign in failed", error)
                    Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
                }
        } else {
            Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Sign-in was cancelled or could not be authorized", e)
        val message = if (e.message?.contains("Account reauth failed", ignoreCase = true) == true) {
            R.string.toast_sign_in_reauth_failed
        } else R.string.toast_sign_in_cancelled
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        return e
    } catch (e: NoCredentialException) {
        Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
        Log.e(TAG, "$failureMessage: No credentials found", e)
        return e
    } catch (e: GetCredentialException) {
        Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
        Log.e(TAG, "$failureMessage: Failure getting credentials", e)
        return e
    } catch (e: GoogleIdTokenParsingException) {
        Toast.makeText(context, context.getString(R.string.toast_sign_in_failed), Toast.LENGTH_SHORT).show()
        Log.e(TAG, "$failureMessage: Issue with parsing received GoogleIdToken", e)
        return e
    }
    return e
}

fun generateSecureRandomNonce(byteLength: Int = 32): String {
    val randomBytes = ByteArray(byteLength)
    SecureRandom.getInstanceStrong().nextBytes(randomBytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes)
}