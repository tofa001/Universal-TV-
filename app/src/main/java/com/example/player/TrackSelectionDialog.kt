package com.example.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackSelectionDialog(
    state: PlayerEngineState,
    onSelectAudio: (PlayerTrackInfo) -> Unit,
    onSelectSubtitle: (PlayerTrackInfo?) -> Unit,
    onSelectDecoderPreference: (DecoderPreference) -> Unit,
    onSelectEngineMode: (PlayerEngineMode) -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler(enabled = true) {
        onDismiss()
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Audio, 1 = Subtitles
    val audioTabFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        repeat(2) {
            withFrameNanos { }
            if (runCatching { audioTabFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8030712))
            .padding(20.dp)
            .testTag("track_selection_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.84f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (activeTab == 0) Icons.Filled.Audiotrack else Icons.Filled.ClosedCaption,
                            contentDescription = null,
                            tint = ElectricCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.track_dialog_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .tvFocusHighlight(RoundedCornerShape(50), ElectricCyan)
                            .testTag("track_dialog_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Stream / Decoder Diagnostics Strip
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NavySurfaceElevated,
                    border = BorderStroke(1.dp, NavyBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Memory,
                                contentDescription = null,
                                tint = LiveEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            val diagSummary = buildList {
                                add(state.engineLabel)
                                add(state.decoderBadge)
                                if (state.resolutionLabel.isNotBlank()) add(state.resolutionLabel)
                                if (state.videoCodec.isNotBlank()) add("V:${state.videoCodec}")
                                if (state.audioCodec.isNotBlank()) add("A:${state.audioCodec}")
                            }.joinToString(" • ")
                            Text(
                                text = diagSummary,
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (state.didFailoverToIjk) {
                                "${stringResource(R.string.player_engine_label)} • ${stringResource(R.string.auto_failover_active)}"
                            } else {
                                stringResource(R.string.player_engine_label)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.didFailoverToIjk) SeriesAmber else TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PlayerEngineMode.entries.forEach { mode ->
                                val selected = state.engineMode == mode
                                val enabled = mode != PlayerEngineMode.IJK_PLAYER || state.ijkAvailable
                                FilterChip(
                                    selected = selected,
                                    enabled = enabled,
                                    onClick = { onSelectEngineMode(mode) },
                                    label = {
                                        Text(
                                            text = mode.localizedShortLabel(),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BroadcastBlue,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = NavySurface,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier
                                        .tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                                        .testTag("dialog_engine_${mode.id}")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.decoder_priority),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DecoderPreference.entries.forEach { pref ->
                                val selected = state.decoderPreference == pref
                                FilterChip(
                                    selected = selected,
                                    enabled = state.engineMode != PlayerEngineMode.EXO_HARDWARE,
                                    onClick = { onSelectDecoderPreference(pref) },
                                    label = {
                                        Text(
                                            text = pref.localizedLabel(),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BroadcastBlue,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = NavySurface,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tabs: Audio vs Subtitles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { activeTab = 0 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeTab == 0) BroadcastBlue else NavySurfaceElevated,
                        border = BorderStroke(1.dp, if (activeTab == 0) ElectricCyan else NavyBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .focusRequester(audioTabFocusRequester)
                            .tvFocusHighlight(RoundedCornerShape(12.dp), ElectricCyan)
                            .testTag("track_tab_audio")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.audio_tab_count, state.audioTracks.size),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }

                    Surface(
                        onClick = { activeTab = 1 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeTab == 1) BroadcastBlue else NavySurfaceElevated,
                        border = BorderStroke(1.dp, if (activeTab == 1) ElectricCyan else NavyBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .tvFocusHighlight(RoundedCornerShape(12.dp), ElectricCyan)
                            .testTag("track_tab_subtitles")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.ClosedCaption, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.subtitles_tab_count, state.subtitleTracks.size),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(modifier = Modifier.height(8.dp))

                // Track List
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == 0) {
                        if (state.audioTracks.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.no_audio_tracks),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(vertical = 18.dp)
                                )
                            }
                        } else {
                            items(state.audioTracks, key = { it.id }) { track ->
                                TrackRowItem(
                                    title = track.displayTitle,
                                    subtitle = if (track.isSupported) stringResource(R.string.track_supported) else stringResource(R.string.track_hw_unsupported_ffmpeg),
                                    isSelected = track.isSelected,
                                    isSupported = track.isSupported,
                                    onClick = { onSelectAudio(track) }
                                )
                            }
                        }
                    } else {
                        item {
                            TrackRowItem(
                                title = stringResource(R.string.subtitles_off_title),
                                subtitle = stringResource(R.string.subtitles_off_subtitle),
                                isSelected = state.subtitlesDisabled,
                                isSupported = true,
                                onClick = { onSelectSubtitle(null) }
                            )
                        }
                        if (state.subtitleTracks.isEmpty()) {
                            item {
                                Text(
                                    text = stringResource(R.string.no_subtitle_tracks),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(vertical = 12.dp)
                                )
                            }
                        } else {
                            items(state.subtitleTracks, key = { it.id }) { track ->
                                TrackRowItem(
                                    title = track.displayTitle,
                                    subtitle = if (track.isSupported) stringResource(R.string.subtitle_embedded) else stringResource(R.string.subtitle_unsupported),
                                    isSelected = track.isSelected && !state.subtitlesDisabled,
                                    isSupported = track.isSupported,
                                    onClick = { onSelectSubtitle(track) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    isSupported: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) BroadcastBlue.copy(alpha = 0.35f) else NavySurfaceElevated,
        border = BorderStroke(1.dp, if (isSelected) ElectricCyan else NavyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .tvFocusHighlight(RoundedCornerShape(12.dp), ElectricCyan, scaleOnFocus = 1.01f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isSupported) TextMuted else SeriesAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isSelected) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = stringResource(R.string.selected),
                    tint = LiveEmerald
                )
            }
        }
    }
}
