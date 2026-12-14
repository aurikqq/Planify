package com.aurikqq.planify

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

const val CHANNEL_ID = "planify_channel_id"

private const val GENERATE_ACTIVITIES = "com.aurikqq.planify.GENERATE_ACTIVITIES"

class TimeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlanifyApp
                val repo = app.repository
                if (intent?.action == GENERATE_ACTIVITIES) {
                    if (repo.getActivities().any { it.hasSchedule }) {
                        try { repo.addUpcomingActivities() }
                        finally { AlarmScheduler.scheduleAlarm(context) }
                    }
                    return@launch
                }
                val currentDate = LocalDate.now().format(
                    DateTimeFormatter.ofPattern(
                        "dd_MM_yyyy", Locale.getDefault()
                    )
                )

                createNotificationChannel(context)
                val todayPlans = repo.getPlansForDate(currentDate)
                val prefix = repo.getPlansPrefix()
                val hasUnfinished = todayPlans.lines().any { line ->
                    val text = line.trim()
                    text.isNotEmpty() && (prefix.isEmpty() || !text.startsWith("$prefix*"))
                }
                if (repo.getPlansNotificationsEnabled() && repo.havePlansForDate(currentDate) && hasUnfinished) {
                    val plans = context.getString(R.string.notification_text) + "\n" + todayPlans

                    val notificationTitles = listOf(
                        context.getString(R.string.notification_title_01),
                        context.getString(R.string.notification_title_02),
                        context.getString(R.string.notification_title_03)
                    )

                    showPlansNotification(context, notificationTitles.random(), plans)
                }
                if (repo.getPlansNotificationsEnabled()) AlarmScheduler.scheduleRepeatingAlarm(context)
            } catch (e: Exception) {
                Log.w("PlanifyAlarms", "Could not process alarm", e)
                if (intent?.action != GENERATE_ACTIVITIES &&
                    (context.applicationContext as PlanifyApp).repository.getPlansNotificationsEnabled()) {
                    AlarmScheduler.scheduleRepeatingAlarm(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED && context != null) {
            val app = context.applicationContext as PlanifyApp
            val repo = app.repository

            if (repo.getActivities().any { it.hasSchedule }) {
                AlarmScheduler.scheduleAlarm(context)
            }
            if (repo.getPlansNotificationsEnabled()) {
                AlarmScheduler.scheduleRepeatingAlarm(context)
            }

            if (repo.getResetNotificationsEnabled()) {
                AlarmScheduler.schedulePlansReset(context)
            }
        }
    }
}

class ResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PlanifyApp
                val repo = app.repository
                val yesterday = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("dd_MM_yyyy", Locale.getDefault()))
                if (repo.getResetNotificationsEnabled()) {
                    createNotificationChannel(context)
                    if (repo.havePlansForDate(yesterday)) showPlansResetNotification(context)
                    AlarmScheduler.schedulePlansReset(context)
                }
            }
            catch (e: Exception) {
                Log.d("PlansReset", "Error: $e")
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object AlarmScheduler {
    @SuppressLint("ScheduleExactAlarm")
    private fun scheduleSafely(manager: AlarmManager, time: Long, operation: PendingIntent) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
                return
            }
        } catch (_: SecurityException) {
            // Permission might change between the check and scheduling.
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, operation)
    }

    @SuppressLint("ScheduleExactAlarm")
    fun scheduleAlarm(context: Context) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        cancelActivityAlarm(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, TimeReceiver::class.java).setAction(GENERATE_ACTIVITIES)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        scheduleSafely(alarmManager, calendar.timeInMillis, pendingIntent)
    }

    fun cancelActivityAlarm(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val legacy = Intent(context, TimeReceiver::class.java)
        listOf(legacy, Intent(legacy).setAction(GENERATE_ACTIVITIES)).forEach { intent ->
            PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { manager.cancel(it) }
        }
    }

    @SuppressLint("ShortAlarm", "ScheduleExactAlarm")
    fun scheduleRepeatingAlarm(context: Context) {
        val sharedPreferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val cooldown = sharedPreferences.getFloat(PLANS_NOTIFICATIONS_COOLDOWN, 2f)
            .coerceIn(1f, MAX_PLANS_NOTIFICATION_HOURS)

        val interval = (cooldown * 60 * 60 * 1000L).toLong()
        val intent = Intent(context, TimeReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduleSafely(alarmManager, System.currentTimeMillis() + interval, pendingIntent)
    }

    fun restoreMissingReminders(context: Context, repo: Repository) {
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val reminders = PendingIntent.getBroadcast(context, 1, Intent(context, TimeReceiver::class.java), flags)
        if (repo.getPlansNotificationsEnabled() && reminders == null) scheduleRepeatingAlarm(context)
        val reset = PendingIntent.getBroadcast(context, 2, Intent(context, ResetReceiver::class.java), flags)
        if (repo.getResetNotificationsEnabled() && reset == null) schedulePlansReset(context)
    }

    fun cancelNotifications(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, TimeReceiver::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun cancelResetNotifications(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ResetReceiver::class.java)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    @SuppressLint("ScheduleExactAlarm")
    fun schedulePlansReset(context: Context) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = System.currentTimeMillis()
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val intent = Intent(context, ResetReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        scheduleSafely(alarmManager, calendar.timeInMillis, pendingIntent)
    }
}

fun createNotificationChannel(context: Context) {
    val channelName = context.getString(R.string.notifications_channel_name)
    val channelDescription = context.getString(R.string.notifications_channel_description)

    val importance = NotificationManager.IMPORTANCE_DEFAULT
    val channel = NotificationChannel(CHANNEL_ID, channelName, importance).apply {
        description = channelDescription
    }
    val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.createNotificationChannel(channel)
}

@SuppressLint("MissingPermission")
fun showPlansNotification(
    context: Context,
    title: String?,
    text: String?,
) {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    val pendingIntent = PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_monochrome)
        .setContentTitle(title)
        .setContentText(text)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        //.setStyle(NotificationCompat.BigTextStyle().bigText(""))

    with(NotificationManagerCompat.from(context)) {
        if (!areNotificationsEnabled()) return
        notify(1, builder.build())
    }
}

@SuppressLint("MissingPermission")
fun showPlansResetNotification(context: Context) {
    val app = context.applicationContext as PlanifyApp
    val repo = app.repository
    val currentDate = LocalDate.now().format(
        DateTimeFormatter.ofPattern(
            "dd_MM_yyyy", Locale.getDefault()
        )
    )
    val plans = repo.getPlansForDate(currentDate)

    val resetNotificationTexts =
        if (plans.isBlank())
            listOf(
                context.getString(R.string.reset_notification_text_01),
                context.getString(R.string.reset_notification_text_02),
                context.getString(R.string.reset_notification_text_03)
            )
        else
            listOf(
                context.getString(R.string.reset_notification_text_plans_01, plans),
                context.getString(R.string.reset_notification_text_plans_02, plans),
                context.getString(R.string.reset_notification_text_plans_03, plans)
            )


    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    val pendingIntent = PendingIntent.getActivity(
        context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

    val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_monochrome)
        .setContentTitle(context.getString(R.string.reset_notification_title))
        .setContentText(resetNotificationTexts.random())
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        //.setStyle(NotificationCompat.BigTextStyle().bigText(""))

    with(NotificationManagerCompat.from(context)) {
        if (!areNotificationsEnabled()) return
        notify(2, builder.build())
    }
}

@Composable
fun RequestNotificationsPermission() {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    SideEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

//fun schedulePlanReminders(context: Context) {
//    val planReminderRequest =
//        PeriodicWorkRequestBuilder<NotificationsWorker>(2, TimeUnit.HOURS)
//            .build()
//
//    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
//        "planReminderWork",
//        ExistingPeriodicWorkPolicy.KEEP,
//        planReminderRequest
//    )
//}
//
//fun cancelPlanReminders(context: Context) {
//    WorkManager.getInstance(context).cancelUniqueWork("planReminderWork")
//}
//
//class NotificationsWorker(val context: Context, workerParams: WorkerParameters) :
//    CoroutineWorker(context, workerParams) {
//    val notificationTitles = listOf(
//        context.getString(R.string.notification_title_01),
//        context.getString(R.string.notification_title_02),
//        context.getString(R.string.notification_title_03))
//    override suspend fun doWork(): Result {
//        val sharedPreferences = applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
//        val plans = sharedPreferences.getString(KEY_PLANS, null)
//        if (!plans.isNullOrEmpty()) {
//            showPlansNotification(applicationContext, notificationTitles.random(),
//                context.getString(R.string.notification_text) + "\n" + plans)
//        }
//        return Result.success()
//    }
//}
//
//class PlansReset(context: Context, parameters: WorkerParameters) :
//    CoroutineWorker(context, parameters) {
//    override suspend fun doWork(): Result {
//        return try {
//            cancelPlanReminders(context = applicationContext)
//            val sharedPreferences = applicationContext.getSharedPreferences(
//                PREFERENCES_NAME,
//                Context.MODE_PRIVATE
//            )
//            sharedPreferences.edit {
//                remove(KEY_PLANS)
//                putBoolean(KEY_HAVE_PLANS, false)
//            }
//            Result.success()
//        }
//        catch (e: Exception) {
//            Log.d("PlansReset", "Error: $e")
//            Result.failure()
//        }
//    }
//}
//
//fun scheduleReset(context: Context) {
//    val workManager = WorkManager.getInstance(context)
//    val calendar = Calendar.getInstance().apply {
//        set(Calendar.HOUR_OF_DAY, 0)
//        set(Calendar.MINUTE, 0)
//        set(Calendar.SECOND, 0)
//        if (before(Calendar.getInstance())) {
//            add(Calendar.DAY_OF_MONTH, 1)
//        }
//    }
//    val initialDelay = calendar.timeInMillis - System.currentTimeMillis()
//    val resetRequest = PeriodicWorkRequestBuilder<PlansReset>(
//        1,
//        TimeUnit.DAYS
//    )
//        .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
//        .build()
//
//    workManager.enqueueUniquePeriodicWork(
//        "daily_plan_reset",
//        ExistingPeriodicWorkPolicy.KEEP,
//        resetRequest
//    )
//}