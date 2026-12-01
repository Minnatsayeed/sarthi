package com.sarthi.app

import retrofit2.HttpException

class ChatRepository {

    suspend fun sendMessage(
        message: String,
        conversationId: String?
    ): ChatResponse {

        val request = ChatRequest(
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
}