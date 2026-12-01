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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.SourceType
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.formatExpirationDate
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
    onOpenCloudSync: () -> Unit = {},
    onSwitchSource: (Long) -> Unit,
    onDeleteSource: (Long) -> Unit
) {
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
                    modifier = Modifier.testTag("playlists_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Playlists & Accounts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = onOpenCloudSync,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("playlists_cloud_sync_button")
                ) {
                    Text("Web Sync", color = ElectricCyan)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onAddSource,
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_new_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Source")
                }
            }

            if (sources.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.Router, contentDescription = null, tint = ElectricCyan.copy(alpha = 0.6f), modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No Playlists Added Yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Add an Xtream Codes account or M3U/M3U8 playlist to begin watching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onAddSource,
                                colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                            ) {
                                Text("Connect Xtream / M3U")
                            }
                            androidx.compose.material3.OutlinedButton(
                                onClick = onOpenCloudSync,
                                border = BorderStroke(1.dp, ElectricCyan)
                            ) {
                                Text("Remote Web Sync", color = ElectricCyan)
                            }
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
                            modifier = Modifier.fillMaxWidth()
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
                                            Icon(Icons.Filled.CheckCircle, contentDescription = "Active", tint = LiveEmerald, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    val subtitle = if (src.type == SourceType.XTREAM) {
                                        "Xtream • User: ${src.username} • Exp: ${formatExpirationDate(src.expirationEpochSec)}"
                                    } else {
                                        "${src.type} • ${src.m3uUrl.ifBlank { "Imported M3U" }}"
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onDeleteSource(src.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Source", tint = LockRose)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
