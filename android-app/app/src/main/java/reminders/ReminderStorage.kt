
package com.sarthi.app.ui.reminders

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

internal data class StoredReminder(
    val title: String,
    val date: String,
    val time: String,
    val id: Int,
    val group: String,
    val triggerAtMillis: Long?,
    val hour: Int,
    val minute: Int,
    val backendReminderId: String? = null
)

internal data class SavedReminderData(
    val reminders: List<StoredReminder>,
    val nextReminderId: Int
)

internal object ReminderStorage {
    private const val PREFS_NAME = "sarathi_reminders"
    private const val KEY_REMINDERS = "reminders"
    private const val KEY_NEXT_ID = "next_reminder_id"
    private const val KEY_REMOVED_IDS = "removed_reminder_ids"
    private const val KEY_REMOVED_BACKEND_IDS = "removed_backend_reminder_ids"

    private const val TAG = "SarathiReminder"

    private fun getPreferences(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasSavedData(context: Context): Boolean =
        getPreferences(context).contains(KEY_REMINDERS)

    private fun getRemovedIds(context: Context): Set<Int> {
        val value = getPreferences(context).getString(KEY_REMOVED_IDS, null)
            ?: return emptySet()

        return try {
            val array = JSONArray(value)
            buildSet {
                for (i in 0 until array.length()) {
                    add(array.getInt(i))
                }
            }
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun getRemovedBackendIds(context: Context): Set<String> {
        val value = getPreferences(context)
            .getString(KEY_REMOVED_BACKEND_IDS, null)
            ?: return emptySet()

        return try {
            val array = JSONArray(value)
            buildSet {
                for (i in 0 until array.length()) {
                    val id = array.optString(i).trim()
                    if (id.isNotBlank()) add(id)
                }
            }
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun isBackendReminderRemoved(
        context: Context,
        backendReminderId: String
    ): Boolean {
        return backendReminderId.trim() in getRemovedBackendIds(context)
    }

    fun markBackendReminderRemoved(
        context: Context,
        backendReminderId: String
    ) {
        val cleanId = backendReminderId.trim()
        if (cleanId.isBlank()) return

        val preferences = getPreferences(context)
        val removedIds = getRemovedBackendIds(context).toMutableSet()
        removedIds.add(cleanId)

        val array = JSONArray()
        removedIds.forEach { array.put(it) }

        preferences.edit()
            .putString(KEY_REMOVED_BACKEND_IDS, array.toString())
            .apply()

        Log.d(TAG, "Backend reminder $cleanId recorded as completed locally")
        Log.d(TAG, "Removed backend IDs are now: $removedIds")
    }

    private fun reminderToJson(reminder: StoredReminder): JSONObject =
        JSONObject().apply {
            put("title", reminder.title)
            put("date", reminder.date)
            put("time", reminder.time)
            put("id", reminder.id)
            put("group", reminder.group)
            put("triggerAtMillis", reminder.triggerAtMillis ?: JSONObject.NULL)
            put("hour", reminder.hour)
            put("minute", reminder.minute)
            put("backendReminderId", reminder.backendReminderId ?: JSONObject.NULL)
        }

    private fun jsonToReminder(json: JSONObject): StoredReminder {
        val triggerAt = if (json.isNull("triggerAtMillis")) {
            null
        } else {
            json.getLong("triggerAtMillis")
        }

        val backendId = if (json.isNull("backendReminderId")) {
            null
        } else {
            json.optString("backendReminderId").trim()
                .takeIf { it.isNotBlank() }
        }

        return StoredReminder(
            title = json.getString("title"),
            date = json.getString("date"),
            time = json.getString("time"),
            id = json.getInt("id"),
            group = json.getString("group"),
            triggerAtMillis = triggerAt,
            hour = json.optInt("hour", 0),
            minute = json.optInt("minute", 0),
            backendReminderId = backendId
        )
    }

    @Synchronized
    fun save(
        context: Context,
        reminders: List<StoredReminder>,
        nextReminderId: Int
    ) {
        val preferences = getPreferences(context)
        val removedIds = getRemovedIds(context)
        val removedBackendIds = getRemovedBackendIds(context)

        val safeReminders = reminders.filterNot { reminder ->
            reminder.id in removedIds ||
                    (reminder.backendReminderId?.trim() in removedBackendIds)
        }

        Log.d(
            TAG,
            "SAVE requested=${reminders.size}, saved=${safeReminders.size}, " +
                    "removedLocalIds=$removedIds, removedBackendIds=$removedBackendIds"
        )

        safeReminders.forEach {
            Log.d(
                TAG,
                "SAVE item: localId=${it.id}, title=${it.title}, " +
                        "backendId=${it.backendReminderId}, group=${it.group}"
            )
        }

        val array = JSONArray()
        safeReminders.forEach {
            array.put(reminderToJson(it))
        }

        preferences.edit()
            .putString(KEY_REMINDERS, array.toString())
            .putInt(KEY_NEXT_ID, nextReminderId)
            .apply()
    }

    @Synchronized
    fun load(context: Context): SavedReminderData {
        val preferences = getPreferences(context)

        val jsonString = preferences.getString(KEY_REMINDERS, null)
            ?: return SavedReminderData(
                emptyList(),
                preferences.getInt(KEY_NEXT_ID, 1)
            )

        return try {
            val removedIds = getRemovedIds(context)
            val removedBackendIds = getRemovedBackendIds(context)

            Log.d(TAG, "LOAD removedLocalIds=$removedIds")
            Log.d(TAG, "LOAD removedBackendIds=$removedBackendIds")

            val array = JSONArray(jsonString)
            val reminders = mutableListOf<StoredReminder>()

            for (i in 0 until array.length()) {
                val reminder = jsonToReminder(array.getJSONObject(i))

                val locallyRemoved = reminder.id in removedIds
                val backendRemoved =
                    reminder.backendReminderId?.trim() in removedBackendIds

                Log.d(
                    TAG,
                    "LOAD item: localId=${reminder.id}, title=${reminder.title}, " +
                            "backendId=${reminder.backendReminderId}, group=${reminder.group}, " +
                            "locallyRemoved=$locallyRemoved, backendRemoved=$backendRemoved"
                )

                if (!locallyRemoved && !backendRemoved) {
                    reminders.add(reminder)
                } else {
                    Log.d(TAG, "LOAD skipped completed reminder: ${reminder.title}")
                }
            }

            Log.d(TAG, "LOAD final reminder count=${reminders.size}")

            SavedReminderData(
                reminders,
                preferences.getInt(KEY_NEXT_ID, 1)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load reminders", e)
            SavedReminderData(
                emptyList(),
                preferences.getInt(KEY_NEXT_ID, 1)
            )
        }
    }

    @Synchronized
    fun removeReminder(context: Context, reminderId: Int) {
        val preferences = getPreferences(context)

        val removedIds = getRemovedIds(context).toMutableSet()
        removedIds.add(reminderId)

        val removedArray = JSONArray()
        removedIds.forEach { removedArray.put(it) }

        val currentJson = preferences.getString(KEY_REMINDERS, null)
        val updatedArray = JSONArray()

        if (currentJson != null) {
            try {
                val currentArray = JSONArray(currentJson)

                for (i in 0 until currentArray.length()) {
                    val reminder = currentArray.getJSONObject(i)

                    if (reminder.optInt("id") != reminderId) {
                        updatedArray.put(reminder)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update local reminder list", e)
            }
        }

        preferences.edit()
            .putString(KEY_REMOVED_IDS, removedArray.toString())
            .putString(KEY_REMINDERS, updatedArray.toString())
            .apply()

        Log.d(TAG, "Local reminder $reminderId removed")
        Log.d(TAG, "Removed local IDs are now: $removedIds")
    }
}
