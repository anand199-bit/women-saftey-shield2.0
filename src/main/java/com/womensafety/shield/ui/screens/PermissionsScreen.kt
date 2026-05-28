package com.womensafety.shield.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.accompanist.permissions.*
import com.womensafety.shield.ui.components.GradientBackground
import com.womensafety.shield.ui.theme.*

import com.womensafety.shield.service.accessibility.WhatsAppAccessibilityService
import com.womensafety.shield.util.DeviceUtils

data class PermissionInfo(
    val id: String,
    val permission: String?,
    val title: String,
    val description: String,
    val icon: ImageVector
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionsScreen(
    onAllPermissionsGranted: () -> Unit
) {
    val context = LocalContext.current
    
    val permissionsList = remember {
        buildList {
            add(PermissionInfo("location", Manifest.permission.ACCESS_FINE_LOCATION, "Location", "Share your location in emergencies", Icons.Default.LocationOn))
            add(PermissionInfo("sms", Manifest.permission.SEND_SMS, "SMS", "Send emergency alerts via SMS", Icons.Default.Message))
            add(PermissionInfo("phone", Manifest.permission.CALL_PHONE, "Phone", "Make emergency calls", Icons.Default.Phone))
            add(PermissionInfo("phone_state", Manifest.permission.READ_PHONE_STATE, "Phone State", "Monitor call status for reliability", Icons.Default.SettingsPhone))
            add(PermissionInfo("mic", Manifest.permission.RECORD_AUDIO, "Microphone", "Record audio during emergencies", Icons.Default.Mic))
            add(PermissionInfo("camera", Manifest.permission.CAMERA, "Camera", "Capture photos/videos if needed", Icons.Default.Camera))
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(PermissionInfo("bg_location", Manifest.permission.ACCESS_BACKGROUND_LOCATION, "Background Location", "Track location even when app is closed. Select 'Allow all the time'.", Icons.Default.LocationOn))
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(PermissionInfo("notifications", Manifest.permission.POST_NOTIFICATIONS, "Notifications", "Show emergency alerts", Icons.Default.Notifications))
            }
            
            add(PermissionInfo("accessibility", null, "Accessibility Service", "Required for automatic WhatsApp sending", Icons.Default.Accessibility))
            add(PermissionInfo("battery", null, "Battery Optimization", "Ignore optimization for reliable background SOS", Icons.Default.BatteryChargingFull))
        }
    }
    
    val standardPermissions = permissionsList.mapNotNull { it.permission }
    val permissionsState = rememberMultiplePermissionsState(permissions = standardPermissions)
    
    // Custom check for Accessibility and Battery
    var isAccessibilityEnabled by remember { mutableStateOf(DeviceUtils.isAccessibilityServiceEnabled(context, WhatsAppAccessibilityService::class.java)) }
    var isBatteryOptimized by remember { mutableStateOf(!DeviceUtils.isBatteryOptimizationDisabled(context)) }

    // Update state when returning to screen
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isAccessibilityEnabled = DeviceUtils.isAccessibilityServiceEnabled(context, WhatsAppAccessibilityService::class.java)
                isBatteryOptimized = !DeviceUtils.isBatteryOptimizationDisabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val allGranted = permissionsState.allPermissionsGranted && isAccessibilityEnabled && !isBatteryOptimized
    
    LaunchedEffect(allGranted) {
        if (allGranted) {
            onAllPermissionsGranted()
        }
    }
    
    GradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(30.dp))
            
            Text(
                text = "Safety Setup",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = HotPink
            )
            
            Text(
                text = "Please grant these permissions for maximum safety",
                fontSize = 14.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(permissionsList) { permInfo ->
                    val isGranted = when (permInfo.id) {
                        "accessibility" -> isAccessibilityEnabled
                        "battery" -> !isBatteryOptimized
                        else -> {
                            permissionsState.permissions.find { it.permission == permInfo.permission }?.status?.isGranted ?: false
                        }
                    }
                    
                    PermissionCard(
                        permissionInfo = permInfo,
                        isGranted = isGranted,
                        onClick = {
                            when (permInfo.id) {
                                "accessibility" -> DeviceUtils.openAccessibilitySettings(context)
                                "battery" -> DeviceUtils.requestDisableBatteryOptimization(context)
                                "bg_location" -> {
                                    if (permissionsState.permissions.find { it.permission == Manifest.permission.ACCESS_FINE_LOCATION }?.status?.isGranted == true) {
                                        permissionsState.launchMultiplePermissionRequest()
                                    } else {
                                        // Request normal location first
                                        permissionsState.launchMultiplePermissionRequest()
                                    }
                                }
                                else -> {
                                    permissionsState.launchMultiplePermissionRequest()
                                }
                            }
                        }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = {
                    if (allGranted) {
                        onAllPermissionsGranted()
                    } else {
                        permissionsState.launchMultiplePermissionRequest()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HotPink)
            ) {
                Text(if (allGranted) "Finish Setup" else "Grant Missing Permissions", fontWeight = FontWeight.Bold)
            }
            
            TextButton(onClick = onAllPermissionsGranted, modifier = Modifier.padding(top = 8.dp)) {
                Text("Skip for now", color = TextSecondary)
            }
        }
    }
}

@Composable
fun PermissionCard(
    permissionInfo: PermissionInfo,
    isGranted: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(if (isGranted) Lavender else HotPink, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(permissionInfo.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(permissionInfo.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(permissionInfo.description, fontSize = 12.sp, color = TextSecondary, lineHeight = 16.sp)
            }
            
            Icon(
                imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Info,
                contentDescription = null,
                tint = if (isGranted) Lavender else HotPink.copy(alpha = 0.5f)
            )
        }
    }
}
