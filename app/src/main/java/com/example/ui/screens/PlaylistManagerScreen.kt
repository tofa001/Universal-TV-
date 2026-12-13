package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.SourceType
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.formatExpirationDate
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PlaylistManagerScreen(
    sources: List<PlaylistSourceEntity>,
    onBack: () -> Unit,
    onAddSource: () -> Unit,
    onSwitchSource: (Long) -> Unit,
    onDeleteSource: (Long) -> Unit
) {
    val context = LocalContext.current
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
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                        .testTag("playlists_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                }
                Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.playlists_accounts),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = onAddSource,
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .tvFocusHighlight(RoundedCornerShape(12.dp), ElectricCyan, scaleOnFocus = 1.04f, fillOnFocusAlpha = 0.18f)
                        .testTag("add_new_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.add_source))
                }
            }

            if (sources.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Router, contentDescription = null, tint = ElectricCyan.copy(alpha = 0.6f), modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(stringResource(R.string.no_playlists_yet), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.no_playlists_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onAddSource,
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                        ) {
                            Text(stringResource(R.string.connect_xtream_m3u))
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sources, key = { it.id }) { src ->
                        Surface(
                            onClick = { onSwitchSource(src.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (src.isActive) BroadcastBlue.copy(alpha = 0.2f) else NavySurface,
                            border = BorderStroke(1.5.dp, if (src.isActive) ElectricCyan else NavyBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(RoundedCornerShape(16.dp), ElectricCyan, scaleOnFocus = 1.02f, fillOnFocusAlpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = NavySurfaceElevated,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (src.type == SourceType.XTREAM) Icons.Filled.Router else Icons.Filled.Link,
                                            contentDescription = null,
                                            tint = if (src.isActive) ElectricCyan else TextSecondary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = src.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (src.isActive) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(R.string.active), tint = LiveEmerald, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    val subtitle = if (src.type == SourceType.XTREAM) {
                                        stringResource(R.string.playlist_xtream_subtitle, src.username, formatExpirationDate(context, src.expirationEpochSec))
                                    } else {
                                        val sourceTypeLabel = when (src.type) {
                                            SourceType.M3U_URL -> stringResource(R.string.source_type_m3u_url)
                                            SourceType.M3U_FILE -> stringResource(R.string.source_type_m3u_file)
                                            else -> stringResource(R.string.source_type_m3u_text)
                                        }
                                        stringResource(
                                            R.string.playlist_m3u_subtitle,
                                            sourceTypeLabel,
                                            src.m3uUrl.ifBlank { stringResource(R.string.imported_m3u) }
                                        )
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteSource(src.id) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(CircleShape, LockRose, scaleOnFocus = 1.12f, fillOnFocusAlpha = 0.24f)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete_source), tint = LockRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
