
package com.sarthi.app.ui.reminders

import com.sarthi.app.CreateReminderRequest
import com.sarthi.app.UpdateReminderRequest
import android.widget.Toast
import kotlinx.coroutines.launch
import com.sarthi.app.ReminderNotificationHelper
import com.sarthi.app.ReminderRepository
import com.sarthi.app.getOrCreateUserId

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat

import kotlinx.coroutines.delay

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class ReminderItem(
    val title: String,
    val date: String,
    val time: String,
    val id: Int,
    val triggerAtMillis: Long? = null,
    val hour: Int = 0,
    val minute: Int = 0,
    var backendReminderId: String? = null
)

private enum class ReminderGroup {
    UPCOMING,
    OVERDUE,
    EVERYDAY
}

@Composable
fun RemindersScreen(onBackClick: () -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedReminderData = remember {
        ReminderStorage.load(context)
    }

    val hasSavedData = remember {
        ReminderStorage.hasSavedData(context)
    }

    val upcomingReminders = remember {
        mutableStateListOf<ReminderItem>().apply {
            if (hasSavedData) {
                addAll(
                    savedReminderData.reminders
                        .filter { it.group == "UPCOMING" }
                        .map {
                            ReminderItem(
                                title = it.title,
                                date = it.date,
                                time = it.time,
                                id = it.id,
                                triggerAtMillis = it.triggerAtMillis,
                                hour = it.hour,
                                minute = it.minute,
                                backendReminderId = it.backendReminderId
                            )
                        }
                )
            } else {
                add(ReminderItem("Call your family", "Today", "6:00 PM", -1))
                add(ReminderItem("Doctor appointment", "Tomorrow", "11:30 AM", -2))
            }
        }
    }

    val overdueReminders = remember {
        mutableStateListOf<ReminderItem>().apply {
            if (hasSavedData) {
                addAll(
                    savedReminderData.reminders
                        .filter { it.group == "OVERDUE" }
                        .map {
                            ReminderItem(
                                title = it.title,
                                date = it.date,
                                time = it.time,
                                id = it.id,
                                triggerAtMillis = it.triggerAtMillis,
                                hour = it.hour,
                                minute = it.minute,
                                backendReminderId = it.backendReminderId
                            )
                        }
                )
            } else {
                add(ReminderItem("Pay electricity bill", "Yesterday", "5:00 PM", -3))
            }
        }
    }

    val everydayReminders = remember {
        mutableStateListOf<ReminderItem>().apply {
            if (hasSavedData) {
                addAll(
                    savedReminderData.reminders
                        .filter { it.group == "EVERYDAY" }
                        .map {
                            ReminderItem(
                                title = it.title,
                                date = it.date,
                                time = it.time,
                                id = it.id,
                                triggerAtMillis = it.triggerAtMillis,
                                hour = it.hour,
                                minute = it.minute,
                                backendReminderId = it.backendReminderId
                            )
                        }
                )
            } else {
                add(ReminderItem("Take morning medicine", "Every day", "9:00 AM", -4))
            }
        }
    }

    var nextReminderId by remember {
        mutableIntStateOf(savedReminderData.nextReminderId)
    }

    // Save all reminder lists whenever their contents change.
    LaunchedEffect(Unit) {

        snapshotFlow {
            val upcoming: List<ReminderItem> = upcomingReminders.toList()
            val overdue: List<ReminderItem> = overdueReminders.toList()
            val everyday: List<ReminderItem> = everydayReminders.toList()
            val nextId: Int = nextReminderId

            Pair(
                Triple(upcoming, overdue, everyday),
                nextId
            )
        }.collect { savedState ->

            val lists = savedState.first
            val nextId = savedState.second

            val allReminders = mutableListOf<StoredReminder>()

            lists.first.forEach { reminder ->
                allReminders.add(
                    StoredReminder(
                        title = reminder.title,
                        date = reminder.date,
                        time = reminder.time,
                        id = reminder.id,
                        group = "UPCOMING",
                        triggerAtMillis = reminder.triggerAtMillis,
                        hour = reminder.hour,
                        minute = reminder.minute,
                        backendReminderId = reminder.backendReminderId
                    )
                )
            }

            lists.second.forEach { reminder ->
                allReminders.add(
                    StoredReminder(
                        title = reminder.title,
                        date = reminder.date,
                        time = reminder.time,
                        id = reminder.id,
                        group = "OVERDUE",
                        triggerAtMillis = reminder.triggerAtMillis,
                        hour = reminder.hour,
                        minute = reminder.minute,
                        backendReminderId = reminder.backendReminderId
                    )
                )
            }

            lists.third.forEach { reminder ->
                allReminders.add(
                    StoredReminder(
                        title = reminder.title,
                        date = reminder.date,
                        time = reminder.time,
                        id = reminder.id,
                        group = "EVERYDAY",
                        triggerAtMillis = reminder.triggerAtMillis,
                        hour = reminder.hour,
                        minute = reminder.minute,
                        backendReminderId = reminder.backendReminderId
                    )
                )
            }

            ReminderStorage.save(
                context = context,
                reminders = allReminders,
                nextReminderId = nextId
            )
        }
    }

    // Refresh the visible lists when notification actions update saved reminders.
    DisposableEffect(context) {

        val preferences = context.getSharedPreferences(
            "sarathi_reminders",
            android.content.Context.MODE_PRIVATE
        )

        val listener =
            android.content.SharedPreferences.OnSharedPreferenceChangeListener {
                    _, key ->

                if (key == "reminders") {

                    val storedReminders =
                        ReminderStorage.load(context).reminders

                    val storedIds = storedReminders
                        .filter { it.group != "EVERYDAY" }
                        .map { it.id }
                        .toSet()

                    // Remove one-time reminders deleted by notification actions.
                    upcomingReminders.removeAll { reminder ->
                        reminder.id > 0 && reminder.id !in storedIds
                    }

                    overdueReminders.removeAll { reminder ->
                        reminder.id > 0 && reminder.id !in storedIds
                    }
                }
            }

        preferences.registerOnSharedPreferenceChangeListener(listener)

        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    // Restore alarms for reminders loaded from storage.
    LaunchedEffect(Unit) {

        savedReminderData.reminders.forEach { reminder ->

            when (reminder.group) {

                "UPCOMING" -> {
                    val trigger = reminder.triggerAtMillis

                    if (
                        trigger != null &&
                        trigger > System.currentTimeMillis()
                    ) {
                        ReminderNotificationHelper.scheduleAtTime(
                            context,
                            reminder.id,
                            reminder.title,
                            trigger
                        )
                    }
                }

                "EVERYDAY" -> {
                    ReminderNotificationHelper.scheduleDaily(
                        context,
                        reminder.id,
                        reminder.title,
                        reminder.hour,
                        reminder.minute
                    )
                }
            }
        }
    }

    // Move missed reminders to Overdue.
    LaunchedEffect(Unit) {

        while (true) {

            val currentTime = System.currentTimeMillis()

            val missedReminders = upcomingReminders.filter { reminder ->
                reminder.triggerAtMillis != null &&
                        reminder.triggerAtMillis <= currentTime
            }

            missedReminders.forEach { reminder ->

                upcomingReminders.remove(reminder)

                if (overdueReminders.none { it.id == reminder.id }) {
                    overdueReminders.add(reminder)
                }
            }

            delay(5_000)
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember {
        mutableStateOf<Pair<ReminderGroup, ReminderItem>?>(null)
    }

    var reminderTitle by remember { mutableStateOf("") }
    var reminderDate by remember { mutableStateOf("") }
    var reminderTime by remember { mutableStateOf("") }
    var repeatEveryDay by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf("") }

    var selectedDateMillis by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    var selectedHour by remember {
        mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }

    var selectedMinute by remember {
        mutableIntStateOf(Calendar.getInstance().get(Calendar.MINUTE))
    }

    var editingGroup by remember { mutableStateOf<ReminderGroup?>(null) }
    var editingIndex by remember { mutableIntStateOf(-1) }

    var isListening by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }

    var voiceStatus by remember {
        mutableStateOf("Starting microphone...")
    }

    val backgroundColor = Color(0xFFF7F5FF)
    val purpleColor = Color(0xFF7656C8)
    val textColor = Color(0xFF302A40)

    val manualFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textColor,
        unfocusedTextColor = textColor,
        focusedLabelColor = purpleColor,
        unfocusedLabelColor = Color(0xFF514960),
        focusedPlaceholderColor = Color(0xFF686174),
        unfocusedPlaceholderColor = Color(0xFF686174),
        focusedBorderColor = purpleColor,
        unfocusedBorderColor = Color(0xFF91899F),
        cursorColor = purpleColor
    )

    fun formatDate(millis: Long): String {
        return SimpleDateFormat(
            "EEE, MMM d, yyyy",
            Locale.getDefault()
        ).format(Date(millis))
    }

    fun formatTime(hour: Int, minute: Int): String {

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }

        return SimpleDateFormat(
            "h:mm a",
            Locale.getDefault()
        ).format(calendar.time)
    }

    // Load pending one-time reminders from backend.
    LaunchedEffect(Unit) {

        val userId = getOrCreateUserId(context)
        val result = ReminderRepository.getReminders(userId)

        result.onSuccess { apiReminders ->

            apiReminders
                .filter { it.status.equals("pending", ignoreCase = true) }
                .forEach { apiReminder ->

                    val backendId = apiReminder.reminderId
                    // Do not import a reminder already completed through its notification.
                    if (ReminderStorage.isBackendReminderRemoved(context, backendId)) {
                        return@forEach
                    }

                    val alreadyExists =
                        (upcomingReminders + overdueReminders + everydayReminders)
                            .any { it.backendReminderId == backendId }

                    if (!alreadyExists) {

                        val dateTime = try {
                            SimpleDateFormat(
                                "yyyy-MM-dd HH:mm",
                                Locale.US
                            ).apply {
                                timeZone = TimeZone.getTimeZone(
                                    apiReminder.timezone.ifBlank {
                                        "Asia/Kolkata"
                                    }
                                )
                            }.parse("${apiReminder.date} ${apiReminder.time}")
                        } catch (e: Exception) {
                            null
                        }

                        if (dateTime != null) {

                            val calendar = Calendar.getInstance().apply {
                                time = dateTime
                            }

                            val reminder = ReminderItem(
                                title = apiReminder.title,
                                date = formatDate(dateTime.time),
                                time = formatTime(
                                    calendar.get(Calendar.HOUR_OF_DAY),
                                    calendar.get(Calendar.MINUTE)
                                ),
                                id = nextReminderId++,
                                triggerAtMillis = dateTime.time,
                                hour = calendar.get(Calendar.HOUR_OF_DAY),
                                minute = calendar.get(Calendar.MINUTE),
                                backendReminderId = backendId
                            )

                            if (dateTime.time <= System.currentTimeMillis()) {
                                overdueReminders.add(reminder)
                            } else {
                                upcomingReminders.add(reminder)

                                ReminderNotificationHelper.scheduleAtTime(
                                    context = context,
                                    id = reminder.id,
                                    title = reminder.title,
                                    triggerAt = dateTime.time
                                )
                            }
                        }
                    }
                }

        }.onFailure { error ->
            android.util.Log.e(
                "SarathiReminder",
                "Failed to load backend reminders",
                error
            )
        }
    }

    fun getList(group: ReminderGroup): MutableList<ReminderItem> {
        return when (group) {
            ReminderGroup.UPCOMING -> upcomingReminders
            ReminderGroup.OVERDUE -> overdueReminders
            ReminderGroup.EVERYDAY -> everydayReminders
        }
    }

    fun deleteReminder(group: ReminderGroup, index: Int) {
        val list = getList(group)

        if (index in list.indices) {
            pendingDelete = group to list[index]
        }
    }

    fun stopEverydayReminder(index: Int) {

        if (index in everydayReminders.indices) {

            val reminder = everydayReminders[index]

            ReminderNotificationHelper.cancel(
                context,
                reminder.id
            )

            everydayReminders.removeAt(index)
        }
    }

    fun openEditDialog(group: ReminderGroup, index: Int) {

        val list = getList(group)

        if (index in list.indices) {

            val reminder = list[index]

            reminderTitle = reminder.title
            reminderDate = reminder.date
            reminderTime = reminder.time

            repeatEveryDay = group == ReminderGroup.EVERYDAY

            selectedDateMillis =
                reminder.triggerAtMillis ?: System.currentTimeMillis()

            selectedHour = reminder.hour
            selectedMinute = reminder.minute

            saveError = ""
            editingGroup = group
            editingIndex = index

            showAddDialog = true
        }
    }

    fun saveReminder() {

        if (
            reminderTitle.isBlank() ||
            reminderTime.isBlank() ||
            (!repeatEveryDay && reminderDate.isBlank())
        ) {
            saveError = "Please enter all reminder details."
            return
        }

        val calendar = Calendar.getInstance()

        calendar.timeInMillis = selectedDateMillis
        calendar.set(Calendar.HOUR_OF_DAY, selectedHour)
        calendar.set(Calendar.MINUTE, selectedMinute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val triggerAt = calendar.timeInMillis

        if (!repeatEveryDay && triggerAt <= System.currentTimeMillis()) {
            saveError = "Please select a future date and time."
            return
        }

        val oldGroup = editingGroup
        val oldIndex = editingIndex

        val oldReminder = if (
            oldGroup != null &&
            oldIndex in getList(oldGroup).indices
        ) {
            getList(oldGroup)[oldIndex]
        } else {
            null
        }

        val reminderId = oldReminder?.id ?: nextReminderId++

        if (oldReminder != null) {
            ReminderNotificationHelper.cancel(context, oldReminder.id)
            getList(oldGroup!!).removeAt(oldIndex)
        }

        val updatedReminder = ReminderItem(
            title = reminderTitle.trim(),
            date = if (repeatEveryDay) {
                "Every day"
            } else {
                formatDate(triggerAt)
            },
            time = formatTime(selectedHour, selectedMinute),
            id = reminderId,
            triggerAtMillis = if (repeatEveryDay) null else triggerAt,
            hour = selectedHour,
            minute = selectedMinute,
            backendReminderId = oldReminder?.backendReminderId
        )

        if (repeatEveryDay) {

            everydayReminders.add(updatedReminder)

            ReminderNotificationHelper.scheduleDaily(
                context = context,
                id = reminderId,
                title = updatedReminder.title,
                hour = selectedHour,
                minute = selectedMinute
            )

        } else {

            upcomingReminders.add(updatedReminder)

            ReminderNotificationHelper.scheduleAtTime(
                context = context,
                id = reminderId,
                title = updatedReminder.title,
                triggerAt = triggerAt
            )

            // Backend synchronization for one-time reminders.
            val userId = getOrCreateUserId(context)

            val apiDateFormat = SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.US
            ).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }

            val apiTimeFormat = SimpleDateFormat(
                "HH:mm",
                Locale.US
            ).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }

            val dateForApi = apiDateFormat.format(triggerAt)
            val timeForApi = apiTimeFormat.format(triggerAt)

            scope.launch {

                val existingBackendId = oldReminder?.backendReminderId

                val result = if (existingBackendId != null) {

                    ReminderRepository.updateReminder(
                        userId = userId,
                        reminderId = existingBackendId,
                        request = UpdateReminderRequest(
                            title = updatedReminder.title,
                            date = dateForApi,
                            time = timeForApi,
                            timezone = "Asia/Kolkata",
                            confirmed = true
                        )
                    )

                } else {

                    ReminderRepository.createReminder(
                        userId = userId,
                        request = CreateReminderRequest(
                            title = updatedReminder.title,
                            date = dateForApi,
                            time = timeForApi,
                            timezone = "Asia/Kolkata",
                            confirmed = true
                        )
                    )
                }

                result.onSuccess { apiReminder ->

                    updatedReminder.backendReminderId = apiReminder.reminderId

                    android.util.Log.d(
                        "SarathiReminder",
                        "Backend reminder synchronized: ${apiReminder.reminderId}"
                    )

                }.onFailure { error ->

                    android.util.Log.e(
                        "SarathiReminder",
                        "Backend synchronization failed",
                        error
                    )

                    Toast.makeText(
                        context,
                        "Reminder saved on this device, but cloud sync failed.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        showAddDialog = false
        editingGroup = null
        editingIndex = -1
        repeatEveryDay = false
        reminderTitle = ""
        reminderDate = ""
        reminderTime = ""
        saveError = ""
    }

    // Speech recognition.
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    val speechIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {

            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )

            putExtra(
                RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                true
            )

            if (android.os.Build.VERSION.SDK_INT >= 34) {

                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,
                    RecognizerIntent.LANGUAGE_SWITCH_BALANCED
                )

                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,
                    arrayListOf("en-IN", "hi-IN", "bn-IN")
                )
            }
        }
    }

    DisposableEffect(speechRecognizer) {

        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceStatus = "Listening... Speak now"
                }

                override fun onBeginningOfSpeech() {
                    voiceStatus = "I'm listening..."
                }

                override fun onEndOfSpeech() {
                    isListening = false
                    voiceStatus = "Processing your words..."
                }

                override fun onResults(results: Bundle?) {

                    isListening = false

                    recognizedText = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull() ?: ""

                    voiceStatus = if (recognizedText.isNotBlank()) {
                        "Your reminder was heard!"
                    } else {
                        "I couldn't hear you. Please try again."
                    }
                }

                override fun onError(error: Int) {

                    isListening = false

                    voiceStatus = when (error) {

                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "I couldn't hear you. Please try again."

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required."

                        else ->
                            "Something went wrong. Please try again."
                    }
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onPartialResults(partialResults: Bundle?) {}
            }
        )

        onDispose {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
    }

    val speechPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {

                if (speechRecognizer != null) {
                    recognizedText = ""
                    speechRecognizer.startListening(speechIntent)
                } else {
                    voiceStatus = "Speech recognition is unavailable."
                }

            } else {
                voiceStatus = "Please allow microphone permission."
            }
        }

    val startVoiceRecognition: () -> Unit = {

        if (speechRecognizer == null) {

            voiceStatus = "Speech recognition is unavailable."

        } else {

            val permissionGranted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

            if (permissionGranted) {

                recognizedText = ""
                voiceStatus = "Starting microphone..."

                speechRecognizer.startListening(speechIntent)

            } else {

                speechPermissionLauncher.launch(
                    Manifest.permission.RECORD_AUDIO
                )
            }
        }
    }

    LaunchedEffect(showVoiceDialog) {

        if (showVoiceDialog) {
            startVoiceRecognition()
        } else {
            speechRecognizer?.cancel()
            isListening = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(20.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Text(
                text = "My Reminders",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            TextButton(onClick = onBackClick) {
                Text(
                    "Back",
                    color = purpleColor,
                    fontSize = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "How would you like to create a reminder?",
            fontSize = 15.sp,
            color = Color(0xFF777184)
        )

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Card(
                modifier = Modifier
                    .weight(1.35f)
                    .height(165.dp),
                onClick = {
                    recognizedText = ""
                    voiceStatus = "Starting microphone..."
                    showVoiceDialog = true
                },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = purpleColor
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 5.dp
                )
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(
                                Color.White.copy(alpha = 0.2f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🎙", fontSize = 38.sp)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Speak",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Text(
                        text = "Create by voice",
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }

            Card(
                modifier = Modifier
                    .weight(0.85f)
                    .height(145.dp),
                onClick = {

                    reminderTitle = ""
                    reminderDate = formatDate(System.currentTimeMillis())
                    reminderTime = ""
                    repeatEveryDay = false

                    selectedDateMillis = System.currentTimeMillis()

                    val calendar = Calendar.getInstance()

                    selectedHour = calendar.get(Calendar.HOUR_OF_DAY)
                    selectedMinute = calendar.get(Calendar.MINUTE)

                    editingGroup = null
                    editingIndex = -1
                    saveError = ""

                    showAddDialog = true
                },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 3.dp
                )
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                Color(0xFFF0EAFE),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "+",
                            fontSize = 32.sp,
                            color = purpleColor
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Add Manually",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            item {
                ReminderSection(
                    title = "Upcoming",
                    reminders = upcomingReminders,
                    accentColor = purpleColor,
                    textColor = textColor,
                    isEveryday = false,
                    onEdit = {
                        openEditDialog(ReminderGroup.UPCOMING, it)
                    },
                    onDelete = {
                        deleteReminder(ReminderGroup.UPCOMING, it)
                    }
                )
            }

            item {
                ReminderSection(
                    title = "Overdue",
                    reminders = overdueReminders,
                    accentColor = Color(0xFFD16B62),
                    textColor = textColor,
                    isEveryday = false,
                    onEdit = {
                        openEditDialog(ReminderGroup.OVERDUE, it)
                    },
                    onDelete = {
                        deleteReminder(ReminderGroup.OVERDUE, it)
                    }
                )
            }

            item {
                ReminderSection(
                    title = "Everyday",
                    reminders = everydayReminders,
                    accentColor = Color(0xFF57977B),
                    textColor = textColor,
                    isEveryday = true,
                    onEdit = {
                        openEditDialog(ReminderGroup.EVERYDAY, it)
                    },
                    onDelete = {
                        stopEverydayReminder(it)
                    }
                )
            }
        }
    }

    // Voice reminder window.
    if (showVoiceDialog) {

        Dialog(
            onDismissRequest = {
                showVoiceDialog = false
            }
        ) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(
                    containerColor = backgroundColor
                )
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                showVoiceDialog = false
                            }
                        ) {
                            Text("Close", color = purpleColor)
                        }
                    }

                    Text(
                        text = "Create by Voice",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Just tell Sarathi what you want to remember.",
                        fontSize = 15.sp,
                        color = Color(0xFF777184),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Box(
                        modifier = Modifier
                            .size(155.dp)
                            .background(
                                Color(0xFFE9DFFF),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .background(
                                    purpleColor,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎙", fontSize = 58.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            if (isListening) {
                                speechRecognizer?.stopListening()
                                isListening = false
                            }
                        },
                        enabled = isListening,
                        modifier = Modifier.size(68.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD16B62),
                            disabledContainerColor = Color(0xFFBDB6CB)
                        )
                    ) {
                        Text("■", fontSize = 27.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = voiceStatus,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )

                    if (recognizedText.isNotBlank()) {

                        Spacer(modifier = Modifier.height(16.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {

                            Text(
                                text = recognizedText,
                                modifier = Modifier.padding(16.dp),
                                fontSize = 17.sp,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {

                            OutlinedButton(
                                onClick = {
                                    startVoiceRecognition()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    "Try Again",
                                    color = purpleColor
                                )
                            }

                            Button(
                                onClick = {

                                    val dailyKeywords = listOf(
                                        "every day",
                                        "everyday",
                                        "daily",
                                        "roz",
                                        "har din",
                                        "har roz",
                                        "pratidin",
                                        "roj",
                                        "রোজ",
                                        "প্রতিদিন",
                                        "প্রতি দিন",
                                        "रोज",
                                        "हर दिन",
                                        "प्रतिदिन"
                                    )

                                    val isDaily = dailyKeywords.any {
                                        recognizedText.contains(
                                            it,
                                            ignoreCase = true
                                        )
                                    }

                                    val newReminder = ReminderItem(
                                        title = recognizedText.trim(),
                                        date = if (isDaily) {
                                            "Every day"
                                        } else {
                                            "Date not set"
                                        },
                                        time = "Time not set",
                                        id = nextReminderId++
                                    )

                                    if (isDaily) {
                                        everydayReminders.add(newReminder)
                                    } else {
                                        upcomingReminders.add(newReminder)
                                    }

                                    showVoiceDialog = false
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = purpleColor
                                )
                            ) {
                                Text("Done")
                            }
                        }

                    } else {

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "Speak naturally. Sarathi is listening.",
                            fontSize = 14.sp,
                            color = purpleColor,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "English • हिंदी • বাংলা",
                        fontSize = 14.sp,
                        color = purpleColor
                    )
                }
            }
        }
    }

    // Create / Edit reminder dialog.
    if (showAddDialog) {

        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingGroup = null
                editingIndex = -1
                repeatEveryDay = false
                saveError = ""
            },

            title = {
                Text(
                    text = if (editingGroup != null) {
                        "Edit Reminder"
                    } else {
                        "Create Reminder"
                    },
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            },

            text = {
                Column {

                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = {
                            reminderTitle = it
                        },
                        label = {
                            Text("Reminder title")
                        },
                        placeholder = {
                            Text("What should we remind you about?")
                        },
                        singleLine = true,
                        colors = manualFieldColors
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Reminder date",
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    OutlinedButton(
                        onClick = {

                            val calendar = Calendar.getInstance()
                            calendar.timeInMillis = selectedDateMillis

                            DatePickerDialog(
                                context,
                                { _, year, month, day ->

                                    val selected = Calendar.getInstance()

                                    selected.set(
                                        year,
                                        month,
                                        day,
                                        0,
                                        0,
                                        0
                                    )

                                    selected.set(
                                        Calendar.MILLISECOND,
                                        0
                                    )

                                    selectedDateMillis = selected.timeInMillis
                                    reminderDate = formatDate(selectedDateMillis)
                                    saveError = ""
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).apply {
                                datePicker.minDate = System.currentTimeMillis()
                            }.show()
                        },
                        enabled = !repeatEveryDay,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {

                        Text(
                            text = if (repeatEveryDay) {
                                "Every day"
                            } else if (reminderDate.isNotBlank()) {
                                reminderDate
                            } else {
                                "Choose date"
                            },
                            color = textColor
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Reminder time",
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    OutlinedButton(
                        onClick = {

                            TimePickerDialog(
                                context,
                                { _, hour, minute ->

                                    selectedHour = hour
                                    selectedMinute = minute

                                    reminderTime = formatTime(
                                        hour,
                                        minute
                                    )

                                    saveError = ""
                                },
                                selectedHour,
                                selectedMinute,
                                false
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {

                        Text(
                            text = if (reminderTime.isNotBlank()) {
                                reminderTime
                            } else {
                                "Choose time"
                            },
                            color = textColor
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Checkbox(
                            checked = repeatEveryDay,
                            onCheckedChange = { checked ->

                                repeatEveryDay = checked

                                reminderDate = if (checked) {
                                    "Every day"
                                } else {
                                    formatDate(selectedDateMillis)
                                }

                                saveError = ""
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = purpleColor
                            )
                        )

                        Text(
                            text = "Repeat every day",
                            fontSize = 15.sp,
                            color = textColor
                        )
                    }

                    if (saveError.isNotBlank()) {

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = saveError,
                            color = Color(0xFFC45151),
                            fontSize = 13.sp
                        )
                    }
                }
            },

            confirmButton = {
                Button(
                    onClick = {
                        saveReminder()
                    },
                    enabled = reminderTitle.isNotBlank() &&
                            reminderTime.isNotBlank() &&
                            (repeatEveryDay || reminderDate.isNotBlank()) &&
                            (repeatEveryDay || run {
                                val calendar = Calendar.getInstance().apply {
                                    timeInMillis = selectedDateMillis
                                    set(Calendar.HOUR_OF_DAY, selectedHour)
                                    set(Calendar.MINUTE, selectedMinute)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                calendar.timeInMillis > System.currentTimeMillis()
                            }),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = purpleColor
                    )
                ) {
                    Text(
                        if (editingGroup != null) {
                            "Save Changes"
                        } else {
                            "Save Reminder"
                        }
                    )
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        editingGroup = null
                        editingIndex = -1
                        repeatEveryDay = false
                        saveError = ""
                    }
                ) {
                    Text(
                        "Cancel",
                        color = purpleColor
                    )
                }
            },

            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp)
        )
    }

    // Delete reminder confirmation dialog.
    if (pendingDelete != null) {

        AlertDialog(
            onDismissRequest = {
                pendingDelete = null
            },

            title = {
                Text(
                    text = "Delete Reminder?",
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
            },

            text = {
                Text(
                    text = "Are you sure you want to delete this reminder?",
                    color = textColor
                )
            },

            confirmButton = {
                TextButton(
                    onClick = {

                        val target = pendingDelete

                        if (target != null) {

                            val (group, reminder) = target
                            val userId = getOrCreateUserId(context)

                            scope.launch {

                                val backendId = reminder.backendReminderId

                                val result = if (backendId != null) {
                                    ReminderRepository.deleteReminder(
                                        userId,
                                        backendId
                                    )
                                } else {
                                    Result.success("")
                                }

                                result.onSuccess {

                                    ReminderNotificationHelper.cancel(
                                        context,
                                        reminder.id
                                    )

                                    val list = getList(group)

                                    val index = list.indexOfFirst {
                                        it.id == reminder.id
                                    }

                                    if (index >= 0) {
                                        list.removeAt(index)
                                    }

                                    Toast.makeText(
                                        context,
                                        "Reminder deleted",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                }.onFailure {

                                    Toast.makeText(
                                        context,
                                        "Could not delete reminder. Please try again.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }

                                pendingDelete = null
                            }
                        }
                    }
                ) {
                    Text(
                        "Delete",
                        color = Color(0xFFC45151)
                    )
                }
            },

            dismissButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                    }
                ) {
                    Text(
                        "Cancel",
                        color = purpleColor
                    )
                }
            },

            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp)
        )
    }
}

@Composable
private fun ReminderSection(
    title: String,
    reminders: List<ReminderItem>,
    accentColor: Color,
    textColor: Color,
    isEveryday: Boolean,
    onEdit: (Int) -> Unit,
    onDelete: (Int) -> Unit
) {

    Column {

        Text(
            text = title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (reminders.isEmpty()) {

            Text(
                text = "No reminders here",
                fontSize = 14.sp,
                color = Color(0xFF777184)
            )
        }

        reminders.forEachIndexed { index, reminder ->

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = 2.dp
                )
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {

                            Text(
                                text = reminder.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "${reminder.date} • ${reminder.time}",
                                fontSize = 14.sp,
                                color = Color(0xFF514960)
                            )
                        }

                        Text(
                            text = "●",
                            color = accentColor,
                            fontSize = 22.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        if (isEveryday) {

                            TextButton(
                                onClick = {
                                    onDelete(index)
                                }
                            ) {
                                Text(
                                    text = "Stop",
                                    color = Color(0xFFD16B62),
                                    fontSize = 13.sp
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                onEdit(index)
                            }
                        ) {
                            Text(
                                text = "Edit",
                                color = Color(0xFF7656C8),
                                fontSize = 13.sp
                            )
                        }

                        TextButton(
                            onClick = {
                                onDelete(index)
                            }
                        ) {
                            Text(
                                text = "Delete",
                                color = Color(0xFFC45151),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
