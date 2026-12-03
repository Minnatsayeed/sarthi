
package com.sarthi.app

data class ChatRequest(
    val user_id: String,
    val message: String,
    val conversation_id: String? = null
)
