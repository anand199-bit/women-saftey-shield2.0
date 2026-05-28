package com.womensafety.shield.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.womensafety.shield.R
import com.womensafety.shield.service.SOSService
import com.womensafety.shield.ui.components.GradientBackground
import com.womensafety.shield.ui.components.SOSButton
import com.womensafety.shield.ui.theme.BabyPink
import com.womensafety.shield.ui.theme.DarkPurple
import com.womensafety.shield.ui.theme.DeepPink
import com.womensafety.shield.ui.theme.HotPink
import com.womensafety.shield.ui.theme.Lavender
import com.womensafety.shield.ui.theme.TextSecondary
import com.womensafety.shield.util.BatteryUtils
import com.womensafety.shield.viewmodel.SOSViewModel
import com.womensafety.shield.viewmodel.SafetyTipsViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToContacts: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToEmergency: () -> Unit = {},
    onNavigateToNavigation: () -> Unit = {},
    onNavigateToLiveTracking: () -> Unit = {},
    onNavigateToNearby: () -> Unit = {},
    viewModel: SOSViewModel = viewModel()
) {
    val context = LocalContext.current
    val isSOSActive by viewModel.isSOSActive.collectAsState()

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            context.getString(R.string.dashboard_title),
                            fontWeight = FontWeight.Bold,
                            color = HotPink
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White.copy(alpha = 0.9f)
                    ),
                    actions = {
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = context.getString(R.string.settings_title),
                                tint = HotPink
                            )
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Status Card
                    StatusCard(isSOSActive = isSOSActive)
                    
                    // Battery Status Card
                    BatteryStatusCard()
                }
                
                // SOS Button
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    SOSButton(
                        onClick = {
                            if (isSOSActive) {
                                viewModel.stopSOS()
                                val intent = Intent(context, SOSService::class.java).apply {
                                    action = SOSService.ACTION_STOP_SOS
                                }
                                context.startService(intent)
                            } else {
                                if (viewModel.canTriggerSOS()) {
                                    viewModel.startSOS()
                                    val intent = Intent(context, SOSService::class.java).apply {
                                        action = SOSService.ACTION_START_SOS
                                    }
                                    context.startForegroundService(intent)
                                    android.widget.Toast.makeText(context, context.getString(R.string.sos_sent), android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    android.widget.Toast.makeText(context, context.getString(R.string.please_wait), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        isActive = isSOSActive
                    )
                }
                
                // Quick Actions
                QuickActionsGrid(
                    onContactsClick = onNavigateToContacts,
                    onHistoryClick = onNavigateToHistory,
                    onEmergencyClick = onNavigateToEmergency,
                    onNavigationClick = onNavigateToNavigation,
                    onLiveTrackingClick = onNavigateToLiveTracking,
                    onNearbyClick = onNavigateToNearby
                )
            }
        }
    }
}

@Composable
fun StatusCard(isSOSActive: Boolean) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = if (isSOSActive) {
                            listOf(DeepPink.copy(alpha = 0.3f), HotPink.copy(alpha = 0.2f))
                        } else {
                            listOf(BabyPink.copy(alpha = 0.3f), Lavender.copy(alpha = 0.2f))
                        }
                    )
                )
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSOSActive) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isSOSActive) DeepPink else HotPink,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = if (isSOSActive) context.getString(R.string.status_active) else context.getString(R.string.status_safe),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSOSActive) DeepPink else HotPink
                )
                Text(
                    text = if (isSOSActive) context.getString(R.string.status_active_desc) else context.getString(R.string.status_safe_desc),
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
fun QuickActionsGrid(
    onContactsClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onEmergencyClick: () -> Unit,
    onNavigationClick: () -> Unit,
    onLiveTrackingClick: () -> Unit,
    onNearbyClick: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                icon = Icons.Default.Shield,
                title = context.getString(R.string.guardians_title),
                onClick = onContactsClick,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                icon = Icons.Default.History,
                title = context.getString(R.string.history_title),
                onClick = onHistoryClick,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                icon = Icons.Default.Navigation,
                title = context.getString(R.string.safe_nav),
                onClick = onNavigationClick,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                icon = Icons.Default.LocationOn,
                title = context.getString(R.string.live_track),
                onClick = onLiveTrackingClick,
                modifier = Modifier.weight(1f)
            )
        }
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                icon = Icons.Default.LocalHospital,
                title = "Nearby Help",
                onClick = onNearbyClick,
                modifier = Modifier.weight(1f)
            )
            QuickActionCard(
                icon = Icons.Default.Emergency,
                title = "Helplines",
                onClick = onEmergencyClick,
                modifier = Modifier.weight(1f),
                isEmergency = true
            )
        }
    }
}

@Composable
fun QuickActionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEmergency: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = modifier
            .height(if (isEmergency) 80.dp else 100.dp)
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = if (isEmergency) {
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFFF1744).copy(alpha = 0.2f),
                                DeepPink.copy(alpha = 0.15f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                BabyPink.copy(alpha = 0.2f),
                                Lavender.copy(alpha = 0.1f)
                            )
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isEmergency) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color(0xFFD32F2F),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD32F2F)
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = HotPink,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkPurple
                    )
                }
            }
        }
    }
}

@Composable
fun BatteryStatusCard() {
    val context = LocalContext.current
    var batteryInfo by remember { mutableStateOf(BatteryUtils.getBatteryInfo(context)) }
    
    // Update battery info every 30 seconds
    LaunchedEffect(Unit) {
        while (true) {
            batteryInfo = BatteryUtils.getBatteryInfo(context)
            delay(30000)
        }
    }
    
    val batteryColor = BatteryUtils.getBatteryColor(batteryInfo.level)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            batteryColor.copy(alpha = 0.2f),
                            BabyPink.copy(alpha = 0.1f)
                        )
                    )
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Battery Icon
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = batteryColor.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (batteryInfo.isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryStd,
                        contentDescription = "Battery",
                        tint = batteryColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Battery Info
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${batteryInfo.level}%",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = batteryColor
                        )
                        if (batteryInfo.isCharging) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Charging",
                                tint = batteryColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = if (batteryInfo.isCharging) context.getString(R.string.battery_charging) else context.getString(R.string.battery_level),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                }
            }
            
            // Battery Health Indicator
            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = context.getString(batteryInfo.healthResId),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (batteryInfo.healthResId == R.string.battery_health_good) batteryColor else DeepPink
                )
                if (batteryInfo.level < 20 && !batteryInfo.isCharging) {
                    Text(
                        text = context.getString(R.string.battery_low),
                        fontSize = 11.sp,
                        color = DeepPink,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
