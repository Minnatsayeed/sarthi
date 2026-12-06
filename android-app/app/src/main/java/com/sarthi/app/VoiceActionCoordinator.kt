
package com.sarthi.app

import android.content.Context

enum class VoiceActionStatus {
    READY_FOR_CONFIRMATION,
    NEEDS_CLARIFICATION,
    CONTACT_SELECTION_REQUIRED,
    CONTACT_NOT_FOUND,
    CONTACT_PERMISSION_REQUIRED,
    NOT_ACTIONABLE
}

data class VoiceActionResult(
    val response: ActionUnderstandResponse,
    val matchingContacts: List<ContactInfo>,
    val status: VoiceActionStatus
)

class VoiceActionCoordinator(
    private val context: Context,
    private val repository: ChatRepository = ChatRepository()
) {

    suspend fun processRequest(
        userId: String,
        conversationId: String?,
        spokenMessage: String,
        preferredLanguage: String
    ): VoiceActionResult {

        val response = repository.understandAction(
            userId = userId,
            conversationId = conversationId,
            message = spokenMessage,
            preferredLanguage = preferredLanguage
        )

        if (
            response.intent != "MAKE_CALL" &&
            response.intent != "SEND_MESSAGE"
        ) {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.NOT_ACTIONABLE
            )
        }

        if (response.status == "NEEDS_CLARIFICATION") {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.NEEDS_CLARIFICATION
            )
        }

        if (
            response.status != "READY_FOR_CONFIRMATION" ||
            !response.requires_confirmation ||
            response.action_id.isNullOrBlank()
        ) {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.NOT_ACTIONABLE
            )
        }

        if (!ContactHelper.hasContactPermission(context)) {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.CONTACT_PERMISSION_REQUIRED
            )
        }

        val recipientName = response.recipient

        if (recipientName.isNullOrBlank()) {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.NEEDS_CLARIFICATION
            )
        }

        val contacts = ContactHelper.getContacts(context)

        val matches = ContactHelper.findMatchingContacts(
            contacts = contacts,
            recipientName = recipientName
        )

        if (matches.isEmpty()) {
            return VoiceActionResult(
                response,
                emptyList(),
                VoiceActionStatus.CONTACT_NOT_FOUND
            )
        }

        if (matches.size > 1) {
            return VoiceActionResult(
                response,
                matches,
                VoiceActionStatus.CONTACT_SELECTION_REQUIRED
            )
        }

        return VoiceActionResult(
            response,
            matches,
            VoiceActionStatus.READY_FOR_CONFIRMATION
        )
    }
}
