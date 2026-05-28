package com.womensafety.shield

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.womensafety.shield.receiver.VolumeButtonReceiver
import com.womensafety.shield.service.SOSService
import com.womensafety.shield.ui.screens.DashboardScreen
import com.womensafety.shield.ui.screens.LoginScreen
import com.womensafety.shield.ui.screens.RegisterScreen
import com.womensafety.shield.ui.screens.WelcomeScreen
import com.womensafety.shield.ui.screens.PermissionsScreen
import com.womensafety.shield.ui.screens.NearbyHelpScreen
import com.womensafety.shield.ui.screens.NavigationScreen
import com.womensafety.shield.ui.screens.LiveTrackingScreen
import com.womensafety.shield.ui.screens.GuardiansScreen
import com.womensafety.shield.ui.screens.HistoryScreen
import com.womensafety.shield.ui.screens.SettingsScreen
import com.womensafety.shield.ui.screens.TroubleshootingScreen
import com.womensafety.shield.ui.screens.EmergencyContactsScreen
import com.womensafety.shield.ui.screens.SafetyTipsScreen
import com.womensafety.shield.ui.theme.WomenSafetyShieldTheme

import com.womensafety.shield.service.TriggerService
import com.womensafety.shield.service.VoiceSOSService

import android.content.Context
import androidx.lifecycle.lifecycleScope
import com.womensafety.shield.util.LocaleHelper
import com.womensafety.shield.data.preferences.PreferencesManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val preferencesManager = PreferencesManager(newBase)
        val languageCode = runBlocking { preferencesManager.selectedLanguage.first() }
        super.attachBaseContext(LocaleHelper.setLocale(newBase, languageCode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        observeTriggers()
        setContent {
            WomenSafetyShieldTheme {
                AppNavigation()
            }
        }
    }

    private fun observeTriggers() {
        val preferencesManager = PreferencesManager(this)
        
        // Observe Voice SOS
        lifecycleScope.launch {
            preferencesManager.voiceSosEnabled.collect { enabled ->
                if (enabled) {
                    startVoiceSOSService()
                } else {
                    stopVoiceSOSService()
                }
            }
        }
        
        // Observe Power/Volume Button Triggers
        lifecycleScope.launch {
            preferencesManager.powerButtonEnabled.collect { enabled ->
                if (enabled) {
                    startTriggerService()
                } else {
                    stopTriggerService()
                }
            }
        }
    }

    private fun startVoiceSOSService() {
        val intent = Intent(this, VoiceSOSService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopVoiceSOSService() {
        val intent = Intent(this, VoiceSOSService::class.java)
        stopService(intent)
    }

    private fun startTriggerService() {
        val intent = Intent(this, TriggerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopTriggerService() {
        val intent = Intent(this, TriggerService::class.java)
        stopService(intent)
    }
    
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                VolumeButtonReceiver.onVolumeButtonPressed()
                if (VolumeButtonReceiver.shouldTriggerSOS()) {
                    triggerSOS()
                    VolumeButtonReceiver.reset()
                }
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
    
    private fun triggerSOS() {
        val intent = Intent(this, SOSService::class.java).apply {
            action = SOSService.ACTION_START_SOS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val authViewModel: com.womensafety.shield.viewmodel.AuthViewModel = viewModel()
    val currentUser by authViewModel.currentUser.collectAsState()
    
    var hasSeenPermissions by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(true) }
    
    // Check for existing session
    LaunchedEffect(Unit) {
        authViewModel.checkSession()
        kotlinx.coroutines.delay(500)
        isCheckingSession = false
    }
    
    val startDestination = if (isCheckingSession) {
        "welcome"
    } else if (currentUser != null) {
        "dashboard"
    } else {
        "login"
    }
    
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable("login") {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate("permissions") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate("register")
                }
            )
        }
        
        composable("register") {
            RegisterScreen(
                onRegisterSuccess = {
                    navController.navigate("permissions") {
                        popUpTo("register") { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                }
            )
        }

        composable("register_test") {
            com.womensafety.shield.ui.screens.RegisterTestScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        composable("welcome") {
            WelcomeScreen(
                onNavigateToMain = {
                    if (currentUser == null) {
                        navController.navigate("login") {
                            popUpTo("welcome") { inclusive = true }
                        }
                    } else if (!hasSeenPermissions) {
                        navController.navigate("permissions") {
                            popUpTo("welcome") { inclusive = true }
                        }
                    } else {
                        navController.navigate("dashboard") {
                            popUpTo("welcome") { inclusive = true }
                        }
                    }
                }
            )
        }
        
        composable("permissions") {
            PermissionsScreen(
                onAllPermissionsGranted = {
                    hasSeenPermissions = true
                    navController.navigate("dashboard") {
                        popUpTo("permissions") { inclusive = true }
                    }
                }
            )
        }
        
        composable("dashboard") {
            DashboardScreen(
                onNavigateToContacts = { navController.navigate("contacts") },
                onNavigateToHistory = { navController.navigate("history") },
                onNavigateToSettings = { navController.navigate("settings") },
                onNavigateToEmergency = { navController.navigate("emergency") },
                onNavigateToNavigation = { navController.navigate("navigation") },
                onNavigateToLiveTracking = { navController.navigate("live_tracking") },
                onNavigateToNearby = { navController.navigate("nearby_help") }
            )
        }

        composable("safety_tips") {
            SafetyTipsScreen(onNavigateBack = { navController.popBackStack() })
        }
        
        composable("nearby_help") {
            NearbyHelpScreen(onNavigateBack = { navController.popBackStack() })
        }
        
        composable("navigation") {
            NavigationScreen(onNavigateBack = { navController.popBackStack() })
        }
        
        composable("live_tracking") {
            LiveTrackingScreen(onNavigateBack = { navController.popBackStack() })
        }
        
        composable("contacts") {
            GuardiansScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        composable("history") {
            HistoryScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        composable("settings") {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToTroubleshooting = { navController.navigate("troubleshooting") },
                onNavigateToSafetyTips = { navController.navigate("safety_tips") }
            )
        }
        
        composable("troubleshooting") {
            TroubleshootingScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        
        composable("emergency") {
            EmergencyContactsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
