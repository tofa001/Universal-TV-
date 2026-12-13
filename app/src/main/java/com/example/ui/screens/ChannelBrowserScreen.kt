package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.EpgProgramEntity
import com.example.data.local.UserSettings
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.ParentalPinDialog
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.MoviesCrimson
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ChannelBrowserScreen(
    contentType: String,
    categories: List<CategoryEntity>,
    channels: List<ChannelEntity>,
    isLoading: Boolean = false,
    expectedCount: Int = 0,
    epgPrograms: List<EpgProgramEntity>,
    settings: UserSettings,
    unlockedSessionCategories: Set<String>,
    onUnlockCategory: (String) -> Unit,
    onVerifyPin: (String) -> Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onSelectChannel: (ChannelEntity, List<ChannelEntity>) -> Unit,
    onOpenAddSource: () -> Unit
) {
    var selectedCategoryId by remember { mutableStateOf<String?>(null) } // null = All, "__FAV__" = Favorites
    var searchQuery by remember { mutableStateOf("") }
    var pendingUnlockCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var pendingUnlockChannel by remember { mutableStateOf<ChannelEntity?>(null) }

    val nowMs = System.currentTimeMillis()
    val nowMinuteBucket = nowMs / 60_000L
    val currentEpgByChannel = remember(epgPrograms, nowMinuteBucket) {
        epgPrograms
            .filter { it.startEpochMs <= nowMs && it.endEpochMs >= nowMs }
            .associateBy { it.channelEpgId }
    }

    fun isCatLocked(cat: CategoryEntity): Boolean {
        if (!settings.parentalEnabled) return false
        if (unlockedSessionCategories.contains(cat.id)) return false
        return settings.lockedCategoryKeys.contains(cat.id) ||
            (settings.autoLockAdultCategories && cat.isAdultHint)
    }

    val visibleCategories = remember(categories, settings, unlockedSessionCategories) {
        if (settings.hideLockedCategories && settings.parentalEnabled) {
            categories.filterNot { isCatLocked(it) }
        } else {
            categories
        }
    }

    val lockedCategoryIdsSet = remember(categories, settings, unlockedSessionCategories) {
        categories.filter { isCatLocked(it) }.map { it.categoryId }.toHashSet()
    }

    val filteredChannels = remember(channels, selectedCategoryId, searchQuery, lockedCategoryIdsSet, settings) {
        channels.filter { ch ->
            val matchesCat = when (selectedCategoryId) {
                null -> !lockedCategoryIdsSet.contains(ch.categoryId)
                "__FAV__" -> ch.isFavorite && !lockedCategoryIdsSet.contains(ch.categoryId)
                else -> ch.categoryId == selectedCategoryId
            }
            val matchesSearch = searchQuery.isBlank() ||
                ch.name.contains(searchQuery, ignoreCase = true) ||
                ch.categoryName.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    val accentColor = when (contentType) {
        ContentType.MOVIE -> MoviesCrimson
        ContentType.SERIES -> SeriesAmber
        else -> ElectricCyan
    }

    val screenTitle = when (contentType) {
        ContentType.MOVIE -> stringResource(R.string.movies)
        ContentType.SERIES -> stringResource(R.string.series)
        else -> stringResource(R.string.live_tv)
    }

    fun attemptSelectCategory(cat: CategoryEntity?) {
        if (cat == null) {
            selectedCategoryId = null
            return
        }
        if (isCatLocked(cat)) {
            pendingUnlockCategory = cat
        } else {
            selectedCategoryId = cat.categoryId
        }
    }

    fun attemptSelectChannel(channel: ChannelEntity) {
        if (lockedCategoryIdsSet.contains(channel.categoryId)) {
            pendingUnlockChannel = channel
        } else {
            onSelectChannel(channel, filteredChannels)
        }
    }

    BroadcastBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isWide = maxWidth >= 600.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .tvFocusHighlight(CircleShape, accentColor, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                            .testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = screenTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = accentColor
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NavySurfaceElevated
                    ) {
                        val badgeCount = if (isLoading && channels.isEmpty() && expectedCount > 0) {
                            expectedCount
                        } else {
                            filteredChannels.size
                        }
                        Text(
                            text = if (isLoading && channels.isEmpty() && expectedCount == 0) "..." else "$badgeCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))

                    if (isWide) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.filter_placeholder, screenTitle), color = TextMuted) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = accentColor) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear), tint = TextMuted)
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = NavyBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .width(260.dp)
                                .height(50.dp)
                                .testTag("browser_search_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .tvFocusHighlight(CircleShape, accentColor, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                            .testTag("browser_refresh_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh), tint = TextPrimary)
                    }
                }

                if (!isWide) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.filter_placeholder, screenTitle), color = TextMuted) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = accentColor) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear), tint = TextMuted)
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentColor,
                            unfocusedBorderColor = NavyBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("browser_search_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if ((isLoading || (expectedCount > 0 && channels.isEmpty())) && channels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = accentColor,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.loading_content, screenTitle),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary
                            )
                        }
                    }
                } else if (channels.isEmpty()) {
                    // Empty State
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = when (contentType) {
                                    ContentType.MOVIE -> Icons.Filled.Movie
                                    ContentType.SERIES -> Icons.Filled.Theaters
                                    else -> Icons.Filled.LiveTv
                                },
                                contentDescription = null,
                                tint = accentColor.copy(alpha = 0.6f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.no_content_loaded, screenTitle),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.connect_playlist_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onOpenAddSource,
                                colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(stringResource(R.string.add_xtream_m3u))
                            }
                        }
                    }
                } else if (isWide) {
                    // Two-pane Category Sidebar + Grid
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .width(230.dp)
                                .fillMaxHeight()
                                .background(NavySurface.copy(alpha = 0.5f))
                        ) {
                            item {
                                CategorySidebarItem(
                                    name = stringResource(R.string.all_content_format, screenTitle),
                                    isSelected = selectedCategoryId == null,
                                    isLocked = false,
                                    accentColor = accentColor,
                                    onClick = { attemptSelectCategory(null) }
                                )
                            }
                            item {
                                CategorySidebarItem(
                                    name = stringResource(R.string.favorites),
                                    isSelected = selectedCategoryId == "__FAV__",
                                    isLocked = false,
                                    accentColor = LockRose,
                                    onClick = { selectedCategoryId = "__FAV__" }
                                )
                            }
                            items(visibleCategories, key = { it.id }) { cat ->
                                CategorySidebarItem(
                                    name = cat.name,
                                    isSelected = selectedCategoryId == cat.categoryId,
                                    isLocked = isCatLocked(cat),
                                    accentColor = accentColor,
                                    onClick = { attemptSelectCategory(cat) }
                                )
                            }
                        }

                        ChannelGridPane(
                            contentType = contentType,
                            channels = filteredChannels,
                            currentEpgByChannel = currentEpgByChannel,
                            accentColor = accentColor,
                            onToggleFavorite = onToggleFavorite,
                            onSelectChannel = { attemptSelectChannel(it) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    // Portrait: Horizontal Category Chips + Grid/List
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == null,
                                onClick = { attemptSelectCategory(null) },
                                label = { Text(stringResource(R.string.all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor,
                                    selectedLabelColor = TextPrimary,
                                    containerColor = NavySurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedCategoryId == "__FAV__",
                                onClick = { selectedCategoryId = "__FAV__" },
                                label = { Text(stringResource(R.string.favorites)) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = LockRose,
                                    selectedLabelColor = TextPrimary,
                                    containerColor = NavySurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                        items(visibleCategories, key = { it.id }) { cat ->
                            val locked = isCatLocked(cat)
                            FilterChip(
                                selected = selectedCategoryId == cat.categoryId,
                                onClick = { attemptSelectCategory(cat) },
                                label = { Text(cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                leadingIcon = if (locked) {
                                    { Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.locked), tint = LockRose, modifier = Modifier.size(15.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor,
                                    selectedLabelColor = TextPrimary,
                                    containerColor = NavySurface,
                                    labelColor = TextSecondary
                                )
                            )
                        }
                    }

                    ChannelGridPane(
                        contentType = contentType,
                        channels = filteredChannels,
                        currentEpgByChannel = currentEpgByChannel,
                        accentColor = accentColor,
                        onToggleFavorite = onToggleFavorite,
                        onSelectChannel = { attemptSelectChannel(it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    pendingUnlockCategory?.let { cat ->
        ParentalPinDialog(
            title = stringResource(R.string.locked_category_title),
            subtitle = stringResource(R.string.locked_category_subtitle, cat.name),
            onDismiss = { pendingUnlockCategory = null },
            onPinSubmitted = { pin ->
                if (onVerifyPin(pin)) {
                    onUnlockCategory(cat.id)
                    selectedCategoryId = cat.categoryId
                    pendingUnlockCategory = null
                    true
                } else false
            }
        )
    }

    pendingUnlockChannel?.let { ch ->
        val matchingCat = categories.firstOrNull { it.categoryId == ch.categoryId && it.contentType == ch.contentType }
        ParentalPinDialog(
            title = stringResource(R.string.restricted_content_title),
            subtitle = stringResource(R.string.restricted_content_subtitle, ch.name),
            onDismiss = { pendingUnlockChannel = null },
            onPinSubmitted = { pin ->
                if (onVerifyPin(pin)) {
                    matchingCat?.let { onUnlockCategory(it.id) }
                    pendingUnlockChannel = null
                    onSelectChannel(ch, filteredChannels)
                    true
                } else false
            }
        )
    }
}

@Composable
private fun CategorySidebarItem(
    name: String,
    isSelected: Boolean,
    isLocked: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent,
        border = if (isSelected) BorderStroke(1.dp, accentColor) else null,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .tvFocusHighlight(RoundedCornerShape(12.dp), accentColor, scaleOnFocus = 1.03f, fillOnFocusAlpha = 0.16f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isLocked) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = stringResource(R.string.locked),
                    tint = LockRose,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ChannelGridPane(
    contentType: String,
    channels: List<ChannelEntity>,
    currentEpgByChannel: Map<String, EpgProgramEntity>,
    accentColor: Color,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (channels.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.no_matching_channels),
                style = MaterialTheme.typography.bodyLarge,
                color = TextMuted
            )
        }
        return
    }

    val minCellWidth = if (contentType == ContentType.LIVE) 250.dp else 155.dp
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellWidth),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        items(channels, key = { it.id }) { item ->
            if (contentType == ContentType.LIVE) {
                LiveChannelCard(
                    channel = item,
                    nowProgram = currentEpgByChannel[item.epgChannelId] ?: currentEpgByChannel[item.name],
                    accentColor = accentColor,
                    onToggleFavorite = { onToggleFavorite(item) },
                    onClick = { onSelectChannel(item) }
                )
            } else {
                VodPosterCard(
                    item = item,
                    accentColor = accentColor,
                    onToggleFavorite = { onToggleFavorite(item) },
                    onClick = { onSelectChannel(item) }
                )
            }
        }
    }
}

@Composable
private fun LiveChannelCard(
    channel: ChannelEntity,
    nowProgram: EpgProgramEntity?,
    accentColor: Color,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = NavySurface,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(14.dp), accentColor, scaleOnFocus = 1.02f)
            .testTag("channel_card_${channel.streamId}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = channel.name.take(2).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (channel.streamNumber > 0) {
                        Text(
                            text = "${channel.streamNumber} ",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = nowProgram?.title ?: channel.categoryName.ifBlank { stringResource(R.string.live_stream_fallback) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (nowProgram != null) LiveEmerald else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .tvFocusHighlight(CircleShape, LockRose, scaleOnFocus = 1.12f, fillOnFocusAlpha = 0.24f)
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(R.string.favorite),
                    tint = if (channel.isFavorite) LockRose else TextMuted
                )
            }
        }
    }
}

@Composable
private fun VodPosterCard(
    item: ChannelEntity,
    accentColor: Color,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = NavySurface,
        border = BorderStroke(1.dp, NavyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(16.dp), accentColor, scaleOnFocus = 1.04f, fillOnFocusAlpha = 0.10f)
            .testTag("vod_card_${item.streamId}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(NavySurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (item.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = item.logoUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (item.contentType == ContentType.SERIES) Icons.Filled.Theaters else Icons.Filled.Movie,
                        contentDescription = null,
                        tint = accentColor.copy(alpha = 0.6f),
                        modifier = Modifier.size(44.dp)
                    )
                }

                if (item.rating.isNotBlank() && item.rating != "0") {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xCC060D21),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(item.rating, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }

                Surface(
                    onClick = onToggleFavorite,
                    shape = CircleShape,
                    color = Color(0xCC060D21),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(R.string.favorite),
                            tint = if (item.isFavorite) LockRose else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.open), tint = TextPrimary)
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.categoryName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
