package com.womensafety.shield.ui.screens

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*
import com.womensafety.shield.R
import com.womensafety.shield.service.TrackingService
import com.womensafety.shield.ui.theme.*
import com.womensafety.shield.viewmodel.NavigationViewModel
import com.womensafety.shield.viewmodel.RouteWithSafety

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationScreen(
    onNavigateBack: () -> Unit,
    viewModel: NavigationViewModel = viewModel()
) {
    val context = LocalContext.current
    val routes by viewModel.routes.collectAsState()
    val selectedRoute by viewModel.selectedRoute.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val currentLocation by viewModel.currentLocation.collectAsState()
    val nearbyPlaces by viewModel.nearbyEmergencyPlaces.collectAsState()
    val destinationLatLng by viewModel.destinationLatLng.collectAsState()
    
    var destinationText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(28.6139, 77.2090), 12f)
    }

    // Auto-follow current location initially
    LaunchedEffect(currentLocation) {
        if (selectedRoute == null && currentLocation != null) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(currentLocation!!, 15f)
            )
        }
    }

    // Zoom to fit route when selected
    LaunchedEffect(selectedRoute) {
        selectedRoute?.let { routeWithSafety ->
            try {
                val points = decodePolyline(routeWithSafety.route.overview_polyline.points)
                Log.d("POLYLINE_DEBUG", "Decoded ${points.size} points for polyline")
                
                if (points.isNotEmpty()) {
                    val bounds = LatLngBounds.builder().apply {
                        points.forEach { p: LatLng -> include(p) }
                        currentLocation?.let { include(it) }
                    }.build()
                    
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngBounds(bounds, 150)
                    )
                    Log.d("MAP_DEBUG", "Camera zoomed to route bounds successfully")
                } else {
                    Log.e("POLYLINE_DEBUG", "Route overview_polyline contains NO points")
                }
            } catch (e: Exception) {
                Log.e("MAP_DEBUG", "Error fitting route bounds", e)
            }
        }
    }

    // Launch Google Maps Navigation automatically when destination is found
    LaunchedEffect(destinationLatLng) {
        destinationLatLng?.let { latLng ->
            Log.d("NAV_DEBUG", "Launching Google Maps for: ${latLng.latitude}, ${latLng.longitude}")
            
            // Start our tracking service first for safety
            val trackingIntent = Intent(context, TrackingService::class.java).apply {
                action = TrackingService.ACTION_START_TRACKING
            }
            context.startForegroundService(trackingIntent)
            
            // Launch Google Maps
            val gmmIntentUri = Uri.parse("google.navigation:q=${latLng.latitude},${latLng.longitude}&mode=w")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
                setPackage("com.google.android.apps.maps")
            }
            
            try {
                context.startActivity(mapIntent)
            } catch (e: Exception) {
                Log.e("NAV_DEBUG", "Google Maps not found, falling back to browser")
                val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${latLng.latitude},${latLng.longitude}&travelmode=walking")
                context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(context.getString(R.string.safe_navigation), fontWeight = FontWeight.Bold, color = HotPink) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = context.getString(R.string.back), tint = HotPink)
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
                // Emergency Places Markers
                nearbyPlaces.forEach { place ->
                    Marker(
                        state = MarkerState(position = place.location),
                        title = place.name,
                        snippet = place.type,
                        icon = BitmapDescriptorFactory.defaultMarker(
                            if (place.type == "Police") BitmapDescriptorFactory.HUE_BLUE 
                            else BitmapDescriptorFactory.HUE_RED
                        )
                    )
                }

                // Selected Route Polyline
                selectedRoute?.let { routeWithSafety ->
                    val path = decodePolyline(routeWithSafety.route.overview_polyline.points)
                    Log.d("POLYLINE_DEBUG", "Rendering polyline with ${path.size} points")
                    
                    Polyline(
                        points = path,
                        color = HotPink,
                        width = 12f,
                        jointType = com.google.android.gms.maps.model.JointType.ROUND,
                        startCap = com.google.android.gms.maps.model.RoundCap(),
                        endCap = com.google.android.gms.maps.model.RoundCap()
                    )
                    
                    // Destination Marker
                    if (path.isNotEmpty()) {
                        val dest = path.last()
                        Log.d("ROUTE_DEBUG", "Adding destination marker at: ${dest.latitude}, ${dest.longitude}")
                        Marker(
                            state = MarkerState(position = dest),
                            title = "Destination",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
                        )
                    }
                }
            }
            
            // Search Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.TopCenter)
            ) {
                OutlinedTextField(
                    value = destinationText,
                    onValueChange = { destinationText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(Color.White, RoundedCornerShape(12.dp)),
                    placeholder = { Text("Enter destination name") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HotPink) },
                    trailingIcon = {
                        if (destinationText.isNotEmpty()) {
                            IconButton(onClick = { destinationText = "" }) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (destinationText.isNotBlank()) {
                            Log.d("SAFE_NAVIGATION", "Search initiated for: $destinationText")
                            viewModel.fetchRoutes(destinationText)
                        }
                        focusManager.clearFocus()
                    }),
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        containerColor = Color.White,
                        focusedBorderColor = HotPink,
                        unfocusedBorderColor = Color.Transparent
                    )
                )
                
                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        color = HotPink
                    )
                }
            }
            
            // Route Info Card
            selectedRoute?.let { route ->
                RouteInfoCard(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    route = route,
                    onStartNavigation = {
                        val intent = Intent(context, TrackingService::class.java).apply {
                            action = TrackingService.ACTION_START_TRACKING
                        }
                        context.startForegroundService(intent)
                        android.widget.Toast.makeText(context, "Safe Navigation Started", android.widget.Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

/**
 * Decodes a polyline points string into a list of LatLng.
 */
fun decodePolyline(encoded: String): List<LatLng> {
    val poly = ArrayList<LatLng>()
    var index = 0
    val len = encoded.length
    var lat = 0
    var lng = 0

    while (index < len) {
        var b: Int
        var shift = 0
        var result = 0
        do {
            b = encoded[index++].code - 63
            result = result or (b and 0x1f shl shift)
            shift += 5
        } while (b >= 0x20)
        val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
        lat += dlat

        shift = 0
        result = 0
        do {
            b = encoded[index++].code - 63
            result = result or (b and 0x1f shl shift)
            shift += 5
        } while (b >= 0x20)
        val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
        lng += dlng

        val p = LatLng(lat.toDouble() / 1E5, lng.toDouble() / 1E5)
        poly.add(p)
    }
    return poly
}

@Composable
fun RouteInfoCard(
    modifier: Modifier, 
    route: RouteWithSafety,
    onStartNavigation: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Badge(
                    containerColor = if (route.type == "Safest") Color(0xFF4CAF50).copy(alpha = 0.2f) else Lavender.copy(alpha = 0.2f),
                    contentColor = if (route.type == "Safest") Color(0xFF2E7D32) else HotPink
                ) {
                    Text(if (route.type == "Safest") context.getString(R.string.safest) else route.type, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontWeight = FontWeight.Bold)
                }
                
                Text(
                    text = context.getString(R.string.safety_score, route.safetyScore.toInt()),
                    color = if (route.safetyScore > 80) Color(0xFF2E7D32) else DeepPink,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InfoItem(Icons.Default.Schedule, route.route.legs.first().duration.text, context.getString(R.string.eta))
                InfoItem(Icons.Default.Route, route.route.legs.first().distance.text, context.getString(R.string.distance))
            }
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Button(
                onClick = onStartNavigation,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HotPink)
            ) {
                Text(context.getString(R.string.start_safe_navigation), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun InfoItem(icon: ImageVector, value: String, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = HotPink, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = DarkPurple)
            Text(label, fontSize = 12.sp, color = TextSecondary)
        }
    }
}
