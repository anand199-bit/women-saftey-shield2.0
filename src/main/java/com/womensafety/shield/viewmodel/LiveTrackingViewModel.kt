package com.womensafety.shield.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class LiveTrackingViewModel(application: Application) : AndroidViewModel(application) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    
    private val _currentLocation = MutableStateFlow<LatLng?>(null)
    val currentLocation = _currentLocation.asStateFlow()
    
    private val _isTrackingActive = MutableStateFlow(false)
    val isTrackingActive = _isTrackingActive.asStateFlow()
    
    private var currentSessionId: String? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let {
                val newLocation = LatLng(it.latitude, it.longitude)
                _currentLocation.value = newLocation
                Log.d("LOCATION_UPDATE", "UI Update - Lat: ${it.latitude}, Lng: ${it.longitude}")
            }
        }
    }

    init {
        startLocationUpdates()
        checkExistingSession()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()
        
        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Failed to start location updates in ViewModel: ${e.message}")
        }
    }

    private fun checkExistingSession() {
        val prefs = getApplication<Application>().getSharedPreferences("tracking_prefs", Context.MODE_PRIVATE)
        val isActive = prefs.getBoolean("is_tracking_active", false)
        val sid = prefs.getString("current_session_id", null)
        
        _isTrackingActive.value = isActive
        currentSessionId = sid
        Log.d("TRACKING_SESSION", "Checked session: Active=$isActive, ID=$sid")
    }

    fun startTracking(): String {
        try {
            val sessionId = UUID.randomUUID().toString()
            currentSessionId = sessionId
            _isTrackingActive.value = true
            
            val prefs = getApplication<Application>().getSharedPreferences("tracking_prefs", Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean("is_tracking_active", true)
                putString("current_session_id", sessionId)
                apply()
            }
            Log.i("TRACKING_SESSION", "New session started: $sessionId")
            return sessionId
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Error starting tracking session: ${e.message}")
            return "error"
        }
    }

    fun stopTracking() {
        try {
            _isTrackingActive.value = false
            currentSessionId = null
            
            val prefs = getApplication<Application>().getSharedPreferences("tracking_prefs", Context.MODE_PRIVATE)
            prefs.edit().apply {
                putBoolean("is_tracking_active", false)
                remove("current_session_id")
                apply()
            }
            Log.i("TRACKING_SESSION", "Session stopped and cleared")
        } catch (e: Exception) {
            Log.e("LIVE_TRACKING", "Error stopping tracking session: ${e.message}")
        }
    }

    /**
     * Generates a link that points to the live tracking view.
     * In a production environment, this would point to a web dashboard 
     * that listens to the Firebase Realtime Database updates for this sessionId.
     */
    fun getShareableLink(): String? {
        val sid = currentSessionId ?: return null
        
        // Constructing a dynamic tracking link. 
        // Note: Using a placeholder domain that represents where the live viewer would be.
        // For the purpose of this implementation, we return a link format that includes the unique session ID.
        val baseUrl = "https://womensafetyshield-e0f65.web.app/track.html"

        val link = "$baseUrl?session=$sid"

        Log.i("SHARE_LOCATION", "Generated live link for guardian: $link")

        return link
    }

    override fun onCleared() {
        super.onCleared()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }
}
