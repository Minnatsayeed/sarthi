package com.sarthi.app


import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
interface ChatApi {

    @POST("chat")
    suspend fun sendMessage(
        @Body request: ChatRequest
    ): Response<ChatResponse>
    @GET("users/{user_id}/preferences")
    suspend fun getUserPreferences(
        @Path("user_id") userId: String
    ): Response<UserPreferencesResponse>

    @PUT("users/{user_id}/preferences")
    suspend fun updateUserPreferences(
        @Path("user_id") userId: String,
        @Body preferences: UserPreferences
    ): Response<UpdatePreferencesResponse>
}
