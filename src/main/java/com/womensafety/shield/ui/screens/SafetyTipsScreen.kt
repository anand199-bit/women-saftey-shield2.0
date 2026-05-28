package com.womensafety.shield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.womensafety.shield.data.model.SafetyTip
import com.womensafety.shield.ui.components.GradientBackground
import com.womensafety.shield.ui.theme.BabyPink
import com.womensafety.shield.ui.theme.DarkPurple
import com.womensafety.shield.ui.theme.HotPink
import com.womensafety.shield.ui.theme.TextSecondary
import com.womensafety.shield.viewmodel.SafetyTipsViewModel

data class CategoryInfo(val id: String, val stringRes: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyTipsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SafetyTipsViewModel = viewModel()
) {
    val context = LocalContext.current
    val tips by viewModel.tips.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()

    val categories = remember {
        listOf(
            CategoryInfo("personal", com.womensafety.shield.R.string.category_personal),
            CategoryInfo("night", com.womensafety.shield.R.string.category_night),
            CategoryInfo("transport", com.womensafety.shield.R.string.category_transport),
            CategoryInfo("cyber", com.womensafety.shield.R.string.category_cyber),
            CategoryInfo("emergency", com.womensafety.shield.R.string.category_emergency),
            CategoryInfo("defense", com.womensafety.shield.R.string.category_defense),
            CategoryInfo("fake_call", com.womensafety.shield.R.string.category_fake_call),
            CategoryInfo("sos", com.womensafety.shield.R.string.category_sos),
            CategoryInfo("live_tracking", com.womensafety.shield.R.string.category_live_tracking)
        )
    }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(context.getString(com.womensafety.shield.R.string.safety_tips_title), fontWeight = FontWeight.Bold, color = HotPink) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = context.getString(com.womensafety.shield.R.string.back), tint = HotPink)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White.copy(alpha = 0.9f))
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(context.getString(com.womensafety.shield.R.string.search_tips)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HotPink) },
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = HotPink,
                        unfocusedBorderColor = Color.LightGray
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Category Filter
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { viewModel.onCategorySelected(null) },
                            label = { Text(context.getString(com.womensafety.shield.R.string.all_categories)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HotPink,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                    items(categories) { categoryInfo ->
                        FilterChip(
                            selected = selectedCategory == categoryInfo.id,
                            onClick = { viewModel.onCategorySelected(categoryInfo.id) },
                            label = { Text(context.getString(categoryInfo.stringRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HotPink,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tips List
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(tips) { tip ->
                        SafetyTipCard(tip = tip)
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun SafetyTipCard(tip: SafetyTip) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val categoryName = remember(tip.category, context) {
        when (tip.category) {
            "personal" -> context.getString(com.womensafety.shield.R.string.category_personal)
            "night" -> context.getString(com.womensafety.shield.R.string.category_night)
            "transport" -> context.getString(com.womensafety.shield.R.string.category_transport)
            "cyber" -> context.getString(com.womensafety.shield.R.string.category_cyber)
            "emergency" -> context.getString(com.womensafety.shield.R.string.category_emergency)
            "defense" -> context.getString(com.womensafety.shield.R.string.category_defense)
            "fake_call" -> context.getString(com.womensafety.shield.R.string.category_fake_call)
            "sos" -> context.getString(com.womensafety.shield.R.string.category_sos)
            "live_tracking" -> context.getString(com.womensafety.shield.R.string.category_live_tracking)
            else -> tip.category
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(BabyPink.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (tip.category) {
                            "cyber" -> Icons.Default.VpnKey
                            "night" -> Icons.Default.NightsStay
                            "transport" -> Icons.Default.DirectionsBus
                            "emergency" -> Icons.Default.MedicalServices
                            "defense" -> Icons.Default.Security
                            "sos" -> Icons.Default.Emergency
                            "live_tracking" -> Icons.Default.LocationOn
                            else -> Icons.Default.HealthAndSafety
                        },
                        contentDescription = null,
                        tint = HotPink,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tip.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = DarkPurple
                    )
                    Text(
                        text = categoryName,
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = HotPink
                )
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = tip.content,
                    fontSize = 14.sp,
                    color = Color.DarkGray,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
