package com.aurikqq.planify

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.aurikqq.planify.viewmodels.Note
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Collections.emptyList
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONObject

class Repository(private val preferences: SharedPreferences, private val context: Context) {
    companion object {
        private val dataLock = Any()
        private val cloudKinds = listOf("plans", "notes", "history", "activities")
    }

    private fun accountFile(email: String): SharedPreferences {
        val key = if (email.isEmpty()) "guest" else storageFingerprint(email.lowercase(Locale.ROOT))
        return context.getSharedPreferences("${PREFERENCES_NAME}_$key", Context.MODE_PRIVATE)
    }

    @Volatile private var account: SharedPreferences? = null
    private val sharedPreferences: SharedPreferences
        get() = account ?: synchronized(dataLock) {
            account ?: accountFile(getEmail()).also { target ->
                if (!preferences.getBoolean("account_storage_migrated", false)) {
                    val changed = target.edit()
                    preferences.all.forEach { (key, value) ->
                        if (isAccountSetting(key)) copyPreference(changed, key, value)
                    }
                    check(changed.commit()) { "Could not save account data" }
                    preferences.edit { putBoolean("account_storage_migrated", true) }
                }
                target.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
                account = target
            }
        }

    private fun isAccountSetting(key: String): Boolean =
        key in setOf(KEY_DAILY_PLANS_LIST, KEY_DAILY_PLANS_HISTORY, KEY_NOTES_LIST, PLANS_PREFIX,
            IS_PREFIX_HINT_SHOWN, "activities_list") ||
            listOf(KEY_PLANS, KEY_HAVE_PLANS, KEY_TEMP_PLANS, KEY_TEMP_NOTE_TITLE, KEY_TEMP_NOTE_TEXT)
                .any { key == it || key.startsWith("${it}_") } || key.startsWith("activit")

    private fun copyPreference(editor: SharedPreferences.Editor, key: String, value: Any?) {
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
        }
    }

    private val db by lazy { Firebase.firestore }

    private val json = Json { ignoreUnknownKeys = true }
    private val activitiesMutex = Mutex()
    private val draftLock = Any()

    private val _plansUpdatedFlow = MutableStateFlow(0)
    val plansUpdatedFlow = _plansUpdatedFlow.asStateFlow()
    private val _notesUpdatedFlow = MutableStateFlow(0)
    val notesUpdatedFlow = _notesUpdatedFlow.asStateFlow()
    private val _historyUpdatedFlow = MutableStateFlow(0)
    val historyUpdatedFlow = _historyUpdatedFlow.asStateFlow()
    private val _daysUpdatedFlow = MutableStateFlow(0)
    val daysUpdatedFlow = _daysUpdatedFlow.asStateFlow()
    private val _activitiesUpdatedFlow = MutableStateFlow(0)
    val activitiesUpdatedFlow = _activitiesUpdatedFlow.asStateFlow()
    private val _accountChanged = MutableStateFlow(getEmail())
    val accountChanged = _accountChanged.asStateFlow()

    private val changedNotes = ChangedKeys()
    private val changedHistory = ChangedKeys()
    private var noteCache: MutableMap<String, Note>? = null
    private val noteOrder = java.util.TreeSet(compareByDescending<Note> { it.timestamp }.thenByDescending { it.id })
    private var historyCache: MutableMap<String, String>? = null
    private var historyIndex: HistoryIndex? = null

    private val preferenceChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when {
            key == KEY_NOTES_LIST || key == NOTES_BUTTON_PLACEMENT_AT_END || key?.startsWith("note_entry_") == true -> {
                changedNotes.mark(key)
                _notesUpdatedFlow.update { it + 1 }
            }
            key == KEY_DAILY_PLANS_HISTORY || key?.startsWith("history_entry_") == true -> {
                changedHistory.mark(key)
                _historyUpdatedFlow.update { it + 1 }
            }
            key == KEY_DAILY_PLANS_LIST -> _daysUpdatedFlow.update { it + 1 }
            key == ACTIVITIES_KEY -> _activitiesUpdatedFlow.update { it + 1 }
            key == PLANS_PREFIX -> invalidateAccountData()
            key?.startsWith("${KEY_PLANS}_") == true -> _plansUpdatedFlow.update { it + 1 }
        }
    }

    private val storageDateFormatter = DateTimeFormatter.ofPattern("dd_MM_uuuu", Locale.ROOT)

    init {
        preferences.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    private fun invalidateAccountData() {
        _plansUpdatedFlow.update { it + 1 }
        _notesUpdatedFlow.update { it + 1 }
        _historyUpdatedFlow.update { it + 1 }
        _daysUpdatedFlow.update { it + 1 }
    }

    fun setUserEmail(email: String) = synchronized(dataLock) {
        if (email == getEmail()) return@synchronized
        val previous = sharedPreferences
        account = null
        if (!preferences.edit().putString(USER_EMAIL, email).commit()) {
            preferences.edit().putString(USER_EMAIL, _accountChanged.value).commit()
            account = previous
            error("Could not switch account storage")
        }
        previous.unregisterOnSharedPreferenceChangeListener(preferenceChangeListener)
        noteCache = null
        noteOrder.clear()
        historyCache = null
        historyIndex = null
        activityCache = null
        _accountChanged.value = email
        refreshConflictCount(sharedPreferences)
        invalidateAccountData()
    }

    internal suspend fun prepareSignIn(email: String): AccountSignInReview = withContext(Dispatchers.IO) {
        check(getEmail().isBlank() && FirebaseAuth.getInstance().currentUser?.email == email)
        val snapshots = coroutineScope {
            cloudKinds.associateWith { kind -> async { readCloudForReview(email, kind) } }
                .mapValues { it.value.await() }
        }
        val remote = AccountRecords(
            plans = readCloudPlans("plans", snapshots.getValue("plans")),
            notes = readCloudNotes(snapshots.getValue("notes")),
            history = readCloudPlans("history", snapshots.getValue("history")),
            activities = readCloudActivities(snapshots.getValue("activities"))
        )
        synchronized(dataLock) {
            check(getEmail().isBlank() && FirebaseAuth.getInstance().currentUser?.email == email)
            val guest = readAccountRecords(sharedPreferences)
            val prefs = accountFile(email)
            val cached = readAccountRecords(prefs)
            val snapshot = prefs.all
            val effective = cached.copy(
                plans = mergeCloud("plans", cached.plans, remote.plans, all = snapshot, fingerprint = ::storageFingerprint),
                notes = mergeCloud("notes", cached.notes, remote.notes, all = snapshot, fingerprint = ::noteFingerprint),
                history = mergeCloud("history", cached.history, remote.history, all = snapshot, fingerprint = ::storageFingerprint),
                activities = mergeCloud("activities", cached.activities, remote.activities, all = snapshot, fingerprint = ::activityFingerprint)
            )
            AccountSignInReview(email, guest, effective, cached, remote)
        }
    }

    private suspend fun readCloudForReview(email: String, kind: String): QuerySnapshot =
        suspendCancellableCoroutine { continuation ->
            cloudCollection(email, kind).get(Source.SERVER).addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    continuation.resumeWithException(task.exception ?: IllegalStateException("Cloud read failed"))
                } else if (task.result.metadata.hasPendingWrites()) {
                    continuation.resumeWithException(IllegalStateException("Account has unconfirmed server writes"))
                } else continuation.resume(task.result)
            }
        }

    internal suspend fun finishSignIn(review: AccountSignInReview, choice: SignInRecords) =
        withContext(Dispatchers.IO) {
            synchronized(dataLock) {
                check(getEmail().isBlank() && FirebaseAuth.getInstance().currentUser?.email == review.email)
                val prefs = accountFile(review.email)
                if (readAccountRecords(sharedPreferences) != review.guest ||
                    readAccountRecords(prefs) != review.cachedAccount
                ) throw AccountReviewChanged()

                val result = chooseSignInRecords(review.guest, review.account, choice)
                val editor = prefs.edit()
                writeAccountRecords(prefs, editor, result)
                writeSignInCloudChanges(prefs, editor, review, result)
                check(editor.commit()) { "Could not save chosen account data" }
                // Publish the active account only after data and pending uploads are persisted together.
                setUserEmail(review.email)
            }
        }

    internal suspend fun finishSignOut(choice: SignOutRecords) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (getEmail().isBlank()) return@synchronized
            if (choice != SignOutRecords.RESTORE_GUEST) {
                val guest = accountFile("")
                val guestSettings = AccountRecords(prefix = guest.getString(PLANS_PREFIX, "--") ?: "--")
                val accountRecords = if (choice == SignOutRecords.COPY_ACCOUNT) readAccountRecords(sharedPreferences)
                else AccountRecords()
                val result = chooseSignOutRecords(guestSettings, accountRecords, choice)
                val editor = guest.edit()
                writeAccountRecords(guest, editor, result)
                check(editor.commit()) { "Could not save guest data" }
            }
            setUserEmail("")
            FirebaseAuth.getInstance().signOut()
        }
    }

    private fun isDraftKey(key: String) = key == KEY_TEMP_NOTE_TITLE || key == KEY_TEMP_NOTE_TEXT ||
        key == KEY_TEMP_PLANS || key.startsWith("${KEY_TEMP_PLANS}_")

    private fun isActivityTrackingKey(key: String) =
        key.startsWith("activity_origin_") || key.startsWith("activities_added_") ||
            key.startsWith("activity_keep_future_") || key == "activity_cleanup_date"

    private fun readAccountRecords(prefs: SharedPreferences): AccountRecords {
        ensureNotesMigrated(prefs)
        ensureHistoryMigrated(prefs)
        val all = prefs.all.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
        val notes = decodeNotes(all)
        val history = decodeHistory(all)
        check(KEY_NOTES_LIST !in all && KEY_DAILY_PLANS_HISTORY !in all &&
            notes.size == all.keys.count { it.startsWith("note_entry_") } &&
            history.size == all.keys.count { it.startsWith("history_entry_") }) { "Could not read all saved records" }
        val days = json.decodeFromString<List<Pair<String, String>>>(
            prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]").associate { (text, date) -> date to text }
        val legacyPlan = prefs.getString(KEY_PLANS, null)?.let { text ->
            mapOf(LocalDate.now().format(storageDateFormatter) to text)
        }.orEmpty()
        val datedPlans = all.mapNotNull { (key, value) ->
            if (key.startsWith("${KEY_PLANS}_") && value is String) key.removePrefix("${KEY_PLANS}_") to value
            else null
        }
        return AccountRecords(
            plans = legacyPlan + days + datedPlans,
            notes = notes,
            history = history,
            activities = ActivitiesStorage(prefs).getActivities().associateBy { it.id },
            prefix = prefs.getString(PLANS_PREFIX, "--") ?: "--",
            drafts = all.filterKeys(::isDraftKey),
            generatedActivities = all.filterKeys(::isActivityTrackingKey)
        )
    }

    private fun writeAccountRecords(prefs: SharedPreferences, editor: SharedPreferences.Editor, records: AccountRecords) {
        prefs.all.keys.filter { key ->
            key == KEY_PLANS || key == KEY_HAVE_PLANS || key == KEY_DAILY_PLANS_LIST ||
                key == KEY_NOTES_LIST || key == KEY_DAILY_PLANS_HISTORY ||
                key.startsWith("${KEY_PLANS}_") || key.startsWith("${KEY_HAVE_PLANS}_") ||
                key.startsWith("note_entry_") || key.startsWith("history_entry_") ||
                isDraftKey(key) || isActivityTrackingKey(key)
        }.forEach { editor.remove(it) }
        val today = LocalDate.now()
        editor.putString(PLANS_PREFIX, records.prefix)
        editor.putString(KEY_DAILY_PLANS_LIST, json.encodeToString(records.plans.keys
            .filter { date -> cloudPlanDate("plans", date)?.isAfter(today) != false }.map { "" to it }))
        records.plans.forEach { (date, text) ->
            editor.putString("${KEY_PLANS}_$date", text)
            editor.putBoolean("${KEY_HAVE_PLANS}_$date", text.isNotBlank())
        }
        records.notes.forEach { (id, note) -> editor.putString("note_entry_$id", json.encodeToString(note)) }
        records.history.forEach { (id, plans) -> editor.putString("history_entry_$id", plans) }
        ActivitiesStorage(prefs).writeActivities(editor, records.activities.values.toList())
        (records.drafts + records.generatedActivities).forEach { (key, value) -> copyPreference(editor, key, value) }
    }

    private fun writeSignInCloudChanges(
        prefs: SharedPreferences, editor: SharedPreferences.Editor, review: AccountSignInReview, chosen: AccountRecords
    ) {
        fun cloudRecords(records: AccountRecords, kind: String): Map<String, Map<String, String>> =
            when (kind) {
                "notes" -> records.notes.mapValues { (_, note) ->
                    mapOf("title" to note.title, "text" to note.text, "is_expanded" to note.isExpanded.toString(),
                        "timestamp" to note.timestamp.toString())
                }
                "activities" -> records.activities.mapValues { activityCloudFields(it.value) }
                else -> (if (kind == "history") records.history else records.plans)
                    .filterKeys { id ->
                        val date = cloudPlanDate(kind, id)
                        date != null && (kind == "history" || !date.isBefore(LocalDate.now()))
                    }
                    .mapValues { mapOf("plans" to it.value) }
            }

        val storedKeys = prefs.all.keys
        for (kind in cloudKinds) {
            val remote = cloudRecords(review.remote, kind)
            val accountRecords = cloudRecords(review.account, kind)
            val desired = cloudRecords(chosen, kind)
            val pendingPrefix = "sync_pending_${kind}_"
            val baselinePrefix = "sync_remote_${kind}_"
            val conflictsPrefix = "sync_conflict_${kind}_"
            val knownIds = storedKeys.mapNotNull { key ->
                listOf(pendingPrefix, baselinePrefix, conflictsPrefix)
                    .firstOrNull { key.startsWith(it) }?.let { key.removePrefix(it) }
            }
            for (id in remote.keys + desired.keys + knownIds) {
                val fields = desired[id]
                val expected = cloudFingerprint(kind, id, remote[id])
                val fingerprint = cloudFingerprint(kind, id, fields)
                val existing = prefs.getString(pendingPrefix + id, null)

                if (expected != null) editor.putString(baselinePrefix + id, expected)
                else editor.remove(baselinePrefix + id)
                if (fingerprint == expected) {
                    editor.remove(pendingPrefix + id)
                    editor.remove(conflictsPrefix + id)
                } else if (existing == null || fields != accountRecords[id]) {
                    editor.putString(pendingPrefix + id, json.encodeToString(CloudOperation(fields, expected)))
                    editor.remove(conflictsPrefix + id)
                }
                // An unchanged pending choice keeps its original expected version and any conflict.
            }
        }
    }

    private var activityCache: Pair<SharedPreferences, ActivitiesStorage>? = null

    internal fun activityStorage(): ActivitiesStorage = synchronized(dataLock) {
        val prefs = sharedPreferences
        activityCache?.takeIf { it.first === prefs }?.second
            ?: ActivitiesStorage(prefs).also { activityCache = prefs to it }
    }

    suspend fun getDaysList(): MutableList<Pair<String, String>> = withContext(Dispatchers.IO) {
        val daysListJson = sharedPreferences.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]"
        return@withContext json.decodeFromString(daysListJson)
    }

    suspend fun saveDaysList(daysList: MutableList<Pair<String, String>>) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            sharedPreferences.edit { putString(KEY_DAILY_PLANS_LIST, json.encodeToString(daysList)) }
        }
    }

    suspend fun addDayIfMissing(date: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            val days = json.decodeFromString<MutableList<Pair<String, String>>>(sharedPreferences.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            if (days.none { it.second == date }) {
                days.add(Pair("", date))
                sharedPreferences.edit { putString(KEY_DAILY_PLANS_LIST, json.encodeToString(days)) }
            }
        }
    }

    suspend fun removeDayFromList(date: String): MutableList<Pair<String, String>> = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            val days = json.decodeFromString<MutableList<Pair<String, String>>>(sharedPreferences.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            days.removeAll { it.second == date }
            sharedPreferences.edit { putString(KEY_DAILY_PLANS_LIST, json.encodeToString(days)) }
            days
        }
    }

    fun getActivities(): List<ActivityDefinition> = activityStorage().getActivities()

    suspend fun addActivitiesForDate(date: LocalDate, owner: String = getEmail()) = generateActivities(listOf(date), owner)

    private suspend fun generateActivities(dates: List<LocalDate>, owner: String) = withContext(Dispatchers.IO) {
        activitiesMutex.withLock {
            synchronized(dataLock) {
                if (owner != getEmail()) return@synchronized
                val activities = getActivities().filter { it.hasSchedule }
                if (activities.isEmpty()) return@synchronized
                val prefs = sharedPreferences
                val today = LocalDate.now()
                val prefix = getPlansPrefix()
                val days = json.decodeFromString<MutableList<Pair<String, String>>>(
                    prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
                val known = days.mapTo(mutableSetOf()) { it.second }
                val editor = prefs.edit()
                var changedDays = false
                val changedPlans = mutableListOf<Pair<String, String>>()
                dates.forEach { date ->
                    val dateText = date.format(storageDateFormatter)
                    val idsKey = "activities_added_$dateText"
                    val added = prefs.getStringSet(idsKey, emptySet()).orEmpty()
                    val scheduled = activities.filter { activity ->
                        if (activity.id in added) return@filter false
                        val skipUntil = prefs.getString("activity_keep_future_${activity.id}", null)
                        (skipUntil == null || date.toString() > skipUntil) && activityOccursOn(activity, date)
                    }
                    if (scheduled.isEmpty()) return@forEach
                    val before = getPlansForDate(dateText)
                    val (after, ids) = addActivityLines(before, prefix, scheduled, added) { id, line ->
                        editor.putString("activity_origin_${id}_$dateText", line)
                    }
                    if (after != before) {
                        if (!date.isAfter(today)) savePlansLocked(dateText, after)
                        else {
                            editor.putString("${KEY_PLANS}_$dateText", after)
                            editor.putBoolean("${KEY_HAVE_PLANS}_$dateText", true)
                            changedPlans += dateText to after
                        }
                    }
                    editor.putStringSet(idsKey, ids)
                    if (date.isAfter(today) && after.isNotBlank() && known.add(dateText)) {
                        days.add("" to dateText)
                        changedDays = true
                    }
                }
                if (changedDays) editor.putString(KEY_DAILY_PLANS_LIST, json.encodeToString(days))
                editor.apply()
                changedPlans.forEach { (date, plans) -> sendDatedPlans(date, plans) }
            }
        }
    }

    suspend fun updateActivity(old: ActivityDefinition, updated: ActivityDefinition, updateSchedule: Boolean,
                               owner: String) = withContext(Dispatchers.IO) {
        activitiesMutex.withLock {
            synchronized(dataLock) {
                if (owner != getEmail()) return@synchronized
                val storage = activityStorage()
                val activities = storage.getActivities()
                val current = activities.firstOrNull { it.id == old.id } ?: return@synchronized
                if (current != old) return@synchronized
                val scheduleChanged = old.copy(title = updated.title) != updated
                val today = LocalDate.now()
                val prefs = sharedPreferences
                val history = readHistoryLocked()
                val prefix = "activity_origin_${old.id}_"
                val cloudHistory = mutableListOf<Pair<String, String>>()
                val cloudPlans = mutableListOf<Pair<String, String>>()
                prefs.edit {
                    storage.writeActivities(this, activities.map { if (it.id == updated.id) updated else it })
                    if (scheduleChanged) {
                        val key = "activity_keep_future_${updated.id}"
                        if (updateSchedule) remove(key) else putString(key, today.plusDays(30).toString())
                    }
                    prefs.all.forEach { (key, value) ->
                        if (!key.startsWith(prefix) || value !is String) return@forEach
                        val dateText = key.removePrefix(prefix)
                        val date = runCatching { LocalDate.parse(dateText, storageDateFormatter) }.getOrNull() ?: return@forEach
                        val renamed = if (old.title == updated.title) value else value.removeSuffix(old.title) + updated.title
                        val removeOccurrence = scheduleChanged && updateSchedule && date.isAfter(today) && !activityOccursOn(updated, date)
                        val plans = getPlansForDate(dateText)
                        val revised = changeTrackedActivityLine(plans, value, renamed, getPlansPrefix(), removeOccurrence)
                        val archived = history[dateText]
                        val revisedArchive = if (old.title != updated.title && archived != null)
                            changeTrackedActivityLine(archived, value, renamed, getPlansPrefix(), false) else null
                        if (revised != null && revised != plans) {
                            putString("${KEY_PLANS}_$dateText", revised)
                            putBoolean("${KEY_HAVE_PLANS}_$dateText", revised.isNotBlank())
                            if (!date.isBefore(today)) cloudPlans += dateText to revised
                        }
                        if (revisedArchive != null && revisedArchive != archived) {
                            putString("history_entry_$dateText", revisedArchive)
                            cloudHistory += dateText to revisedArchive
                        }
                        if (removeOccurrence && revised != null && revised != plans) {
                            remove(key)
                            val ids = "activities_added_$dateText"
                            putStringSet(ids, prefs.getStringSet(ids, emptySet()).orEmpty() - old.id)
                        } else if (revised != null || revisedArchive != null) putString(key, renamed)
                    }
                }
                queueCloudWrite("activities", updated.id, activityCloudFields(updated))
                cloudPlans.forEach { (date, plans) -> sendDatedPlans(date, plans) }
                cloudHistory.forEach { (date, plans) -> savePlansToHistoryDatabase(date, plans) }
            }
        }
    }

    suspend fun saveActivities(activities: List<ActivityDefinition>, owner: String) =
        mutateActivities(owner) { activities }

    internal suspend fun mutateActivities(
        owner: String, transform: (List<ActivityDefinition>) -> List<ActivityDefinition>
    ) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized
            val storage = activityStorage()
            val before = storage.getActivities()
            val after = transform(before)
            if (before == after) return@synchronized
            val old = before.associateBy { it.id }
            val updated = after.associateBy { it.id }
            storage.saveActivities(after)
            (old.keys + updated.keys).forEach { id ->
                if (old[id] != updated[id]) {
                    queueCloudWrite("activities", id, updated[id]?.let(::activityCloudFields))
                }
            }
        }
    }

    suspend fun addUpcomingActivities() {
        val today = LocalDate.now()
        val owner = getEmail()
        generateActivities((0L..30L).map(today::plusDays), owner)
        withContext(Dispatchers.IO) {
            synchronized(dataLock) {
                val prefs = sharedPreferences
                if (owner != getEmail()) return@synchronized
                if (prefs.getString("activity_cleanup_date", null) == today.toString()) return@synchronized
                val ids = getActivities().mapTo(mutableSetOf()) { "activity_origin_${it.id}_" }
                prefs.edit {
                    prefs.all.keys.forEach { key ->
                        if (key.startsWith("activities_added_")) {
                            val day = runCatching {
                                LocalDate.parse(key.removePrefix("activities_added_"), storageDateFormatter)
                            }.getOrNull()
                            if (day != null && day.isBefore(today.minusDays(7))) remove(key)
                        } else if (key.startsWith("activity_origin_") && ids.none(key::startsWith)) {
                            remove(key)
                        }
                    }
                    putString("activity_cleanup_date", today.toString())
                }
            }
        }
    }

    // One listener for the visible summary, independent of the number of dates on screen.
    internal fun observePlanDates(owner: String, changed: (String) -> Unit): () -> Unit {
        val prefs = sharedPreferences
        val prefix = "${KEY_PLANS}_"
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (prefs === account && owner == accountChanged.value && key?.startsWith(prefix) == true) {
                changed(key.substring(prefix.length))
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun getPlansForDate(date: String): String {
        return sharedPreferences.getString("${KEY_PLANS}_$date", "") ?: ""
    }

    fun havePlansForDate(date: String): Boolean {
        return getPlansForDate(date).isNotBlank()
    }

    suspend fun savePlansForDate(date: String, plans: String, owner: String = getEmail()) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner == getEmail()) savePlansLocked(date, plans)
        }
    }

    suspend fun mutatePlans(date: String, owner: String, draft: String? = null,
                            transform: (String) -> String): String? =
        withContext(Dispatchers.IO) {
            synchronized(dataLock) {
                if (owner != getEmail() || runCatching { LocalDate.parse(date, storageDateFormatter) }.isFailure)
                    return@synchronized null
                val previous = getPlansForDate(date)
                val updated = transform(previous)
                if (updated != previous || draft != null) savePlansLocked(date, updated, draft)
                updated
            }
        }

    private fun savePlansLocked(date: String, plans: String, draft: String? = null) {
        val formattedDate = LocalDate.parse(date, storageDateFormatter)
        val today = LocalDate.now()
        if (!formattedDate.isAfter(today)) ensureHistoryMigrated()
        // Serialize only the draft comparison and apply, never migration or cloud work.
        synchronized(draftLock) {
            sharedPreferences.edit {
                if (!formattedDate.isAfter(today)) putString("history_entry_$date", plans)
                putString("${KEY_PLANS}_$date", plans)
                putBoolean("${KEY_HAVE_PLANS}_$date", plans.isNotBlank())
                if (draft != null && getTempPlans(date) == draft) {
                    if (date == today.format(storageDateFormatter)) remove(KEY_TEMP_PLANS)
                    remove("${KEY_TEMP_PLANS}_$date")
                    remove("${KEY_TEMP_PLANS}_editing_$date")
                }
            }
        }
        if (preferences.getBoolean(KEY_IS_FIRST_LAUNCH, true)) preferences.edit { putBoolean(KEY_IS_FIRST_LAUNCH, false) }
        if (!formattedDate.isAfter(today)) savePlansToHistoryDatabase(date, plans)
        if (!formattedDate.isBefore(today)) sendDatedPlans(date, plans)
    }

    private fun sendDatedPlans(date: String, plans: String) {
        queueCloudWrite("plans", date, mapOf("plans" to plans))
    }

    private val cloudCallbacks = Dispatchers.IO.limitedParallelism(1).asExecutor()
    private val cloudWrites = mutableSetOf<String>()
    private val retryAccounts = mutableSetOf<String>()

    private fun cloudPlanDate(kind: String, id: String): LocalDate? = runCatching {
        LocalDate.parse(if (kind == "history") id.substringBefore('#') else id, storageDateFormatter)
    }.getOrNull()

    private fun cloudCollection(email: String, kind: String) =
        db.collection(email).document(kind).collection("${kind}_collection")

    @Serializable
    private data class CloudOperation(
        val fields: Map<String, String>?,
        val expected: String?,
        val id: String = java.util.UUID.randomUUID().toString()
    )

    @Serializable
    private data class CloudResult(val fingerprint: String?, val fields: Map<String, String>?)

    private val _syncConflicts = MutableStateFlow(0)
    val syncConflicts = _syncConflicts.asStateFlow()

    private fun refreshConflictCount(prefs: SharedPreferences) {
        if (prefs == sharedPreferences) _syncConflicts.value = prefs.all.keys.count { it.startsWith("sync_conflict_") }
    }

    private fun queueCloudWrite(kind: String, id: String, data: Map<String, Any>?, fallback: String? = null) {
        synchronized(dataLock) {
            if (!getIsSignedIn()) return
            val email = getEmail()
            val prefs = sharedPreferences
            val key = "sync_pending_${kind}_$id"
            val baseline = prefs.getString("sync_remote_${kind}_$id", fallback)
            val operation = json.encodeToString(CloudOperation(data?.mapValues { it.value.toString() }, baseline))
            prefs.edit { putString(key, operation) }
            sendCloudWrite(email, prefs, kind, id, key, operation)
        }
    }

    private fun sendCloudWrite(email: String, prefs: SharedPreferences, kind: String,
                               id: String, key: String, operation: String) {
        val conflictKey = "sync_conflict_${kind}_$id"
        if (prefs.contains(conflictKey)) return
        val activeKey = "$email/$key"
        if (!cloudWrites.add(activeKey)) return
        val change = json.decodeFromString<CloudOperation>(operation)
        val document = cloudCollection(email, kind).document(id)
        val targetHash = cloudFingerprint(kind, id, change.fields)
        val task = db.runTransaction { transaction ->
            val snapshot = transaction.get(document)
            val remote = readCloudFields(kind, snapshot)
            val remoteHash = cloudFingerprint(kind, id, remote)
            if (remoteHash == targetHash) return@runTransaction null
            if (remoteHash != change.expected) return@runTransaction CloudResult(remoteHash, remote)
            if (change.fields == null) transaction.delete(document)
            else transaction.set(document, change.fields.mapValues { (field, value) ->
                when (field) {
                    "timestamp" -> value.toLongOrNull() ?: 0L
                    "is_expanded" -> value.toBoolean()
                    else -> value
                }
            })
            null
        }
        task.addOnCompleteListener(cloudCallbacks) { result ->
            synchronized(dataLock) {
                cloudWrites.remove(activeKey)
                if (!result.isSuccessful) {
                    retryAccounts.add(email)
                    Log.w("Cloud Sync", "Could not write $kind", result.exception)
                    return@synchronized
                }
                val current = prefs.getString(key, null)
                if (result.result != null) {
                    prefs.edit { putString(conflictKey, json.encodeToString(result.result)) }
                    refreshConflictCount(prefs)
                    return@synchronized
                }
                val fingerprint = targetHash
                val newer = current?.takeIf { it != operation }?.let {
                    json.decodeFromString<CloudOperation>(it).copy(expected = fingerprint)
                }
                prefs.edit {
                    val baseline = "sync_remote_${kind}_$id"
                    if (fingerprint == null) remove(baseline) else putString(baseline, fingerprint)
                    if (newer == null) remove(key) else putString(key, json.encodeToString(newer))
                }
                if (newer != null) {
                    if (isCurrentAccount(email)) sendCloudWrite(email, prefs, kind, id, key, json.encodeToString(newer))
                    else retryAccounts.add(email)
                }
            }
        }
    }

    private fun cloudFingerprint(kind: String, id: String, fields: Map<String, String>?): String? {
        if (fields == null) return null
        return if (kind == "notes") noteFingerprint(Note(id, fields["title"].orEmpty(), fields["text"].orEmpty(),
            fields["is_expanded"].toBoolean(), fields["timestamp"]?.toLongOrNull() ?: 0L))
        else storageFingerprint(fields[if (kind == "activities") "activity" else "plans"].orEmpty())
    }

    private fun activityCloudFields(activity: ActivityDefinition) =
        mapOf("activity" to encodeActivity(activity).toString())

    private fun readCloudFields(kind: String, doc: DocumentSnapshot): Map<String, String>? {
        if (!doc.exists()) return null
        return when (kind) {
            "notes" -> mapOf("title" to doc.getString("title").orEmpty(),
                "text" to doc.getString("text").orEmpty(),
                "is_expanded" to (doc.getBoolean("is_expanded") ?: true).toString(),
                "timestamp" to (doc.getLong("timestamp") ?: 0L).toString())
            "activities" -> mapOf("activity" to requireNotNull(doc.getString("activity")))
            else -> mapOf("plans" to doc.getString("plans").orEmpty())
        }
    }

    suspend fun resolveCloudConflicts(useLocal: Boolean, owner: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (!isCurrentAccount(owner)) return@synchronized
            val prefs = sharedPreferences
            val snapshot = prefs.all
            cloudKinds.forEach { kind ->
                val prefix = "sync_conflict_${kind}_"
                snapshot.forEach { (key, raw) ->
                    if (!key.startsWith(prefix) || raw !is String) return@forEach
                    val id = key.removePrefix(prefix)
                    val conflict = json.decodeFromString<CloudResult>(raw)
                    val pending = "sync_pending_${kind}_$id"
                    val baseline = "sync_remote_${kind}_$id"
                    val operation = prefs.getString(pending, null)?.let { json.decodeFromString<CloudOperation>(it) }
                    if (useLocal && operation != null) {
                        val revised = json.encodeToString(operation.copy(expected = conflict.fingerprint))
                        prefs.edit {
                            remove(key)
                            putString(pending, revised)
                        }
                        sendCloudWrite(owner, prefs, kind, id, pending, revised)
                    } else prefs.edit {
                        remove(key)
                        remove(pending)
                        conflict.fingerprint?.let { putString(baseline, it) } ?: remove(baseline)
                        val value = conflict.fields
                        when (kind) {
                            "notes" -> {
                                if (value == null) remove("note_entry_$id")
                                else putString("note_entry_$id", json.encodeToString(Note(id, value["title"].orEmpty(),
                                    value["text"].orEmpty(), value["is_expanded"].toBoolean(),
                                    value["timestamp"]?.toLongOrNull() ?: 0L)))
                            }
                            "activities" -> {
                                val storage = activityStorage()
                                val activities = storage.getActivities().associateBy { it.id }.toMutableMap()
                                if (value == null) activities.remove(id)
                                else activities[id] = decodeActivity(JSONObject(value.getValue("activity"))).copy(id = id)
                                storage.writeActivities(this, activities.values.toList())
                            }
                            "history" -> {
                                if (value == null) remove("history_entry_$id")
                                else putString("history_entry_$id", value["plans"].orEmpty())
                            }
                            "plans" -> {
                                val date = LocalDate.parse(id, storageDateFormatter)
                                if (value == null) {
                                    remove("${KEY_PLANS}_$id")
                                    remove("${KEY_HAVE_PLANS}_$id")
                                } else {
                                    val plans = value["plans"].orEmpty()
                                    putString("${KEY_PLANS}_$id", plans)
                                    putBoolean("${KEY_HAVE_PLANS}_$id", plans.isNotBlank())
                                }
                                if (date.isAfter(LocalDate.now())) {
                                    val days = json.decodeFromString<List<Pair<String, String>>>(
                                        prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]").filter { it.second != id }
                                    putString(KEY_DAILY_PLANS_LIST, json.encodeToString(if (value == null) days else days + ("" to id)))
                                }
                            }
                        }
                    }
                }
            }
            refreshConflictCount(prefs)
        }
    }

    private fun cloudSnapshots(email: String, kind: String) = callbackFlow {
        val listener = cloudCollection(email, kind)
            .addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                    trySend(snapshot)
                }
            }
        awaitClose { listener.remove() }
    }.buffer(Channel.CONFLATED)

    suspend fun synchronizeAccount(email: String) = withContext(Dispatchers.IO) {
        coroutineScope {
            val kinds = cloudKinds
            synchronized(dataLock) {
                if (isCurrentAccount(email)) retryPendingCloudWrites(email)
            }
            launch {
                while (true) {
                    delay(60_000)
                    synchronized(dataLock) {
                        if (email in retryAccounts && isCurrentAccount(email)) retryPendingCloudWrites(email)
                    }
                }
            }
            kinds.forEach { kind ->
                launch {
                    fun retryWrites() = synchronized(dataLock) {
                        if (isCurrentAccount(email)) retryPendingCloudWrites(email, kind)
                    }
                    cloudSnapshots(email, kind).retryWhen { cause, attempt ->
                        Log.w("Cloud Sync", "Could not read $kind", cause)
                        delay((1L shl attempt.coerceAtMost(5).toInt()) * 1000L)
                        retryWrites()
                        isCurrentAccount(email)
                    }.collect { snapshot ->
                        // Decode independent remote snapshots before acquiring the local write lock.
                        when (kind) {
                            "notes" -> applySnapshot(email, readCloudNotes(snapshot)) { mergeCloudNotes(it) }
                            "activities" -> applySnapshot(email, readCloudActivities(snapshot)) { mergeCloudActivities(email, it) }
                            else -> applySnapshot(email, readCloudPlans(kind, snapshot)) { mergeCloudPlans(kind, it) }
                        }
                    }
                }
            }
        }
    }

    private inline fun <T> applySnapshot(email: String, records: T, apply: (T) -> Unit) {
        synchronized(dataLock) {
            if (isCurrentAccount(email)) apply(records)
        }
    }

    private fun isCurrentAccount(email: String): Boolean =
        email.isNotBlank() && getEmail() == email && getIsSignedIn()

    private fun retryPendingCloudWrites(email: String, onlyKind: String? = null) {
        val prefs = sharedPreferences
        if (onlyKind == null) retryAccounts.remove(email)
        var conflicts = 0
        for ((key, operation) in prefs.all) {
            if (key.startsWith("sync_conflict_")) conflicts++
            if (!key.startsWith("sync_pending_") || operation !is String) continue
            val path = key.removePrefix("sync_pending_")
            val kind = path.substringBefore('_')
            if (kind !in cloudKinds || (onlyKind != null && kind != onlyKind)) continue
            sendCloudWrite(email, prefs, kind, path.substringAfter('_'), key, operation)
        }
        _syncConflicts.value = conflicts
    }

    private fun <T> mergeCloud(kind: String, local: Map<String, T>, remote: Map<String, T>,
                               editor: SharedPreferences.Editor? = null,
                               all: Map<String, *> = sharedPreferences.all,
                               fingerprint: (T) -> String): Map<String, T> {
        val baselinePrefix = "sync_remote_${kind}_"
        val pendingPrefix = "sync_pending_${kind}_"
        val baseline = mutableMapOf<String, String>()
        val pending = mutableSetOf<String>()
        val deleted = mutableSetOf<String>()
        for ((key, value) in all) {
            if (key.startsWith(baselinePrefix) && value is String) {
                baseline[key.removePrefix(baselinePrefix)] = value
            } else if (key.startsWith(pendingPrefix)) {
                val id = key.removePrefix(pendingPrefix)
                pending.add(id)
                if (value is String && json.decodeFromString<CloudOperation>(value).fields == null) deleted.add(id)
            }
        }
        val merged = mergeCloudSnapshot(local, remote, baseline, deleted, fingerprint).toMutableMap()
        pending.forEach { id -> local[id]?.let { merged[id] = it } }
        if (editor != null) {
            for ((id, value) in remote) {
                if (id in pending) continue
                val hash = fingerprint(value)
                if (baseline[id] == hash) continue
                if (id in baseline || merged[id] == value || merged[id]?.let(fingerprint) == hash)
                    editor.putString(baselinePrefix + id, hash)
            }
            for (id in baseline.keys) {
                if (id !in pending && id !in remote) editor.remove(baselinePrefix + id)
            }
        }
        return merged
    }

    private fun noteFingerprint(note: Note): String = storageFingerprint(json.encodeToString(
        listOf(note.id, note.title, note.text, note.isExpanded.toString(), note.timestamp.toString())))

    private fun mergeCloudNotes(remote: Map<String, Note>) {
        ensureNotesMigrated()
        val all = sharedPreferences.all
        val local = decodeNotes(all)
        sharedPreferences.edit {
            val merged = mergeCloud("notes", local, remote, this, all, fingerprint = ::noteFingerprint)
            (local.keys + merged.keys).forEach { id ->
                val note = merged[id]
                if (note != local[id]) {
                    if (note == null) remove("note_entry_$id")
                    else putString("note_entry_$id", json.encodeToString(note))
                }
            }
        }
    }

    private fun readCloudNotes(snapshot: QuerySnapshot): Map<String, Note> =
        snapshot.associate { document ->
            document.id to Note(document.id, document.getString("title").orEmpty(), document.getString("text").orEmpty(),
                document.getBoolean("is_expanded") ?: true, document.getLong("timestamp") ?: 0L)
        }

    private fun mergeCloudActivities(email: String, remote: Map<String, ActivityDefinition>) {
        val prefs = sharedPreferences
        val storage = activityStorage()
        val local = storage.getActivities().associateBy { it.id }
        // Activities from versions that only saved locally have no remote version yet.
        val localOnly = local.filterKeys { id ->
            id !in remote && !prefs.contains("sync_remote_activities_$id") && !prefs.contains("sync_pending_activities_$id")
        }
        prefs.edit {
            val merged = mergeCloud("activities", local, remote, this, fingerprint = ::activityFingerprint)
            if (local != merged) storage.writeActivities(this, merged.values.toList())
        }
        if (isCurrentAccount(email)) localOnly.forEach { (id, activity) ->
            queueCloudWrite("activities", id, activityCloudFields(activity))
        }
    }

    private fun activityFingerprint(activity: ActivityDefinition): String =
        storageFingerprint(encodeActivity(activity).toString())

    private fun readCloudActivities(snapshot: QuerySnapshot): Map<String, ActivityDefinition> =
        snapshot.associate { doc ->
            val activity = decodeActivity(JSONObject(requireNotNull(doc.getString("activity")))).copy(id = doc.id)
            doc.id to activity
        }

    private fun readCloudPlans(kind: String, snapshot: QuerySnapshot): Map<String, String> =
        snapshot.mapNotNull { document ->
            val date = cloudPlanDate(kind, document.id) ?: return@mapNotNull null
            if (kind == "plans" && date.isBefore(LocalDate.now())) return@mapNotNull null
            document.getString("plans")?.let { document.id to it }
        }.toMap()

    private fun mergeCloudPlans(kind: String, remote: Map<String, String>) {
        val prefs = sharedPreferences
        if (kind == "history") ensureHistoryMigrated(prefs)
        val all = prefs.all
        if (kind == "history") {
            val local = decodeHistory(all)
            prefs.edit {
                val merged = mergeCloud(kind, local, remote, this, all, fingerprint = ::storageFingerprint)
                (local.keys + merged.keys).forEach { date ->
                    if (merged[date] != local[date]) {
                        val value = merged[date]
                        if (value == null) remove("history_entry_$date") else putString("history_entry_$date", value)
                    }
                }
            }
        } else {
            val today = LocalDate.now()
            val todayKey = today.format(storageDateFormatter)
            val planPrefix = "${KEY_PLANS}_"
            val local = all.mapNotNull { (key, value) ->
                if (!key.startsWith(planPrefix) || value !is String) return@mapNotNull null
                val day = key.removePrefix(planPrefix)
                val date = runCatching { LocalDate.parse(day, storageDateFormatter) }.getOrNull() ?: return@mapNotNull null
                if (date.isBefore(today)) null else day to value
            }.toMap()
            val days = json.decodeFromString<List<Pair<String, String>>>(prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            prefs.edit {
                val merged = mergeCloud(kind, local, remote, this, all, fingerprint = ::storageFingerprint)
                (local.keys + merged.keys).forEach { id ->
                    val plans = merged[id]
                    if (plans != local[id]) {
                        if (plans == null) {
                            remove(planPrefix + id)
                            remove("${KEY_HAVE_PLANS}_$id")
                        } else {
                            putString(planPrefix + id, plans)
                            putBoolean("${KEY_HAVE_PLANS}_$id", plans.isNotBlank())
                        }
                    }
                }
                val removed = local.keys - merged.keys
                val known = days.mapTo(mutableSetOf()) { it.second }
                val updated = days.filter { it.second !in removed }.map { day ->
                    if (day.second in merged) day.copy(first = "") else day
                } +
                    merged.keys.filter { it !in known && it != todayKey }.map { "" to it }
                if (updated != days) putString(KEY_DAILY_PLANS_LIST, json.encodeToString(updated))
            }
        }
    }

    fun savePlansToHistoryDatabase(date: String, plans: String) =
        queueCloudWrite("history", date, mapOf("plans" to plans))

    fun removePlansForDate(date: String) = synchronized(dataLock) {
        val original = getPlansForDate(date)
        sharedPreferences.edit {
            remove("${KEY_PLANS}_$date")
            remove("${KEY_HAVE_PLANS}_$date")
        }
        queueCloudWrite("plans", date, null, storageFingerprint(original))
    }

    suspend fun removeFromHistory(date: String, plans: String? = null, owner: String = getEmail()) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized
            val key = historyKey(date)
            ensureHistoryMigrated()
            val prefKey = "history_entry_$key"
            val current = sharedPreferences.getString(prefKey, null) ?: return@synchronized
            if (plans != null && current != plans) return@synchronized
            sharedPreferences.edit { remove(prefKey) }
            if (cloudPlanDate("history", key) != null)
                queueCloudWrite("history", key, null, storageFingerprint(current))
            // Past dated entries also back the summary. Keep today's live plan independent.
            val parsed = runCatching { LocalDate.parse(key, storageDateFormatter) }.getOrNull()
            if (parsed != null && parsed.isBefore(LocalDate.now())) sharedPreferences.edit {
                remove("${KEY_PLANS}_$key")
                remove("${KEY_HAVE_PLANS}_$key")
            }
        }
    }

    suspend fun toggleHistoryLine(date: String, index: Int, owner: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized
            val key = historyKey(date)
            ensureHistoryMigrated()
            val preference = "history_entry_$key"
            val lines = sharedPreferences.getString(preference, null)?.lines()?.toMutableList() ?: return@synchronized
            val line = lines.getOrNull(index) ?: return@synchronized
            val toggled = togglePlanLine(line, getPlansPrefix())
            if (toggled == line) return@synchronized
            lines[index] = toggled
            val plans = lines.joinToString("\n")
            sharedPreferences.edit { putString(preference, plans) }
            if (cloudPlanDate("history", key) != null) {
                if (key == LocalDate.now().format(storageDateFormatter) && havePlansForDate(key))
                    savePlansLocked(key, plans)
                else savePlansToHistoryDatabase(key, plans)
            }
        }
    }

    fun getIsFirstLaunch(): Boolean {
        return preferences.getBoolean(KEY_IS_FIRST_LAUNCH, true)
    }

    suspend fun addDateFromPicker(date: String, owner: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail() || runCatching { LocalDate.parse(date, storageDateFormatter) }.isFailure)
                return@synchronized
            val prefs = sharedPreferences
            val days = json.decodeFromString<MutableList<Pair<String, String>>>(prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            if (days.none { it.second == date }) prefs.edit {
                days.add("" to date)
                putString(KEY_DAILY_PLANS_LIST, json.encodeToString(days))
            }
        }
    }

    suspend fun removeSelectedDay(date: String, removePlans: Boolean, owner: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized null
            val prefs = sharedPreferences
            val days = json.decodeFromString<List<Pair<String, String>>>(prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            if (removePlans) removePlansForDate(date)
            val remaining = days.filterNot { it.second == date }
            prefs.edit { putString(KEY_DAILY_PLANS_LIST, json.encodeToString(remaining)) }
            remaining
        }
    }

    fun sendToast(@StringRes text: Int, length: Int) {
        Toast.makeText(
            context,
            context.getString(text),
            length
        ).show()
    }

    fun historyDateLabel(key: String): String = runCatching { reformatDate(key.substringBefore('#')) }
        .getOrDefault(key)

    @Volatile private var historyFormatter: DateTimeFormatter? = null

    fun reformatDate(date: String) : String {
        val locale = Locale.getDefault()
        val outputFormatter = historyFormatter?.takeIf { it.locale == locale } ?: run {
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMMyEEE")
            DateTimeFormatter.ofPattern(pattern, locale).also { historyFormatter = it }
        }

        val parsedDate = LocalDate.parse(date, storageDateFormatter)
        return parsedDate.formatDateLabel(outputFormatter)
    }

    fun reformatHistoryDate(date: String) : String {
        val direct = runCatching { LocalDate.parse(date, storageDateFormatter) }.getOrNull()
        if (direct != null) return direct.format(storageDateFormatter)
        val locales = listOf(Locale.getDefault(), Locale.ENGLISH, Locale.forLanguageTag("ru"))
        for (locale in locales.distinct()) {
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMMyEEE")
            val parsed = runCatching { LocalDate.parse(date, DateTimeFormatter.ofPattern(pattern, locale)) }.getOrNull()
            if (parsed != null) return parsed.format(storageDateFormatter)
        }
        throw java.time.format.DateTimeParseException("Cannot parse history date", date, 0)
    }

    private fun ensureNotesMigrated(prefs: SharedPreferences = sharedPreferences) {
        val legacy = prefs.getString(KEY_NOTES_LIST, null) ?: return
        val rows = runCatching { json.decodeFromString<List<Note>>(legacy.ifBlank { "[]" }) }.getOrNull() ?: return
        prefs.edit {
            rows.forEach { note ->
                val key = "note_entry_${note.id}"
                if (!prefs.contains(key)) putString(key, json.encodeToString(note))
            }
            remove(KEY_NOTES_LIST)
        }
    }

    private fun readNotesLocked(prefs: SharedPreferences = sharedPreferences): Map<String, Note> {
        ensureNotesMigrated(prefs)
        return decodeNotes(prefs.all)
    }

    private fun decodeNotes(all: Map<String, *>): Map<String, Note> {
        return all.mapNotNull { (key, value) ->
            if (key.startsWith("note_entry_") && value is String) {
                runCatching { json.decodeFromString<Note>(value) }.getOrNull()?.let { it.id to it }
            } else null
        }.toMap()
    }

    private fun writeNoteLocked(note: Note) {
        ensureNotesMigrated()
        sharedPreferences.edit { putString("note_entry_${note.id}", json.encodeToString(note)) }
        queueCloudWrite("notes", note.id, mapOf("title" to note.title, "text" to note.text,
            "is_expanded" to note.isExpanded, "timestamp" to note.timestamp))
    }

    suspend fun saveNote(note: Note, owner: String = getEmail()) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner == getEmail()) writeNoteLocked(note)
        }
    }

    suspend fun removeNote(note: Note, owner: String = getEmail()) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized
            ensureNotesMigrated()
            val current = sharedPreferences.getString("note_entry_${note.id}", null)
                ?.let { json.decodeFromString<Note>(it) }
            sharedPreferences.edit { remove("note_entry_${note.id}") }
            queueCloudWrite("notes", note.id, null, current?.let(::noteFingerprint))
        }
    }

    suspend fun toggleNoteLine(id: String, index: Int, owner: String) = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            if (owner != getEmail()) return@synchronized
            ensureNotesMigrated()
            val raw = sharedPreferences.getString("note_entry_$id", null) ?: return@synchronized
            val note = json.decodeFromString<Note>(raw)
            val lines = note.text.lines().toMutableList()
            val line = lines.getOrNull(index) ?: return@synchronized
            val result = togglePlanLine(line, getPlansPrefix())
            if (result == line) return@synchronized
            lines[index] = result
            writeNoteLocked(note.copy(text = lines.joinToString("\n")))
        }
    }

    // Display snapshots only. Sync and transactional reads always use authoritative preferences.
    internal suspend fun displayedNotes(): MutableList<Note> = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            val keys = changedNotes.take()
            val cache = noteCache
            if (cache == null || KEY_NOTES_LIST in keys) {
                noteCache = readNotesLocked().toMutableMap()
                noteOrder.clear()
                noteOrder.addAll(checkNotNull(noteCache).values)
            } else {
                for (key in keys) {
                    if (!key.startsWith("note_entry_")) continue
                    val id = key.removePrefix("note_entry_")
                    val note = sharedPreferences.getString(key, null)?.let {
                        runCatching { json.decodeFromString<Note>(it) }.getOrNull()
                    }
                    cache.remove(id)?.let { noteOrder.remove(it) }
                    if (note != null) {
                        cache[id] = note
                        noteOrder.add(note)
                    }
                }
            }
            noteOrder.toMutableList()
        }
    }

    suspend fun getNotesList(): MutableList<Note> = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            readNotesLocked().values.sortedWith(compareByDescending<Note> { it.timestamp }.thenByDescending { it.id }).toMutableList()
        }
    }

    private fun historyKey(date: String): String =
        runCatching { reformatHistoryDate(date) }.getOrDefault(date)

    private fun ensureHistoryMigrated(prefs: SharedPreferences = sharedPreferences) {
        val legacy = prefs.getString(KEY_DAILY_PLANS_HISTORY, null) ?: return
        val rows = runCatching { json.decodeFromString<List<Pair<String, String>>>(legacy.ifBlank { "[]" }) }.getOrNull() ?: return
        val stored = mutableMapOf<String, String>()
        rows.forEach { (plans, raw) ->
            val date = historyKey(raw)
            if (stored[date] != null && stored[date] != plans) {
                stored["$date#${storageFingerprint(plans)}"] = plans
            } else stored[date] = plans
        }
        prefs.edit {
            stored.forEach { (date, plans) ->
                val key = "history_entry_$date"
                val existing = prefs.getString(key, null)
                if (existing == null) putString(key, plans)
                else if (existing != plans) putString("history_entry_${date.substringBefore('#')}#${storageFingerprint(plans)}", plans)
            }
            remove(KEY_DAILY_PLANS_HISTORY)
        }
    }

    private fun readHistoryLocked(prefs: SharedPreferences = sharedPreferences): Map<String, String> {
        ensureHistoryMigrated(prefs)
        return decodeHistory(prefs.all)
    }

    private fun decodeHistory(all: Map<String, *>): Map<String, String> {
        return all.mapNotNull { (key, value) ->
            if (key.startsWith("history_entry_") && value is String) key.removePrefix("history_entry_") to value else null
        }.toMap()
    }

    internal suspend fun displayedHistory(): HistoryIndex = withContext(Dispatchers.Default) {
        synchronized(dataLock) {
            val keys = changedHistory.take()
            val cache = historyCache
            if (cache == null || KEY_DAILY_PLANS_HISTORY in keys) {
                historyCache = readHistoryLocked().toMutableMap()
            } else if (keys.isEmpty() && historyIndex != null) {
                return@synchronized checkNotNull(historyIndex)
            } else {
                val updated = mutableMapOf<String, String>()
                var orderChanged = false
                for (key in keys) {
                    val id = key.removePrefix("history_entry_")
                    val text = sharedPreferences.getString(key, null)
                    if (text == null) {
                        if (cache.remove(id) != null) orderChanged = true
                    } else {
                        val previous = cache.put(id, text)
                        if (previous == null) orderChanged = true
                        if (previous != text) updated[id] = text
                    }
                }
                val existing = historyIndex
                if (!orderChanged && existing != null) {
                    return@synchronized existing.withEdits(updated).also { historyIndex = it }
                }
            }
            indexHistory(checkNotNull(historyCache), storageDateFormatter).also { historyIndex = it }
        }
    }

    suspend fun getPlansList(): MutableList<Pair<String, String>> = withContext(Dispatchers.IO) {
        synchronized(dataLock) { readHistoryLocked().map { it.value to it.key }.toMutableList() }
    }

    fun getTempNoteTitle(): String = sharedPreferences.getString(KEY_TEMP_NOTE_TITLE, "") ?: ""
    fun getTempNoteText(): String = sharedPreferences.getString(KEY_TEMP_NOTE_TEXT, "") ?: ""

    fun setTempNoteTitle(title: String) {
        sharedPreferences.edit {
            putString(KEY_TEMP_NOTE_TITLE, title)
        }
    }
    fun setTempNoteText(text: String) {
        sharedPreferences.edit {
            putString(KEY_TEMP_NOTE_TEXT, text)
        }
    } /*TODO*/
    fun setTempPlans(date: String, plans: String, editing: Boolean, owner: String = getEmail()) {
        if (date.isBlank()) return
        val prefs = sharedPreferences
        synchronized(draftLock) {
            if (owner != getEmail() || prefs !== account) return
            prefs.edit {
                if (date == LocalDate.now().format(storageDateFormatter)) remove(KEY_TEMP_PLANS)
                if (plans.isEmpty()) remove("${KEY_TEMP_PLANS}_$date")
                else putString("${KEY_TEMP_PLANS}_$date", plans)
                if (editing) putBoolean("${KEY_TEMP_PLANS}_editing_$date", true)
                else remove("${KEY_TEMP_PLANS}_editing_$date")
            }
        }
    }

    fun isEditingPlans(date: String): Boolean =
        sharedPreferences.getBoolean("${KEY_TEMP_PLANS}_editing_$date", false)

    fun getTempPlans(date: String): String {
        val legacy = if (date == LocalDate.now().format(storageDateFormatter) && !havePlansForDate(date))
            sharedPreferences.getString(KEY_TEMP_PLANS, "") ?: "" else ""
        return sharedPreferences.getString("${KEY_TEMP_PLANS}_$date", legacy) ?: ""
    }

    suspend fun pruneDayList(today: LocalDate): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        synchronized(dataLock) {
            val original = json.decodeFromString<List<Pair<String, String>>>(
                sharedPreferences.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            val unreadable = mutableListOf<Pair<String, String>>()
            val future = original.mapNotNull { item ->
                val date = runCatching { LocalDate.parse(item.second, storageDateFormatter) }.getOrNull()
                if (date == null) unreadable.add(item)
                if (date != null && date.isAfter(today)) date to item else null
            }.sortedBy { it.first }.map { it.second }
            // Keep dated plans in storage, including legacy rows that have no separate dated value.
            val legacy = original.filter { it.first.isNotBlank() && !sharedPreferences.contains("${KEY_PLANS}_${it.second}") }
            val kept = future + unreadable
            if (original != kept || legacy.isNotEmpty()) sharedPreferences.edit {
                putString(KEY_DAILY_PLANS_LIST, json.encodeToString(kept))
                legacy.forEach { (plans, date) ->
                    putString("${KEY_PLANS}_$date", plans)
                    putBoolean("${KEY_HAVE_PLANS}_$date", true)
                }
            }
            future
        }
    }

    private fun changelogVersion(): String = "changelog_seen_${BuildConfig.VERSION_CODE}"

    fun setIsUpdatePopupShown(value: Boolean) {
        preferences.edit { putBoolean(changelogVersion(), value) }
    }
    fun getIsUpdatePopupShown(): Boolean {
        val legacySeen = BuildConfig.VERSION_CODE <= 3 && preferences.getBoolean(KEY_IS_UPDATE_CHANGELOG_SHOWN, false)
        return preferences.getBoolean(changelogVersion(), legacySeen)
    }

    fun plansNotificationsEnabled(value: Boolean) {
        preferences.edit {
            putBoolean(PLANS_NOTIFICATIONS_ENABLED, value)
        }
    }
    fun resetNotificationsEnabled(value: Boolean) {
        preferences.edit {
            putBoolean(RESET_NOTIFICATIONS_ENABLED, value)
        }
    }
    fun notificationsCooldown(time: Float) {
        preferences.edit {
            putFloat(PLANS_NOTIFICATIONS_COOLDOWN, time.coerceIn(1f, MAX_PLANS_NOTIFICATION_HOURS))
        }
    }
//    fun daysListPlacement(side: Int) {
//        sharedPreferences.edit {
//            putInt(DAYS_LIST_PLACEMENT, side)
//        }
//    }
    fun getPlansNotificationsEnabled() : Boolean {
        return preferences.getBoolean(PLANS_NOTIFICATIONS_ENABLED, true)
    }
    fun getResetNotificationsEnabled() : Boolean {
        return preferences.getBoolean(RESET_NOTIFICATIONS_ENABLED, true)
    }
    fun getPlansNotificationsCooldown() : Float {
        return preferences.getFloat(PLANS_NOTIFICATIONS_COOLDOWN, 2f).coerceIn(1f, MAX_PLANS_NOTIFICATION_HOURS)
    }

    fun getSeasonalEffectsEnabled(): Boolean = preferences.getBoolean("seasonal_effects_enabled", true)

    fun setSeasonalEffectsEnabled(enabled: Boolean) {
        preferences.edit { putBoolean("seasonal_effects_enabled", enabled) }
    }

    fun setIsInDarkTheme(value: Boolean) {
        preferences.edit {
            putBoolean(IS_DARK_THEME_ON, value)
        }
    }

    fun getIsInDarkTheme() : Boolean {
        if (!preferences.contains(IS_DARK_THEME_ON)) {
            val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            return uiMode == Configuration.UI_MODE_NIGHT_YES
        }
        return preferences.getBoolean(IS_DARK_THEME_ON, false)
    }

    internal fun clearGuestSession() {
        if (getEmail().isNotBlank()) return
        val app = com.google.firebase.FirebaseApp.getApps(context)
            .firstOrNull { it.name == com.google.firebase.FirebaseApp.DEFAULT_APP_NAME } ?: return
        val auth = FirebaseAuth.getInstance(app)
        if (auth.currentUser != null && getEmail().isBlank()) auth.signOut()
    }

    fun getIsSignedIn() : Boolean {
        val storedEmail = preferences.getString(USER_EMAIL, "") ?: ""
        if (storedEmail.isBlank()) return false
        val user = FirebaseAuth.getInstance().currentUser
        return user?.email.equals(storedEmail, ignoreCase = true)
    }

    fun getEmail() : String {
        return preferences.getString(USER_EMAIL, "") ?: ""
    }

    fun isOnline(): Boolean {
        val connectManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectManager.activeNetwork ?: return false
        val caps = connectManager.getNetworkCapabilities(network) ?: return false

        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun observeConnectivity(): Flow<Boolean> = callbackFlow {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: android.net.Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            }
            override fun onLost(network: android.net.Network) {
                trySend(isOnline())
            }
        }
        connectivityManager.registerDefaultNetworkCallback(callback)
        trySend(isOnline())
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

/*
    fun getTextWidgetText() : String {
        return sharedPreferences.getString(TEXT_WIDGET_TEXT, "") ?: ""
    }
    fun getTextWidgetTitle() : String {
        return sharedPreferences.getString(TEXT_WIDGET_TITLE, "") ?: ""
    }
    fun getTextWidgetData() : String {
        return sharedPreferences.getString(TEXT_WIDGET_DATA, "") ?: ""
    }
    fun setTextWidgetTitle(data: String) {
        sharedPreferences.edit {
            putString(TEXT_WIDGET_TITLE, data)
        }
    }
    fun setTextWidgetText(data: String) {
        sharedPreferences.edit {
            putString(TEXT_WIDGET_TEXT, data)
        }
    }
    fun setTextWidgetData(data: String) {
        sharedPreferences.edit {
            putString(TEXT_WIDGET_DATA, data)
        }
    }
*/

    fun setPlansPrefix(prefix: String) {
        sharedPreferences.edit {
            putString(PLANS_PREFIX, prefix)
        }
    }
    fun getPlansPrefix() : String {
        return sharedPreferences.getString(PLANS_PREFIX, "--") ?: "--"
    }

    fun setIsPrefixHintShown(value: Boolean) {
        sharedPreferences.edit {
            putBoolean(IS_PREFIX_HINT_SHOWN, value)
        }
    }
    fun getIsPrefixHintShown() : Boolean {
        return sharedPreferences.getBoolean(IS_PREFIX_HINT_SHOWN, true)
    }

    fun setNotesButtonPlacement(atEnd: Boolean) {
        preferences.edit {
            putBoolean(NOTES_BUTTON_PLACEMENT_AT_END, atEnd)
        }
    }

    fun getNotesButtonPlacement() : Boolean {
        return preferences.getBoolean(NOTES_BUTTON_PLACEMENT_AT_END, true)
    }

    suspend fun updatePrefixInAllPlans(oldPrefix: String, newPrefix: String, owner: String) = withContext(Dispatchers.IO) {
        if (oldPrefix == newPrefix || oldPrefix.isEmpty() || newPrefix.isBlank()) return@withContext
        synchronized(dataLock) {
            if (owner != getEmail() || getPlansPrefix() != oldPrefix) return@synchronized
            val prefs = sharedPreferences
            ensureHistoryMigrated()
            fun transform(value: String): String = value.lineSequence().joinToString("\n") { line ->
                val body = line.trimStart()
                if (body.startsWith(oldPrefix)) line.take(line.length - body.length) + newPrefix + body.drop(oldPrefix.length)
                else line
            }
            val notes = readNotesLocked().values.toList()
            val updatedNotes = notes.map { it.copy(text = transform(it.text)) }
            val days = json.decodeFromString<List<Pair<String, String>>>(prefs.getString(KEY_DAILY_PLANS_LIST, "[]") ?: "[]")
            val updatedDays = days.map { it.copy(first = transform(it.first)) }
            val changes = mutableListOf<Triple<String, String, String>>()
            prefs.edit {
                putString(PLANS_PREFIX, newPrefix)
                notes.zip(updatedNotes).forEach { (before, after) ->
                    if (before != after) putString("note_entry_${after.id}", json.encodeToString(after))
                }
                if (days != updatedDays) putString(KEY_DAILY_PLANS_LIST, json.encodeToString(updatedDays))
                prefs.all.forEach { (key, value) ->
                    if (value !is String) return@forEach
                    if (key.startsWith("${KEY_PLANS}_") || key.startsWith("history_entry_") ||
                        key.startsWith("activity_origin_") || key.startsWith(KEY_TEMP_PLANS) || key == KEY_TEMP_NOTE_TEXT) {
                        val revised = transform(value)
                        if (revised != value) {
                            putString(key, revised)
                            val kind = if (key.startsWith("history_entry_")) "history" else "plans"
                            val date = key.removePrefix(if (kind == "history") "history_entry_" else "${KEY_PLANS}_")
                            if (runCatching { LocalDate.parse(date, storageDateFormatter) }.isSuccess)
                                changes.add(Triple(kind, date, revised))
                        }
                    }
                }
            }
            changes.forEach { (kind, date, plans) ->
                if (kind == "history" || !LocalDate.parse(date, storageDateFormatter).isBefore(LocalDate.now()))
                    queueCloudWrite(kind, date, mapOf("plans" to plans))
            }
            notes.zip(updatedNotes).forEach { (before, note) ->
                if (before != note) queueCloudWrite("notes", note.id, mapOf("title" to note.title, "text" to note.text,
                    "is_expanded" to note.isExpanded, "timestamp" to note.timestamp))
            }
        }
    }
}
