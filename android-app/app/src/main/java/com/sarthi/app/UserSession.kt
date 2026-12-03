package com.sarthi.app


import android.content.Context
import java.util.UUID

fun getOrCreateUserId(context: Context): String {
    val prefs = context.getSharedPreferences(
        "sarthi_prefs",
        Context.MODE_PRIVATE
    )

    val existingId = prefs.getString("user_id", null)

    if (existingId != null) {
        return existingId
    }

    val newId = "user_${UUID.randomUUID()}"

    prefs.edit()
        .putString("user_id", newId)
        .apply()

    return newId
}