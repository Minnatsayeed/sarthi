
package com.sarthi.app

import com.google.gson.annotations.SerializedName

data class CreateReminderRequest(
    val title: String,
    val date: String,
    val time: String,
    val timezone: String = "Asia/Kolkata",
    val confirmed: Boolean
)

data class UpdateReminderRequest(
    val title: String? = null,
    val date: String? = null,
    val time: String? = null,
    val timezone: String? = null,
    val confirmed: Boolean
)

data class ReminderConfirmationRequest(
    val confirmed: Boolean
)

data class ReminderApiItem(
    @SerializedName("reminder_id")
    val reminderId: String,
    @SerializedName("user_id")
    val userId: String,
    val title: String,
    val date: String,
    val time: String,
    val timezone: String,
    val status: String,
    @SerializedName("created_at")
    val createdAt: String? = null,
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

data class ReminderMutationResponse(
    val success: Boolean,
    val message: String,
    val reminder: ReminderApiItem
)

data class ReminderListResponse(
    val success: Boolean,
    val count: Int,
    val reminders: List<ReminderApiItem>
)

data class ReminderDeleteResponse(
    val success: Boolean,
    val message: String,
    @SerializedName("reminder_id")
    val reminderId: String
)
