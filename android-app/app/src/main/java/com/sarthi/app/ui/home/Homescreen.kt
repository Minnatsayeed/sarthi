
package com.sarthi.app.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.UUID

private val DarkText = Color(0xFF30263B)
private val MutedText = Color(0xFF82778C)

@Composable
fun HomeScreen(
    onTalkClick: () -> Unit = {},
    onVoiceSessionEnd: () -> Unit = {},
    onContactsClick: () -> Unit = {},
    onScreenShareClick: () -> Unit = {},
    onRemindersClick: () -> Unit = {},
    onVoiceMessageReady: (String) -> Unit = {},
    voiceResponse: String? = null,
    screenSharingStatus: String = "idle",
    screenAnalysisReply: String? = null
) {
    val context = LocalContext.current

    var voiceMode by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var greetingSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }

    var voiceStatus by remember {
        mutableStateOf("Tap the microphone and speak")
    }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var textToSpeech by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    // Identifies the currently active recognition session.
    // Old callbacks are ignored after a session is cancelled or replaced.
    var recognitionSession by remember {
        mutableIntStateOf(0)
    }

    val deviceLanguage = remember {
        Locale.getDefault().language
    }

    val greeting = remember(deviceLanguage) {
        when (deviceLanguage) {
            "hi" ->
                "नमस्ते! मैं सारथि हूँ। मैं आपकी बात सुनने और मदद करने के लिए यहाँ हूँ।"

            "bn" ->
                "নমস্কার! আমি সারথি। আপনার কথা শুনতে এবং সাহায্য করতে আমি এখানে আছি।"

            else ->
                "Hello! I'm Sarathi. I'm here to listen and help you. How can I assist you today?"
        }
    }

    // Initialize Text-to-Speech and its listener.
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {
                    greetingSpeaking = true
                }

                override fun onDone(utteranceId: String?) {
                    greetingSpeaking = false

                    if (voiceMode) {
                        voiceStatus = "Tap the microphone and speak"
                    }
                }

                override fun onError(utteranceId: String?) {
                    greetingSpeaking = false

                    if (voiceMode) {
                        voiceStatus = "Speech playback failed. Please try again."
                    }
                }
            }
        )

        textToSpeech = engine

        onDispose {
            engine.stop()
            engine.shutdown()
            textToSpeech = null
            ttsReady = false
        }
    }

    // Start greeting when the user enters voice mode.
    LaunchedEffect(voiceMode, ttsReady) {
        if (voiceMode && ttsReady) {
            val engine = textToSpeech ?: return@LaunchedEffect

            speechRecognizer?.cancel()
            listening = false

            val locale = when (deviceLanguage) {
                "hi" -> Locale("hi", "IN")
                "bn" -> Locale("bn", "IN")
                else -> Locale.US
            }

            val languageResult = engine.setLanguage(locale)

            if (
                languageResult == TextToSpeech.LANG_MISSING_DATA ||
                languageResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.setLanguage(Locale.US)
            }

            engine.setSpeechRate(0.9f)

            greetingSpeaking = true
            voiceStatus = "Sarathi is greeting you..."

            engine.speak(
                greeting,
                TextToSpeech.QUEUE_FLUSH,
                null,
                UUID.randomUUID().toString()
            )
        }
    }

    // Speak backend responses, including clarification and confirmation questions.
    LaunchedEffect(voiceResponse, ttsReady, voiceMode) {
        if (
            voiceMode &&
            ttsReady &&
            !voiceResponse.isNullOrBlank()
        ) {
            val engine = textToSpeech ?: return@LaunchedEffect

            speechRecognizer?.cancel()
            listening = false

            greetingSpeaking = true
            voiceStatus = "Sarathi is speaking..."

            engine.speak(
                voiceResponse,
                TextToSpeech.QUEUE_FLUSH,
                null,
                UUID.randomUUID().toString()
            )
        }
    }

    // Stop all active voice operations when leaving voice mode.
    fun stopVoiceSession() {
        recognitionSession++

        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null

        textToSpeech?.stop()

        listening = false
        greetingSpeaking = false
    }

    // Speech recognition.
    fun startVoiceRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceStatus = "Speech recognition is not available"
            return
        }

        // Stop any previous speech before listening.
        textToSpeech?.stop()
        greetingSpeaking = false

        // Invalidate and destroy any previous recognition session.
        recognitionSession++

        speechRecognizer?.cancel()
        speechRecognizer?.destroy()

        val currentSession = recognitionSession

        val recognizer =
            SpeechRecognizer.createSpeechRecognizer(context)

        speechRecognizer = recognizer

        recognizer.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    if (currentSession != recognitionSession) return

                    listening = true
                    voiceStatus = "I'm listening..."
                }

                override fun onBeginningOfSpeech() {
                    if (currentSession != recognitionSession) return

                    voiceStatus = "I'm listening..."
                }

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    if (currentSession != recognitionSession) return

                    listening = false
                    voiceStatus = "Understanding your words..."
                }

                override fun onError(error: Int) {
                    if (currentSession != recognitionSession) return

                    // Invalidate this completed recognition session.
                    recognitionSession++

                    listening = false

                    voiceStatus = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "I couldn't hear that. Please try again."

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is needed."

                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network problem. Please try again."

                        else ->
                            "Speech recognition failed. Please try again."
                    }
                }

                override fun onResults(results: Bundle?) {
                    if (currentSession != recognitionSession) return

                    // Invalidate immediately to prevent duplicate processing.
                    recognitionSession++

                    listening = false

                    val spokenText = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        ?.trim()

                    if (!spokenText.isNullOrBlank()) {
                        voiceStatus = "Processing your request..."
                        onVoiceMessageReady(spokenText)
                    } else {
                        voiceStatus =
                            "I didn't catch that. Please try again."
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )

        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                Locale.getDefault().toLanguageTag()
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )
        }

        recognizer.startListening(intent)
    }

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted && voiceMode) {
                startVoiceRecognition()
            } else if (!granted) {
                voiceStatus = "Microphone permission is needed"
            }
        }

    // Release speech recognition when this screen is removed.
    DisposableEffect(Unit) {
        onDispose {
            recognitionSession++

            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }

    // VOICE MODE
    if (voiceMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE8E0FF),
                            Color(0xFFEAF0FF),
                            Color(0xFFF8EAF5),
                            Color(0xFFFFF8FC)
                        )
                    )
                )
                .padding(horizontal = 24.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Hello! I'm Sarathi.",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "I'm here to listen. Tell me what you need.",
                fontSize = 17.sp,
                color = MutedText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(35.dp))

            SarathiOrb(
                size = 280.dp,
                animated = true,
                listening = listening || greetingSpeaking
            )

            Spacer(modifier = Modifier.height(35.dp))

            Box(
                modifier = Modifier
                    .size(82.dp)
                    .shadow(10.dp, CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFCB8AF0),
                                Color(0xFF8548C9)
                            )
                        ),
                        CircleShape
                    )
                    .clickable(
                        enabled = !listening && !greetingSpeaking
                    ) {
                        val permissionGranted =
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                        if (permissionGranted) {
                            startVoiceRecognition()
                        } else {
                            microphonePermissionLauncher.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🎙",
                    fontSize = 34.sp,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = voiceStatus,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                color = DarkText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(35.dp))

            Text(
                text = "Back to Home",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF8050BE),
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .clickable {
                        stopVoiceSession()
                        voiceMode = false

                        // Notify MainActivity to cancel pending actions.
                        onVoiceSessionEnd()
                    }
                    .padding(14.dp)
            )
        }
    } else {

        // HOME SCREEN
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE8E0FF),
                            Color(0xFFEAF0FF),
                            Color(0xFFF8EAF5),
                            Color(0xFFFFF8FC)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 24.dp,
                        top = 22.dp,
                        end = 24.dp,
                        bottom = 100.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Hello, there! 👋",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        Text(
                            text = "A little help can make a big difference.",
                            fontSize = 13.sp,
                            color = MutedText
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .shadow(8.dp, CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFEBDFFF),
                                        Color(0xFFC7A7F1)
                                    )
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "S",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7043AD)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SarathiOrb(size = 215.dp)

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Your companion, Sarathi",
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Here to listen, understand and help.",
                    fontSize = 17.sp,
                    color = MutedText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(30.dp))

                HomeButton(
                    text = "🎙   Talk to Sarathi",
                    colors = listOf(
                        Color(0xFFCB8AF0),
                        Color(0xFFAA62DF),
                        Color(0xFF8548C9)
                    ),
                    onClick = {
                        voiceMode = true
                        onTalkClick()
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                HomeButton(
                    text = "▣   Share My Screen",
                    colors = listOf(
                        Color(0xFFB99AEF),
                        Color(0xFF9669D2),
                        Color(0xFF8050BE)
                    ),
                    onClick = onScreenShareClick
                )

                if (screenSharingStatus != "idle") {
                    Spacer(modifier = Modifier.height(14.dp))

                    ScreenSharingStatusMessage(
                        status = screenSharingStatus
                    )
                }

                if (!screenAnalysisReply.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))

                    ScreenAnalysisGuidance(
                        reply = screenAnalysisReply
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = "Technology, made human. ♡",
                    fontSize = 14.sp,
                    color = MutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 22.dp, bottom = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Contacts floating button
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .shadow(12.dp, CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFCB8AF0),
                                    Color(0xFFAA62DF),
                                    Color(0xFF8548C9)
                                )
                            ),
                            CircleShape
                        )
                        .clickable(onClick = onContactsClick),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "👥",
                        fontSize = 27.sp
                    )
                }

                // Reminders floating button
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .shadow(12.dp, CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFCB8AF0),
                                    Color(0xFFAA62DF),
                                    Color(0xFF8548C9)
                                )
                            ),
                            CircleShape
                        )
                        .clickable(onClick = onRemindersClick),
                    contentAlignment = Alignment.Center
                ) {
                    BellIcon(
                        modifier = Modifier.size(29.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreenAnalysisGuidance(
    reply: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFFF0E9FF))
            .padding(18.dp)
    ) {
        Text(
            text = "Sarathi's guidance",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7043AD)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = reply,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = DarkText
        )
    }
}

@Composable
private fun ScreenSharingStatusMessage(
    status: String
) {
    val message = when (status) {
        "active" -> "●  Sarathi is viewing your screen."
        "stopped" -> "Screen sharing has stopped."
        "denied" -> "Screen sharing permission was not granted."
        "error" -> "Unable to start screen sharing."
        else -> return
    }

    val backgroundColor = when (status) {
        "active" -> Color(0xFFE2F3E9)
        "denied", "error" -> Color(0xFFFFE8E8)
        else -> Color(0xFFEDE8F5)
    }

    val textColor = when (status) {
        "active" -> Color(0xFF286344)
        "denied", "error" -> Color(0xFF9B3D45)
        else -> Color(0xFF665477)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BellIcon(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val bellPath = Path().apply {
            moveTo(size.width * 0.5f, size.height * 0.12f)

            cubicTo(
                size.width * 0.32f, size.height * 0.12f,
                size.width * 0.25f, size.height * 0.28f,
                size.width * 0.25f, size.height * 0.48f
            )

            cubicTo(
                size.width * 0.25f, size.height * 0.65f,
                size.width * 0.20f, size.height * 0.75f,
                size.width * 0.12f, size.height * 0.82f
            )

            lineTo(size.width * 0.88f, size.height * 0.82f)

            cubicTo(
                size.width * 0.80f, size.height * 0.75f,
                size.width * 0.75f, size.height * 0.65f,
                size.width * 0.75f, size.height * 0.48f
            )

            cubicTo(
                size.width * 0.75f, size.height * 0.28f,
                size.width * 0.68f, size.height * 0.12f,
                size.width * 0.5f, size.height * 0.12f
            )

            close()
        }

        drawPath(
            path = bellPath,
            color = Color.White,
            style = Fill
        )

        drawCircle(
            color = Color.White,
            radius = size.width * 0.07f,
            center = Offset(
                size.width * 0.5f,
                size.height * 0.92f
            )
        )
    }
}

@Composable
private fun HomeButton(
    text: String,
    colors: List<Color>,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp)
            .shadow(7.dp, RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .background(Brush.horizontalGradient(colors))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White
        )
    }
}

@Composable
private fun SarathiOrb(
    size: Dp,
    animated: Boolean = false,
    listening: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(
        label = "Sarathi orb animation"
    )

    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = when {
            listening -> 1.10f
            animated -> 1.05f
            else -> 1.015f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (listening) 650 else 1500,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Orb pulse"
    )

    Box(
        modifier = Modifier
            .size(size * 1.35f)
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size * 1.35f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x88B78AFF),
                            Color(0x44C7B0FF),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )

        Box(
            modifier = Modifier
                .size(size)
                .shadow(16.dp, CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFEADFFF),
                            Color(0xFFD0A5FF),
                            Color(0xFF9A4DFA),
                            Color(0xFF7929D8),
                            Color(0xFFC8B5FF)
                        ),
                        center = Offset(80f, 75f),
                        radius = 410f
                    ),
                    CircleShape
                )
        ) {
            Box(
                modifier = Modifier
                    .offset(
                        x = size * 0.08f,
                        y = size * 0.08f
                    )
                    .size(
                        width = size * 0.67f,
                        height = size * 0.44f
                    )
                    .graphicsLayer {
                        rotationZ = -32f
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xDDFFFFFF),
                                Color(0x66F6E9FF),
                                Color.Transparent
                            )
                        ),
                        CircleShape
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(
                        x = -size * 0.11f,
                        y = -size * 0.18f
                    )
                    .size(
                        width = size * 0.44f,
                        height = size * 0.14f
                    )
                    .graphicsLayer {
                        rotationZ = -35f
                    }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x77FFFFFF),
                                Color.Transparent
                            )
                        ),
                        RoundedCornerShape(50)
                    )
            )
        }
    }
}
