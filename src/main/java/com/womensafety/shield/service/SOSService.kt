package com.womensafety.shield.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import androidx.lifecycle.LifecycleService
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.media.MediaRecorder
import android.hardware.camera2.CameraManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.*
import android.telephony.PhoneStateListener
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.womensafety.shield.MainActivity
import com.womensafety.shield.R
import com.womensafety.shield.data.local.AppDatabase
import com.womensafety.shield.data.model.SOSHistory
import com.womensafety.shield.util.BatteryUtils
import kotlinx.coroutines.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class SOSService : LifecycleService() {
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var isEmergencyActive = false
    private var lastLocation: Location? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaPlayer: MediaPlayer? = null
    private var flashlightJob: Job? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            super.onLocationResult(result)
            result.lastLocation?.let { location ->
                lastLocation = location
                Log.d(TAG, "Location Update: ${location.latitude}, ${location.longitude}")
                // Save/Update history or send to live tracking server if needed
                serviceScope.launch {
                    try {
                        val db = AppDatabase.getDatabase(applicationContext)
                        // Optionally update active tracking session here
                    } catch (e: Exception) {
                        Log.e(TAG, "Live tracking update error: ${e.message}")
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "SOS Service Created")
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        
        val action = intent?.action
        Log.d(TAG, "onStartCommand action: $action")
        
        when (action) {
            ACTION_START_SOS -> {
                if (!isEmergencyActive) {
                    startSOSWorkflow()
                } else {
                    Log.d(TAG, "SOS already active, ignoring start request")
                }
            }
            ACTION_STOP_SOS -> stopSOS()
        }
        
        return START_STICKY
    }

    private fun startSOSWorkflow() {
        isEmergencyActive = true
        Log.i(TAG, "SOS_TRIGGER: SOS Workflow Started")
        
        // Acquire WakeLock to keep CPU alive
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WomenSafety:SOSWakeLock")
        wakeLock?.acquire(12 * 60 * 60 * 1000L) // 12 hours max
        
        // 1. Immediately go foreground to prevent being killed
        startForegroundService()
        
        // 2. Alert user (Vibrate/Toast)
        silentFeedback()
        
        // 3. Start auxiliary tasks (Recording, Photos) - doing these early as they are independent
        startRecording()
        captureImageSilently()

        // 4. Get Location and then process the rest of the flow in order
        serviceScope.launch {
            try {
                Log.d(TAG, "LOCATION_FETCH: Starting location retrieval...")
                // Get Location (with 8s timeout to be more reliable)
                val location = withTimeoutOrNull(8000) {
                    suspendCancellableCoroutine { continuation ->
                        getCurrentLocation { loc ->
                            if (continuation.isActive) continuation.resume(loc) {}
                        }
                    }
                }
                
                lastLocation = location
                if (location != null) {
                    Log.i(TAG, "LOCATION_FETCH: Successfully fetched location: ${location.latitude}, ${location.longitude}")
                } else {
                    Log.w(TAG, "LOCATION_FETCH: Could not fetch fresh location in time, proceeding with best effort")
                }
                
                // Proceed with alerts and calls in the specific order requested
                processEmergency(location)
                
                // Finally start continuous live tracking
                withContext(Dispatchers.Main) {
                    startLocationTracking()
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "SOS_TRIGGER: Error in SOS workflow sequence: ${e.message}", e)
                processEmergency(null)
            }
        }
    }

    private fun startForegroundService() {
        val notification = createNotification()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Start with location as base (most common for SOS)
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            
            // On Android 14+, we MUST check permissions before requesting specific FGS types
            // and handle potential background start restrictions.
            
            val hasMicPermission = ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            val hasCameraPermission = ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (hasMicPermission) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                }
                if (hasCameraPermission) {
                    type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                }
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
            
            try {
                Log.d(TAG, "Attempting to start foreground with types: $type")
                startForeground(NOTIFICATION_ID, notification, type)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start foreground with combined types: ${e.message}")
                
                // Fallback: Try with a safer set of types
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        // On Android 14, always provide at least one declared type
                        val fallbackType = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or 
                                         ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                        startForeground(NOTIFICATION_ID, notification, fallbackType)
                    } else {
                        @Suppress("DEPRECATION")
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (e2: Exception) {
                    Log.e(TAG, "Final fallback failed: ${e2.message}")
                    // Last resort: try just location or just notification
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        try {
                            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
                        } catch (e3: Exception) {
                            Log.e(TAG, "Absolute last resort failed: ${e3.message}")
                        }
                    }
                }
            }
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private suspend fun processEmergency(location: Location?) {
        val db = AppDatabase.getDatabase(applicationContext)
        val contacts = db.contactDao().getAllContactsList()
        
        if (contacts.isEmpty()) {
            Log.e(TAG, "SOS_TRIGGER: No emergency contacts found!")
            return
        }

        // Get user info for the message
        val userId = applicationContext.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE).getInt("user_id", -1)
        val user = if (userId != -1) db.userDao().getUserById(userId) else null
        val userName = user?.name ?: "User"

        // 1. Send SMS and WhatsApp alert FIRST to all contacts
        Log.d(TAG, "SOS_TRIGGER: Notifying all contacts with messages...")
        contacts.forEachIndexed { index, contact ->
            if (isEmergencyActive) {
                Log.d(TAG, "SMS_ALERT: Sending alerts to ${contact.name} (${index + 1}/${contacts.size})")
                
                // Send SMS
                sendSMS(contact.phoneNumber, location, userName)
                
                // Send WhatsApp
                sendWhatsApp(contact.phoneNumber, location, userName)
                
                // Small delay between contacts to prevent message congestion
                delay(2000) 
            }
        }

        // 2. Start Auto Call to Guardians (Primary then Secondary if needed)
        val primaryContact = contacts.find { it.isPrimary } ?: contacts.firstOrNull()
        val secondaryContact = if (contacts.size > 1) {
            contacts.find { !it.isPrimary } ?: contacts[1]
        } else null

        if (isEmergencyActive) {
            // Breather to ensure messages are sent and UI is ready for the call activity
            delay(1500)
            withContext(Dispatchers.Main) {
                primaryContact?.let { 
                    Log.i(TAG, "EMERGENCY_CALL: Initiating primary auto-call to ${it.name} (${it.phoneNumber})")
                    val callStarted = makeAutoCall(it.phoneNumber)
                    
                    if (!callStarted && secondaryContact != null) {
                        Log.w(TAG, "EMERGENCY_CALL: Primary call failed or missing, attempting secondary: ${secondaryContact.name}")
                        makeAutoCall(secondaryContact.phoneNumber)
                    }
                }
            }
        }
        
        // 3. Save to history
        location?.let { saveHistory(it) }
    }

    private fun makeAutoCall(phoneNumber: String): Boolean {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "EMERGENCY_CALL: Permission not granted")
            return false
        }
        
        return try {
            val cleanNumber = phoneNumber.replace(Regex("[^0-9+]"), "")
            Log.i(TAG, "EMERGENCY_CALL: Starting auto-call to $cleanNumber")
            
            val intent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$cleanNumber")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            
            startActivity(intent)
            Log.i(TAG, "EMERGENCY_CALL: Call started for $cleanNumber")
            true
        } catch (e: Exception) {
            Log.e(TAG, "EMERGENCY_CALL: Failed to start call: ${e.message}")
            false
        }
    }

    private fun sendSMS(phoneNumber: String, location: Location?, userName: String) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "SMS Permission not granted")
            return
        }

        val message = buildEmergencyMessage(location, false, userName)
        val cleanNumber = phoneNumber.replace(Regex("[^0-9+]"), "")

        try {
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }
            
            val parts = smsManager.divideMessage(message)
            smsManager.sendMultipartTextMessage(cleanNumber, null, parts, null, null)
            Log.i(TAG, "SMS_ALERT: SMS sent to $cleanNumber")
        } catch (e: Exception) {
            Log.e(TAG, "SMS_ALERT: Failed to send SMS to $cleanNumber: ${e.message}")
        }
    }

    private fun sendWhatsApp(phoneNumber: String, location: Location?, userName: String) {
        try {
            val message = buildEmergencyMessage(location, true, userName)
            val cleanNumber = phoneNumber.replace(Regex("[^0-9+]"), "")
            val whatsappNumber = if (cleanNumber.startsWith("+")) cleanNumber.substring(1) else "91$cleanNumber"

            val packageManager = packageManager
            val isWhatsAppInstalled = isPackageInstalled("com.whatsapp", packageManager)
            val isWhatsAppBusinessInstalled = isPackageInstalled("com.whatsapp.w4b", packageManager)

            val targetPackage = when {
                isWhatsAppInstalled -> "com.whatsapp"
                isWhatsAppBusinessInstalled -> "com.whatsapp.w4b"
                else -> null
            }

            if (targetPackage != null) {
                val uri = Uri.parse("https://wa.me/$whatsappNumber?text=${Uri.encode(message)}")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(targetPackage)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                startActivity(intent)
                Log.i(TAG, "SMS_ALERT: WhatsApp Intent started for $targetPackage to $whatsappNumber")
            } else {
                Log.w(TAG, "SMS_ALERT: WhatsApp not installed, skipping auto-send")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to send WhatsApp: ${e.message}")
        }
    }

    private fun buildEmergencyMessage(location: Location?, isWhatsApp: Boolean, userName: String): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        
        val batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batteryLevel = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        
        val header = if (isWhatsApp) "🚨 *EMERGENCY ALERT* 🚨\n\n" else "EMERGENCY ALERT: "
        val body = "I am $userName and I need help immediately! My safety is at risk.\n\n"
        
        // Use the passed location, or fallback to the last stored location in the service
        val finalLocation = location ?: lastLocation
        
        val locationPart = if (finalLocation != null) {
            val mapsLink = "https://maps.google.com/?q=${finalLocation.latitude},${finalLocation.longitude}"
            Log.d(TAG, "SMS_ALERT: Generated Maps Link: $mapsLink")
            "📍 *Location:* $mapsLink\n" +
            "Accuracy: ${finalLocation.accuracy}m\n"
        } else {
            // Last resort: If absolutely no location, don't show "Unavailable", show instructions or generic text
            "📍 *Location:* [Coordinates pending, please track my live location link]\n"
        }
        
        val details = "🕒 *Time:* $timestamp\n" +
                      "🔋 *Battery:* $batteryLevel%\n"
        
        val footer = if (isWhatsApp) "\n_Sent via Women Safety Shield_" else "\n- Women Safety Shield"
        
        return "$header$body$locationPart$details$footer"
    }

    private fun isPackageInstalled(packageName: String, packageManager: PackageManager): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun getCurrentLocation(callback: (Location?) -> Unit) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "LOCATION_FETCH: Permission denied")
            callback(null)
            return
        }

        // 1. Try last known location first (fastest)
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null && (System.currentTimeMillis() - location.time) < 120000) {
                Log.i(TAG, "LOCATION_FETCH: Using fresh lastKnownLocation: ${location.latitude}, ${location.longitude}")
                callback(location)
            } else {
                // 2. Request a fresh highly accurate location
                Log.d(TAG, "LOCATION_FETCH: Requesting fresh location...")
                val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                    .setMaxUpdates(1)
                    .build()
                
                fusedLocationClient.requestLocationUpdates(request, object : LocationCallback() {
                    override fun onLocationResult(p0: LocationResult) {
                        val freshLoc = p0.lastLocation
                        if (freshLoc != null) {
                            Log.i(TAG, "LOCATION_FETCH: Fresh coordinates: ${freshLoc.latitude}, ${freshLoc.longitude}")
                            callback(freshLoc)
                        } else {
                            Log.w(TAG, "LOCATION_FETCH: Fresh location null, falling back to lastKnown")
                            callback(location)
                        }
                        fusedLocationClient.removeLocationUpdates(this)
                    }
                }, Looper.getMainLooper())
            }
        }.addOnFailureListener {
            Log.e(TAG, "LOCATION_FETCH: Failure in retrieval: ${it.message}")
            callback(null)
        }
    }

    private fun startLocationTracking() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMinUpdateIntervalMillis(2000)
            .build()
        fusedLocationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        Log.i(TAG, "LIVE_TRACKING: Background location tracking started")
    }

    private fun silentFeedback() {
        // Short Vibrate only - avoid long continuous vibration
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(500)
        }

        // Silent local feedback via Toast
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, "Emergency alert sent", Toast.LENGTH_SHORT).show()
        }
        
        Log.i(TAG, "SOS_TRIGGER: Silent feedback provided (short vibration + toast)")
    }

    private fun startFlashingFlashlight() {
        // Disabled for silent SOS as requested
        Log.d(TAG, "Flashlight blinking disabled for silent operation")
    }

    private fun startRecording() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        
        try {
            val outputDir = getExternalFilesDir(null)
            recordingFile = File(outputDir, "SOS_AUDIO_${System.currentTimeMillis()}.3gp")
            
            mediaRecorder = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(recordingFile?.absolutePath)
                prepare()
                start()
            }
            Log.d(TAG, "Audio recording started")
        } catch (e: Exception) {
            Log.e(TAG, "Recording failed: ${e.message}")
        }
    }

    private fun captureImageSilently() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val imageCapture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                
                if (cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, imageCapture)
                    val file = File(getExternalFilesDir(null), "SOS_IMG_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
                    val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
                    imageCapture.takePicture(outputOptions, executor, object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            Log.d(TAG, "Image captured: ${file.absolutePath}")
                            executor.shutdown()
                        }
                        override fun onError(exception: ImageCaptureException) {
                            Log.e(TAG, "Image capture error: ${exception.message}")
                            executor.shutdown()
                        }
                    })
                }
            } catch (e: Exception) {
                Log.e(TAG, "Camera setup error: ${e.message}")
            }
        }, ActivityCompat.getMainExecutor(this))
    }

    private fun saveHistory(location: Location) {
        serviceScope.launch {
            try {
                val db = AppDatabase.getDatabase(applicationContext)
                val contacts = db.contactDao().getAllContactsList()
                val history = SOSHistory(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    address = "Lat: ${location.latitude}, Lon: ${location.longitude}",
                    contactsNotified = contacts.joinToString { it.name },
                    recordingPath = recordingFile?.absolutePath ?: ""
                )
                db.historyDao().insertHistory(history)
            } catch (e: Exception) {
                Log.e(TAG, "History save error: ${e.message}")
            }
        }
    }

    private fun stopSOS() {
        Log.i(TAG, "Stopping SOS Service")
        isEmergencyActive = false
        fusedLocationClient.removeLocationUpdates(locationCallback)
        
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        wakeLock = null

        // Cleanup
        mediaPlayer?.apply {
            try {
                if (isPlaying) stop()
                release()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping media player: ${e.message}")
            }
        }
        mediaPlayer = null

        flashlightJob?.cancel()
        flashlightJob = null
        
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        vibrator.cancel()
        
        mediaRecorder?.apply {
            try {
                stop()
                release()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping recorder: ${e.message}")
            }
        }
        mediaRecorder = null
        
        serviceJob.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Emergency SOS", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Used for emergency SOS alert status"
                enableVibration(false)
                setSound(null, null)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("Safety Shield Active")
        .setContentText("Emergency assistance system is running")
        .setSmallIcon(R.drawable.ic_notification)
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .build()

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    companion object {
        private const val TAG = "SOSService"
        const val ACTION_START_SOS = "START_SOS"
        const val ACTION_STOP_SOS = "STOP_SOS"
        private const val CHANNEL_ID = "sos_service_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
