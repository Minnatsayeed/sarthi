
package com.sarthi.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.WindowManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class ScreenCaptureService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        const val ACTION_STOP =
            "com.sarthi.app.STOP_SCREEN_SHARING"

        private const val CHANNEL_ID = "sarathi_screen_capture"
        private const val NOTIFICATION_ID = 1001

        private const val TAG = "SarathiLiveScreen"

        private const val MAX_FRAME_WIDTH = 720
        private const val JPEG_QUALITY = 80
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null

    private var ttsReady = false
    private var recognizerReady = false
    private var isStopping = false
    private var isSpeaking = false
    private var isProcessing = false

    private var latestFrame: ByteArray? = null

    private var preferredLanguage = "English"

    private val uploadScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val analysisInProgress = AtomicBoolean(false)

    private val mainHandler = Handler(android.os.Looper.getMainLooper())

    private val projectionCallback =
        object : MediaProjection.Callback() {
            override fun onStop() {
                stopSession("stopped")
            }
        }

    override fun onCreate() {
        super.onCreate()

        textToSpeech = TextToSpeech(this, this)

        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSession("stopped")
            return START_NOT_STICKY
        }

        val resultCode =
            intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0

        val resultData =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent?.getParcelableExtra(
                    EXTRA_RESULT_DATA,
                    Intent::class.java
                )
            } else {
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra(EXTRA_RESULT_DATA)
            }

        if (resultData == null || resultCode == 0) {
            stopSession("error")
            return START_NOT_STICKY
        }

        try {
            isStopping = false

            startForegroundSafely()

            val manager = getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager

            mediaProjection =
                manager.getMediaProjection(resultCode, resultData)

            val projection = mediaProjection
                ?: throw IllegalStateException(
                    "Screen capture permission unavailable"
                )

            projection.registerCallback(
                projectionCallback,
                mainHandler
            )

            startScreenCapture(projection)
            loadLanguageAndStartListening()

            updateStatus("active")

        } catch (e: Exception) {
            Log.e(TAG, "Unable to start live session", e)
            stopSession("error")
        }

        return START_NOT_STICKY
    }

    private fun startForegroundSafely() {
        val notification = createNotification()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sarathi live screen assistance",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description =
                "Notification shown while Sarathi shares your screen"

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val stopIntent = Intent(
            this,
            ScreenCaptureService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            1002,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val builder =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }

        return builder
            .setContentTitle("Sarathi live assistance")
            .setContentText(
                "Screen sharing and voice listening are active"
            )
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop sharing",
                stopPendingIntent
            )
            .build()
    }

    private fun startScreenCapture(
        projection: MediaProjection
    ) {
        val metrics = resources.displayMetrics

        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val density = metrics.densityDpi

        frameThread = HandlerThread(
            "SarathiScreenFrames"
        ).apply {
            start()
        }

        frameHandler = Handler(frameThread!!.looper)

        imageReader = ImageReader.newInstance(
            screenWidth,
            screenHeight,
            PixelFormat.RGBA_8888,
            2
        )

        imageReader?.setOnImageAvailableListener(
            { reader ->
                var image: Image? = null

                try {
                    image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener

                    val jpeg = convertImageToJpeg(image)

                    if (jpeg != null && !isStopping) {
                        synchronized(this) {
                            latestFrame = jpeg
                        }
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "Frame processing failed", e)
                } finally {
                    image?.close()
                }
            },
            frameHandler
        )

        virtualDisplay = projection.createVirtualDisplay(
            "SarathiLiveScreen",
            screenWidth,
            screenHeight,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            frameHandler
        )
    }

    private fun convertImageToJpeg(image: Image): ByteArray? {
        val plane = image.planes[0]
        val buffer = plane.buffer

        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride

        val width = image.width
        val height = image.height

        val rowPadding =
            rowStride - pixelStride * width

        val paddedWidth =
            width + rowPadding / pixelStride

        val bitmap = Bitmap.createBitmap(
            paddedWidth,
            height,
            Bitmap.Config.ARGB_8888
        )

        bitmap.copyPixelsFromBuffer(buffer)

        val cropped = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            width,
            height
        )

        bitmap.recycle()

        val scaled = if (width > MAX_FRAME_WIDTH) {
            val newHeight =
                (height * MAX_FRAME_WIDTH.toFloat() / width).toInt()

            Bitmap.createScaledBitmap(
                cropped,
                MAX_FRAME_WIDTH,
                newHeight,
                true
            ).also {
                cropped.recycle()
            }
        } else {
            cropped
        }

        val output = ByteArrayOutputStream()

        scaled.compress(
            Bitmap.CompressFormat.JPEG,
            JPEG_QUALITY,
            output
        )

        scaled.recycle()

        return output.toByteArray()
    }

    private fun loadLanguageAndStartListening() {
        uploadScope.launch {
            try {
                val userId = getOrCreateUserId(this@ScreenCaptureService)

                val saved = ChatRepository()
                    .getUserPreferences(userId)

                preferredLanguage =
                    saved.preferred_language

            } catch (e: Exception) {
                Log.e(TAG, "Using default speech language", e)
            }

            mainHandler.post {
                configureSpeechLanguage()
                startListening()
            }
        }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "Text to speech initialization failed")
            return
        }

        ttsReady = true

        textToSpeech?.language = languageLocale()
    }

    private fun languageLocale(): Locale {
        return when (preferredLanguage.lowercase()) {
            "hindi" -> Locale.forLanguageTag("hi-IN")
            "bengali" -> Locale.forLanguageTag("bn-IN")
            else -> Locale.forLanguageTag("en-IN")
        }
    }

    private fun configureSpeechLanguage() {
        val locale = languageLocale()

        try {
            speechRecognizer?.destroy()
            speechRecognizer = null

            if (SpeechRecognizer.isRecognitionAvailable(this)) {
                speechRecognizer =
                    SpeechRecognizer.createSpeechRecognizer(this)

                speechRecognizer?.setRecognitionListener(
                    recognitionListener
                )

                recognizerReady = true
            }

            textToSpeech?.language = locale

        } catch (e: Exception) {
            Log.e(TAG, "Speech setup failed", e)
        }
    }

    private val recognitionListener =
        object : RecognitionListener {

            override fun onReadyForSpeech(params: android.os.Bundle?) {
                Log.d(TAG, "Listening for a question")
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                Log.e(TAG, "Speech recognition error: $error")

                if (!isStopping && !isSpeaking && !isProcessing) {
                    mainHandler.postDelayed(
                        { startListening() },
                        1200
                    )
                }
            }

            override fun onResults(results: android.os.Bundle?) {
                val spokenText =
                    results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        ?.trim()

                if (!spokenText.isNullOrBlank()) {
                    handleSpokenQuestion(spokenText)
                } else {
                    startListening()
                }
            }

            override fun onPartialResults(
                partialResults: android.os.Bundle?
            ) {}

            override fun onEvent(
                eventType: Int,
                params: android.os.Bundle?
            ) {}
        }

    private fun startListening() {
        if (
            isStopping ||
            isSpeaking ||
            isProcessing ||
            !recognizerReady ||
            speechRecognizer == null
        ) {
            return
        }

        try {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    languageLocale().toLanguageTag()
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    languageLocale().toLanguageTag()
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    1
                )
            }

            speechRecognizer?.startListening(intent)

        } catch (e: Exception) {
            Log.e(TAG, "Could not start listening", e)

            mainHandler.postDelayed(
                { startListening() },
                1500
            )
        }
    }

    private fun handleSpokenQuestion(question: String) {
        if (isStopping || isProcessing) return

        isProcessing = true

        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }

        val frame = synchronized(this) {
            latestFrame?.copyOf()
        }

        if (frame == null) {
            isProcessing = false

            speakResponse(
                "I cannot see the screen yet. Please wait a moment and try again."
            )
            return
        }

        if (!analysisInProgress.compareAndSet(false, true)) {
            isProcessing = false
            return
        }

        uploadScope.launch {
            try {
                val userId =
                    getOrCreateUserId(this@ScreenCaptureService)

                val conversationPreferences =
                    getSharedPreferences(
                        "sarathi_prefs",
                        Context.MODE_PRIVATE
                    )

                var conversationId =
                    conversationPreferences.getString(
                        "conversation_id",
                        null
                    )

                if (conversationId.isNullOrBlank()) {
                    conversationId = UUID.randomUUID().toString()

                    conversationPreferences.edit()
                        .putString(
                            "conversation_id",
                            conversationId
                        )
                        .apply()
                }

                val response = ChatRepository().analyzeScreen(
                    userId = userId,
                    conversationId = conversationId,
                    imageBytes = frame,
                    message = question
                )

                mainHandler.post {
                    isProcessing = false
                    speakResponse(response.reply)
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(TAG, "Screen analysis failed", e)

                mainHandler.post {
                    isProcessing = false

                    speakResponse(
                        "Sorry, I could not analyze the screen. Please try again."
                    )
                }

            } finally {
                analysisInProgress.set(false)
            }
        }
    }

    private fun speakResponse(message: String) {
        if (isStopping) return

        if (!ttsReady || textToSpeech == null) {
            isProcessing = false
            mainHandler.postDelayed(
                { startListening() },
                1000
            )
            return
        }

        isSpeaking = true

        textToSpeech?.setOnUtteranceProgressListener(
            object : android.speech.tts.UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        isSpeaking = false
                        isProcessing = false
                        startListening()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        isSpeaking = false
                        isProcessing = false
                        startListening()
                    }
                }
            }
        )

        textToSpeech?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "sarathi_screen_reply"
        )
    }

    private fun updateStatus(status: String) {
        getSharedPreferences(
            "sarathi_prefs",
            Context.MODE_PRIVATE
        ).edit()
            .putString("screen_sharing_status", status)
            .apply()

        val intent = Intent(
            "com.sarthi.app.SCREEN_SHARING_STATUS"
        ).apply {
            setPackage(packageName)
            putExtra("screen_sharing_status", status)
        }

        sendBroadcast(intent)
    }

    private fun stopSession(status: String) {
        if (isStopping) return

        isStopping = true

        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }

        speechRecognizer = null
        recognizerReady = false

        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }

        textToSpeech = null

        try {
            imageReader?.setOnImageAvailableListener(null, null)
            virtualDisplay?.release()
            imageReader?.close()

            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Capture cleanup error", e)
        }

        virtualDisplay = null
        imageReader = null
        mediaProjection = null

        frameThread?.quitSafely()
        frameThread = null
        frameHandler = null

        synchronized(this) {
            latestFrame = null
        }

        uploadScope.cancel()

        updateStatus(status)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }

        stopSelf()
    }

    override fun onDestroy() {
        if (!isStopping) {
            stopSession("stopped")
        }

        super.onDestroy()
    }
}
