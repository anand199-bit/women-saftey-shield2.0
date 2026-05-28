package com.womensafety.shield

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class WomenSafetyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            FirebaseApp.initializeApp(this)
            Log.i("FIREBASE_INIT", "Firebase initialized successfully in Application class")
        } catch (e: Exception) {
            Log.e("FIREBASE_INIT", "Error initializing Firebase: ${e.message}")
        }
    }
}
