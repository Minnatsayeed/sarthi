
package com.sarthi.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sarthi.app.ui.reminders.ReminderStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object ReminderNotificationHelper {

    const val CHANNEL_ID = "sarathi_reminders"
    const val ACTION_DONE = "com.sarthi.app.REMINDER_DONE"
    const val ACTION_SNOOZE = "com.sarthi.app.REMINDER_SNOOZE"
    const val ACTION_TRIGGER = "com.sarthi.app.REMINDER_TRIGGER"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sarathi Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for your reminders"
            }

            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun scheduleAt(
        context: Context,
        id: Int,
        title: String,
        triggerAt: Long,
        isDaily: Boolean = false,
        hour: Int = 0,
        minute: Int = 0
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TRIGGER
            putExtra("reminder_id", id)
            putExtra("reminder_title", title)
            putExtra("is_daily", isDaily)
            putExtra("daily_hour", hour)
            putExtra("daily_minute", minute)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        try {
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()
            ) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    fun scheduleAtTime(
        context: Context,
        id: Int,
        title: String,
        triggerAt: Long
    ) {
        scheduleAt(context, id, title, triggerAt)
    }

    fun scheduleDaily(
        context: Context,
        id: Int,
        title: String,
        hour: Int,
        minute: Int
    ) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)

            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        scheduleAt(
            context = context,
            id = id,
            title = title,
            triggerAt = calendar.timeInMillis,
            isDaily = true,
            hour = hour,
            minute = minute
        )
    }

    fun schedule(
        context: Context,
        id: Int,
        title: String,
        delayMillis: Long
    ) {
        scheduleAt(
            context,
            id,
            title,
            System.currentTimeMillis() + delayMillis
        )
    }

    fun cancel(context: Context, id: Int) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_TRIGGER
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()

        NotificationManagerCompat.from(context).cancel(id)
    }

    fun showNotification(
        context: Context,
        id: Int,
        title: String
    ) {
        createChannel(context)

        val doneIntent = Intent(
            context,
            ReminderActionReceiver::class.java
        ).apply {
            action = ACTION_DONE
            putExtra("reminder_id", id)
        }

        val snoozeIntent = Intent(
            context,
            ReminderActionReceiver::class.java
        ).apply {
            action = ACTION_SNOOZE
            putExtra("reminder_id", id)
            putExtra("reminder_title", title)
        }

        val donePendingIntent = PendingIntent.getBroadcast(
            context,
            id * 10 + 1,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            id * 10 + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Sarathi Reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addAction(0, "Done", donePendingIntent)
            .addAction(0, "Snooze 10 min", snoozePendingIntent)
            .build()

        try {
            if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                NotificationManagerCompat.from(context).notify(id, notification)
            }
        } catch (e: SecurityException) {
            android.util.Log.e(
                "SarathiReminder",
                "Notification permission is unavailable",
                e
            )
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderNotificationHelper.ACTION_TRIGGER) return

        val id = intent.getIntExtra("reminder_id", 0)
        val title = intent.getStringExtra("reminder_title") ?: "Your reminder"
        val isDaily = intent.getBooleanExtra("is_daily", false)
        val hour = intent.getIntExtra("daily_hour", 0)
        val minute = intent.getIntExtra("daily_minute", 0)

        ReminderNotificationHelper.showNotification(context, id, title)

        if (isDaily) {
            ReminderNotificationHelper.scheduleDaily(
                context,
                id,
                title,
                hour,
                minute
            )
        }
    }
}

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra("reminder_id", 0)

        when (intent.action) {

            ReminderNotificationHelper.ACTION_DONE -> {

                ReminderNotificationHelper.cancel(context, id)

                val pendingResult = goAsync()

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val savedData = ReminderStorage.load(context)

                        val reminder = savedData.reminders.find {
                            it.id == id && it.group != "EVERYDAY"
                        }

                        if (reminder != null) {

                            // Remove the local reminder immediately.
                            ReminderStorage.removeReminder(context, id)

                            val backendId = reminder.backendReminderId

                            if (backendId != null) {

                                // Remember the backend ID so a stale backend
                                // response cannot recreate this reminder.
                                ReminderStorage.markBackendReminderRemoved(
                                    context,
                                    backendId
                                )

                                val userId = getOrCreateUserId(context)

                                val result =
                                    ReminderRepository.completeReminder(
                                        userId,
                                        backendId
                                    )

                                result.onSuccess {
                                    android.util.Log.d(
                                        "SarathiReminder",
                                        "Reminder marked completed in backend"
                                    )
                                }.onFailure { error ->
                                    android.util.Log.e(
                                        "SarathiReminder",
                                        "Backend completion failed",
                                        error
                                    )
                                }
                            }

                            android.util.Log.d(
                                "SarathiReminder",
                                "One-time reminder removed locally"
                            )
                        } else {
                            android.util.Log.d(
                                "SarathiReminder",
                                "Reminder not found or is a daily reminder"
                            )
                        }

                    } catch (e: Exception) {
                        android.util.Log.e(
                            "SarathiReminder",
                            "Error processing Done action",
                            e
                        )
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ReminderNotificationHelper.ACTION_SNOOZE -> {
                val title = intent.getStringExtra("reminder_title")
                    ?: "Your reminder"

                ReminderNotificationHelper.schedule(
                    context,
                    id + 100000,
                    title,
                    10 * 60 * 1000L
                )
            }
        }
    }
}
