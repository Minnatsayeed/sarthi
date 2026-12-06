
package com.sarthi.app.ui.chat

import com.sarthi.app.ChatRepository
import com.sarthi.app.getOrCreateUserId
import com.sarthi.app.ui.settings.SettingsScreen

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat

import kotlinx.coroutines.launch
import java.util.Locale
import java.io.IOException
import retrofit2.HttpException

// SARATHI LAVENDER COLOUR PALETTE

private val SarathiBackground = Color(0xFFF3EEFC)
private val SarathiGreen = Color(0xFF8062B0)
private val SarathiUserBubble = Color(0xFFE6D8FA)
private val SarathiAssistantBubble = Color(0xFFFFFAFF)
private val SarathiText = Color(0xFF30263B)
private val SarathiSecondary = Color(0xFF82778C)
private val SarathiBorder = Color(0xFFE5D9F1)

private val SarathiGradient = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFFB78BEA),
        Color(0xFF9669D2),
        Color(0xFF7043AD)
    )
)

data class ChatMessage(
    val id: Long,
    val text: String,
    val isUser: Boolean
)

@Composable
fun ChatScreen(
    onHomeClick: () -> Unit = {},
    initialMessage: String? = null,
    onInitialMessageHandled: () -> Unit = {}
) {

    val context = LocalContext.current

    var textToSpeech by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    DisposableEffect(context) {
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech?.setLanguage(Locale.getDefault())
            }
        }

        textToSpeech = tts

        onDispose {
            tts.stop()
            tts.shutdown()
            textToSpeech = null
        }
    }

    val userId: String = getOrCreateUserId(context)
    val scope = rememberCoroutineScope()

    var message by remember { mutableStateOf("") }
    var nextId by remember { mutableStateOf(1L) }

    val chatRepository = remember { ChatRepository() }

    var speechSpeed by remember {
        mutableStateOf("normal")
    }

    LaunchedEffect(userId) {
        try {
            val preferences = chatRepository.getUserPreferences(userId)
            speechSpeed = preferences.speech_speed
        } catch (e: Exception) {
            Log.e("SarathiTTS", "Unable to load speech speed", e)
        }
    }

    val screenSharePrefs = remember {
        context.getSharedPreferences("sarathi_prefs", android.content.Context.MODE_PRIVATE)
    }

    var conversationId by remember {
        mutableStateOf(
            screenSharePrefs.getString("conversation_id", null)
        )
    }
    var isSending by remember {
        mutableStateOf(false)
    }

    var isListening by remember {
        mutableStateOf(false)
    }
    var isSpeaking by remember {
        mutableStateOf(false)
    }

    var voiceStatus by remember {
        mutableStateOf("")
    }

    var currentPage by remember {
        mutableStateOf("Chat")
    }

    val welcomeMessage = ChatMessage(
        id = 0L,
        text = "Hello! How can I help you today?",
        isUser = false
    )

    var messages by remember {
        mutableStateOf(listOf(welcomeMessage))
    }

    val listState = rememberLazyListState()

    val drawerState = rememberDrawerState(
        initialValue = DrawerValue.Closed
    )

    // SPEECH RECOGNITION

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {

        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceStatus = "Listening... Speak to Sarathi"
                }

                override fun onBeginningOfSpeech() {
                    voiceStatus = "Hearing your voice..."
                }

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    voiceStatus = "Processing speech..."
                }

                override fun onError(error: Int) {
                    isListening = false

                    voiceStatus = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "No speech detected. Please try again."

                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Speech timeout. Please try again."

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission required."

                        else ->
                            "Voice recognition failed. Please try again."
                    }
                }

                override fun onResults(results: Bundle?) {

                    isListening = false

                    val candidates = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val spokenText = candidates?.firstOrNull { candidate ->
                        candidate.any {
                            it in '\u0980'..'\u09FF' || // Bengali
                                    it in '\u0900'..'\u097F'    // Hindi / Devanagari
                        }
                    } ?: candidates?.firstOrNull()

                    if (!spokenText.isNullOrBlank()) {
                        message = spokenText
                        voiceStatus = "Voice converted to text"
                    } else {
                        voiceStatus = "No speech detected."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {

                    val spokenText = partialResults?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )?.firstOrNull()

                    if (!spokenText.isNullOrBlank()) {
                        message = spokenText
                    }
                }

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )

        onDispose {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
    }

    // START VOICE INPUT


    fun startListening() {

        if (speechRecognizer == null) {
            voiceStatus = "Speech recognition unavailable."
            return
        }

        if (isListening) {
            speechRecognizer.stopListening()
            return
        }

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            // Allow automatic detection and switching between
            // Bengali, Hindi and English.
            putExtra(
                "android.speech.extra.ENABLE_LANGUAGE_DETECTION",
                true
            )

            putExtra(
                "android.speech.extra.ENABLE_LANGUAGE_SWITCH",
                "balanced"
            )

            putStringArrayListExtra(
                "android.speech.extra.LANGUAGE_SWITCH_ALLOWED_LANGUAGES",
                arrayListOf("bn-IN", "hi-IN", "en-IN")
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                3
            )

            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Speak to Sarathi"
            )
        }

        try {
            speechRecognizer.startListening(intent)
            voiceStatus = "Starting microphone..."
        } catch (e: Exception) {
            isListening = false
            voiceStatus = "Unable to start microphone."
        }
    }

    // MICROPHONE PERMISSION

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                startListening()
            } else {
                voiceStatus = "Microphone permission denied."
            }
        }

    fun requestMicrophone() {

        val permissionGranted =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

        if (permissionGranted) {
            startListening()
        } else {
            microphonePermissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    // TEXT TO SPEECH

    fun speakText(text: String) {

        // Stop microphone before Sarathi starts speaking
        speechRecognizer?.cancel()
        isListening = false
        isSpeaking = true
        voiceStatus = "Sarathi is speaking..."

        // Handle TTS speaking and completion states
        textToSpeech?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                }

                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    voiceStatus = "Tap the microphone to speak again."
                }

                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                    voiceStatus = "Tap the microphone to continue."
                }
            }
        )

        // Set speech speed according to user preference
        val speechRate = when (speechSpeed.lowercase()) {
            "slow" -> 0.75f
            "normal" -> 1.0f
            "fast" -> 1.25f
            else -> 1.0f
        }

        textToSpeech?.setSpeechRate(speechRate)

        // Speak Sarathi's reply
        textToSpeech?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "SARATHI_REPLY"
        )
    }
    // SEND MESSAGE TO BACKEND

    fun sendMessage(prefilledMessage: String? = null) {

        val userMessage = (prefilledMessage ?: message).trim()

        if (userMessage.isBlank() || isSending) {
            return
        }

        messages = messages + ChatMessage(
            id = nextId,
            text = userMessage,
            isUser = true
        )

        nextId++
        message = ""
        voiceStatus = ""
        isSending = true

        scope.launch {

            try {
                Log.d(
                    "ConversationTest",
                    "Sending chat request | Conversation ID: $conversationId"
                )

                val response = chatRepository.sendMessage(
                    userId = userId,
                    message = userMessage,
                    conversationId = conversationId
                )

                Log.d("ConversationTest", "API Response: ${response.reply}")

                conversationId = response.conversation_id

                screenSharePrefs.edit()
                    .putString("conversation_id", response.conversation_id)
                    .apply()

                messages = messages + ChatMessage(
                    id = nextId,
                    text = response.reply,
                    isUser = false
                )

                speakText(response.reply)

                nextId++

            } catch (e: IOException) {

                Log.e("SarathiAPI", "Network error", e)

                messages = messages + ChatMessage(
                    id = nextId,
                    text = "Unable to connect to the server. Please check your internet connection and try again.",
                    isUser = false
                )

                nextId++

            } catch (e: HttpException) {

                Log.e("SarathiAPI", "HTTP error: ${e.code()}", e)
                Log.e(
                    "SarathiAPI",
                    "Request URL: ${e.response()?.raw()?.request?.url}"
                )

                val errorMessage = when (e.code()) {
                    400 -> "Invalid request. Please try again."
                    401, 403 -> "You are not authorized to access this service."
                    404 -> "The requested service could not be found."
                    429 -> "Too many requests. Please wait and try again."
                    in 500..599 -> "Sarathi's server is temporarily unavailable. Please try again later."
                    else -> "Something went wrong. Please try again."
                }

                messages = messages + ChatMessage(
                    id = nextId,
                    text = errorMessage,
                    isUser = false
                )

                nextId++

            } catch (e: Exception) {

                Log.e("SarathiAPI", "Unexpected error", e)

                messages = messages + ChatMessage(
                    id = nextId,
                    text = "Something went wrong. Please check your internet connection and try again.",
                    isUser = false
                )

                nextId++
            }

            isSending = false
        }
    }

    // RECEIVE INITIAL MESSAGE FROM HOME

    LaunchedEffect(initialMessage) {
        if (!initialMessage.isNullOrBlank()) {
            sendMessage(initialMessage)
            onInitialMessageHandled()
        }
    }

    // NEW CHAT

    fun startNewChat() {

        messages = listOf(welcomeMessage)
        message = ""
        voiceStatus = ""
        isListening = false
        isSending = false
        conversationId = null

        screenSharePrefs.edit()
            .remove("conversation_id")
            .apply()

        speechRecognizer?.cancel()
        currentPage = "Chat"
    }

    // AUTO SCROLL

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // NAVIGATION DRAWER

    ModalNavigationDrawer(

        drawerState = drawerState,

        drawerContent = {

            ModalDrawerSheet(
                modifier = Modifier.width(300.dp),
                drawerContainerColor = SarathiBackground
            ) {

                Spacer(Modifier.height(30.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {

                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = SarathiGreen
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "S",
                                color = Color.White,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "Sarathi",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = SarathiText
                    )

                    Text(
                        text = "Your personal AI companion",
                        fontSize = 15.sp,
                        color = SarathiSecondary
                    )
                }

                Spacer(Modifier.height(28.dp))

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = SarathiBorder
                )

                Spacer(Modifier.height(16.dp))

                NavigationDrawerItem(
                    label = { Text("New Chat", fontSize = 18.sp) },
                    icon = { Text("＋", fontSize = 25.sp) },
                    selected = false,
                    onClick = {
                        startNewChat()
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(
                        NavigationDrawerItemDefaults.ItemPadding
                    ),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SarathiText,
                        unselectedIconColor = SarathiText,
                        selectedTextColor = SarathiGreen,
                        selectedIconColor = SarathiGreen
                    )
                )

                NavigationDrawerItem(
                    label = { Text("Chat", fontSize = 18.sp) },
                    icon = { Text("▤", fontSize = 22.sp) },
                    selected = currentPage == "Chat",
                    onClick = {
                        currentPage = "Chat"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(
                        NavigationDrawerItemDefaults.ItemPadding
                    ),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SarathiText,
                        unselectedIconColor = SarathiText,
                        selectedTextColor = SarathiGreen,
                        selectedIconColor = SarathiGreen,
                        selectedContainerColor = SarathiUserBubble
                    )
                )

                NavigationDrawerItem(
                    label = { Text("History", fontSize = 18.sp) },
                    icon = { Text("◷", fontSize = 23.sp) },
                    selected = currentPage == "History",
                    onClick = {
                        currentPage = "History"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(
                        NavigationDrawerItemDefaults.ItemPadding
                    ),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SarathiText,
                        unselectedIconColor = SarathiText,
                        selectedTextColor = SarathiGreen,
                        selectedIconColor = SarathiGreen,
                        selectedContainerColor = SarathiUserBubble
                    )
                )

                NavigationDrawerItem(
                    label = {
                        Text("Settings", fontSize = 18.sp)
                    },
                    icon = {
                        Text("⚙", fontSize = 22.sp)
                    },
                    selected = currentPage == "Settings",
                    onClick = {
                        currentPage = "Settings"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(
                        NavigationDrawerItemDefaults.ItemPadding
                    ),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SarathiText,
                        unselectedIconColor = SarathiText,
                        selectedTextColor = SarathiGreen,
                        selectedIconColor = SarathiGreen,
                        selectedContainerColor = SarathiUserBubble
                    )
                )

                NavigationDrawerItem(
                    label = {
                        Text("About Sarathi", fontSize = 18.sp)
                    },
                    icon = {
                        Text("ⓘ", fontSize = 23.sp)
                    },
                    selected = currentPage == "About",
                    onClick = {
                        currentPage = "About"
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(
                        NavigationDrawerItemDefaults.ItemPadding
                    ),
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedTextColor = SarathiText,
                        unselectedIconColor = SarathiText,
                        selectedTextColor = SarathiGreen,
                        selectedIconColor = SarathiGreen,
                        selectedContainerColor = SarathiUserBubble
                    )
                )

                Spacer(Modifier.weight(1f))

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = SarathiBorder
                )

                Text(
                    text = "Sarathi Assistant • Version 1.0",
                    modifier = Modifier.padding(20.dp),
                    fontSize = 13.sp,
                    color = SarathiSecondary
                )
            }
        }
    ) {

        // MAIN SCREEN

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SarathiBackground)
                .imePadding()
        ) {

            // HEADER

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SarathiGradient)
                    .padding(horizontal = 12.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                TextButton(
                    onClick = {
                        scope.launch { drawerState.open() }
                    }
                ) {
                    Text(
                        text = "☰",
                        fontSize = 28.sp,
                        color = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        text = "Sarathi",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Text(
                        text = "Your personal AI companion",
                        fontSize = 14.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                IconButton(
                    onClick = onHomeClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Text(
                        text = "⌂",
                        fontSize = 30.sp,
                        color = Color.White
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "S",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            // PAGE CONTENT

            when (currentPage) {

                "Chat" -> {

                    // CHAT MESSAGES

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            horizontal = 18.dp,
                            vertical = 22.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {

                        if (messages.isEmpty()) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillParentMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Welcome to Sarathi!",
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SarathiGreen
                                    )

                                    Text(
                                        text = "I'm here to help you. Type or speak to start a conversation.",
                                        fontSize = 17.sp,
                                        color = SarathiSecondary,
                                        modifier = Modifier.padding(top = 12.dp)
                                    )
                                }
                            }
                        }

                        items(
                            items = messages,
                            key = { it.id }
                        ) { chat ->

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (chat.isUser) {
                                    Arrangement.End
                                } else {
                                    Arrangement.Start
                                }
                            ) {

                                Column(
                                    modifier = Modifier.fillMaxWidth(0.90f),
                                    horizontalAlignment = if (chat.isUser) {
                                        Alignment.End
                                    } else {
                                        Alignment.Start
                                    }
                                ) {

                                    Text(
                                        text = if (chat.isUser) "YOU" else "SARATHI",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SarathiGreen,
                                        modifier = Modifier.padding(
                                            horizontal = 9.dp,
                                            vertical = 6.dp
                                        )
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 20.dp,
                                            topEnd = 20.dp,
                                            bottomStart = if (chat.isUser) 20.dp else 5.dp,
                                            bottomEnd = if (chat.isUser) 5.dp else 20.dp
                                        ),
                                        color = if (chat.isUser) {
                                            SarathiUserBubble
                                        } else {
                                            SarathiAssistantBubble
                                        },
                                        shadowElevation = 2.dp,
                                        border = if (chat.isUser) null else
                                            androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                SarathiBorder
                                            )
                                    ) {

                                        Text(
                                            text = chat.text,
                                            modifier = Modifier.padding(
                                                horizontal = 19.dp,
                                                vertical = 17.dp
                                            ),
                                            fontSize = 18.sp,
                                            lineHeight = 28.sp,
                                            color = SarathiText
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // VOICE STATUS

                    if (voiceStatus.isNotEmpty()) {

                        Text(
                            text = voiceStatus,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            color = SarathiGreen,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // LOADING INDICATOR

                    if (isSending) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = SarathiGreen,
                                strokeWidth = 3.dp
                            )

                            Text(
                                text = "Sarathi is thinking...",
                                color = SarathiGreen,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // MESSAGE COMPOSER

                    Surface(
                        color = Color(0xFFFFFAFF),
                        shadowElevation = 5.dp,
                        shape = RoundedCornerShape(
                            topStart = 26.dp,
                            topEnd = 26.dp
                        )
                    ) {

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = 14.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {

                            OutlinedTextField(
                                value = message,
                                onValueChange = { message = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp),
                                placeholder = {
                                    Text(
                                        "Type your message...",
                                        fontSize = 17.sp,
                                        color = SarathiSecondary
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                maxLines = 3,
                                textStyle = LocalTextStyle.current.copy(
                                    fontSize = 18.sp,
                                    color = SarathiText
                                ),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = SarathiGreen,
                                    unfocusedBorderColor = SarathiBorder,
                                    focusedTextColor = SarathiText,
                                    unfocusedTextColor = SarathiText,
                                    cursorColor = SarathiGreen
                                ),
                                keyboardOptions = KeyboardOptions(
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = { sendMessage() }
                                )
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                // MICROPHONE BUTTON

                                FilledTonalButton(
                                    onClick = { requestMicrophone() },
                                    enabled = speechRecognizer != null && !isSpeaking,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(68.dp)
                                        .semantics {
                                            contentDescription = if (isListening) {
                                                "Stop listening"
                                            } else {
                                                "Start voice input"
                                            }
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = if (isListening) {
                                            Color(0xFFF5DFDC)
                                        } else {
                                            SarathiUserBubble
                                        },
                                        contentColor = SarathiGreen
                                    )
                                ) {

                                    Text(
                                        text = if (isListening) {
                                            "■  Stop listening"
                                        } else {
                                            "🎙  Tap to speak"
                                        },
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                // SEND BUTTON

                                Button(
                                    onClick = { sendMessage() },
                                    enabled = message.isNotBlank() && !isSending,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .semantics {
                                            contentDescription = "Send message"
                                        },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SarathiGreen,
                                        disabledContainerColor = Color(0xFFCBBBDD)
                                    ),
                                    contentPadding = PaddingValues(0.dp)
                                ) {

                                    Text(
                                        text = "➤",
                                        fontSize = 30.sp,
                                        color = Color.White
                                    )
                                }
                            }

                            Text(
                                text = "You can speak or type to Sarathi",
                                modifier = Modifier.fillMaxWidth(),
                                fontSize = 16.sp,
                                color = SarathiSecondary
                            )
                        }
                    }
                }

                "History" -> {

                    PagePlaceholder(
                        title = "Conversation History",
                        description = "Your saved conversations will appear here. Conversation history storage has not been implemented yet."
                    )
                }

                "Settings" -> {
                    SettingsScreen()
                }

                "About" -> {

                    PagePlaceholder(
                        title = "About Sarathi",
                        description = "Sarathi is your personal AI companion, designed to make smartphone interaction easier through voice and simple conversations."
                    )
                }
            }
        }
    }
}

// PLACEHOLDER PAGES

@Composable
fun PagePlaceholder(
    title: String,
    description: String
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SarathiBackground)
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SarathiUserBubble,
            modifier = Modifier.size(75.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "S",
                    fontSize = 35.sp,
                    fontWeight = FontWeight.Bold,
                    color = SarathiGreen
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = title,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            color = SarathiGreen
        )

        Spacer(Modifier.height(16.dp))

        Text(
            text = description,
            fontSize = 18.sp,
            lineHeight = 28.sp,
            color = SarathiSecondary
        )
    }
}
