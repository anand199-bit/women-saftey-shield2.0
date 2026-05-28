package com.womensafety.shield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.womensafety.shield.service.TriggerService
import com.womensafety.shield.service.VoiceSOSService
import com.womensafety.shield.data.preferences.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.i("BootReceiver", "Boot Completed. Restoring services...")
            
            val preferencesManager = PreferencesManager(context)
            
            CoroutineScope(Dispatchers.IO).launch {
                // 1. Start Trigger Service (Power Button monitoring) if enabled
                val powerEnabled = preferencesManager.powerButtonEnabled.first()
                if (powerEnabled) {
                    Log.i("BootReceiver", "Power Button SOS was enabled. Starting TriggerService...")
                    val triggerIntent = Intent(context, TriggerService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(triggerIntent)
                    } else {
                        context.startService(triggerIntent)
                    }
                }
                
                // 2. Start Voice SOS Service if it was previously enabled
                val voiceEnabled = preferencesManager.voiceSosEnabled.first()
                if (voiceEnabled) {
                    Log.i("BootReceiver", "Voice SOS was enabled. Starting VoiceSOSService...")
                    val voiceIntent = Intent(context, VoiceSOSService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(voiceIntent)
                    } else {
                        context.startService(voiceIntent)
                    }
                }
            }
        }
    }
}
