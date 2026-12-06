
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
import android.util.DisplayMetrics
import android.util.Log
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ScreenCaptureService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var frameThread: HandlerThread? = null
    private var frameHandler: Handler? = null
    private var projectionCallback: MediaProjection.Callback? = null

    private var lastFrameProcessedAt = 0L
    private var isStopping = false

    private val uploadScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val isAnalysisInProgress = AtomicBoolean(false)

    companion object {
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        const val ACTION_STOP =
            "com.sarthi.app.STOP_SCREEN_SHARING"

        private const val SCREEN_STATUS_ACTION =
            "com.sarthi.app.SCREEN_SHARING_STATUS"

        private const val SCREEN_STATUS_EXTRA =
            "screen_sharing_status"

        const val SCREEN_ANALYSIS_ACTION =
            "com.sarthi.app.SCREEN_ANALYSIS_RESULT"

        const val SCREEN_ANALYSIS_REPLY_EXTRA =
            "screen_analysis_reply"

        private const val CHANNEL_ID =
            "sarathi_screen_capture"

        private const val NOTIFICATION_ID = 1001

        private const val JPEG_QUALITY = 80
        private const val MAX_FRAME_WIDTH = 720
        private const val FRAME_INTERVAL_MS = 2000L

        private const val SCREEN_ANALYSIS_MESSAGE =
            "Please guide me through what is shown on my screen. " +
                    "Give me one simple step at a time."
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopScreenCapture("stopped")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            isStopping = false

            createNotificationChannel()

            val notification = createNotification()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(
                    NOTIFICATION_ID,
                    notification
                )
            }

            val resultCode =
                intent?.getIntExtra(EXTRA_RESULT_CODE, 0)
                    ?: throw IllegalStateException(
                        "Screen capture permission result is missing"
                    )

            @Suppress("DEPRECATION")
            val resultData: Intent? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(
                        EXTRA_RESULT_DATA,
                        Intent::class.java
                    )
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }

            if (resultData == null) {
                throw IllegalStateException(
                    "Screen capture permission data is missing"
                )
            }

            val projectionManager =
                getSystemService(
                    Context.MEDIA_PROJECTION_SERVICE
                ) as MediaProjectionManager

            mediaProjection =
                projectionManager.getMediaProjection(
                    resultCode,
                    resultData
                )

            if (mediaProjection == null) {
                throw IllegalStateException(
                    "Unable to create MediaProjection"
                )
            }

            startScreenCapture()

            if (virtualDisplay == null) {
                throw IllegalStateException(
                    "Unable to create virtual display"
                )
            }

            updateScreenSharingStatus("active")

        } catch (exception: Exception) {
            Log.e(
                "ScreenCaptureService",
                "Screen capture startup failed",
                exception
            )

            updateScreenSharingStatus("error")
            stopScreenCapture(null)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sarathi Screen Sharing",
                NotificationManager.IMPORTANCE_LOW
            )

            channel.description =
                "Notification shown while Sarathi is viewing your screen"

            val manager =
                getSystemService(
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
            .setContentTitle("Sarathi screen sharing")
            .setContentText("Sarathi is viewing your screen")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "Stop sharing",
                stopPendingIntent
            )
            .build()
    }

    private fun updateScreenSharingStatus(status: String) {

        getSharedPreferences(
            "sarathi_prefs",
            Context.MODE_PRIVATE
        ).edit()
            .putString("screen_sharing_status", status)
            .apply()

        val statusIntent = Intent(
            SCREEN_STATUS_ACTION
        ).apply {
            setPackage(packageName)
            putExtra(SCREEN_STATUS_EXTRA, status)
        }

        sendBroadcast(statusIntent)
    }

    private fun startScreenCapture() {

        val metrics = DisplayMetrics()

        @Suppress("DEPRECATION")
        val windowManager =
            getSystemService(Context.WINDOW_SERVICE)
                    as android.view.WindowManager

        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(metrics)

        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val screenDensity = metrics.densityDpi

        if (screenWidth <= 0 || screenHeight <= 0) {
            throw IllegalStateException(
                "Invalid screen dimensions"
            )
        }

        frameThread = HandlerThread(
            "SarathiScreenCaptureThread"
        ).apply {
            start()
        }

        frameHandler = Handler(
            frameThread!!.looper
        )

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
                    image = reader.acquireLatestImage()
                        ?: return@setOnImageAvailableListener

                    val currentTime =
                        android.os.SystemClock.elapsedRealtime()

                    if (
                        currentTime - lastFrameProcessedAt <
                        FRAME_INTERVAL_MS
                    ) {
                        return@setOnImageAvailableListener
                    }

                    lastFrameProcessedAt = currentTime

                    val imageBytes =
                        convertImageToJpeg(image)
                            ?: return@setOnImageAvailableListener

                    uploadFrameForAnalysis(imageBytes)

                } catch (exception: Exception) {
                    Log.e(
                        "ScreenCaptureService",
                        "Frame processing failed",
                        exception
                    )
                } finally {
                    image?.close()
                }

            },
            frameHandler
        )

        projectionCallback =
            object : MediaProjection.Callback() {

                override fun onStop() {
                    Log.d(
                        "ScreenCaptureService",
                        "MediaProjection stopped"
                    )

                    if (!isStopping) {
                        stopScreenCapture("stopped")
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                }
            }

        mediaProjection?.registerCallback(
            projectionCallback!!,
            frameHandler
        )

        virtualDisplay =
            mediaProjection?.createVirtualDisplay(
                "SarathiScreenCapture",
                screenWidth,
                screenHeight,
                screenDensity,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                frameHandler
            )
    }

    private fun uploadFrameForAnalysis(
        imageBytes: ByteArray
    ) {

        if (!isAnalysisInProgress.compareAndSet(false, true)) {
            return
        }

        uploadScope.launch {

            try {
                // User ID is stored in sarthi_prefs by UserSession.kt.
                val userPreferences = getSharedPreferences(
                    "sarthi_prefs",
                    Context.MODE_PRIVATE
                )

                // Conversation ID is stored in sarathi_prefs by ChatScreen.kt.
                val chatPreferences = getSharedPreferences(
                    "sarathi_prefs",
                    Context.MODE_PRIVATE
                )

                val userId = userPreferences.getString(
                    "user_id",
                    null
                )

                val conversationId = chatPreferences.getString(
                    "conversation_id",
                    null
                )

                if (userId.isNullOrBlank()) {
                    Log.e(
                        "ScreenCaptureService",
                        "User ID is missing. Cannot upload screen frame."
                    )
                    return@launch
                }

                if (conversationId.isNullOrBlank()) {
                    Log.e(
                        "ScreenCaptureService",
                        "Conversation ID is missing. Cannot upload screen frame."
                    )
                    return@launch
                }

                Log.d(
                    "ScreenCaptureService",
                    "Uploading screen frame for analysis..."
                )

                val response = ChatRepository().analyzeScreen(
                    userId = userId,
                    conversationId = conversationId,
                    imageBytes = imageBytes,
                    message = SCREEN_ANALYSIS_MESSAGE
                )

                Log.d(
                    "ScreenCaptureService",
                    "Screen analysis received successfully."
                )

                val reply = response.reply

                if (reply.isNotBlank()) {
                    val replyIntent = Intent(
                        SCREEN_ANALYSIS_ACTION
                    ).apply {
                        setPackage(packageName)
                        putExtra(
                            SCREEN_ANALYSIS_REPLY_EXTRA,
                            reply
                        )
                    }

                    sendBroadcast(replyIntent)
                }

            } catch (exception: CancellationException) {
                throw exception

            } catch (exception: Exception) {
                Log.e(
                    "ScreenCaptureService",
                    "Screen frame upload or analysis failed",
                    exception
                )

            } finally {
                isAnalysisInProgress.set(false)
            }
        }
    }

    private fun convertImageToJpeg(
        image: Image
    ): ByteArray? {

        try {
            val plane = image.planes[0]
            val buffer = plane.buffer

            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride

            val imageWidth = image.width
            val imageHeight = image.height

            val rowPadding =
                rowStride - pixelStride * imageWidth

            val bitmapWidth =
                imageWidth + rowPadding / pixelStride

            val fullBitmap = Bitmap.createBitmap(
                bitmapWidth,
                imageHeight,
                Bitmap.Config.ARGB_8888
            )

            buffer.rewind()
            fullBitmap.copyPixelsFromBuffer(buffer)

            val croppedBitmap = Bitmap.createBitmap(
                fullBitmap,
                0,
                0,
                imageWidth,
                imageHeight
            )

            fullBitmap.recycle()

            val finalBitmap =
                if (imageWidth > MAX_FRAME_WIDTH) {

                    val newHeight =
                        (imageHeight.toFloat() *
                                MAX_FRAME_WIDTH /
                                imageWidth).toInt()

                    Bitmap.createScaledBitmap(
                        croppedBitmap,
                        MAX_FRAME_WIDTH,
                        newHeight,
                        true
                    ).also {
                        croppedBitmap.recycle()
                    }

                } else {
                    croppedBitmap
                }

            val outputStream = ByteArrayOutputStream()

            finalBitmap.compress(
                Bitmap.CompressFormat.JPEG,
                JPEG_QUALITY,
                outputStream
            )

            finalBitmap.recycle()

            return outputStream.toByteArray()

        } catch (exception: Exception) {
            Log.e(
                "ScreenCaptureService",
                "JPEG conversion failed",
                exception
            )
            return null
        }
    }

    private fun stopScreenCapture(
        status: String? = "stopped"
    ) {

        if (isStopping) return

        isStopping = true

        try {
            imageReader?.setOnImageAvailableListener(
                null,
                null
            )

            virtualDisplay?.release()
            virtualDisplay = null

            imageReader?.close()
            imageReader = null

            projectionCallback?.let { callback ->
                mediaProjection?.unregisterCallback(callback)
            }

            projectionCallback = null

            mediaProjection?.stop()
            mediaProjection = null

            frameThread?.quitSafely()
            frameThread = null
            frameHandler = null

            uploadScope.cancel()

            Log.d(
                "ScreenCaptureService",
                "Screen sharing resources released"
            )

            if (status != null) {
                updateScreenSharingStatus(status)
            }

        } catch (exception: Exception) {
            Log.e(
                "ScreenCaptureService",
                "Error while stopping screen capture",
                exception
            )
        }
    }

    override fun onDestroy() {
        if (!isStopping) {
            stopScreenCapture("stopped")
        }

        super.onDestroy()
    }
}
