package com.womensafety.shield.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.location.Geocoder
import android.os.Looper
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.*
import com.google.android.gms.maps.model.LatLng
import com.womensafety.shield.data.remote.*
import com.womensafety.shield.util.MapsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.*

class NavigationViewModel(application: Application) : AndroidViewModel(application) {
    
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    private val apiKey = MapsUtils.getApiKey(application)
    private val geocoder = Geocoder(application, Locale.getDefault())
    
    private val _currentLocation = MutableStateFlow<LatLng?>(null)
    val currentLocation = _currentLocation.asStateFlow()
    
    private val _destinationLatLng = MutableStateFlow<LatLng?>(null)
    val destinationLatLng = _destinationLatLng.asStateFlow()
    
    private val _routes = MutableStateFlow<List<RouteWithSafety>>(emptyList())
    val routes = _routes.asStateFlow()
    
    private val _selectedRoute = MutableStateFlow<RouteWithSafety?>(null)
    val selectedRoute = _selectedRoute.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _nearbyEmergencyPlaces = MutableStateFlow<List<EmergencyPlace>>(emptyList())
    val nearbyEmergencyPlaces = _nearbyEmergencyPlaces.asStateFlow()

    private val retrofit = Retrofit.Builder()
        .baseUrl("https://maps.googleapis.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val directionsApi: DirectionsApiService = retrofit.create(DirectionsApiService::class.java)
    private val placesApi: PlacesApiService = retrofit.create(PlacesApiService::class.java)

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { location ->
                val newLatLng = LatLng(location.latitude, location.longitude)
                if (_currentLocation.value == null) {
                    fetchNearbyEmergencyPlaces(newLatLng)
                }
                _currentLocation.value = newLatLng
            }
        }
    }

    init {
        startLocationUpdates()
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
            .setMinUpdateIntervalMillis(2000L)
            .build()
        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
    }

    fun fetchRoutes(destinationQuery: String) {
        val origin = _currentLocation.value ?: run {
            Log.e("LOCATION_DEBUG", "Current location is NULL, cannot fetch routes")
            return
        }
        val originStr = "${origin.latitude},${origin.longitude}"
        Log.d("LOCATION_DEBUG", "Source LatLng: $originStr")
        
        viewModelScope.launch {
            _isLoading.value = true
            try {
                Log.d("ROUTE_DEBUG", "Searching for destination: $destinationQuery")
                
                // 1. Resolve address to LatLng using Geocoder
                val destinationLatLng = withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        val addresses = geocoder.getFromLocationName(destinationQuery, 1)
                        if (!addresses.isNullOrEmpty()) {
                            val addr = addresses[0]
                            Log.d("ROUTE_DEBUG", "Geocoder found location: ${addr.latitude}, ${addr.longitude}")
                            LatLng(addr.latitude, addr.longitude)
                        } else {
                            Log.e("ROUTE_DEBUG", "Geocoder found no addresses for: $destinationQuery")
                            null
                        }
                    } catch (e: Exception) {
                        Log.e("ROUTE_DEBUG", "Geocoder exception", e)
                        null
                    }
                }

                if (destinationLatLng == null) {
                    Log.e("ROUTE_DEBUG", "Could not find location for: $destinationQuery")
                    _isLoading.value = false
                    return@launch
                }

                _destinationLatLng.value = destinationLatLng
                val destinationStr = "${destinationLatLng.latitude},${destinationLatLng.longitude}"
                Log.d("LOCATION_DEBUG", "Destination LatLng: $destinationStr")
                
                // 2. Call Directions API
                Log.d("DIRECTIONS_API", "Requesting directions from $originStr to $destinationStr")
                val response = directionsApi.getDirections(originStr, destinationStr, apiKey)
                
                if (response.isSuccessful) {
                    val body = response.body()
                    Log.d("DIRECTIONS_API", "Response Status: ${body?.status}")
                    
                    if (body != null && body.status == "OK") {
                        val rawRoutes = body.routes
                        Log.d("DIRECTIONS_API", "Found ${rawRoutes.size} raw routes")
                        
                        if (rawRoutes.isEmpty()) {
                            Log.w("ROUTE_DEBUG", "API returned OK but empty routes list")
                        }
                        
                        val evaluatedRoutes = rawRoutes.mapIndexed { index, route ->
                            evaluateRouteSafety(route, index)
                        }.sortedByDescending { it.safetyScore }
                        
                        _routes.value = evaluatedRoutes
                        if (evaluatedRoutes.isNotEmpty()) {
                            _selectedRoute.value = evaluatedRoutes.first()
                            Log.d("ROUTE_DEBUG", "Selected safest route with score: ${evaluatedRoutes.first().safetyScore}")
                        }
                        Log.d("ROUTE_DEBUG", "Successfully loaded and evaluated ${evaluatedRoutes.size} routes")
                    } else {
                        Log.e("DIRECTIONS_API", "API Error Status: ${body?.status}. Check if Directions API is enabled.")
                    }
                } else {
                    Log.e("DIRECTIONS_API", "HTTP Error: ${response.code()} ${response.message()}")
                }
            } catch (e: Exception) {
                Log.e("ROUTE_DEBUG", "Network or parsing error in fetchRoutes", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun fetchNearbyEmergencyPlaces(location: LatLng) {
        val locStr = "${location.latitude},${location.longitude}"
        viewModelScope.launch {
            try {
                val policeResponse = placesApi.getNearbyPlaces(locStr, 5000, "police", apiKey)
                val hospitalResponse = placesApi.getNearbyPlaces(locStr, 5000, "hospital", apiKey)
                
                val places = mutableListOf<EmergencyPlace>()
                
                policeResponse.body()?.results?.forEach { 
                    places.add(EmergencyPlace(it.name, LatLng(it.geometry.location.lat, it.geometry.location.lng), "Police"))
                }
                
                hospitalResponse.body()?.results?.forEach { 
                    places.add(EmergencyPlace(it.name, LatLng(it.geometry.location.lat, it.geometry.location.lng), "Hospital"))
                }
                
                _nearbyEmergencyPlaces.value = places
                Log.d("SAFE_NAVIGATION", "Found ${places.size} nearby emergency places")
            } catch (e: Exception) {
                Log.e("SAFE_NAVIGATION", "Places API error", e)
            }
        }
    }

    private fun evaluateRouteSafety(route: RouteInfo, index: Int): RouteWithSafety {
        var score = 70.0 
        score += (route.legs.firstOrNull()?.steps?.size ?: 0) * 0.3
        
        if (index == 1 && index < 2) score += 15.0
        
        val type = when {
            index == 1 -> "Safest"
            index == 0 -> "Fastest"
            else -> "Shortest"
        }
        
        return RouteWithSafety(route, score.coerceIn(0.0, 100.0), type)
    }

    fun selectRoute(route: RouteWithSafety) {
        _selectedRoute.value = route
    }

    override fun onCleared() {
        super.onCleared()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }
}

data class RouteWithSafety(
    val route: RouteInfo,
    val safetyScore: Double,
    val type: String
)

data class EmergencyPlace(
    val name: String,
    val location: LatLng,
    val type: String
)
