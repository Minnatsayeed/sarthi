
package com.sarthi.app

object ReminderRepository {

    suspend fun getReminders(
        userId: String
    ): Result<List<ReminderApiItem>> {
        return try {
            val response = RetrofitClient.api.getReminders(userId)

            if (response.isSuccessful) {
                val reminders = response.body()?.reminders
                    ?: emptyList()
                Result.success(reminders)
            } else {
                Result.failure(
                    Exception("Failed to load reminders: HTTP ${response.code()}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createReminder(
        userId: String,
        request: CreateReminderRequest
    ): Result<ReminderApiItem> {
        return try {
            val response = RetrofitClient.api.createReminder(userId, request)

            if (response.isSuccessful) {
                val reminder = response.body()?.reminder
                    ?: throw Exception("Empty reminder response")
                Result.success(reminder)
            } else {
                Result.failure(
                    Exception("Failed to create reminder: HTTP ${response.code()}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateReminder(
        userId: String,
        reminderId: String,
        request: UpdateReminderRequest
    ): Result<ReminderApiItem> {
        return try {
            val response = RetrofitClient.api.updateReminder(
                userId,
                reminderId,
                request
            )

            if (response.isSuccessful) {
                val reminder = response.body()?.reminder
                    ?: throw Exception("Empty reminder response")
                Result.success(reminder)
            } else {
                Result.failure(
                    Exception("Failed to update reminder: HTTP ${response.code()}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(
        userId: String,
        reminderId: String
    ): Result<String> {
        return try {
            val response = RetrofitClient.api.deleteReminder(
                userId,
                reminderId,
                ReminderConfirmationRequest(confirmed = true)
            )

            if (response.isSuccessful) {
                val deletedId = response.body()?.reminderId
                    ?: throw Exception("Empty delete response")
                Result.success(deletedId)
            } else {
                Result.failure(
                    Exception("Failed to delete reminder: HTTP ${response.code()}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun completeReminder(
        userId: String,
        reminderId: String
    ): Result<ReminderApiItem> {
        return try {
            val response = RetrofitClient.api.completeReminder(
                userId,
                reminderId,
                ReminderConfirmationRequest(confirmed = true)
            )

            if (response.isSuccessful) {
                val reminder = response.body()?.reminder
                    ?: throw Exception("Empty completion response")
                Result.success(reminder)
            } else {
                Result.failure(
                    Exception("Failed to complete reminder: HTTP ${response.code()}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
