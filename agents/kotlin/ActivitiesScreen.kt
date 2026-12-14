package com.aurikqq.planify

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.aurikqq.planify.components.AnimatedElevatedButton
import com.aurikqq.planify.components.AnimatedTonalButton
import com.aurikqq.planify.components.AnimatedButton
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

private const val ACTIVITIES_KEY = "activities_list"

class ActivitiesStorage(private val prefs: android.content.SharedPreferences) {

    fun getActivities(): List<ActivityDefinition> {
        val array = JSONArray(prefs.getString(ACTIVITIES_KEY, "[]") ?: "[]")
        return (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            val weekdays = item.getJSONArray("weekdays")
            val monthDays = item.getJSONArray("monthDays")
            ActivityDefinition(item.getString("id"), item.getString("title"),
                (0 until weekdays.length()).map { weekdays.getInt(it) },
                (0 until monthDays.length()).map { monthDays.getInt(it) }, item.getString("startDate"),
                item.optBoolean("workdays"), item.optBoolean("weekends"), item.optBoolean("evenDays"), item.optBoolean("oddDays"))
        }
    }

    fun saveActivities(activities: List<ActivityDefinition>) {
        prefs.edit().also { writeActivities(it, activities) }.apply()
    }

    fun writeActivities(editor: android.content.SharedPreferences.Editor, activities: List<ActivityDefinition>) {
        val array = JSONArray()
        activities.forEach { activity ->
            array.put(JSONObject().put("id", activity.id).put("title", activity.title)
                .put("weekdays", JSONArray(activity.weekdays)).put("monthDays", JSONArray(activity.monthDays))
                .put("startDate", activity.startDate).put("workdays", activity.workdays)
                .put("weekends", activity.weekends).put("evenDays", activity.evenDays).put("oddDays", activity.oddDays))
        }
        editor.putString(ACTIVITIES_KEY, array.toString())
    }
}

@Composable
fun ActivitiesScreen(addAtEnd: Boolean, onChanged: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = (context.applicationContext as PlanifyApp).repository
    val account by repository.accountChanged.collectAsState()
    val storage = remember(account) { repository.activityStorage() }
    var activities by remember(storage) { mutableStateOf(storage.getActivities()) }
    var editing by remember { mutableStateOf<ActivityDefinition?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ActivityDefinition?>(null) }
    var pendingChange by remember { mutableStateOf<Pair<ActivityDefinition, ActivityDefinition>?>(null) }
    val scope = rememberCoroutineScope()

    fun refreshList() {
        activities = storage.getActivities()
        onChanged()
        if (activities.any { it.hasSchedule }) AlarmScheduler.scheduleAlarm(context)
        else AlarmScheduler.cancelActivityAlarm(context)
    }

    fun saveList(list: List<ActivityDefinition>) {
        scope.launch {
            repository.saveActivities(list, account)
            if (account == repository.accountChanged.value) refreshList()
        }
    }

    val addActivity = @Composable {
        AnimatedButton(onClick = { editing = null; showEditor = true }) {
            Text(stringResource(R.string.activity_add))
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.label_activities))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp)
        ) {
            if (activities.isEmpty()) item("help") {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f))
                Text(stringResource(R.string.activity_empty), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(8.dp))
            }
            if (!addAtEnd) item("add") { Box(Modifier.animateItem().padding(vertical = 12.dp)) { addActivity() } }
            items(activities, key = { it.id }) { activity ->
                Card(Modifier.animateItem().fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(16.dp).animateContentSize()) {
                        Text(activity.title, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(8.dp))
                        val days = activity.weekdays.mapNotNull { weekdayNames.getOrNull(it - 1) }.map { stringResource(it) }
                        val detail = listOfNotNull(
                            days.joinToString(", ").ifBlank { null },
                            stringResource(R.string.activity_workdays).takeIf { activity.workdays },
                            stringResource(R.string.activity_weekends).takeIf { activity.weekends },
                            stringResource(R.string.activity_even).takeIf { activity.evenDays },
                            stringResource(R.string.activity_odd).takeIf { activity.oddDays },
                            activity.monthDays.takeIf { it.isNotEmpty() }?.let {
                                stringResource(R.string.activity_month_days_detail, it.joinToString(", "))
                            }
                        ).joinToString(" · ")
                        Text(detail.ifBlank { stringResource(R.string.activity_suggestions_only) }, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(16.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            val edit = { editing = activity; showEditor = true }
                            if (isSystemInDarkTheme()) {
                                AnimatedTonalButton(onClick = edit) { Text(stringResource(R.string.activity_edit)) }
                            } else {
                                AnimatedElevatedButton(onClick = edit, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                    Text(stringResource(R.string.activity_edit))
                                }
                            }
                            IconButton(onClick = { deleting = activity }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.activity_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (addAtEnd) item("add") { Box(Modifier.animateItem().padding(vertical = 12.dp)) { addActivity() } }
        }
    }
    fun updateActivity(old: ActivityDefinition, updated: ActivityDefinition, updateSchedule: Boolean) {
        scope.launch {
            repository.updateActivity(old, updated, updateSchedule, account)
            if (account == repository.accountChanged.value) refreshList()
        }
    }
    if (showEditor) ActivityEditor(editing, onDismiss = { showEditor = false }) { activity ->
        val old = editing
        if (old != null && (old.copy(title = activity.title) != activity)) {
            pendingChange = old to activity
        } else if (old == null) saveList(activities + activity)
        else updateActivity(old, activity, false)
        showEditor = false
    }
    pendingChange?.let { (old, updated) ->
        AlertDialog(onDismissRequest = { pendingChange = null },
            title = { Text(stringResource(R.string.activity_change_title)) },
            text = { Text(stringResource(R.string.activity_change_text)) },
            confirmButton = { TextButton(onClick = {
                pendingChange = null
                updateActivity(old, updated, true)
            }) { Text(stringResource(R.string.activity_change_update)) } },
            dismissButton = { Row {
                TextButton(onClick = { pendingChange = null }) { Text(stringResource(R.string.button_cancel)) }
                TextButton(onClick = { pendingChange = null; updateActivity(old, updated, false) }) {
                    Text(stringResource(R.string.activity_change_keep))
                }
            } })
    }
    deleting?.let { activity ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.activity_delete)) },
            text = { Text(stringResource(R.string.activity_delete_confirm, activity.title)) },
            confirmButton = { TextButton(onClick = { saveList(activities.filterNot { it.id == activity.id }); deleting = null }) { Text(stringResource(R.string.activity_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.button_cancel)) } })
    }
}

private val weekdayNames = listOf(R.string.activity_mon, R.string.activity_tue, R.string.activity_wed,
    R.string.activity_thu, R.string.activity_fri, R.string.activity_sat, R.string.activity_sun)

@Composable
private fun ActivityEditor(activity: ActivityDefinition?, onDismiss: () -> Unit, onSave: (ActivityDefinition) -> Unit) {
    val initial = remember(activity) {
        activity ?: ActivityDefinition(UUID.randomUUID().toString(), "", emptyList(), emptyList(), LocalDate.now().toString())
    }
    var draft by remember(initial) { mutableStateOf(initial) }
    var chooseMonthDays by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().padding(horizontal = 10.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(stringResource(if (activity == null) R.string.activity_add else R.string.activity_edit)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(draft.title, { draft = draft.copy(title = it.replace('\n', ' ')) },
                    label = { Text(stringResource(R.string.activity_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    weekdayNames.forEachIndexed { index, name ->
                        val day = index + 1
                        val preset = if (day <= 5) draft.workdays else draft.weekends
                        val selected = preset || day in draft.weekdays
                        WeekdayChip(selected, stringResource(name), Modifier.weight(1f), onClick = {
                            val explicit = draft.weekdays.toSet()
                            draft = if (preset) {
                                val group = if (day <= 5) (1..5).toSet() else setOf(6, 7)
                                draft.copy(weekdays = ((explicit + group) - day).sorted(),
                                    workdays = draft.workdays && day > 5, weekends = draft.weekends && day <= 5)
                            } else draft.copy(weekdays = (if (selected) explicit - day else explicit + day).sorted())
                        })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(draft.workdays, { draft = draft.copy(workdays = !draft.workdays) },
                        label = { Text(stringResource(R.string.activity_workdays), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, modifier = Modifier.weight(1f))
                    FilterChip(draft.weekends, { draft = draft.copy(weekends = !draft.weekends) },
                        label = { Text(stringResource(R.string.activity_weekends), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(draft.evenDays, { draft = draft.copy(evenDays = !draft.evenDays) },
                        label = { Text(stringResource(R.string.activity_even), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, modifier = Modifier.weight(1f))
                    FilterChip(draft.oddDays, { draft = draft.copy(oddDays = !draft.oddDays) },
                        label = { Text(stringResource(R.string.activity_odd), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                FilterChip(draft.monthDays.isNotEmpty(), { chooseMonthDays = true },
                    label = { Text(stringResource(R.string.activity_month_days), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }, modifier = Modifier.fillMaxWidth())
                if (draft.monthDays.isNotEmpty()) {
                    Text(draft.monthDays.joinToString(", "), modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.activity_optional_repeat), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = draft.title.isNotBlank(), onClick = {
            onSave(draft.copy(title = draft.title.trim()))
        }) { Text(stringResource(R.string.button_done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.button_cancel)) } })
    if (chooseMonthDays) {
        var days by remember { mutableStateOf(draft.monthDays.toSet()) }
        AlertDialog(onDismissRequest = { chooseMonthDays = false },
            title = { Text(stringResource(R.string.activity_month_days)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (1..31).chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            week.forEach { day ->
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    val selected = day in days
                                    FilledIconButton(
                                        onClick = { days = if (selected) days - day else days + day },
                                        modifier = Modifier.size(32.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                    ) { Text(day.toString()) }
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                draft = draft.copy(monthDays = days.sorted())
                chooseMonthDays = false
            }) { Text(stringResource(R.string.button_done)) } },
            dismissButton = { TextButton(onClick = { chooseMonthDays = false }) { Text(stringResource(R.string.button_cancel)) } })
    }
}


@Composable
private fun WeekdayChip(selected: Boolean, title: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (selected) colors.secondaryContainer else colors.surfaceContainerHigh,
        label = "weekdayBackground"
    )
    val content by animateColorAsState(
        if (selected) colors.onSecondaryContainer else colors.onSurface,
        label = "weekdayText"
    )
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(8.dp),
        color = background,
        contentColor = content,
        border = if (selected) null else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box(Modifier.padding(horizontal = 2.dp), contentAlignment = Alignment.Center) {
            Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
