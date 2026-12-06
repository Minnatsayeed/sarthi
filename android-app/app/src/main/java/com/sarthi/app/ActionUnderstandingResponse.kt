package com.sarthi.app

data class ActionUnderstandResponse(
    val action_id: String?,
    val intent: String,
    val recipient: String?,
    val message_content: String?,
    val status: String,
    val needs_clarification: Boolean,
    val clarification_question: String?,
    val confirmation_message: String?,
    val requires_confirmation: Boolean
)