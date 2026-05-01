package com.example.pokertracker

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.*
import java.util.regex.Pattern

class MainActivity : AppCompatActivity() {

    private lateinit var btnStartTracking: Button
    private lateinit var statusText: TextView
    private lateinit var database: AppDatabase
    private lateinit var mediaProjectionManager: MediaProjectionManager
    private lateinit var recyclerView: RecyclerView
    private val adapter = HandAdapter()
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    
    private var isTracking = false
    private var uiUpdateJob: Job? = null

    private val screenCaptureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            startTrackingService(result.resultCode, result.data!!)
        }
    }

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val imageUri = result.data?.data
            if (imageUri != null) { testOcrOnImage(imageUri) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        database = AppDatabase.getDatabase(this)
        btnStartTracking = findViewById(R.id.btnStartTracking)
        statusText = findViewById(R.id.statusText)
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        
        recyclerView = findViewById(R.id.recyclerViewHistory)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        btnStartTracking.setOnClickListener {
            if (isTracking) { stopTrackingService() } 
            else {
                if (hasNotificationPermission()) { requestScreenCapture() } 
                else { requestNotificationPermission() }
            }
        }
        
        findViewById<Button>(R.id.btnClear)?.setOnClickListener {
            CoroutineScope(Dispatchers.IO).launch { 
                database.chipCountDao().deleteAllHands()
                withContext(Dispatchers.Main) { 
                    adapter.setHands(emptyList()) 
                    statusText.text = "DATABASE CLEARED"
                }
            }
        }

        findViewById<Button>(R.id.btnTestGallery)?.setOnClickListener {
            val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
            galleryLauncher.launch(intent)
        }

        startUiUpdates()
    }

    private fun testOcrOnImage(uri: Uri) {
        try {
            val inputStream = contentResolver.openInputStream(uri)
            val fullBitmap = BitmapFactory.decodeStream(inputStream)
            val croppedBitmap = Bitmap.createBitmap(
                fullBitmap,
                (fullBitmap.width * 0.2).toInt(),
                (fullBitmap.height * 0.1).toInt(),
                (fullBitmap.width * 0.6).toInt(),
                (fullBitmap.height * 0.8).toInt()
            )

            val image = InputImage.fromBitmap(croppedBitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val text = visionText.text.uppercase()
                        .replace("\\b10\\b".toRegex(), "T")
                        .replace("\\bIO\\b".toRegex(), "T")
                        .replace("\\bI\\b".toRegex(), "A")
                        .replace("\\bL\\b".toRegex(), "A")

                    val action = when {
                        text.contains("FOLD") -> "FOLD"
                        text.contains("CALL") -> "CALL"
                        text.contains("RAISE") || text.contains("BET") -> "RAISE"
                        else -> "None Found"
                    }
                    
                    statusText.text = """
                        [ TEST RESULT ]
                        ACTION FOUND: $action
                        WINNER SEEN: ${text.contains("WINNER")}
                        
                        [ CLEANED TEXT ]
                        ${text.take(300)}...
                    """.trimIndent()
                }
        } catch (e: Exception) { statusText.text = "Error: ${e.message}" }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else { true }
    }

    private fun requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }

    private fun requestScreenCapture() {
        screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent())
    }

    private fun startTrackingService(resultCode: Int, data: Intent) {
        isTracking = true
        btnStartTracking.text = "STOP"
        val intent = Intent(this, PokerTrackerService::class.java).apply {
            putExtra("RESULT_CODE", resultCode)
            putExtra("DATA", data)
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun stopTrackingService() {
        stopService(Intent(this, PokerTrackerService::class.java))
        isTracking = false
        btnStartTracking.text = "START"
    }

    private fun startUiUpdates() {
        uiUpdateJob?.cancel()
        uiUpdateJob = CoroutineScope(Dispatchers.Main).launch {
            while (isActive) {
                val allHands = withContext(Dispatchers.IO) { database.chipCountDao().getAllHands() }
                if (allHands.isNotEmpty()) {
                    val latest = allHands.first()
                    statusText.text = "LIVE: ${latest.rawText?.take(50)}...\nTotal Scans: ${allHands.size}"
                    adapter.setHands(allHands)
                }
                delay(1500)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        uiUpdateJob?.cancel()
    }
}
