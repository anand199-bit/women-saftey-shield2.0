package com.womensafety.shield.util

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

object MapsUtils {
    /**
     * Retrieves the Google Maps API Key from the AndroidManifest metadata.
     */
    fun getApiKey(context: Context): String {
        return try {
            val ai = context.packageManager.getApplicationInfo(
                context.packageName,
                PackageManager.GET_META_DATA
            )
            val bundle = ai.metaData
            val key = bundle.getString("com.google.android.geo.API_KEY") ?: ""
            if (key.isEmpty() || key == "YOUR_API_KEY_HERE") {
                Log.e("DIRECTIONS_API", "CRITICAL: Google Maps API Key is MISSING or DEFAULT in AndroidManifest.xml")
            } else {
                Log.d("DIRECTIONS_API", "API Key retrieved successfully")
            }
            key
        } catch (e: Exception) {
            Log.e("DIRECTIONS_API", "FAILED to retrieve API Key from Manifest", e)
            ""
        }
    }
}
