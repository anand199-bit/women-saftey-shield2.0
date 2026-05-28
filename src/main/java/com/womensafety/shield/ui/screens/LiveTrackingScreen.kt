package com.womensafety.shield.ui.screens

import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.womensafety.shield.service.TrackingService
import com.womensafety.shield.ui.theme.*
import com.womensafety.shield.viewmodel.AuthViewModel
import com.womensafety.shield.viewmodel.LiveTrackingViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTrackingScreen(
    onNavigateBack: () -> Unit,
    trackingViewModel: LiveTrackingViewModel = viewModel(),
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    val isTrackingActive by trackingViewModel.isTrackingActive.collectAsState()
    val currentLocation by trackingViewModel.currentLocation.collectAsState()
    val currentUser by authViewModel.currentUser.collectAsState()
    
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(currentLocation ?: LatLng(0.0, 0.0), 17f)
    }

    // Follow current location
    LaunchedEffect(currentLocation) {
        currentLocation?.let {
            cameraPositionState.animate(CameraUpdateFactory.newLatLng(it))
            Log.d("MAP_DEBUG", "Camera moved to: ${it.latitude}, ${it.longitude}")
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Real-Time Tracking", fontWeight = FontWeight.Bold, color = HotPink) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = HotPink)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraPositionState,
                uiSettings = MapUiSettings(myLocationButtonEnabled = true),
                properties = MapProperties(isMyLocationEnabled = true)
            ) {
                currentLocation?.let {
                    Marker(
                        state = MarkerState(position = it),
                        title = "Your Location",
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE)
                    )
                }
            }
            
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Tracking Controls Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = if (isTrackingActive) "Live Tracking Active" else "Ready to Share Location",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isTrackingActive) Color(0xFF2E7D32) else DarkPurple
                        )
                        
                        if (isTrackingActive) {
                            Text(
                                text = "Your movement is being shared in real-time",
                                fontSize = 14.sp,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    try {
                                        if (!isTrackingActive) {
                                            val sid = trackingViewModel.startTracking()
                                            
                                            val intent = Intent(context, TrackingService::class.java).apply {
                                                action = TrackingService.ACTION_START_TRACKING
                                                putExtra(TrackingService.EXTRA_USER_ID, currentUser?.id?.toString() ?: "anonymous")
                                                putExtra(TrackingService.EXTRA_USER_NAME, currentUser?.name ?: "User")
                                                putExtra(TrackingService.EXTRA_SESSION_ID, sid)
                                            }
                                            context.startForegroundService(intent)
                                            Log.i("LIVE_TRACKING", "Tracking session $sid initiated")
                                            
                                            // Automatically trigger share
                                            val link = trackingViewModel.getShareableLink()
                                            if (link != null) {
                                                val shareText = "Track my LIVE movement for safety: $link\n\nStay safe with Women Safety Shield."
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Live Tracking Link"))
                                            }
                                        } else {
                                            trackingViewModel.stopTracking()
                                            val intent = Intent(context, TrackingService::class.java).apply {
                                                action = TrackingService.ACTION_STOP_TRACKING
                                            }
                                            context.stopService(intent)
                                            Log.i("LIVE_TRACKING", "Tracking stopped by user")
                                        }
                                    } catch (e: Exception) {
                                        Log.e("LIVE_TRACKING", "Error: ${e.message}", e)
                                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f).height(50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isTrackingActive) DeepPink else HotPink
                                )
                            ) {
                                Text(if (isTrackingActive) "Stop Tracking" else "Start Sharing")
                            }
                            
                            if (isTrackingActive) {
                                IconButton(
                                    onClick = {
                                        try {
                                            val link = trackingViewModel.getShareableLink()
                                            if (link != null) {
                                                val shareText = "Track my LIVE movement for safety: $link\n\nStay safe with Women Safety Shield."
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Live Tracking Link"))
                                                Log.i("SHARE_LOCATION", "Manual share triggered")
                                            }
                                        } catch (e: Exception) {
                                            Log.e("SHARE_LOCATION", "Sharing failed: ${e.message}")
                                            Toast.makeText(context, "Sharing failed", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(50.dp)
                                        .background(Lavender.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Share", tint = HotPink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
