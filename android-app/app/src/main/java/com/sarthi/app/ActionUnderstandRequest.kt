package com.sarthi.app

data class ActionUnderstandRequest(
    val user_id: String,
    val conversation_id: String? = null,
    val message: String,
    val preferred_language: String = "English"
)