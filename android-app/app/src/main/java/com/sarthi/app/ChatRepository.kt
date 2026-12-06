
package com.sarthi.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

class ChatRepository {

    // Send normal chat message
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

    // Analyze and upload a screen screenshot
    suspend fun analyzeScreen(
        userId: String,
        conversationId: String,
        imageBytes: ByteArray,
        message: String? = null
    ): ScreenShareResponse {

        val textMediaType = "text/plain".toMediaType()
        val imageMediaType = "image/jpeg".toMediaType()

        val userIdBody = userId.toRequestBody(textMediaType)
        val conversationIdBody =
            conversationId.toRequestBody(textMediaType)
        val messageBody = message?.toRequestBody(textMediaType)
        val imageRequestBody =
            imageBytes.toRequestBody(imageMediaType)

        val imagePart = MultipartBody.Part.createFormData(
            "image",
            "screen.jpg",
            imageRequestBody
        )

        val response = RetrofitClient.api.analyzeScreen(
            userId = userIdBody,
            conversationId = conversationIdBody,
            message = messageBody,
            image = imagePart
        )

        if (response.isSuccessful) {
            return response.body()
                ?: throw Exception("Empty screen analysis response")
        } else {
            throw HttpException(response)
        }
    }

    // Get user preferences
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

    // Update user preferences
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

    // Phase 6: Understand call and SMS actions
    suspend fun understandAction(
        userId: String,
        conversationId: String?,
        message: String,
        preferredLanguage: String = "English"
    ): ActionUnderstandResponse {

        val request = ActionUnderstandRequest(
            user_id = userId,
            conversation_id = conversationId,
            message = message,
            preferred_language = preferredLanguage
        )

        val response = RetrofitClient.api.understandAction(request)

        if (response.isSuccessful) {
            return response.body()
                ?: throw Exception("Empty action understanding response")
        } else {
            throw HttpException(response)
        }
    }
}
