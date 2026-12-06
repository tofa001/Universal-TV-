package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.UserSettings
import com.example.player.IjkIptvPlayerEngine
import com.example.player.PlaybackDataSourceFactory
import com.example.player.PlayerEngineMode
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.ThemeOptionCardsRow
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentalSettingsScreen(
    settings: UserSettings,
    categories: List<CategoryEntity>,
    onBack: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onSetParentalEnabled: (Boolean) -> Unit,
    onClearPin: () -> Unit,
    onToggleCategoryLock: (String) -> Unit,
    onSetHideLocked: (Boolean) -> Unit,
    onSetAutoLockAdult: (Boolean) -> Unit,
    onSetLiveFormat: (String) -> Unit,
    onSetEpgShift: (Int) -> Unit,
    onSetAppTheme: (AppTheme) -> Unit,
    onSetEngineMode: (PlayerEngineMode) -> Unit = {},
    onClearSessionUnlocks: () -> Unit
) {
    // If Parental PIN is set and enabled, require PIN entry before editing Parental Control locks
    var isParentalSettingsUnlocked by remember(settings.hasParentalPin, settings.parentalEnabled) {
        mutableStateOf(!settings.hasParentalPin || !settings.parentalEnabled)
    }
    var showCreatePinDialog by remember { mutableStateOf(false) }
    var showVerifyToAccessDialog by remember { mutableStateOf(false) }
    var categorySearch by remember { mutableStateOf("") }

    BroadcastBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Icon(Icons.Filled.Settings, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Settings & Parental Control",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- APP THEME SELECTOR ---
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NavySurface,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Palette, contentDescription = null, tint = ElectricCyan)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "App Theme • المظهر",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Choose between Algérie, Goldy, or Spacial",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            ThemeOptionCardsRow(
                                currentTheme = AppTheme.fromId(settings.appTheme),
                                onSelectTheme = onSetAppTheme
                            )
                        }
                    }
                }

                // --- PLAYER ENGINE SELECTOR (ESMAX MULTI-ENGINE) ---
                item {
                    val activeMode = PlayerEngineMode.fromId(settings.playerEngineMode)
                    val ffmpegReady = remember { PlaybackDataSourceFactory.isFfmpegAvailable() }
                    val ijkReady = remember { IjkIptvPlayerEngine.isIjkAvailable() }
                    val activeDecoderLabel = when (activeMode) {
                        PlayerEngineMode.AUTO -> if (ffmpegReady) "HW Video + FFmpeg Audio (AUTO IJK Failover)" else "HW MediaCodec (AUTO)"
                        PlayerEngineMode.EXO_HARDWARE -> "MediaCodec Hardware Only"
                        PlayerEngineMode.EXO_FFMPEG -> if (ffmpegReady) "Hardware + FFmpeg Audio Extension" else "FFmpeg Extension Unavailable"
                        PlayerEngineMode.IJK_PLAYER -> if (ijkReady) "MediaCodec HW / FFmpeg 5.1 SW + OpenSSL 3" else "IJK Native Libraries Unavailable"
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NavySurface,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = ElectricCyan)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Player Engine • محرك التشغيل",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Active: ${activeMode.label} • Decoder: $activeDecoderLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlayerEngineMode.entries.forEach { mode ->
                                    val isSelected = activeMode == mode
                                    val isEnabled = mode != PlayerEngineMode.IJK_PLAYER || ijkReady
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = isEnabled,
                                        onClick = { onSetEngineMode(mode) },
                                        label = { Text(mode.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BroadcastBlue,
                                            selectedLabelColor = TextPrimary,
                                            containerColor = NavySurfaceElevated,
                                            labelColor = TextSecondary
                                        ),
                                        modifier = Modifier
                                            .tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                                            .testTag("settings_engine_${mode.id}")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = activeMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = NavySurfaceElevated,
                                    border = BorderStroke(1.dp, if (ffmpegReady) LiveEmerald.copy(alpha = 0.5f) else SeriesAmber)
                                ) {
                                    Text(
                                        text = if (ffmpegReady) "FFmpeg Decoder: Active" else "FFmpeg Decoder: Unavailable",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (ffmpegReady) LiveEmerald else SeriesAmber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = NavySurfaceElevated,
                                    border = BorderStroke(1.dp, if (ijkReady) LiveEmerald.copy(alpha = 0.5f) else LockRose)
                                ) {
                                    Text(
                                        text = if (ijkReady) "IJK Engine: Ready (TLS 1.3 + 16KB)" else "IJK Engine: Unavailable",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (ijkReady) LiveEmerald else LockRose,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Quad Multi-Screen stays locked on Media3 ExoPlayer for stability.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                // --- STREAMING & EPG SETTINGS ---
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NavySurface,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Stream & EPG Preferences", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                            Spacer(modifier = Modifier.height(10.dp))

                            Text("Xtream Live Stream Format", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf("m3u8" to "HLS (.m3u8)", "ts" to "MPEG-TS (.ts)").forEach { (fmt, label) ->
                                    FilterChip(
                                        selected = settings.preferredLiveFormat == fmt,
                                        onClick = { onSetLiveFormat(fmt) },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BroadcastBlue,
                                            selectedLabelColor = TextPrimary,
                                            containerColor = NavySurfaceElevated,
                                            labelColor = TextSecondary
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "EPG Time Shift: ${if (settings.epgTimeShiftHours >= 0) "+${settings.epgTimeShiftHours}" else settings.epgTimeShiftHours} hours",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Slider(
                                value = settings.epgTimeShiftHours.toFloat(),
                                onValueChange = { onSetEpgShift(it.roundToInt()) },
                                valueRange = -12f..12f,
                                steps = 23,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricCyan,
                                    activeTrackColor = ElectricCyan,
                                    inactiveTrackColor = NavySurfaceElevated
                                )
                            )
                        }
                    }
                }

                // --- PARENTAL CONTROL SECTION ---
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = NavySurface,
                        border = BorderStroke(1.dp, LockRose.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = LockRose)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Parental Control", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                }
                                if (settings.hasParentalPin && isParentalSettingsUnlocked) {
                                    Switch(
                                        checked = settings.parentalEnabled,
                                        onCheckedChange = { onSetParentalEnabled(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = TextPrimary,
                                            checkedTrackColor = LockRose
                                        ),
                                        modifier = Modifier.testTag("parental_enable_switch")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            if (!isParentalSettingsUnlocked) {
                                Text(
                                    text = "Parental Control is PIN-protected. Unlock to modify PIN or locked categories.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { showVerifyToAccessDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = LockRose),
                                    modifier = Modifier.testTag("unlock_parental_settings_button")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Enter PIN to Manage Parental Controls")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { showCreatePinDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("setup_pin_button")
                                    ) {
                                        Text(if (settings.hasParentalPin) "Change 4-Digit PIN" else "Set 4-Digit PIN")
                                    }
                                    if (settings.hasParentalPin) {
                                        OutlinedButton(
                                            onClick = onClearPin,
                                            border = BorderStroke(1.dp, LockRose),
                                            modifier = Modifier.testTag("remove_pin_button")
                                        ) {
                                            Text("Remove PIN", color = LockRose)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = NavyBorder)
                                Spacer(modifier = Modifier.height(8.dp))

                                ToggleSettingRow(
                                    title = "Auto-Lock Adult & 18+ Categories",
                                    subtitle = "Automatically protect categories matching adult keywords",
                                    checked = settings.autoLockAdultCategories,
                                    onCheckedChange = onSetAutoLockAdult
                                )
                                ToggleSettingRow(
                                    title = "Hide Locked Categories",
                                    subtitle = "Completely hide locked categories instead of showing a padlock",
                                    checked = settings.hideLockedCategories,
                                    onCheckedChange = onSetHideLocked
                                )

                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onClearSessionUnlocks,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Re-Lock All Temporarily Unlocked Categories", color = SeriesAmber)
                                }
                            }
                        }
                    }
                }

                if (isParentalSettingsUnlocked && categories.isNotEmpty()) {
                    item {
                        Text(
                            text = "Lock Specific Categories (${categories.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    val filtered = categories.filter {
                        categorySearch.isBlank() || it.name.contains(categorySearch, ignoreCase = true)
                    }

                    items(filtered, key = { it.id }) { cat ->
                        val isLocked = settings.lockedCategoryKeys.contains(cat.id) ||
                            (settings.autoLockAdultCategories && cat.isAdultHint)
                        Surface(
                            onClick = { onToggleCategoryLock(cat.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, if (isLocked) LockRose else NavyBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = cat.contentType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Icon(
                                    imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = if (isLocked) "Locked" else "Unlocked",
                                    tint = if (isLocked) LockRose else LiveEmerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePinDialog) {
        ParentalPinDialog(
            title = if (settings.hasParentalPin) "Set New PIN" else "Create Parental PIN",
            subtitle = "Choose a 4-digit PIN to protect restricted categories.",
            isCreatingPin = true,
            onDismiss = { showCreatePinDialog = false },
            onPinSubmitted = { pin ->
                onSetPin(pin)
                showCreatePinDialog = false
                isParentalSettingsUnlocked = true
                true
            }
        )
    }

    if (showVerifyToAccessDialog) {
        ParentalPinDialog(
            title = "Unlock Parental Control",
            subtitle = "Enter your current 4-digit PIN.",
            onDismiss = { showVerifyToAccessDialog = false },
            onPinSubmitted = { pin ->
                if (onVerifyPin(pin)) {
                    isParentalSettingsUnlocked = true
                    showVerifyToAccessDialog = false
                    true
                } else false
            }
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = ElectricCyan
            )
        )
    }
}
