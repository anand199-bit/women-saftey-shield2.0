package com.womensafety.shield.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.womensafety.shield.MainActivity
import com.womensafety.shield.R
import java.util.Locale

/**
 * Robust Foreground Service for Voice SOS listening.
 * Monitors for emergency keywords and triggers the main SOS workflow even in background.
 */
class VoiceSOSService : Service() {

    private var speechRecognizer: SpeechRecognizer? = null
    private var recognizerIntent: Intent? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    
    private var isRecognitionStarted = false
    private var wakeLock: PowerManager.WakeLock? = null
    
    private var lastTriggerTime = 0L
    private val TRIGGER_COOLDOWN = 20000L // 20s cooldown protection
    
    private var consecutiveErrorCount = 0
    private val MAX_CONSECUTIVE_ERRORS = 5

    private val keywords = listOf(
        "help me",
        "help me help me",
        "save me",
        "emergency",
        "sos",
        "someone help me",
        "please help",
        "emergency help",
        "please help me",
        "please save me",
        "save my life"
    )

    private val restartRunnable = Runnable {
        Log.d(TAG, "BACKGROUND_LISTENING: Restart logic triggered by runnable")
        startListening()
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "VOICE_SOS: Foreground Service Created")
        createNotificationChannel()
        startForegroundService()
        acquireWakeLock()
        
        mainHandler.post {
            initializeSpeechRecognizer()
        }
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WomenSafety:VoiceSOSWakeLock")
            // Acquire to keep CPU alive during background operations/screen-off
            wakeLock?.acquire(24 * 60 * 60 * 1000L) // 24h safety timeout
            Log.d(TAG, "VOICE_SOS: WakeLock acquired for continuous listening")
        } catch (e: Exception) {
            Log.e(TAG, "VOICE_SOS: WakeLock acquisition failed: ${e.message}")
        }
    }

    private fun startForegroundService() {
        Log.d(TAG, "FOREGROUND_SERVICE: Starting Voice SOS persistent monitor")
        val notification = createNotification()
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            Log.d(TAG, "FOREGROUND_SERVICE: Service running in foreground successfully")
        } catch (e: Exception) {
            Log.e(TAG, "FOREGROUND_SERVICE: Failed to start foreground: ${e.message}")
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun initializeSpeechRecognizer() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "VOICE_SOS: Microphone permission missing. Stopping service.")
            stopSelf()
            return
        }

        try {
            cleanupRecognizer()
            
            if (SpeechRecognizer.isRecognitionAvailable(this)) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer?.setRecognitionListener(createRecognitionListener())
                
                recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                    putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
                    // OEM optimization: some devices need these to stay open
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 5000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra("android.speech.extra.DICTATION_MODE", true)
                }
                
                startListening()
                Log.i(TAG, "VOICE_SOS: Speech Recognizer initialized and listening started")
            } else {
                Log.e(TAG, "VOICE_SOS: Speech recognition NOT supported on this device")
                stopSelf()
            }
        } catch (e: Exception) {
            Log.e(TAG, "VOICE_SOS: Initialization error: ${e.message}")
            scheduleRestart(5000)
        }
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Log.d(TAG, "SPEECH_DEBUG: Recognizer started and ready for speech")
            isRecognitionStarted = true
            consecutiveErrorCount = 0
        }

        override fun onBeginningOfSpeech() {
            Log.v(TAG, "SPEECH_DEBUG: User started speaking")
        }

        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        
        override fun onEndOfSpeech() {
            Log.d(TAG, "SPEECH_DEBUG: End of speech detected")
            // Recognizer naturally stops here, we must restart listening manually
            restartListeningSafe()
        }

        override fun onError(error: Int) {
            val message = getErrorText(error)
            Log.e(TAG, "SPEECH_DEBUG: Recognizer Error: $message ($error)")
            
            isRecognitionStarted = false
            consecutiveErrorCount++

            // Handle specific errors for smarter restarts
            val delay = when (error) {
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> 2000L
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> 500L
                SpeechRecognizer.ERROR_NO_MATCH -> 500L
                SpeechRecognizer.ERROR_NETWORK -> 4000L
                else -> 1000L
            }

            if (consecutiveErrorCount >= MAX_CONSECUTIVE_ERRORS || error == SpeechRecognizer.ERROR_CLIENT) {
                Log.w(TAG, "VOICE_SOS: Too many errors or critical failure. Full re-initialization scheduled.")
                consecutiveErrorCount = 0
                scheduleReinitialization(3000)
            } else {
                scheduleRestart(delay)
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            Log.d(TAG, "SPEECH_DEBUG: Final speech results: $matches")
            processResults(matches)
            restartListeningSafe()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            Log.v(TAG, "SPEECH_DEBUG: Partial speech results: $matches")
            processResults(matches)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun processResults(matches: ArrayList<String>?) {
        matches?.forEach { text ->
            if (checkKeywords(text)) {
                triggerSOS(text)
                return 
            }
        }
    }

    private fun checkKeywords(text: String): Boolean {
        val lowerText = text.lowercase(Locale.getDefault()).trim()
        val matched = keywords.any { keyword ->
            lowerText.contains(keyword) || lowerText.replace(" ", "").contains(keyword.replace(" ", ""))
        }
        
        if (matched) {
            Log.i(TAG, "SOS_TRIGGER: VOICE COMMAND MATCHED! Detected: \"$lowerText\"")
        }
        return matched
    }

    private fun startListening() {
        mainHandler.post {
            try {
                if (isRecognitionStarted) {
                    speechRecognizer?.stopListening()
                }
                speechRecognizer?.startListening(recognizerIntent)
                isRecognitionStarted = true
                Log.d(TAG, "BACKGROUND_LISTENING: startListening() called successfully")
            } catch (e: Exception) {
                Log.e(TAG, "BACKGROUND_LISTENING: startListening() failed: ${e.message}")
                isRecognitionStarted = false
                scheduleRestart(1000)
            }
        }
    }

    private fun restartListeningSafe() {
        isRecognitionStarted = false
        scheduleRestart(500)
    }

    private fun scheduleRestart(delay: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delay)
    }

    private fun scheduleReinitialization(delay: Long) {
        mainHandler.postDelayed({
            initializeSpeechRecognizer()
        }, delay)
    }

    private fun triggerSOS(matchedText: String) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastTriggerTime < TRIGGER_COOLDOWN) {
            Log.d(TAG, "SOS_TRIGGER: Trigger ignored (cooldown active)")
            return
        }
        
        lastTriggerTime = currentTime
        Log.i(TAG, "SOS_TRIGGER: Voice SOS SUCCESS. Matched Text: \"$matchedText\"")
        
        // Signal existing SOS Service to start emergency workflow
        val intent = Intent(this, SOSService::class.java).apply {
            action = SOSService.ACTION_START_SOS
        }
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            Log.i(TAG, "SOS_TRIGGER: SOS Service signaled to start emergency flow")
        } catch (e: Exception) {
            Log.e(TAG, "SOS_TRIGGER: Failed to initiate emergency flow: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "VOICE_SOS: onStartCommand received (Sticky startId: $startId)")
        
        if (intent?.action == ACTION_STOP_SERVICE) {
            Log.i(TAG, "VOICE_SOS: Stop action received. Stopping service.")
            stopSelf()
            return START_NOT_STICKY
        }

        if (!isRecognitionStarted) {
            startListening()
        }
        
        // START_STICKY ensures service is restarted by OS if killed
        return START_STICKY
    }

    private fun cleanupRecognizer() {
        try {
            speechRecognizer?.apply {
                stopListening()
                setRecognitionListener(null)
                destroy()
            }
            speechRecognizer = null
            isRecognitionStarted = false
            Log.d(TAG, "VOICE_SOS: Existing recognizer cleaned up")
        } catch (e: Exception) {
            Log.e(TAG, "VOICE_SOS: Recognizer cleanup error: ${e.message}")
        }
    }

    override fun onDestroy() {
        Log.i(TAG, "VOICE_SOS: VoiceSOSService being destroyed. Cleaning up resources...")
        mainHandler.removeCallbacksAndMessages(null)
        cleanupRecognizer()
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Women Safety Shield active")
        .setContentText("Voice SOS enabled")
        .setSmallIcon(R.drawable.ic_notification)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Voice SOS Monitoring",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors microphone for emergency voice commands"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun getErrorText(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Client side error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
            SpeechRecognizer.ERROR_NETWORK -> "Network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No match found"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "RecognitionService busy"
            SpeechRecognizer.ERROR_SERVER -> "Error from server"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input / timeout"
            else -> "Unknown error code ($errorCode)"
        }
    }

    companion object {
        private const val TAG = "VOICE_SOS"
        private const val CHANNEL_ID = "voice_sos_channel"
        private const val NOTIFICATION_ID = 4
        const val ACTION_STOP_SERVICE = "STOP_VOICE_SOS"
    }
}
