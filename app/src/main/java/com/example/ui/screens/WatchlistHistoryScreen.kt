package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.ProgramReminderEntity
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WatchlistHistoryScreen(
    favorites: List<ChannelEntity>,
    history: List<ChannelEntity>,
    reminders: List<ProgramReminderEntity>,
    onBack: () -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val timeFmt = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }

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
                    modifier = Modifier.testTag("history_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                }
                Icon(Icons.Filled.Videocam, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.watchlist_history_title), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = NavySurface,
                contentColor = ElectricCyan,
                modifier = Modifier.clip(RoundedCornerShape(14.dp))
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.favorites_tab_count, favorites.size)) },
                    icon = { Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.history_tab_count, history.size)) },
                    icon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text(stringResource(R.string.reminders_tab_count, reminders.size)) },
                    icon = { Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> ChannelSavedList(
                    items = favorites,
                    emptyText = stringResource(R.string.no_favorites_desc),
                    subtitleProvider = { ch ->
                        val typeLabel = when (ch.contentType) {
                            ContentType.MOVIE -> context.getString(R.string.movies)
                            ContentType.SERIES -> context.getString(R.string.series)
                            else -> context.getString(R.string.live_tv)
                        }
                        "$typeLabel • ${ch.categoryName}"
                    },
                    onSelect = onSelectChannel,
                    onRemoveFavorite = onToggleFavorite
                )
                1 -> ChannelSavedList(
                    items = history,
                    emptyText = stringResource(R.string.no_history_desc),
                    subtitleProvider = { ch ->
                        val typeLabel = when (ch.contentType) {
                            ContentType.MOVIE -> context.getString(R.string.movies)
                            ContentType.SERIES -> context.getString(R.string.series)
                            else -> context.getString(R.string.live_tv)
                        }
                        context.getString(
                            R.string.watched_rel_subtitle,
                            formatRelativeTime(context, ch.lastWatchedAt),
                            typeLabel
                        )
                    },
                    onSelect = onSelectChannel,
                    onRemoveFavorite = null
                )
                else -> {
                    if (reminders.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(stringResource(R.string.no_epg_reminders_set), style = MaterialTheme.typography.bodyLarge, color = TextMuted)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(reminders, key = { it.id }) { rem ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = NavySurface,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = SeriesAmber)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rem.programTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                            Text(
                                                "${rem.channelName} • ${timeFmt.format(Date(rem.startEpochMs))}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_reminder), tint = TextMuted)
                                        }
                                    }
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
private fun ChannelSavedList(
    items: List<ChannelEntity>,
    emptyText: String,
    subtitleProvider: (ChannelEntity) -> String,
    onSelect: (ChannelEntity) -> Unit,
    onRemoveFavorite: ((ChannelEntity) -> Unit)?
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyText, style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { ch ->
            Surface(
                onClick = { onSelect(ch) },
                shape = RoundedCornerShape(14.dp),
                color = NavySurface,
                border = BorderStroke(1.dp, NavyBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(NavySurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (ch.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = ch.logoUrl,
                                contentDescription = ch.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Text(ch.name.take(2).uppercase(), color = ElectricCyan)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(subtitleProvider(ch), style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (onRemoveFavorite != null) {
                        IconButton(onClick = { onRemoveFavorite(ch) }) {
                            Icon(Icons.Filled.Favorite, contentDescription = stringResource(R.string.unfavorite), tint = LockRose)
                        }
                    }
                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.play), tint = ElectricCyan)
                }
            }
        }
    }
}
