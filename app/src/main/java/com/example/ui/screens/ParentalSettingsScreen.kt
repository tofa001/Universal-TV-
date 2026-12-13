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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ContentType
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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                }
                Icon(Icons.Filled.Settings, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_parental_control),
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
                                    text = stringResource(R.string.app_theme_header),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.app_theme_subtitle),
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
                        PlayerEngineMode.AUTO -> if (ffmpegReady) {
                            stringResource(R.string.decoder_desc_auto_ffmpeg)
                        } else {
                            stringResource(R.string.decoder_desc_auto_hw)
                        }
                        PlayerEngineMode.EXO_HARDWARE -> stringResource(R.string.decoder_desc_exo_hw)
                        PlayerEngineMode.EXO_FFMPEG -> if (ffmpegReady) {
                            stringResource(R.string.decoder_desc_exo_ffmpeg)
                        } else {
                            stringResource(R.string.decoder_desc_exo_ffmpeg_unavail)
                        }
                        PlayerEngineMode.IJK_PLAYER -> if (ijkReady) {
                            stringResource(R.string.decoder_desc_ijk)
                        } else {
                            stringResource(R.string.decoder_desc_ijk_unavail)
                        }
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
                                    text = stringResource(R.string.player_engine_section_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = ElectricCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.player_engine_active_decoder, activeMode.localizedLabel(), activeDecoderLabel),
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
                                        label = { Text(mode.localizedLabel()) },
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
                                text = activeMode.localizedDescription(),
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
                                        text = stringResource(if (ffmpegReady) R.string.ffmpeg_decoder_active else R.string.ffmpeg_decoder_unavail),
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
                                        text = stringResource(if (ijkReady) R.string.ijk_engine_ready else R.string.ijk_engine_unavail),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (ijkReady) LiveEmerald else LockRose,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.quad_exo_locked_note),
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
                            Text(stringResource(R.string.stream_epg_preferences), style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(stringResource(R.string.xtream_live_stream_format), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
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
                            val shiftStr = if (settings.epgTimeShiftHours >= 0) "+${settings.epgTimeShiftHours}" else "${settings.epgTimeShiftHours}"
                            Text(
                                text = stringResource(R.string.epg_time_shift_hours, shiftStr),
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
                                    Text(stringResource(R.string.parental_control), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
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
                                    text = stringResource(R.string.parental_pin_protected_desc),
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
                                    Text(stringResource(R.string.enter_pin_manage_parental))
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
                                        Text(stringResource(if (settings.hasParentalPin) R.string.change_pin_btn else R.string.set_pin_btn))
                                    }
                                    if (settings.hasParentalPin) {
                                        OutlinedButton(
                                            onClick = onClearPin,
                                            border = BorderStroke(1.dp, LockRose),
                                            modifier = Modifier.testTag("remove_pin_button")
                                        ) {
                                            Text(stringResource(R.string.remove_pin_btn), color = LockRose)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = NavyBorder)
                                Spacer(modifier = Modifier.height(8.dp))

                                ToggleSettingRow(
                                    title = stringResource(R.string.auto_lock_adult_title),
                                    subtitle = stringResource(R.string.auto_lock_adult_sub),
                                    checked = settings.autoLockAdultCategories,
                                    onCheckedChange = onSetAutoLockAdult
                                )
                                ToggleSettingRow(
                                    title = stringResource(R.string.hide_locked_title),
                                    subtitle = stringResource(R.string.hide_locked_sub),
                                    checked = settings.hideLockedCategories,
                                    onCheckedChange = onSetHideLocked
                                )

                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = onClearSessionUnlocks,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.relock_temp_unlocked_btn), color = SeriesAmber)
                                }
                            }
                        }
                    }
                }

                if (isParentalSettingsUnlocked && categories.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.lock_specific_categories, categories.size),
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
                        val typeLabel = when (cat.contentType) {
                            ContentType.MOVIE -> stringResource(R.string.movies)
                            ContentType.SERIES -> stringResource(R.string.series)
                            else -> stringResource(R.string.live_tv)
                        }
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
                                        text = typeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                Icon(
                                    imageVector = if (isLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                    contentDescription = stringResource(if (isLocked) R.string.locked else R.string.unlocked),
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
            title = stringResource(if (settings.hasParentalPin) R.string.set_new_pin_title else R.string.create_pin_title),
            subtitle = stringResource(R.string.choose_pin_subtitle),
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
            title = stringResource(R.string.unlock_parental_title),
            subtitle = stringResource(R.string.enter_current_pin_subtitle),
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
