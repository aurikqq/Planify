package com.aurikqq.planify.screens

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aurikqq.planify.AccountRecords
import com.aurikqq.planify.KEY_TEMP_NOTE_TEXT
import com.aurikqq.planify.KEY_TEMP_NOTE_TITLE
import com.aurikqq.planify.KEY_TEMP_PLANS
import com.aurikqq.planify.R
import com.aurikqq.planify.ScreenTopBar
import com.aurikqq.planify.ScreenTopBarHeight
import com.aurikqq.planify.SnowfallBackground
import com.aurikqq.planify.ScreenTransitionMillis
import com.aurikqq.planify.rememberScreenTransition
import com.aurikqq.planify.SignInRecords
import com.aurikqq.planify.SignOutRecords
import com.aurikqq.planify.activityScheduleLabel
import com.aurikqq.planify.formatDateLabel
import com.aurikqq.planify.components.AnimatedButton
import com.aurikqq.planify.components.PlansUnit
import com.aurikqq.planify.components.cardCollapse
import com.aurikqq.planify.components.cardExpand
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun SignInRecordsDialog(
    visible: Boolean,
    busy: Boolean,
    onCompare: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (SignInRecords) -> Unit
) {
    var merge by rememberSaveable { mutableStateOf(true) }
    var preferAccount by rememberSaveable { mutableStateOf(true) }
    if (!visible) return
    RecordsChoiceDialog(
        title = R.string.account_sign_in_choice_title,
        description = R.string.account_sign_in_choice_description,
        confirmLabel = R.string.button_continue,
        selected = merge,
        options = listOf(true to R.string.account_merge, false to R.string.account_replace),
        busy = busy,
        onSelect = { merge = it },
        onConfirm = {
            val choice = if (merge) {
                if (preferAccount) SignInRecords.MERGE_ACCOUNT_FIRST else SignInRecords.MERGE_GUEST_FIRST
            } else {
                if (preferAccount) SignInRecords.ACCOUNT_ONLY else SignInRecords.GUEST_ONLY
            }
            onConfirm(choice)
        },
        onDismiss = onDismiss,
        onCompare = onCompare
    ) {
        Text(stringResource(R.string.account_priority), modifier = Modifier.padding(top = 8.dp))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !preferAccount,
                onClick = { preferAccount = false },
                label = { Text(stringResource(R.string.account_old)) },
                enabled = !busy
            )
            FilterChip(
                selected = preferAccount,
                onClick = { preferAccount = true },
                label = { Text(stringResource(R.string.account_new_data)) },
                enabled = !busy
            )
        }
    }
}

@Composable
internal fun SignOutRecordsDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (SignOutRecords) -> Unit
) {
    var choice by rememberSaveable { mutableStateOf(SignOutRecords.RESTORE_GUEST) }
    RecordsChoiceDialog(
        title = R.string.logout_confirm_title,
        description = R.string.account_sign_out_choice_description,
        confirmLabel = R.string.button_log_out,
        selected = choice,
        options = listOf(
            SignOutRecords.COPY_ACCOUNT to R.string.account_logout_copy,
            SignOutRecords.RESTORE_GUEST to R.string.account_logout_restore,
            SignOutRecords.CLEAR_GUEST to R.string.account_logout_clear
        ),
        busy = busy,
        onSelect = { choice = it },
        onConfirm = { onConfirm(choice) },
        onDismiss = onDismiss
    )
}

@Composable
private fun <T> RecordsChoiceDialog(
    @StringRes title: Int,
    @StringRes description: Int,
    @StringRes confirmLabel: Int,
    selected: T,
    options: List<Pair<T, Int>>,
    busy: Boolean,
    onSelect: (T) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onCompare: (() -> Unit)? = null,
    extraOptions: @Composable () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(description), modifier = Modifier.padding(bottom = 8.dp))
                if (onCompare != null) {
                    TextButton(onClick = onCompare, enabled = !busy) {
                        Text(stringResource(R.string.account_compare))
                    }
                }
                Column(Modifier.selectableGroup()) {
                    options.forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(selected = selected == value, enabled = !busy, role = Role.RadioButton) { onSelect(value) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(selected = selected == value, onClick = null, enabled = !busy)
                            Text(stringResource(label))
                        }
                    }
                }
                extraOptions()
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(stringResource(confirmLabel))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.button_cancel)) }
        }
    )
}

@Composable
internal fun AccountReviewStatusDialog(loading: Boolean, onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(stringResource(R.string.account_sign_in_choice_title)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (loading) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                Text(stringResource(if (loading) R.string.account_loading else R.string.account_load_failed))
            }
        },
        confirmButton = {
            if (!loading) TextButton(onClick = onRetry) { Text(stringResource(R.string.account_retry)) }
        },
        dismissButton = {
            if (!loading) TextButton(onClick = onDismiss) { Text(stringResource(R.string.button_cancel)) }
        }
    )
}

@Composable
internal fun AccountComparisonScreen(guest: AccountRecords, account: AccountRecords, onExit: () -> Unit) {
    val covered = com.aurikqq.planify.LocalSnowfallCovered.current
    androidx.compose.runtime.DisposableEffect(covered) {
        covered.value = true
        onDispose { covered.value = false }
    }
    Dialog(
        onDismissRequest = onExit,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        AccountComparisonContent(guest, account, onExit)
    }
}

@Composable
internal fun AccountComparisonContent(guest: AccountRecords, account: AccountRecords, onExit: () -> Unit) {
    var showAccount by rememberSaveable { mutableStateOf(false) }
    val pageTransition = rememberScreenTransition(showAccount, backEnabled = true) { showAccount = false }
    var guestExpanded by rememberSaveable { mutableIntStateOf(15) }
    var accountExpanded by rememberSaveable { mutableIntStateOf(15) }
    val guestList = rememberLazyListState()
    val accountList = rememberLazyListState()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                SnowfallBackground(Modifier.matchParentSize(), ScreenTopBarHeight, overlay = true)
                pageTransition.AnimatedContent(
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val direction = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left
                        else AnimatedContentTransitionScope.SlideDirection.Right
                        val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                            durationMillis = ScreenTransitionMillis, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
                        )
                        slideIntoContainer(direction, slideSpec) togetherWith slideOutOfContainer(direction, slideSpec)
                    }
                ) { accountPage ->
                    val listState = if (accountPage) accountList else guestList
                    val records = if (accountPage) account else guest
                    val expanded = if (accountPage) accountExpanded else guestExpanded
                    Column(Modifier.fillMaxSize()) {
                        ScreenTopBar(stringResource(if (accountPage) R.string.account_new else R.string.account_old))
                        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                            val stripWidth = maxWidth / 10
                            Row(Modifier.fillMaxSize()) {
                                if (accountPage) ComparisonArrow(true, stripWidth, enabled = accountPage == showAccount) {
                                    showAccount = false
                                }
                                RecordsList(records, expanded, listState, Modifier.weight(1f)) { section ->
                                    if (accountPage) accountExpanded = accountExpanded xor section
                                    else guestExpanded = guestExpanded xor section
                                }
                                if (!accountPage) ComparisonArrow(false, stripWidth, enabled = accountPage == showAccount) {
                                    showAccount = true
                                }
                            }

                        }
                    }
                }
                val activeList = if (showAccount) accountList else guestList
                ComparisonExitButton(
                    visible = !activeList.isScrollInProgress || !activeList.lastScrolledForward,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onExit = onExit
                )
            }
        }
    }
}

@Composable
private fun ComparisonExitButton(visible: Boolean, modifier: Modifier, onExit: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut()
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            AnimatedButton(onClick = onExit) {
                Text(stringResource(R.string.account_exit_comparison))
            }
        }
    }
}

@Composable
private fun ComparisonArrow(back: Boolean, width: androidx.compose.ui.unit.Dp, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.width(width).fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        VerticalDivider(Modifier.align(if (back) Alignment.CenterEnd else Alignment.CenterStart))
        Icon(
            if (back) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
            stringResource(if (back) R.string.account_old else R.string.account_new),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

private data class RecordCard(val id: String, val title: String, val text: String, val checklist: Boolean = true)
private data class RecordSection(val key: Int, @StringRes val title: Int, val rows: List<RecordCard>)

@Composable
private fun RecordsList(
    records: AccountRecords, expanded: Int, state: LazyListState, modifier: Modifier, onToggle: (Int) -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val dateOutput = DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale)
    val emptyPlan = stringResource(R.string.summary_no_plans)
    val untitled = stringResource(R.string.account_untitled_note)
    val draftLabel = stringResource(R.string.account_draft)
    val prepared = androidx.compose.runtime.key(records, locale) {
        androidx.compose.runtime.produceState<List<RecordSection>?>(null) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val input = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)
                val dates = mutableMapOf<String, LocalDate?>()
                fun parseDay(key: String) = dates.getOrPut(key) {
                    runCatching { LocalDate.parse(key.substringBefore('#'), input) }.getOrNull()
                }
                fun dateLabel(key: String) = parseDay(key)?.formatDateLabel(dateOutput) ?: key
                listOf(
                    RecordSection(1, R.string.label_plans,
                        records.plans.entries.sortedBy { parseDay(it.key) ?: LocalDate.MAX }.map { (date, body) ->
                            RecordCard(date, dateLabel(date), body.ifBlank { emptyPlan })
                        } + records.drafts.mapNotNull { (key, value) ->
                            if (value !is String || !key.startsWith(KEY_TEMP_PLANS) || value.isBlank()) null
                            else RecordCard("draft-$key", if (key == KEY_TEMP_PLANS) draftLabel
                                else "$draftLabel · ${dateLabel(key.removePrefix("${KEY_TEMP_PLANS}_"))}", value)
                        }),
                    RecordSection(2, R.string.label_notes,
                        records.notes.values.sortedByDescending { it.timestamp }.map { note ->
                            RecordCard(note.id, note.title.ifBlank { untitled }, note.text)
                        } + listOfNotNull(
                            if (records.drafts.containsKey(KEY_TEMP_NOTE_TITLE) || records.drafts.containsKey(KEY_TEMP_NOTE_TEXT)) {
                                val title = records.drafts[KEY_TEMP_NOTE_TITLE] as? String
                                RecordCard("pending-note", listOfNotNull(draftLabel, title?.takeIf { it.isNotBlank() }).joinToString(" · "),
                                    records.drafts[KEY_TEMP_NOTE_TEXT] as? String ?: "")
                            } else null
                        )),
                    RecordSection(4, R.string.account_history,
                        records.history.entries.sortedByDescending { parseDay(it.key) ?: LocalDate.MIN }.map { (date, text) ->
                            RecordCard(date, dateLabel(date), text)
                        }),
                )
            }
        }.value
    } ?: return
    val sections = prepared + RecordSection(8, R.string.label_activities, records.activities.values.map { activity ->
            RecordCard(activity.id, activity.title,
                activityScheduleLabel(activity) + if (activity.hasSchedule) "\n" +
                    stringResource(R.string.account_activity_start, runCatching {
                        LocalDate.parse(activity.startDate).formatDateLabel(dateOutput)
                    }.getOrDefault(activity.startDate)) else "", checklist = false)
        })
    val sectionAnimations = sections.map { updateTransition(expanded and it.key != 0, label = "RecordSection") }
    LazyColumn(
        modifier = modifier.fillMaxHeight(),
        state = state,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 72.dp)
    ) {
        sections.zip(sectionAnimations).forEach { (section, animation) ->
            val open = animation.targetState
            item("section-${section.key}") {
                Row(
                    Modifier.fillMaxWidth().semantics { heading() }
                        .clickable(role = Role.Button) { onToggle(section.key) }.padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.account_section_count, stringResource(section.title), section.rows.size),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        stringResource(if (open) R.string.account_collapse else R.string.account_expand)
                    )
                }
            }
            if (!animation.currentState && !animation.targetState) return@forEach
            if (section.rows.isEmpty()) item("empty-${section.key}") {
                animation.AnimatedVisibility(
                    visible = { it },
                    enter = cardExpand,
                    exit = cardCollapse
                ) {
                    Text(
                        stringResource(R.string.account_no_entries),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }
            items(section.rows, key = { "${section.key}-${it.id}" }) { record ->
                animation.AnimatedVisibility(
                    visible = { it },
                    enter = cardExpand,
                    exit = cardCollapse
                ) {
                    Card(Modifier.fillMaxWidth().padding(bottom = 8.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(record.title, style = MaterialTheme.typography.titleMedium)
                            if (!record.checklist) Text(record.text)
                            else androidx.compose.runtime.remember(record.text) { record.text.lines() }.forEach { line ->
                                val text = line.trimStart()
                                if (records.prefix.isNotEmpty() && text.startsWith(records.prefix)) {
                                    val checklistText = text.removePrefix(records.prefix)
                                    PlansUnit(checklistText.startsWith("*"), checklistText.removePrefix("*").trim(), {}, enabled = false)
                                } else if (line.isNotEmpty()) Text(line)
                            }
                        }
                    }
                }
            }
        }
    }
}
