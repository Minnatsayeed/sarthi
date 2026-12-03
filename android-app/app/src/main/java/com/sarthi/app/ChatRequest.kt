package com.sarthi.app



data class ChatRequest(
    val message: String,
    val conversation_id: String? = null
)
