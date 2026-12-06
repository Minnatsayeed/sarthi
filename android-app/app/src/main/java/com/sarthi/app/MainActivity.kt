
package com.sarthi.app

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.sarthi.app.ui.chat.ChatScreen
import com.sarthi.app.ui.contacts.ContactSelectionScreen
import com.sarthi.app.ui.home.HomeScreen
import com.sarthi.app.ui.onboarding.GetStartedScreen
import com.sarthi.app.ui.reminders.RemindersScreen
import com.sarthi.app.ui.settings.SettingsScreen
import com.sarthi.app.ui.theme.SarthiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SCREEN_STATUS_ACTION =
    "com.sarthi.app.SCREEN_SHARING_STATUS"

private const val SCREEN_STATUS_EXTRA = "screen_sharing_status"

private const val STATUS_MESSAGE_DURATION = 7 * 1000L

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences(
            "sarathi_prefs",
            MODE_PRIVATE
        )

        setContent {
            SarthiTheme {

                val coroutineScope = rememberCoroutineScope()

                val voiceActionCoordinator = remember {
                    VoiceActionCoordinator(this@MainActivity)
                }

                val userId = remember {
                    getOrCreateUserId(this@MainActivity)
                }

                var preferredLanguage by remember {
                    mutableStateOf("English")
                }

                LaunchedEffect(userId) {
                    try {
                        val savedPreferences =
                            ChatRepository().getUserPreferences(userId)

                        preferredLanguage =
                            savedPreferences.preferred_language

                    } catch (e: Exception) {
                        android.util.Log.e(
                            "SarathiVoiceAction",
                            "Could not load preferred language",
                            e
                        )
                    }
                }

                // Voice session protection.
                var voiceSessionId by remember {
                    mutableIntStateOf(0)
                }

                var voiceSessionActive by remember {
                    mutableStateOf(false)
                }

                var contactsPermissionSessionId by remember {
                    mutableIntStateOf(-1)
                }

                var callPermissionSessionId by remember {
                    mutableIntStateOf(-1)
                }

                var smsPermissionSessionId by remember {
                    mutableIntStateOf(-1)
                }

                var resumeConfirmedActionSessionId by remember {
                    mutableIntStateOf(-1)
                }

                fun isCurrentVoiceSession(sessionId: Int): Boolean {
                    return voiceSessionActive &&
                            voiceSessionId == sessionId
                }

                fun invalidateVoiceSession() {
                    voiceSessionActive = false
                    voiceSessionId++

                    contactsPermissionSessionId = -1
                    callPermissionSessionId = -1
                    smsPermissionSessionId = -1
                    resumeConfirmedActionSessionId = -1
                }

                var screenSharingStatus by remember {
                    mutableStateOf(
                        preferences.getString(
                            SCREEN_STATUS_EXTRA,
                            "idle"
                        ) ?: "idle"
                    )
                }

                DisposableEffect(Unit) {

                    val screenStatusReceiver =
                        object : BroadcastReceiver() {

                            override fun onReceive(
                                context: Context?,
                                intent: Intent?
                            ) {
                                val newStatus =
                                    intent?.getStringExtra(
                                        SCREEN_STATUS_EXTRA
                                    ) ?: return

                                screenSharingStatus = newStatus
                            }
                        }

                    val filter = IntentFilter(SCREEN_STATUS_ACTION)

                    ContextCompat.registerReceiver(
                        this@MainActivity,
                        screenStatusReceiver,
                        filter,
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )

                    screenSharingStatus =
                        preferences.getString(
                            SCREEN_STATUS_EXTRA,
                            "idle"
                        ) ?: "idle"

                    onDispose {
                        unregisterReceiver(screenStatusReceiver)
                    }
                }

                LaunchedEffect(screenSharingStatus) {

                    if (
                        screenSharingStatus == "stopped" ||
                        screenSharingStatus == "denied" ||
                        screenSharingStatus == "error"
                    ) {
                        delay(STATUS_MESSAGE_DURATION)

                        if (
                            preferences.getString(
                                SCREEN_STATUS_EXTRA,
                                "idle"
                            ) == screenSharingStatus
                        ) {
                            preferences.edit()
                                .putString(
                                    SCREEN_STATUS_EXTRA,
                                    "idle"
                                )
                                .apply()

                            screenSharingStatus = "idle"
                        }
                    }
                }

                val notificationPermissionLauncher =
                    rememberLauncherForActivityResult(
                        contract =
                            ActivityResultContracts.RequestPermission()
                    ) { isGranted ->

                        android.util.Log.d(
                            "SarathiReminder",
                            if (isGranted) {
                                "Notification permission granted"
                            } else {
                                "Notification permission denied"
                            }
                        )
                    }

                LaunchedEffect(Unit) {
                    ReminderNotificationHelper.createChannel(
                        this@MainActivity
                    )

                    if (
                        Build.VERSION.SDK_INT >=
                        Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    }
                }

                val mediaProjectionManager =
                    getSystemService(
                        Context.MEDIA_PROJECTION_SERVICE
                    ) as MediaProjectionManager

                val screenCaptureLauncher =
                    rememberLauncherForActivityResult(
                        contract =
                            ActivityResultContracts.StartActivityForResult()
                    ) { result ->

                        if (
                            result.resultCode == Activity.RESULT_OK &&
                            result.data != null
                        ) {
                            try {
                                val serviceIntent = Intent(
                                    this@MainActivity,
                                    ScreenCaptureService::class.java
                                ).apply {

                                    putExtra(
                                        ScreenCaptureService.EXTRA_RESULT_CODE,
                                        result.resultCode
                                    )

                                    putExtra(
                                        ScreenCaptureService.EXTRA_RESULT_DATA,
                                        result.data
                                    )
                                }

                                ContextCompat.startForegroundService(
                                    this@MainActivity,
                                    serviceIntent
                                )

                                android.util.Log.d(
                                    "SarathiScreen",
                                    "Full-screen capture service started"
                                )

                                Toast.makeText(
                                    this@MainActivity,
                                    "Full screen sharing started",
                                    Toast.LENGTH_SHORT
                                ).show()

                            } catch (e: Exception) {

                                screenSharingStatus = "error"

                                preferences.edit()
                                    .putString(
                                        SCREEN_STATUS_EXTRA,
                                        "error"
                                    )
                                    .apply()

                                android.util.Log.e(
                                    "SarathiScreen",
                                    "Failed to start screen capture service",
                                    e
                                )

                                Toast.makeText(
                                    this@MainActivity,
                                    "Unable to start screen sharing",
                                    Toast.LENGTH_LONG
                                ).show()
                            }

                        } else {

                            screenSharingStatus = "denied"

                            preferences.edit()
                                .putString(
                                    SCREEN_STATUS_EXTRA,
                                    "denied"
                                )
                                .apply()

                            android.util.Log.d(
                                "SarathiScreen",
                                "Screen-sharing permission denied"
                            )

                            Toast.makeText(
                                this@MainActivity,
                                "Screen sharing permission was not granted",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                val microphonePermissionLauncher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestPermission()
                    ) { isGranted ->

                        if (isGranted) {
                            val captureIntent =
                                if (
                                    Build.VERSION.SDK_INT >=
                                    Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                                ) {
                                    mediaProjectionManager.createScreenCaptureIntent(
                                        MediaProjectionConfig.createConfigForDefaultDisplay()
                                    )
                                } else {
                                    mediaProjectionManager.createScreenCaptureIntent()
                                }

                            screenCaptureLauncher.launch(captureIntent)

                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                "Microphone permission is required for live voice assistance.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }

                var showGetStarted by remember {
                    mutableStateOf(
                        !preferences.getBoolean(
                            "has_seen_get_started",
                            false
                        )
                    )
                }

                var showChat by remember {
                    mutableStateOf(false)
                }

                var showReminders by remember {
                    mutableStateOf(false)
                }

                var showContacts by remember {
                    mutableStateOf(false)
                }

                // NEW: Opens the existing Settings screen from Home.
                var showSettings by remember {
                    mutableStateOf(false)
                }

                var initialVoiceMessage by remember {
                    mutableStateOf<String?>(null)
                }

                var voiceResponse by remember {
                    mutableStateOf<String?>(null)
                }

                var pendingVoiceAction by remember {
                    mutableStateOf<VoiceActionResult?>(null)
                }

                var pendingContactSelection by remember {
                    mutableStateOf<VoiceActionResult?>(null)
                }

                var pendingSpokenRequest by remember {
                    mutableStateOf<String?>(null)
                }

                var confirmedActionId by remember {
                    mutableStateOf<String?>(null)
                }

                var retryContactsRequest by remember {
                    mutableStateOf(false)
                }

                var resumeConfirmedAction by remember {
                    mutableStateOf(false)
                }

                fun clearPendingAction() {
                    pendingVoiceAction = null
                    pendingContactSelection = null
                    pendingSpokenRequest = null
                    confirmedActionId = null
                    retryContactsRequest = false
                    resumeConfirmedAction = false
                    resumeConfirmedActionSessionId = -1
                }

                val contactsPermissionLauncher =
                    rememberLauncherForActivityResult(
                        contract =
                            ActivityResultContracts.RequestPermission()
                    ) { isGranted ->

                        val requestSession =
                            contactsPermissionSessionId

                        contactsPermissionSessionId = -1

                        if (!isCurrentVoiceSession(requestSession)) {
                            return@rememberLauncherForActivityResult
                        }

                        if (isGranted) {
                            voiceResponse =
                                "Contacts permission granted. Let me continue your request."

                            retryContactsRequest = true

                        } else {
                            pendingSpokenRequest = null

                            voiceResponse =
                                "I need contacts permission to find the person you mentioned."
                        }
                    }

                val smsPermissionLauncher =
                    rememberLauncherForActivityResult(
                        contract =
                            ActivityResultContracts.RequestPermission()
                    ) { isGranted ->

                        val requestSession =
                            smsPermissionSessionId

                        smsPermissionSessionId = -1

                        if (!isCurrentVoiceSession(requestSession)) {
                            return@rememberLauncherForActivityResult
                        }

                        if (isGranted) {
                            voiceResponse =
                                "SMS permission granted. Continuing your confirmed action."

                            resumeConfirmedActionSessionId =
                                requestSession

                            resumeConfirmedAction = true

                        } else {
                            pendingVoiceAction = null
                            pendingContactSelection = null
                            confirmedActionId = null

                            voiceResponse =
                                "SMS permission was denied. I cancelled the message."
                        }
                    }

                val callPermissionLauncher =
                    rememberLauncherForActivityResult(
                        contract =
                            ActivityResultContracts.RequestPermission()
                    ) { isGranted ->

                        val requestSession =
                            callPermissionSessionId

                        callPermissionSessionId = -1

                        if (!isCurrentVoiceSession(requestSession)) {
                            return@rememberLauncherForActivityResult
                        }

                        if (isGranted) {
                            voiceResponse =
                                "Calling permission granted. Continuing your confirmed action."

                            resumeConfirmedActionSessionId =
                                requestSession

                            resumeConfirmedAction = true

                        } else {
                            pendingVoiceAction = null
                            pendingContactSelection = null
                            confirmedActionId = null

                            voiceResponse =
                                "Calling permission was denied. I cancelled the call."
                        }
                    }

                fun executeConfirmedVoiceAction(
                    sessionId: Int
                ) {

                    if (!isCurrentVoiceSession(sessionId)) return

                    val pending = pendingVoiceAction ?: return
                    val action = pending.response
                    val actionId = action.action_id ?: return

                    if (
                        confirmedActionId != actionId ||
                        !action.requires_confirmation
                    ) {
                        return
                    }

                    val contact =
                        pending.matchingContacts.singleOrNull()
                            ?: return

                    when (action.intent) {

                        "MAKE_CALL" -> {

                            if (
                                !CallHelper.hasCallPermission(
                                    this@MainActivity
                                )
                            ) {
                                callPermissionSessionId = sessionId

                                callPermissionLauncher.launch(
                                    Manifest.permission.CALL_PHONE
                                )
                                return
                            }

                            if (!isCurrentVoiceSession(sessionId)) return

                            val success = CallHelper.makeCall(
                                this@MainActivity,
                                contact.phoneNumber
                            )

                            voiceResponse = if (success) {
                                "Starting the call to ${contact.name}."
                            } else {
                                "I couldn't start the call."
                            }
                        }

                        "SEND_MESSAGE" -> {

                            val message =
                                action.message_content ?: ""

                            if (message.isBlank()) {
                                voiceResponse =
                                    "The message is empty. I cannot send it."

                                pendingVoiceAction = null
                                confirmedActionId = null
                                return
                            }

                            if (
                                !SmsHelper.hasSmsPermission(
                                    this@MainActivity
                                )
                            ) {
                                smsPermissionSessionId = sessionId

                                smsPermissionLauncher.launch(
                                    Manifest.permission.SEND_SMS
                                )
                                return
                            }

                            if (!isCurrentVoiceSession(sessionId)) return

                            val success = SmsHelper.sendSms(
                                this@MainActivity,
                                contact.phoneNumber,
                                message
                            )

                            voiceResponse = if (success) {
                                "Your message is being sent to ${contact.name}."
                            } else {
                                "I couldn't send the message."
                            }
                        }

                        else -> return
                    }

                    pendingVoiceAction = null
                    pendingContactSelection = null
                    confirmedActionId = null
                }

                fun prepareContactConfirmation(
                    result: VoiceActionResult,
                    contact: ContactInfo,
                    sessionId: Int
                ) {
                    if (!isCurrentVoiceSession(sessionId)) return

                    pendingVoiceAction = result.copy(
                        matchingContacts = listOf(contact),
                        status = VoiceActionStatus.READY_FOR_CONFIRMATION
                    )

                    pendingContactSelection = null
                    confirmedActionId = null

                    val action = result.response

                    voiceResponse = buildString {

                        append("I selected ${contact.name}. ")

                        if (action.intent == "SEND_MESSAGE") {
                            append("The message is: ")
                            append(action.message_content ?: "")
                            append(". ")
                            append(
                                "Do you want me to send this message to ${contact.name}?"
                            )
                        } else {
                            append("Do you want me to call ${contact.name}?")
                        }
                    }
                }

                fun resolveSpokenContactChoice(
                    spokenText: String,
                    sessionId: Int
                ) {

                    if (!isCurrentVoiceSession(sessionId)) return

                    val selection = pendingContactSelection ?: return
                    val answer = spokenText.trim().lowercase()

                    if (
                        answer in listOf(
                            "no",
                            "nope",
                            "cancel",
                            "nahin",
                            "नहीं",
                            "না"
                        )
                    ) {
                        pendingContactSelection = null
                        pendingVoiceAction = null
                        confirmedActionId = null

                        voiceResponse =
                            "Okay, I have cancelled the action."

                        return
                    }

                    val contacts = selection.matchingContacts

                    val exactMatches = contacts.filter {
                        it.name.trim().equals(
                            spokenText.trim(),
                            ignoreCase = true
                        )
                    }

                    val selectedContact = when {
                        exactMatches.size == 1 -> exactMatches.single()

                        exactMatches.size > 1 -> null

                        else -> {
                            val partialMatches = contacts.filter {
                                val contactName = it.name.trim()
                                val spokenName = spokenText.trim()

                                contactName.contains(
                                    spokenName,
                                    ignoreCase = true
                                ) ||
                                        spokenName.contains(
                                            contactName,
                                            ignoreCase = true
                                        )
                            }

                            partialMatches.singleOrNull()
                        }
                    }

                    if (selectedContact != null) {
                        prepareContactConfirmation(
                            selection,
                            selectedContact,
                            sessionId
                        )
                    } else {
                        voiceResponse =
                            "I couldn't identify one exact contact. Please say one of these names: " +
                                    contacts.joinToString(", ") {
                                        it.name
                                    }
                    }
                }

                suspend fun processSpokenRequest(
                    spokenText: String,
                    sessionId: Int
                ) {

                    if (!isCurrentVoiceSession(sessionId)) return

                    try {

                        val result =
                            voiceActionCoordinator.processRequest(
                                userId = userId,
                                conversationId = null,
                                spokenMessage = spokenText,
                                preferredLanguage = preferredLanguage
                            )

                        // Ignore late responses from an old session.
                        if (!isCurrentVoiceSession(sessionId)) return

                        when (result.status) {

                            VoiceActionStatus.READY_FOR_CONFIRMATION -> {

                                val contact =
                                    result.matchingContacts.singleOrNull()

                                if (contact == null) {
                                    voiceResponse =
                                        "I couldn't identify one exact contact. Please try again."
                                } else {
                                    prepareContactConfirmation(
                                        result,
                                        contact,
                                        sessionId
                                    )
                                }
                            }

                            VoiceActionStatus.NEEDS_CLARIFICATION -> {

                                voiceResponse =
                                    result.response.clarification_question
                                        ?: "Could you please clarify your request?"
                            }

                            VoiceActionStatus.CONTACT_SELECTION_REQUIRED -> {

                                pendingContactSelection = result
                                pendingVoiceAction = null
                                confirmedActionId = null

                                voiceResponse =
                                    "I found these contacts: " +
                                            result.matchingContacts.joinToString(", ") {
                                                it.name
                                            } +
                                            ". Please say the full name of the person you mean."
                            }

                            VoiceActionStatus.CONTACT_NOT_FOUND -> {

                                voiceResponse =
                                    "I couldn't find that person in your contacts."
                            }

                            VoiceActionStatus.CONTACT_PERMISSION_REQUIRED -> {

                                pendingSpokenRequest = spokenText
                                contactsPermissionSessionId = sessionId

                                contactsPermissionLauncher.launch(
                                    Manifest.permission.READ_CONTACTS
                                )
                            }

                            VoiceActionStatus.NOT_ACTIONABLE -> {

                                // End this voice session before opening chat.
                                invalidateVoiceSession()
                                clearPendingAction()

                                initialVoiceMessage = spokenText
                                showChat = true
                            }
                        }

                    } catch (e: Exception) {

                        android.util.Log.e(
                            "SarathiVoiceAction",
                            "Unable to process spoken request",
                            e
                        )

                        if (!isCurrentVoiceSession(sessionId)) return

                        voiceResponse =
                            "I'm having trouble understanding your request. Please try again."
                    }
                }

                LaunchedEffect(retryContactsRequest) {

                    if (retryContactsRequest) {
                        retryContactsRequest = false

                        val sessionId = contactsPermissionSessionId
                        val originalRequest = pendingSpokenRequest
                        pendingSpokenRequest = null

                        if (
                            isCurrentVoiceSession(sessionId) &&
                            !originalRequest.isNullOrBlank()
                        ) {
                            processSpokenRequest(
                                originalRequest,
                                sessionId
                            )
                        }
                    }
                }

                LaunchedEffect(resumeConfirmedAction) {

                    if (resumeConfirmedAction) {
                        resumeConfirmedAction = false

                        val sessionId =
                            resumeConfirmedActionSessionId

                        resumeConfirmedActionSessionId = -1

                        if (isCurrentVoiceSession(sessionId)) {
                            executeConfirmedVoiceAction(sessionId)
                        }
                    }
                }

                // Back navigation for all app screens, including Settings.
                BackHandler(
                    enabled =
                        showChat ||
                                showReminders ||
                                showContacts ||
                                showSettings
                ) {
                    when {
                        showChat -> {
                            showChat = false
                            initialVoiceMessage = null
                        }

                        showReminders -> {
                            showReminders = false
                        }

                        showContacts -> {
                            showContacts = false
                        }

                        showSettings -> {
                            showSettings = false
                        }
                    }
                }

                when {

                    showGetStarted -> {

                        GetStartedScreen(
                            onGetStartedClick = {

                                preferences.edit()
                                    .putBoolean(
                                        "has_seen_get_started",
                                        true
                                    )
                                    .apply()

                                showGetStarted = false
                            }
                        )
                    }

                    showChat -> {

                        ChatScreen(
                            onHomeClick = {
                                showChat = false
                                initialVoiceMessage = null
                            },
                            initialMessage = initialVoiceMessage,
                            onInitialMessageHandled = {
                                initialVoiceMessage = null
                            }
                        )
                    }

                    showReminders -> {

                        RemindersScreen(
                            onBackClick = {
                                showReminders = false
                            }
                        )
                    }

                    showContacts -> {

                        ContactSelectionScreen(
                            onContactSelected = { contact ->

                                Toast.makeText(
                                    this@MainActivity,
                                    "Selected: ${contact.name}",
                                    Toast.LENGTH_SHORT
                                ).show()

                                showContacts = false
                            },
                            onBackClick = {
                                showContacts = false
                            }
                        )
                    }

                    // NEW: Reuse the existing Settings screen from Home.
                    showSettings -> {

                        SettingsScreen()
                    }

                    else -> {

                        HomeScreen(

                            onTalkClick = {

                                // Start a new, uniquely identified session.
                                voiceSessionId++
                                voiceSessionActive = true

                                clearPendingAction()

                                voiceResponse = null
                            },

                            onVoiceSessionEnd = {

                                // Invalidate all old backend and permission callbacks.
                                invalidateVoiceSession()
                                clearPendingAction()

                                voiceResponse = null
                            },

                            onScreenShareClick = {

                                if (
                                    ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.RECORD_AUDIO
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    microphonePermissionLauncher.launch(
                                        Manifest.permission.RECORD_AUDIO
                                    )
                                } else {
                                    val captureIntent =
                                        if (
                                            Build.VERSION.SDK_INT >=
                                            Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                                        ) {
                                            mediaProjectionManager.createScreenCaptureIntent(
                                                MediaProjectionConfig.createConfigForDefaultDisplay()
                                            )
                                        } else {
                                            mediaProjectionManager.createScreenCaptureIntent()
                                        }

                                    screenCaptureLauncher.launch(captureIntent)
                                }
                            },

                            onRemindersClick = {
                                showReminders = true
                            },

                            onContactsClick = {
                                showContacts = true
                            },

                            // NEW: Home screen Settings icon.
                            onSettingsClick = {
                                showSettings = true
                            },

                            onVoiceMessageReady = { spokenText ->

                                if (!voiceSessionActive) return@HomeScreen

                                val currentSessionId = voiceSessionId

                                when {

                                    pendingContactSelection != null -> {
                                        resolveSpokenContactChoice(
                                            spokenText,
                                            currentSessionId
                                        )
                                    }

                                    pendingVoiceAction != null -> {

                                        val answer =
                                            spokenText.trim().lowercase()

                                        when (answer) {

                                            "yes",
                                            "yeah",
                                            "confirm",
                                            "haan",
                                            "हाँ",
                                            "হ্যাঁ" -> {

                                                val actionId =
                                                    pendingVoiceAction
                                                        ?.response
                                                        ?.action_id

                                                if (actionId != null) {
                                                    confirmedActionId = actionId

                                                    executeConfirmedVoiceAction(
                                                        currentSessionId
                                                    )
                                                } else {
                                                    voiceResponse =
                                                        "I cannot confirm this action. Please try again."
                                                }
                                            }

                                            "no",
                                            "nope",
                                            "cancel",
                                            "nahin",
                                            "नहीं",
                                            "না" -> {

                                                pendingVoiceAction = null
                                                pendingContactSelection = null
                                                confirmedActionId = null

                                                voiceResponse =
                                                    "Okay, I have cancelled the action."
                                            }

                                            else -> {
                                                voiceResponse =
                                                    "Please say yes to confirm or no to cancel."
                                            }
                                        }
                                    }

                                    else -> {
                                        coroutineScope.launch {
                                            processSpokenRequest(
                                                spokenText,
                                                currentSessionId
                                            )
                                        }
                                    }
                                }
                            },

                            voiceResponse = voiceResponse,

                            screenSharingStatus = screenSharingStatus
                        )
                    }
                }
            }
        }
    }
}
