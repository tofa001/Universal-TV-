package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.remote.XtreamEpisodeDto
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.LockRose
import com.example.ui.theme.MoviesCrimson
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MediaDetailUiState

@Composable
fun MediaDetailDialog(
    state: MediaDetailUiState,
    onDismiss: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onPlayMovie: (ChannelEntity) -> Unit,
    onPlayEpisode: (ChannelEntity, XtreamEpisodeDto) -> Unit
) {
    val item = state.item
    val seasons = state.seriesInfo?.seasons.orEmpty()
    val seasonKeys = remember(seasons) {
        seasons.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
    }
    var selectedSeason by remember(seasonKeys) { mutableStateOf(seasonKeys.firstOrNull().orEmpty()) }
    LaunchedEffect(seasonKeys) {
        if (selectedSeason.isBlank() && seasonKeys.isNotEmpty()) {
            selectedSeason = seasonKeys.first()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 620.dp)
                .heightIn(max = 640.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 100.dp, height = 142.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NavySurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (item.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = item.logoUrl,
                                contentDescription = item.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                        } else {
                            Icon(
                                Icons.Filled.Movie,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val typeFallback = when (item.contentType) {
                                ContentType.LIVE -> stringResource(R.string.live_tv)
                                ContentType.MOVIE -> stringResource(R.string.movies)
                                ContentType.SERIES -> stringResource(R.string.series)
                                else -> item.contentType
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (item.contentType == ContentType.MOVIE) MoviesCrimson else SeriesAmber
                            ) {
                                Text(
                                    text = item.categoryName.ifBlank { typeFallback },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            val rating = state.vodInfo?.rating?.ifBlank { item.rating }
                                ?: state.seriesInfo?.info?.rating?.ifBlank { item.rating }
                                ?: item.rating
                            if (rating.isNotBlank() && rating != "0") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(rating, style = MaterialTheme.typography.labelLarge, color = GoldHighlight)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        val plotText = state.vodInfo?.plot?.ifBlank { null }
                            ?: state.seriesInfo?.info?.plot?.ifBlank { null }
                            ?: item.plot.ifBlank { stringResource(R.string.default_media_plot) }
                        Text(
                            text = plotText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.contentType == ContentType.MOVIE || item.streamUrl.isNotBlank()) {
                        Button(
                            onClick = { onPlayMovie(item) },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_play_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.watch_now), fontWeight = FontWeight.Bold)
                        }
                    }

                    Surface(
                        onClick = { onToggleFavorite(item) },
                        shape = RoundedCornerShape(12.dp),
                        color = NavySurfaceElevated,
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = stringResource(R.string.toggle_favorite),
                                tint = if (item.isFavorite) LockRose else TextSecondary
                            )
                        }
                    }
                }

                if (item.contentType == ContentType.SERIES) {
                    Spacer(modifier = Modifier.height(14.dp))
                    if (state.isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricCyan)
                        }
                    } else if (seasonKeys.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(seasonKeys) { sKey ->
                                FilterChip(
                                    selected = selectedSeason == sKey,
                                    onClick = { selectedSeason = sKey },
                                    label = { Text(stringResource(R.string.season_format, sKey)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SeriesAmber,
                                        selectedLabelColor = TextPrimary,
                                        containerColor = NavySurfaceElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        val episodes = seasons[selectedSeason].orEmpty()
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            items(episodes) { ep ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NavySurfaceElevated,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onPlayEpisode(item, ep) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.play_episode_desc),
                                            tint = ElectricCyan
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.episode_row_format,
                                                ep.episodeNum.toString(),
                                                ep.title.ifBlank { stringResource(R.string.episode_fallback_title, ep.episodeNum.toString()) }
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else if (!state.error.isNullOrBlank()) {
                        Text(
                            text = state.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LockRose
                        )
                    }
                }
            }
        }
    }
}
