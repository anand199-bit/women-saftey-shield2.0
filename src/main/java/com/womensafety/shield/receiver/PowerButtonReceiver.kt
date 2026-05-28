package com.womensafety.shield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.womensafety.shield.service.SOSService

/**
 * Receiver to detect Power Button double-press patterns via Screen ON/OFF intents.
 * Designed to work reliably in background and on lock screen.
 */
class PowerButtonReceiver : BroadcastReceiver() {
    
    companion object {
        private const val TAG = "POWER_SOS"
        private const val DEBUG_TAG = "BUTTON_TRIGGER"
        
        private var lastPressTime = 0L
        private var pressCount = 0
        
        // Requirements: 2 presses within 1500-2000ms
        private const val PRESS_INTERVAL_MAX = 2000L 
        private const val REQUIRED_PRESSES = 2
        
        // Requirements: 15-20 second cooldown
        private const val COOLDOWN_MS = 20000L
        private var lastTriggerTime = 0L
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_SCREEN_OFF || action == Intent.ACTION_SCREEN_ON) {
            val currentTime = SystemClock.elapsedRealtime()
            
            Log.d(DEBUG_TAG, "POWER_SOS: Power button interaction detected via $action")

            // 1. Cooldown Protection
            if (currentTime - lastTriggerTime < COOLDOWN_MS) {
                val remaining = (COOLDOWN_MS - (currentTime - lastTriggerTime)) / 1000
                Log.d(TAG, "BUTTON_TRIGGER: SOS trigger blocked by cooldown ($remaining s remaining)")
                return
            }

            // 2. Double Press Timing Logic
            val timeSinceLastPress = currentTime - lastPressTime
            
            if (timeSinceLastPress < PRESS_INTERVAL_MAX) {
                pressCount++
                Log.i(DEBUG_TAG, "BUTTON_TRIGGER: Button press detected. Count: $pressCount, Interval: ${timeSinceLastPress}ms")
                
                if (pressCount >= REQUIRED_PRESSES) {
                    Log.i(TAG, "SOS_TRIGGER: Double press threshold reached! Initiating SOS workflow.")
                    triggerSOS(context)
                    
                    // Reset state after success
                    pressCount = 0
                    lastTriggerTime = currentTime
                }
            } else {
                // Too long since last press, start new sequence
                Log.d(DEBUG_TAG, "BUTTON_TRIGGER: Interval too long (${timeSinceLastPress}ms). Resetting count to 1.")
                pressCount = 1
            }
            
            lastPressTime = currentTime
        }
    }

    private fun triggerSOS(context: Context) {
        try {
            val intent = Intent(context, SOSService::class.java).apply {
                action = SOSService.ACTION_START_SOS
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            
            Log.i(TAG, "SOS_TRIGGER: Success - SOSService signaled to start via Power Button")
        } catch (e: Exception) {
            Log.e(TAG, "SOS_TRIGGER: Failed to start SOS Service: ${e.message}", e)
            
            // Critical fallback for OEM devices with strict background restrictions
            try {
                val fallbackIntent = Intent(context, SOSService::class.java).apply {
                    action = SOSService.ACTION_START_SOS
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startService(fallbackIntent)
            } catch (e2: Exception) {
                Log.e(TAG, "SOS_TRIGGER: All service start attempts failed")
            }
        }
    }
}
