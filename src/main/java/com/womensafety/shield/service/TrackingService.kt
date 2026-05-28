package com.womensafety.shield.service

import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.google.firebase.database.FirebaseDatabase
import com.womensafety.shield.MainActivity
import com.womensafety.shield.R
import kotlinx.coroutines.*
import java.util.UUID

class TrackingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var wakeLock: PowerManager.WakeLock? = null
    private var sessionId: String? = null
    
    private val database = FirebaseDatabase.getInstance().reference

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                Log.d("LOCATION_UPDATE", "Live Tracking: ${location.latitude}, ${location.longitude}")
                updateLocationInFirebase(location)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
        acquireWakeLock()
    }

    private fun acquireWakeLock() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WomenSafety:TrackingWakeLock")
        wakeLock?.acquire(24 * 60 * 60 * 1000L) // 24 hours max
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val id = intent?.getStringExtra(EXTRA_USER_ID) ?: "anonymous"
        
        when (action) {
            ACTION_START_TRACKING -> {
                sessionId = intent?.getStringExtra(EXTRA_SESSION_ID) ?: UUID.randomUUID().toString()
                startTracking(id)
            }
            ACTION_STOP_TRACKING -> stopTracking()
        }
        
        return START_STICKY
    }

    private fun startTracking(userId: String) {
        try {
            Log.i("LIVE_TRACKING", "TrackingService: Starting session $sessionId for user $userId")
            
            val notification = createNotification("Sharing real-time location with your guardians")
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            
            requestLocationUpdates()
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Error in startTracking: ${e.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()
            
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
            Log.d("LIVE_TRACKING", "Location updates requested successfully")
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Failed to request location updates: ${e.message}")
        }
    }

    private fun updateLocationInFirebase(location: Location) {
        val sid = sessionId ?: return
        
        val locationData = mapOf(
            "latitude" to location.latitude,
            "longitude" to location.longitude,
            "timestamp" to System.currentTimeMillis(),
            "speed" to location.speed,
            "accuracy" to location.accuracy,
            "bearing" to location.bearing,
            "active" to true
        )

        serviceScope.launch {
            try {
                // Update current location
                database.child("active_tracking").child(sid).child("current").setValue(locationData)
                
                // Also append to path for route visualization
                database.child("active_tracking").child(sid).child("path").push().setValue(locationData)
                
                Log.d("FIREBASE_SYNC", "Sync success for session: $sid")
            } catch (e: Exception) {
                Log.e("FIREBASE_SYNC", "Sync failed: ${e.message}")
            }
        }
    }

    private fun stopTracking() {
        try {
            Log.i("LIVE_TRACKING", "TrackingService: Stopping tracking")
            
            // Mark session as inactive in Firebase
            sessionId?.let { sid ->
                database.child("active_tracking").child(sid).child("current").child("active").setValue(false)
            }
            
            fusedLocationClient.removeLocationUpdates(locationCallback)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Error in stopTracking: ${e.message}")
        }
    }

    override fun onDestroy() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotification(contentText: String) = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Live Tracking Active")
        .setContentText(contentText)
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
                "Live Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Used to keep the app alive during real-time location sharing"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START_TRACKING = "START_TRACKING"
        const val ACTION_STOP_TRACKING = "STOP_TRACKING"
        const val EXTRA_USER_ID = "user_id"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_USER_NAME = "user_name"
        private const val CHANNEL_ID = "tracking_channel"
        private const val NOTIFICATION_ID = 3
    }
}
