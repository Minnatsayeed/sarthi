
package com.sarthi.app

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface ChatApi {
    // Phase 6: Understand call and SMS actions
    @POST("actions/understand")
    suspend fun understandAction(
        @Body request: ActionUnderstandRequest
    ): Response<ActionUnderstandResponse>

    // Chat API
    @POST("chat")
    suspend fun sendMessage(
        @Body request: ChatRequest
    ): Response<ChatResponse>

    // Screen-sharing analysis API
    @Multipart
    @POST("screen-share/analyze")
    suspend fun analyzeScreen(
        @Part("user_id") userId: RequestBody,
        @Part("conversation_id") conversationId: RequestBody,
        @Part("message") message: RequestBody?,
        @Part image: MultipartBody.Part
    ): Response<ScreenShareResponse>

    // User preferences APIs
    @GET("users/{user_id}/preferences")
    suspend fun getUserPreferences(
        @Path("user_id") userId: String
    ): Response<UserPreferencesResponse>

    @PUT("users/{user_id}/preferences")
    suspend fun updateUserPreferences(
        @Path("user_id") userId: String,
        @Body preferences: UserPreferences
    ): Response<UpdatePreferencesResponse>

    // Create reminder
    @POST("users/{user_id}/reminders")
    suspend fun createReminder(
        @Path("user_id") userId: String,
        @Body request: CreateReminderRequest
    ): Response<ReminderMutationResponse>

    // Get reminders
    @GET("users/{user_id}/reminders")
    suspend fun getReminders(
        @Path("user_id") userId: String,
        @Query("date") date: String? = null
    ): Response<ReminderListResponse>

    // Update reminder
    @PUT("users/{user_id}/reminders/{reminder_id}")
    suspend fun updateReminder(
        @Path("user_id") userId: String,
        @Path("reminder_id") reminderId: String,
        @Body request: UpdateReminderRequest
    ): Response<ReminderMutationResponse>

    // Delete reminder
    @DELETE("users/{user_id}/reminders/{reminder_id}")
    suspend fun deleteReminder(
        @Path("user_id") userId: String,
        @Path("reminder_id") reminderId: String,
        @Body request: ReminderConfirmationRequest
    ): Response<ReminderDeleteResponse>

    // Complete reminder
    @PATCH("users/{user_id}/reminders/{reminder_id}/complete")
    suspend fun completeReminder(
        @Path("user_id") userId: String,
        @Path("reminder_id") reminderId: String,
        @Body request: ReminderConfirmationRequest
    ): Response<ReminderMutationResponse>
}
