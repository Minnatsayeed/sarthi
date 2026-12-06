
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
import com.sarthi.app.ui.home.HomeScreen
import com.sarthi.app.ui.onboarding.GetStartedScreen
import com.sarthi.app.ui.reminders.RemindersScreen
import com.sarthi.app.ui.theme.SarthiTheme
import kotlinx.coroutines.delay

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

                var screenSharingStatus by remember {
                    mutableStateOf(
                        preferences.getString(
                            SCREEN_STATUS_EXTRA,
                            "idle"
                        ) ?: "idle"
                    )
                }

                DisposableEffect(Unit) {

                    val screenStatusReceiver = object : BroadcastReceiver() {
                        override fun onReceive(
                            context: Context?,
                            intent: Intent?
                        ) {
                            val newStatus = intent?.getStringExtra(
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

                    screenSharingStatus = preferences.getString(
                        SCREEN_STATUS_EXTRA,
                        "idle"
                    ) ?: "idle"

                    onDispose {
                        unregisterReceiver(screenStatusReceiver)
                    }
                }

                // Keep active status visible.
                // Automatically remove stopped, denied and error messages
                // after five minutes.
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
                        contract = ActivityResultContracts.RequestPermission()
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
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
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
                    getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                            as MediaProjectionManager

                val screenCaptureLauncher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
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

                var initialVoiceMessage by remember {
                    mutableStateOf<String?>(null)
                }

                BackHandler(
                    enabled = showChat || showReminders
                ) {
                    if (showChat) {
                        showChat = false
                        initialVoiceMessage = null
                    } else if (showReminders) {
                        showReminders = false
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

                    else -> {
                        HomeScreen(
                            onTalkClick = {
                                // Voice mode opens inside HomeScreen.
                            },

                            onScreenShareClick = {
                                val captureIntent =
                                    if (
                                        Build.VERSION.SDK_INT >=
                                        Build.VERSION_CODES.UPSIDE_DOWN_CAKE
                                    ) {
                                        mediaProjectionManager
                                            .createScreenCaptureIntent(
                                                MediaProjectionConfig
                                                    .createConfigForDefaultDisplay()
                                            )
                                    } else {
                                        mediaProjectionManager
                                            .createScreenCaptureIntent()
                                    }

                                screenCaptureLauncher.launch(
                                    captureIntent
                                )
                            },

                            onRemindersClick = {
                                showReminders = true
                            },

                            onVoiceMessageReady = { spokenText ->
                                initialVoiceMessage = spokenText
                                showChat = true
                            },

                            screenSharingStatus = screenSharingStatus
                        )
                    }
                }
            }
        }
    }
}
