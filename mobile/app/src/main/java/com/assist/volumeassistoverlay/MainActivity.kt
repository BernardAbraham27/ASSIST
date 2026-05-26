package com.assist.volumeassistoverlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private lateinit var requestOverlayPermissionLauncher: androidx.activity.result.ActivityResultLauncher<Intent>
    private lateinit var requestNotificationPermissionLauncher: androidx.activity.result.ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val context = this
        requestOverlayPermissionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (Settings.canDrawOverlays(context)) {
                Toast.makeText(context, "Overlay permission granted.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Overlay permission denied. The app will still run but overlay cannot start.", Toast.LENGTH_LONG).show()
            }
        }

        requestNotificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(this, "Notification permission is recommended for foreground alerts.", Toast.LENGTH_SHORT).show()
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            val prefs = AppPreferences.get(this)
            var canDraw by remember { mutableStateOf(Settings.canDrawOverlays(this)) }
            var overlayRunning by remember { mutableStateOf(prefs.isOverlayRunning) }
            var iconSize by remember { mutableStateOf(prefs.iconSize) }
            var autoHide by remember { mutableStateOf(prefs.autoHideEnabled) }
            var vibration by remember { mutableStateOf(prefs.vibrationEnabled) }
            var showOnBoot by remember { mutableStateOf(prefs.showOnBootEnabled) }

            LaunchedEffect(key1 = true) {
                canDraw = Settings.canDrawOverlays(this@MainActivity)
            }

            VolumeAssistOverlayTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colors.background) {
                    Column(modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())) {
                        TopBar()
                        Spacer(modifier = Modifier.height(16.dp))
                        PermissionCard(canDraw) {
                            openOverlayPermissionSettings(this@MainActivity)
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        StatusCard(overlayRunning)
                        Spacer(modifier = Modifier.height(16.dp))
                        ControlButtons(
                            enabled = canDraw,
                            overlayRunning = overlayRunning,
                            onStart = {
                                FloatingVolumeService.startService(this@MainActivity)
                                prefs.isOverlayRunning = true
                                overlayRunning = true
                            },
                            onStop = {
                                FloatingVolumeService.stopService(this@MainActivity)
                                prefs.isOverlayRunning = false
                                overlayRunning = false
                            }
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        SettingsSection(
                            iconSize = iconSize,
                            onIconSizeChange = {
                                iconSize = it
                                prefs.iconSize = it
                            },
                            autoHide = autoHide,
                            onAutoHideChange = {
                                autoHide = it
                                prefs.autoHideEnabled = it
                            },
                            vibration = vibration,
                            onVibrationChange = {
                                vibration = it
                                prefs.vibrationEnabled = it
                            },
                            showOnBoot = showOnBoot,
                            onShowOnBootChange = {
                                showOnBoot = it
                                prefs.showOnBootEnabled = it
                            }
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        AboutSection()
                        Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }

    private fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        requestOverlayPermissionLauncher.launch(intent)
    }
}

@Composable
private fun TopBar() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF6E44FF), Color(0xFF9C73FF))
                )
            )
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text(
                text = "Volume Assist",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Assist icon overlay, quick controls and boot support.",
                color = Color(0xCCFFFFFF),
                fontSize = 16.sp,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun PermissionCard(canDraw: Boolean, onRequest: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth(),
        backgroundColor = Color(0xFFF6F4FF),
        shape = RoundedCornerShape(20.dp),
        elevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = "Overlay Permission", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (canDraw) "System overlay permission is granted. You can start the floating assist." else "Volume Assist needs overlay permission to show the floating icon above apps.",
                fontSize = 14.sp,
                color = Color(0xFF555555)
            )
            if (!canDraw) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onRequest,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF7C53FF))
                ) {
                    Text(text = "Grant Overlay Permission")
                }
            }
        }
    }
}

@Composable
private fun StatusCard(isRunning: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = 4.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = "Overlay Status", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (isRunning) Color(0xFF22C55E) else Color(0xFFF59E0B))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isRunning) "Running" else "Stopped",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRunning) "The floating assist overlay is active and ready." else "The overlay is stopped. Start it to use the floating volume controls.",
                fontSize = 14.sp,
                color = Color(0xFF555555)
            )
        }
    }
}

@Composable
private fun ControlButtons(enabled: Boolean, overlayRunning: Boolean, onStart: () -> Unit, onStop: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Button(
            onClick = onStart,
            enabled = enabled && !overlayRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF7C53FF))
        ) {
            Text(text = "START OVERLAY", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onStop,
            enabled = overlayRunning,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF7C53FF)),
            border = BorderStroke(1.dp, Color(0xFF7C53FF))
        ) {
            Text(text = "STOP OVERLAY", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SettingsSection(
    iconSize: IconSize,
    onIconSizeChange: (IconSize) -> Unit,
    autoHide: Boolean,
    onAutoHideChange: (Boolean) -> Unit,
    vibration: Boolean,
    onVibrationChange: (Boolean) -> Unit,
    showOnBoot: Boolean,
    onShowOnBootChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Outlined.Settings, contentDescription = "Settings icon", tint = Color(0xFF7C53FF))
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = "Settings", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = "Icon Size", fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconSizeChip("Small", iconSize == IconSize.SMALL) { onIconSizeChange(IconSize.SMALL) }
                IconSizeChip("Normal", iconSize == IconSize.NORMAL) { onIconSizeChange(IconSize.NORMAL) }
                IconSizeChip("Large", iconSize == IconSize.LARGE) { onIconSizeChange(IconSize.LARGE) }
            }
            Spacer(modifier = Modifier.height(16.dp))
            SettingToggle(label = "Auto Hide", value = autoHide, onCheckedChange = onAutoHideChange)
            Spacer(modifier = Modifier.height(12.dp))
            SettingToggle(label = "Vibration", value = vibration, onCheckedChange = onVibrationChange)
            Spacer(modifier = Modifier.height(12.dp))
            SettingToggle(label = "Show on Boot", value = showOnBoot, onCheckedChange = onShowOnBootChange)
        }
    }
}

@Composable
private fun IconSizeChip(label: String, selected: Boolean, onSelect: () -> Unit) {
    val backgroundColor by animateColorAsState(if (selected) Color(0xFF7C53FF) else Color(0xFFF1E9FF))
    val contentColor = if (selected) Color.White else Color(0xFF5A4EAB)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
            .clickable(onClick = onSelect)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(text = label, color = contentColor, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SettingToggle(label: String, value: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontWeight = FontWeight.Medium)
            Text(text = if (value) "Enabled" else "Disabled", fontSize = 13.sp, color = Color(0xFF666666))
        }
        Switch(checked = value, onCheckedChange = onCheckedChange, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF7C53FF)))
    }
}

@Composable
private fun AboutSection() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(text = "About", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Version 1.0.0", fontSize = 14.sp, color = Color(0xFF555555))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Volume Assist Overlay keeps a floating control icon ready when physical buttons are broken.",
                fontSize = 14.sp,
                color = Color(0xFF555555)
            )
        }
    }
}
