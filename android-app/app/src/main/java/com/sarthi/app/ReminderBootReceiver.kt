
package com.sarthi.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sarthi.app.ui.reminders.ReminderStorage

class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }

        val savedData = ReminderStorage.load(context)

        savedData.reminders.forEach { reminder ->

            when (reminder.group) {

                "UPCOMING" -> {
                    val triggerTime = reminder.triggerAtMillis

                    if (
                        triggerTime != null &&
                        triggerTime > System.currentTimeMillis()
                    ) {
                        ReminderNotificationHelper.scheduleAtTime(
                            context,
                            reminder.id,
                            reminder.title,
                            triggerTime
                        )
                    }
                }

                "EVERYDAY" -> {
                    ReminderNotificationHelper.scheduleDaily(
                        context,
                        reminder.id,
                        reminder.title,
                        reminder.hour,
                        reminder.minute
                    )
                }
            }
        }

        android.util.Log.d(
            "SarathiReminder",
            "Reminder alarms restored after restart"
        )
    }
}


