package com.womensafety.shield.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.womensafety.shield.MainActivity
import com.womensafety.shield.R
import com.womensafety.shield.receiver.PowerButtonReceiver

/**
 * Background Service that monitors hardware triggers (Power Button) 
 * even when the app is minimized or screen is locked.
 */
class TriggerService : Service() {
    private val powerButtonReceiver = PowerButtonReceiver()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "BACKGROUND_SERVICE: TriggerService creating...")
        createNotificationChannel()
        startForegroundService()
        registerReceivers()
        acquireWakeLock()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WomenSafety:TriggerWakeLock")
            // Acquire with 10 min timeout if needed or indefinite
            wakeLock?.acquire(24 * 60 * 60 * 1000L) // 24 hours
            Log.d(TAG, "BACKGROUND_SERVICE: WakeLock acquired for trigger monitoring")
        } catch (e: Exception) {
            Log.e(TAG, "BACKGROUND_SERVICE: Failed to acquire WakeLock: ${e.message}")
        }
    }

    private fun startForegroundService() {
        val notification = createNotification()
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID, 
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            Log.d(TAG, "BACKGROUND_SERVICE: Service running in foreground")
        } catch (e: Exception) {
            Log.e(TAG, "BACKGROUND_SERVICE: Failed to start foreground: ${e.message}")
            // Fallback
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            // Lower priority might help some OEM restrictions
            priority = 999
        }
        registerReceiver(powerButtonReceiver, filter)
        Log.d(TAG, "BACKGROUND_SERVICE: PowerButtonReceiver registered")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "BACKGROUND_SERVICE: onStartCommand received")
        // START_STICKY ensures Android restarts this service if killed
        return START_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "BACKGROUND_SERVICE: TriggerService being destroyed")
        try {
            unregisterReceiver(powerButtonReceiver)
        } catch (e: Exception) {
            Log.e(TAG, "BACKGROUND_SERVICE: Error unregistering receiver: ${e.message}")
        }
        
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Safety Shield Active")
        .setContentText("Power Button SOS monitoring enabled")
        .setSmallIcon(R.drawable.ic_notification)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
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
                "Emergency Triggers",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors hardware buttons for SOS triggers"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "POWER_SOS"
        private const val CHANNEL_ID = "trigger_channel"
        private const val NOTIFICATION_ID = 2
    }
}
