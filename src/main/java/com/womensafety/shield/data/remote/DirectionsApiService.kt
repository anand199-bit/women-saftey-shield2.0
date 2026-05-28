package com.womensafety.shield.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

interface DirectionsApiService {
    @GET("maps/api/directions/json")
    suspend fun getDirections(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("key") apiKey: String,
        @Query("alternatives") alternatives: Boolean = true,
        @Query("mode") mode: String = "walking"
    ): Response<DirectionsResponse>
}

data class DirectionsResponse(
    val routes: List<RouteInfo>,
    val status: String
)

data class RouteInfo(
    val summary: String,
    val legs: List<Leg>,
    val overview_polyline: Polyline,
    val warnings: List<String>
)

data class Leg(
    val distance: TextValue,
    val duration: TextValue,
    val end_address: String,
    val start_address: String,
    val steps: List<Step>
)

data class Step(
    val distance: TextValue,
    val duration: TextValue,
    val end_location: LatLngLiteral,
    val html_instructions: String,
    val polyline: Polyline,
    val start_location: LatLngLiteral,
    val travel_mode: String
)

data class Polyline(
    val points: String
)

data class TextValue(
    val text: String,
    val value: Int
)

data class LatLngLiteral(
    val lat: Double,
    val lng: Double
)
