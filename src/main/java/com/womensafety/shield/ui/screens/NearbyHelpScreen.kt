package com.womensafety.shield.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import com.womensafety.shield.ui.theme.*
import com.womensafety.shield.ui.components.GradientBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyHelpScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    
    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(28.6139, 77.2090), 14f)
    }

    // Fetch current location
    LaunchedEffect(Unit) {
        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                location?.let {
                    val latLng = LatLng(it.latitude, it.longitude)
                    userLocation = latLng
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 14f)
                }
            }
        } catch (e: SecurityException) {
            // Permission might not be granted
        }
    }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Nearby Help",
                            fontWeight = FontWeight.Bold,
                            color = HotPink
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, context.getString(com.womensafety.shield.R.string.back), tint = HotPink)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.White.copy(alpha = 0.9f)
                    )
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Map Section
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(isMyLocationEnabled = userLocation != null),
                        uiSettings = MapUiSettings(myLocationButtonEnabled = true)
                    ) {
                        userLocation?.let {
                            Marker(
                                state = MarkerState(position = it),
                                title = "You",
                                snippet = "Your current location"
                            )
                        }
                    }
                }

                // Actions Section
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(16.dp, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)),
                    shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            "Nearby Services",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = DarkPurple
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Nearby Search Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NearbyActionButton(
                                icon = Icons.Default.LocalPolice,
                                label = context.getString(com.womensafety.shield.R.string.police_emergency).split(" ")[0],
                                onClick = { openGoogleMapsSearch(context, "police station", userLocation) },
                                modifier = Modifier.weight(1f)
                            )
                            NearbyActionButton(
                                icon = Icons.Default.LocalHospital,
                                label = context.getString(com.womensafety.shield.R.string.ambulance),
                                onClick = { openGoogleMapsSearch(context, "hospital", userLocation) },
                                modifier = Modifier.weight(1f)
                            )
                            NearbyActionButton(
                                icon = Icons.Default.SupportAgent,
                                label = context.getString(com.womensafety.shield.R.string.women_helpline).split(" ")[0],
                                onClick = { openGoogleMapsSearch(context, "women helpline", userLocation) },
                                modifier = Modifier.weight(1f)
                            )
                            NearbyActionButton(
                                icon = Icons.Default.Search,
                                label = "All",
                                onClick = { openGoogleMapsSearch(context, "emergency services", userLocation) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        
                        Text(
                            "Quick Emergency Dial",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = DarkPurple
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Dial Buttons
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.height(120.dp)
                        ) {
                            val dialButtons = listOf(
                                "100" to context.getString(com.womensafety.shield.R.string.police_emergency).split(" ")[0],
                                "112" to context.getString(com.womensafety.shield.R.string.national_emergency).split(" ")[0],
                                "1091" to context.getString(com.womensafety.shield.R.string.women_helpline).split(" ")[0],
                                "108" to context.getString(com.womensafety.shield.R.string.ambulance)
                            )
                            items(dialButtons) { (number, label) ->
                                QuickDialButton(number, label) {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                                    context.startActivity(intent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NearbyActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(60.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BabyPink.copy(alpha = 0.2f)),
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = HotPink, modifier = Modifier.size(24.dp))
            Text(label, fontSize = 11.sp, color = DarkPurple, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun QuickDialButton(
    number: String,
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, HotPink.copy(alpha = 0.3f))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Call, contentDescription = null, tint = HotPink, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(number, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DarkPurple)
                Text(label, fontSize = 10.sp, color = TextSecondary)
            }
        }
    }
}

private fun openGoogleMapsSearch(context: android.content.Context, query: String, location: LatLng?) {
    val lat = location?.latitude ?: 28.6139
    val lng = location?.longitude ?: 77.2090
    val uri = Uri.parse("geo:$lat,$lng?q=${Uri.encode(query)}&z=14")
    val mapIntent = Intent(Intent.ACTION_VIEW, uri)
    mapIntent.setPackage("com.google.android.apps.maps")
    try {
        context.startActivity(mapIntent)
    } catch (e: Exception) {
        // Fallback to browser
        val webUri = Uri.parse("https://www.google.com/maps/search/$query/@$lat,$lng,14z")
        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
    }
}
