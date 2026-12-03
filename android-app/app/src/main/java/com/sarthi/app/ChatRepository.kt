
package com.sarthi.app

import retrofit2.HttpException

class ChatRepository {

    suspend fun sendMessage(
        userId: String,
        message: String,
        conversationId: String?
    ): ChatResponse {

        val request = ChatRequest(
            user_id = userId,
            message = message,
            conversation_id = conversationId
        )

        val response = RetrofitClient.api.sendMessage(request)

        if (response.isSuccessful) {
            return response.body()
                ?: throw Exception("Empty response from server")
        } else {
            throw HttpException(response)
        }
    }
    suspend fun getUserPreferences(
        userId: String
    ): UserPreferencesResponse {

        val response = RetrofitClient.api.getUserPreferences(userId)

        if (response.isSuccessful) {
            return response.body()
                ?: throw Exception("Empty preferences response")
        } else {
            throw HttpException(response)
        }
    }
    suspend fun updateUserPreferences(
        userId: String,
        preferences: UserPreferences
    ): UpdatePreferencesResponse {

        val response = RetrofitClient.api.updateUserPreferences(
            userId,
            preferences
        )

        if (response.isSuccessful) {
            return response.body()
                ?: throw Exception("Empty update preferences response")
        } else {
            throw HttpException(response)
        }
    }
}
