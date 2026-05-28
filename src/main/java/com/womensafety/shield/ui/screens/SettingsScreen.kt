package com.womensafety.shield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.womensafety.shield.ui.components.GradientBackground
import com.womensafety.shield.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToTroubleshooting: () -> Unit = {},
    onNavigateToSafetyTips: () -> Unit = {}
) {
    val context = LocalContext.current
    val preferencesManager = remember { com.womensafety.shield.data.preferences.PreferencesManager(context) }
    val scope = rememberCoroutineScope()
    
    val powerButtonEnabled by preferencesManager.powerButtonEnabled.collectAsState(initial = true)
    val volumeButtonEnabled by preferencesManager.volumeButtonEnabled.collectAsState(initial = false)
    val voiceSosEnabled by preferencesManager.voiceSosEnabled.collectAsState(initial = false)
    val countdownSeconds by preferencesManager.countdownSeconds.collectAsState(initial = 10)
    val autoRecording by preferencesManager.autoRecording.collectAsState(initial = true)
    val useCustomMessage by preferencesManager.useCustomMessage.collectAsState(initial = false)
    val customMessage by preferencesManager.customMessage.collectAsState(initial = "🚨 EMERGENCY! I need help!")
    val selectedLanguage by preferencesManager.selectedLanguage.collectAsState(initial = "en")
    
    var showCountdownDialog by remember { mutableStateOf(false) }
    var showCustomMessageDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    
    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            context.getString(com.womensafety.shield.R.string.settings_title),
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    SectionHeader(context.getString(com.womensafety.shield.R.string.language))
                }

                item {
                    SettingCard {
                        SettingItem(
                            icon = Icons.Default.Language,
                            title = context.getString(com.womensafety.shield.R.string.select_language),
                            description = when(selectedLanguage) {
                                "hi" -> context.getString(com.womensafety.shield.R.string.hindi)
                                "bn" -> context.getString(com.womensafety.shield.R.string.bengali)
                                else -> context.getString(com.womensafety.shield.R.string.english)
                            },
                            onClick = { showLanguageDialog = true }
                        )
                    }
                }

                item {
                    SectionHeader(context.getString(com.womensafety.shield.R.string.emergency_triggers))
                }
                
                item {
                    SettingCard {
                        SettingSwitch(
                            icon = Icons.Default.PowerSettingsNew,
                            title = context.getString(com.womensafety.shield.R.string.power_button),
                            description = context.getString(com.womensafety.shield.R.string.power_button_desc),
                            checked = powerButtonEnabled,
                            onCheckedChange = { 
                                scope.launch {
                                    preferencesManager.setPowerButtonEnabled(it)
                                }
                            }
                        )
                    }
                }
                
                item {
                    SettingCard {
                        SettingSwitch(
                            icon = Icons.Default.VolumeUp,
                            title = context.getString(com.womensafety.shield.R.string.volume_button),
                            description = context.getString(com.womensafety.shield.R.string.volume_button_desc),
                            checked = volumeButtonEnabled,
                            onCheckedChange = { 
                                scope.launch {
                                    preferencesManager.setVolumeButtonEnabled(it)
                                }
                            }
                        )
                    }
                }

                item {
                    SettingCard {
                        SettingSwitch(
                            icon = Icons.Default.RecordVoiceOver,
                            title = context.getString(com.womensafety.shield.R.string.voice_sos),
                            description = context.getString(com.womensafety.shield.R.string.voice_sos_desc),
                            checked = voiceSosEnabled,
                            onCheckedChange = { 
                                scope.launch {
                                    preferencesManager.setVoiceSosEnabled(it)
                                }
                            }
                        )
                    }
                }
                
                item {
                    SectionHeader(context.getString(com.womensafety.shield.R.string.alert_settings))
                }
                
                item {
                    SettingCard {
                        SettingItem(
                            icon = Icons.Default.Timer,
                            title = context.getString(com.womensafety.shield.R.string.countdown_duration),
                            description = context.getString(com.womensafety.shield.R.string.countdown_desc, countdownSeconds),
                            onClick = { showCountdownDialog = true }
                        )
                    }
                }
                
                item {
                    SettingCard {
                        Column {
                            SettingSwitch(
                                icon = Icons.Default.Message,
                                title = context.getString(com.womensafety.shield.R.string.custom_message),
                                description = context.getString(com.womensafety.shield.R.string.custom_message_desc),
                                checked = useCustomMessage,
                                onCheckedChange = { 
                                    scope.launch {
                                        preferencesManager.setUseCustomMessage(it)
                                    }
                                }
                            )
                            if (useCustomMessage) {
                                Divider(modifier = Modifier.padding(vertical = 8.dp))
                                SettingItem(
                                    icon = Icons.Default.Edit,
                                    title = context.getString(com.womensafety.shield.R.string.edit_message),
                                    description = customMessage.take(50) + if (customMessage.length > 50) "..." else "",
                                    onClick = { showCustomMessageDialog = true }
                                )
                            }
                        }
                    }
                }
                
                item {
                    SettingCard {
                        SettingSwitch(
                            icon = Icons.Default.Mic,
                            title = context.getString(com.womensafety.shield.R.string.auto_recording),
                            description = context.getString(com.womensafety.shield.R.string.auto_recording_desc),
                            checked = autoRecording,
                            onCheckedChange = { 
                                scope.launch {
                                    preferencesManager.setAutoRecording(it)
                                }
                            }
                        )
                    }
                }
                
                item {
                    SectionHeader(context.getString(com.womensafety.shield.R.string.emergency_helplines))
                }
                
                item {
                    SettingCard {
                        Column {
                            SettingItem(
                                icon = Icons.Default.Lightbulb,
                                title = context.getString(com.womensafety.shield.R.string.safety_tips_title),
                                description = context.getString(com.womensafety.shield.R.string.safety_tips_desc),
                                onClick = onNavigateToSafetyTips
                            )
                            Divider(modifier = Modifier.padding(vertical = 8.dp))
                            SettingItem(
                                icon = Icons.Default.Build,
                                title = context.getString(com.womensafety.shield.R.string.troubleshooting),
                                description = context.getString(com.womensafety.shield.R.string.common_issues),
                                onClick = onNavigateToTroubleshooting
                            )
                        }
                    }
                }
                
                item {
                    SectionHeader(context.getString(com.womensafety.shield.R.string.about))
                }
                
                item {
                    SettingCard {
                        Column {
                            SettingItem(
                                icon = Icons.Default.Info,
                                title = context.getString(com.womensafety.shield.R.string.app_version),
                                description = "1.0.0",
                                onClick = {}
                            )
                            Divider(modifier = Modifier.padding(vertical = 8.dp))
                            SettingItem(
                                icon = Icons.Default.PrivacyTip,
                                title = context.getString(com.womensafety.shield.R.string.privacy_policy),
                                description = context.getString(com.womensafety.shield.R.string.privacy_policy_desc),
                                onClick = {}
                            )
                            Divider(modifier = Modifier.padding(vertical = 8.dp))
                            SettingItem(
                                icon = Icons.Default.Description,
                                title = context.getString(com.womensafety.shield.R.string.terms_of_service),
                                description = context.getString(com.womensafety.shield.R.string.terms_desc),
                                onClick = {}
                            )
                        }
                    }
                }
            }
        }
    }
    
    if (showCountdownDialog) {
        CountdownSettingDialog(
            currentValue = countdownSeconds,
            onDismiss = { showCountdownDialog = false },
            onConfirm = { newValue ->
                scope.launch {
                    preferencesManager.setCountdownSeconds(newValue)
                }
                showCountdownDialog = false
            }
        )
    }
    
    if (showCustomMessageDialog) {
        CustomMessageDialog(
            currentMessage = customMessage,
            onDismiss = { showCustomMessageDialog = false },
            onConfirm = { newMessage ->
                scope.launch {
                    preferencesManager.setCustomMessage(newMessage)
                }
                showCustomMessageDialog = false
            }
        )
    }

    if (showLanguageDialog) {
        LanguageSelectionDialog(
            currentLanguage = selectedLanguage,
            onDismiss = { showLanguageDialog = false },
            onSelect = { languageCode ->
                scope.launch {
                    preferencesManager.setSelectedLanguage(languageCode)
                    showLanguageDialog = false
                    // Recreate activity to apply changes
                    (context as? android.app.Activity)?.recreate()
                }
            }
        )
    }
}

@Composable
fun LanguageSelectionDialog(
    currentLanguage: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(context.getString(com.womensafety.shield.R.string.select_language), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageOption("en", context.getString(com.womensafety.shield.R.string.english), currentLanguage == "en") { onSelect("en") }
                LanguageOption("hi", context.getString(com.womensafety.shield.R.string.hindi), currentLanguage == "hi") { onSelect("hi") }
                LanguageOption("bn", context.getString(com.womensafety.shield.R.string.bengali), currentLanguage == "bn") { onSelect("bn") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(com.womensafety.shield.R.string.cancel))
            }
        },
        containerColor = Color.White
    )
}

@Composable
fun LanguageOption(
    code: String,
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, fontSize = 16.sp, color = if (isSelected) HotPink else DarkPurple, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
        if (isSelected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = HotPink)
        }
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = DarkPurple,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
    )
}

@Composable
fun SettingCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            BabyPink.copy(alpha = 0.1f),
                            Lavender.copy(alpha = 0.05f)
                        )
                    )
                )
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
fun SettingSwitch(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = HotPink,
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = DarkPurple
            )
            Text(
                text = description,
                fontSize = 14.sp,
                color = TextSecondary
            )
        }
        
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = HotPink,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color.Gray
            )
        )
    }
}

@Composable
fun SettingItem(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = HotPink,
            modifier = Modifier.size(24.dp)
        )
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = DarkPurple
            )
            Text(
                text = description,
                fontSize = 14.sp,
                color = TextSecondary
            )
        }
        
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
fun CountdownSettingDialog(
    currentValue: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val context = LocalContext.current
    var selectedValue by remember { mutableStateOf(currentValue) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Timer, contentDescription = null, tint = HotPink)
        },
        title = {
            Text(context.getString(com.womensafety.shield.R.string.countdown_duration), fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(context.getString(com.womensafety.shield.R.string.alert_settings))
                Spacer(modifier = Modifier.height(16.dp))
                
                listOf(5, 10, 15, 20, 30).forEach { seconds ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedValue = seconds }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedValue == seconds,
                            onClick = { selectedValue = seconds },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = HotPink
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(context.getString(com.womensafety.shield.R.string.countdown_desc, seconds))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedValue) }) {
                Text(context.getString(com.womensafety.shield.R.string.save), color = HotPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(com.womensafety.shield.R.string.cancel))
            }
        },
        containerColor = Color.White
    )
}

@Composable
fun CustomMessageDialog(
    currentMessage: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var message by remember { mutableStateOf(currentMessage) }
    var charCount by remember { mutableStateOf(currentMessage.length) }
    val maxChars = 160 // SMS character limit
    
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Message, contentDescription = null, tint = HotPink)
        },
        title = {
            Text(context.getString(com.womensafety.shield.R.string.custom_message), fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(
                    context.getString(com.womensafety.shield.R.string.custom_message_desc),
                    fontSize = 14.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                OutlinedTextField(
                    value = message,
                    onValueChange = { 
                        if (it.length <= maxChars) {
                            message = it
                            charCount = it.length
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(context.getString(com.womensafety.shield.R.string.edit_message)) },
                    placeholder = { Text(com.womensafety.shield.data.preferences.PreferencesManager.DEFAULT_MESSAGE) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HotPink,
                        focusedLabelColor = HotPink,
                        cursorColor = HotPink
                    )
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$charCount / $maxChars characters",
                        fontSize = 12.sp,
                        color = if (charCount > maxChars * 0.9) DeepPink else TextSecondary
                    )
                    
                    TextButton(
                        onClick = { 
                            message = com.womensafety.shield.data.preferences.PreferencesManager.DEFAULT_MESSAGE
                            charCount = message.length
                        }
                    ) {
                        Text(context.getString(com.womensafety.shield.R.string.retry), fontSize = 12.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = BabyPink.copy(alpha = 0.2f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Preview:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkPurple
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "$message Battery: 75%\nLocation: https://maps.google.com/?q=...",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(message) },
                enabled = message.isNotBlank()
            ) {
                Text(context.getString(com.womensafety.shield.R.string.save), color = HotPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(context.getString(com.womensafety.shield.R.string.cancel))
            }
        },
        containerColor = Color.White
    )
}

