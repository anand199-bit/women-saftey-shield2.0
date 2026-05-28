package com.womensafety.shield.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class SOSViewModel(application: Application) : AndroidViewModel(application) {
    private val _isSOSActive = MutableStateFlow(false)
    val isSOSActive = _isSOSActive.asStateFlow()

    private val _lastTriggerTime = MutableStateFlow(0L)
    private val COOLDOWN_MS = 5000L // 5 seconds cooldown

    fun canTriggerSOS(): Boolean {
        val currentTime = System.currentTimeMillis()
        if (currentTime - _lastTriggerTime.value < COOLDOWN_MS) {
            return false
        }
        _lastTriggerTime.value = currentTime
        return true
    }

    fun startSOS() {
        _isSOSActive.value = true
    }

    fun stopSOS() {
        _isSOSActive.value = false
    }
}
