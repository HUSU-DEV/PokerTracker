package com.example.pokertracker

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.math.abs

class PokerTrackerService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    
    private var lastProcessTime = 0L
    private val PROCESS_INTERVAL_MS = 3000L
    private var isProcessing = false
    private var totalScans = 0
    
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private lateinit var database: AppDatabase
    
    private val CHANNEL_ID = "PokerTrackerChannel"
    private val NOTIFICATION_ID = 888

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getDatabase(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra("RESULT_CODE", Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra("DATA", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra("DATA")
        }

        if (resultCode == Activity.RESULT_OK && data != null) {
            startForegroundService()
            try {
                val mpManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                mediaProjection = mpManager.getMediaProjection(resultCode, data)
                mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() { stopSelf() }
                }, null)
                setupVirtualDisplay()
                
                // Force an initial log entry to confirm DB is alive
                serviceScope.launch {
                    database.chipCountDao().insertHand(HandRecord(street = "SYSTEM", rawText = "Capturing Started..."))
                }
            } catch (e: Exception) { 
                showToast("Capture Init Error: ${e.message}")
                stopSelf() 
            }
        } else { 
            showToast("Permissions Error")
            stopSelf() 
        }
        return START_NOT_STICKY
    }

    private fun startForegroundService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Poker Tracker Agent", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
        val notification = createNotification("Poker Tracker", "FORCE-LOGGING ACTIVE")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else { startForeground(NOTIFICATION_ID, notification) }
    }

    private fun createNotification(title: String, content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
    }

    private fun setupVirtualDisplay() {
        val metrics = resources.displayMetrics
        imageReader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "PokerTracker", metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader?.surface, null, null
        )
        imageReader?.setOnImageAvailableListener({ reader ->
            val image = try { reader.acquireLatestImage() } catch (e: Exception) { null }
            if (image == null) return@setOnImageAvailableListener

            val currentTime = System.currentTimeMillis()
            if (!isProcessing && (currentTime - lastProcessTime >= PROCESS_INTERVAL_MS)) {
                processImage(image)
            } else {
                image.close()
            }
        }, null)
    }

    private fun processImage(image: android.media.Image) {
        isProcessing = true
        try {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val rowStride = planes[0].rowStride
            val rowPadding = rowStride - pixelStride * image.width
            
            val fullBitmap = Bitmap.createBitmap(image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888)
            fullBitmap.copyPixelsFromBuffer(buffer)
            image.close()

            // DOWNSCALE & FORCE SCAN
            val targetHeight = 600
            val scale = targetHeight.toFloat() / fullBitmap.height
            val scaledWidth = (fullBitmap.width * scale).toInt()
            val scaledBitmap = Bitmap.createScaledBitmap(fullBitmap, scaledWidth, targetHeight, true)
            fullBitmap.recycle()

            val inputImage = InputImage.fromBitmap(scaledBitmap, 0)
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText -> 
                    totalScans++
                    lastProcessTime = System.currentTimeMillis()
                    agentAnalyze(visionText.text) 
                }
                .addOnFailureListener { e -> Log.e("PokerTracker", "OCR Failed", e) }
                .addOnCompleteListener { 
                    scaledBitmap.recycle()
                    isProcessing = false
                }
        } catch (e: Exception) { 
            Log.e("PokerTracker", "Process Error", e)
            isProcessing = false
        }
    }

    private fun agentAnalyze(text: String) {
        // SAVE EVERY SCAN so we can see what the OCR sees
        serviceScope.launch {
            val record = HandRecord(
                street = "SCAN #$totalScans",
                action = if (text.contains("FOLD", true)) "FOLD" else if (text.contains("CALL", true)) "CALL" else null,
                rawText = if (text.isEmpty()) "[EMPTY SCREEN]" else text.take(100).replace("\n", " ")
            )
            database.chipCountDao().insertHand(record)
        }
    }

    private fun showToast(msg: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        virtualDisplay?.release()
        imageReader?.close()
        mediaProjection?.stop()
        recognizer.close()
    }
}
