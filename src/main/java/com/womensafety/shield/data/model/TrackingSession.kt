package com.womensafety.shield.data.model

data class TrackingSession(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val speed: Float = 0f,
    val batteryLevel: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val isEmergency: Boolean = false,
    val destinationLat: Double? = null,
    val destinationLng: Double? = null,
    val status: String = "active" // active, completed, expired
)
