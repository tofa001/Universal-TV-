package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.UserSettings
import com.example.ui.components.BroadcastBackground
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SyncState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun EpgGuideScreen(
    activeSource: PlaylistSourceEntity?,
    categories: List<CategoryEntity>,
    liveChannels: List<ChannelEntity>,
    epgPrograms: List<EpgProgramEntity>,
    settings: UserSettings,
    syncState: SyncState,
    onBack: () -> Unit,
    onSyncEpg: (String?) -> Unit,
    onFetchChannelEpg: (ChannelEntity) -> Unit,
    onWatchChannel: (ChannelEntity, List<ChannelEntity>) -> Unit,
    onSetReminder: (ChannelEntity, EpgProgramEntity) -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedProgramPair by remember { mutableStateOf<Pair<ChannelEntity, EpgProgramEntity>?>(null) }
    var showCustomEpgUrlDialog by remember { mutableStateOf(false) }

    val shiftMs = settings.epgTimeShiftHours * 3600_000L
    val nowMs = System.currentTimeMillis()

    // Anchor timeline window to the start of the previous hour
    val windowStartMs = remember(nowMs / 300_000L) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMs - 3600_000L
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.timeInMillis
    }
    val totalHours = 8
    val windowEndMs = windowStartMs + totalHours * 3600_000L
    val dpPerMinute = 3.2.dp
    val totalTimelineWidth = (totalHours * 60 * 3.2f).dp

    val filteredChannels = remember(liveChannels, selectedCategoryId, settings) {
        liveChannels.filter { ch ->
            val catMatch = selectedCategoryId == null || ch.categoryId == selectedCategoryId
            val notHidden = !settings.parentalEnabled || !settings.hideLockedCategories ||
                !settings.lockedCategoryKeys.contains("${ch.sourceId}_LIVE_${ch.categoryId}")
            catMatch && notHidden
        }.take(120)
    }

    val programsByEpgId = remember(epgPrograms, shiftMs) {
        epgPrograms.groupBy { it.channelEpgId.lowercase() }
    }

    val horizontalScrollState = rememberScrollState()
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    BroadcastBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("epg_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                }
                Icon(Icons.Filled.GridView, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.epg_tv_guide), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        text = stringResource(R.string.epg_programs_shift_summary, epgPrograms.size, settings.epgTimeShiftHours),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                OutlinedButton(
                    onClick = { showCustomEpgUrlDialog = true },
                    border = BorderStroke(1.dp, NavyBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("epg_url_button")
                ) {
                    Text(stringResource(R.string.epg_url_btn), color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSyncEpg(null) },
                    enabled = syncState !is SyncState.Syncing,
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("epg_sync_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sync_epg))
                }
            }

            if (syncState is SyncState.Syncing) {
                LinearProgressIndicator(
                    color = ElectricCyan,
                    trackColor = NavySurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text(stringResource(R.string.all_channels)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan,
                            selectedLabelColor = MidnightBg,
                            containerColor = NavySurface,
                            labelColor = TextSecondary
                        )
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.categoryId,
                        onClick = { selectedCategoryId = cat.categoryId },
                        label = { Text(cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan,
                            selectedLabelColor = MidnightBg,
                            containerColor = NavySurface,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            if (filteredChannels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.epg_empty_playlist),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                }
            } else {
                // Timeline Time Ruler Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(NavySurface)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(140.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(stringResource(R.string.epg_channel_col), style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScrollState)
                    ) {
                        Row(modifier = Modifier.width(totalTimelineWidth)) {
                            for (slot in 0 until totalHours * 2) {
                                val slotMs = windowStartMs + slot * 30 * 60_000L
                                Box(
                                    modifier = Modifier
                                        .width(dpPerMinute * 30f)
                                        .padding(start = 6.dp)
                                ) {
                                    Text(
                                        text = timeFormat.format(Date(slotMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = NavyBorder)

                // EPG Rows
                val nowOffsetDp = (((nowMs - windowStartMs).coerceIn(0L, totalHours * 3600_000L) / 60_000f) * 3.2f).dp

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredChannels, key = { it.id }) { channel ->
                        val chPrograms = remember(channel, programsByEpgId, shiftMs) {
                            val byId = programsByEpgId[channel.epgChannelId.lowercase()].orEmpty()
                            val list = if (byId.isNotEmpty()) byId else programsByEpgId[channel.name.lowercase()].orEmpty()
                            list.map {
                                it.copy(
                                    startEpochMs = it.startEpochMs + shiftMs,
                                    endEpochMs = it.endEpochMs + shiftMs
                                )
                            }.filter { it.endEpochMs > windowStartMs && it.startEpochMs < windowEndMs }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(74.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sticky Channel Info Cell
                            Surface(
                                onClick = { onWatchChannel(channel, filteredChannels) },
                                color = NavySurface.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .width(140.dp)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(NavySurfaceElevated),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (channel.logoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = channel.logoUrl,
                                                contentDescription = channel.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(3.dp)
                                            )
                                        } else {
                                            Text(
                                                channel.name.take(2).uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ElectricCyan
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Scrollable Program Timeline Row
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .horizontalScroll(horizontalScrollState)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(totalTimelineWidth)
                                        .fillMaxHeight()
                                        .padding(vertical = 5.dp)
                                ) {
                                    if (chPrograms.isEmpty()) {
                                        Surface(
                                            onClick = { onFetchChannelEpg(channel) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = NavySurfaceElevated.copy(alpha = 0.6f),
                                            border = BorderStroke(1.dp, NavyBorder),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.no_epg_tap_to_fetch),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextMuted
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(Icons.Filled.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    } else {
                                        chPrograms.forEach { prog ->
                                            val clippedStart = maxOf(prog.startEpochMs, windowStartMs)
                                            val clippedEnd = minOf(prog.endEpochMs, windowEndMs)
                                            val startOffsetMin = (clippedStart - windowStartMs) / 60_000f
                                            val durationMin = ((clippedEnd - clippedStart) / 60_000f).coerceAtLeast(15f)
                                            val isAiringNow = nowMs in prog.startEpochMs..prog.endEpochMs
                                            val progress = if (isAiringNow && prog.endEpochMs > prog.startEpochMs) {
                                                ((nowMs - prog.startEpochMs).toFloat() / (prog.endEpochMs - prog.startEpochMs)).coerceIn(0f, 1f)
                                            } else 0f

                                            Surface(
                                                onClick = { selectedProgramPair = channel to prog },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isAiringNow) BroadcastBlue.copy(alpha = 0.35f) else NavySurfaceElevated,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isAiringNow) ElectricCyan else NavyBorder
                                                ),
                                                modifier = Modifier
                                                    .offset(x = (startOffsetMin * 3.2f).dp)
                                                    .width((durationMin * 3.2f - 4f).coerceAtLeast(48f).dp)
                                                    .fillMaxHeight()
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = prog.title,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${timeFormat.format(Date(prog.startEpochMs))} - ${timeFormat.format(Date(prog.endEpochMs))}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isAiringNow) ElectricCyan else TextMuted,
                                                        maxLines = 1
                                                    )
                                                    if (isAiringNow) {
                                                        LinearProgressIndicator(
                                                            progress = { progress },
                                                            color = LiveEmerald,
                                                            trackColor = NavySurface,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(3.dp)
                                                                .clip(RoundedCornerShape(2.dp))
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Live "NOW" vertical indicator
                                    Box(
                                        modifier = Modifier
                                            .offset(x = nowOffsetDp)
                                            .width(2.dp)
                                            .fillMaxHeight()
                                            .background(SeriesAmber)
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = NavyBorder.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }

    // Program Synopsis & Actions Dialog
    selectedProgramPair?.let { (channel, program) ->
        Dialog(onDismissRequest = { selectedProgramPair = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = program.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${timeFormat.format(Date(program.startEpochMs))} — ${timeFormat.format(Date(program.endEpochMs))}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SeriesAmber
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = program.description.ifBlank { stringResource(R.string.no_epg_synopsis) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                selectedProgramPair = null
                                onWatchChannel(channel, filteredChannels)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.watch))
                        }
                        OutlinedButton(
                            onClick = {
                                onSetReminder(channel, program)
                                selectedProgramPair = null
                            },
                            border = BorderStroke(1.dp, ElectricCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AlarmAdd, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.epg_remind_btn), color = ElectricCyan)
                        }
                    }
                }
            }
        }
    }

    if (showCustomEpgUrlDialog) {
        var urlInput by remember { mutableStateOf(activeSource?.epgUrl.orEmpty()) }
        Dialog(onDismissRequest = { showCustomEpgUrlDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(stringResource(R.string.xmltv_epg_url_title), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.xmltv_epg_url_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(stringResource(R.string.epg_url_field_label)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = NavyBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { showCustomEpgUrlDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                showCustomEpgUrlDialog = false
                                onSyncEpg(urlInput)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                        ) {
                            Text(stringResource(R.string.save_and_sync))
                        }
                    }
                }
            }
        }
    }
}
