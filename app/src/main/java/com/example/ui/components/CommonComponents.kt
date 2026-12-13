package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.ProgramReminderEntity
import com.example.data.local.SourceType
import com.example.data.remote.NetworkClientFactory
import com.example.recording.RecordedClip
import com.example.recording.ScreenRecordingState
import com.example.ui.theme.AppTheme
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.DeepNavyBg
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.LocalAppTheme
import com.example.ui.theme.LockRose
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.paletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Modifier.tvFocusHighlight(
    shape: Shape = RoundedCornerShape(18.dp),
    focusColor: Color? = null,
    scaleOnFocus: Float = 1.04f,
    fillOnFocusAlpha: Float = 0.10f
): Modifier = composed {
    val resolvedFocusColor = focusColor ?: ElectricCyan
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleOnFocus else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tv_focus_scale"
    )
    val focusAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "tv_focus_alpha"
    )
    this
        .zIndex(if (isFocused) 6f else 0f)
        .scale(scale)
        .onFocusChanged { isFocused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (focusAlpha > 0.01f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                if (fillOnFocusAlpha > 0f) {
                    drawOutline(
                        outline = outline,
                        color = resolvedFocusColor.copy(alpha = fillOnFocusAlpha * focusAlpha)
                    )
                }
                // Outer luminous halo
                drawOutline(
                    outline = outline,
                    color = resolvedFocusColor.copy(alpha = 0.40f * focusAlpha),
                    style = Stroke(width = 7.dp.toPx())
                )
                // Primary bold theme-accent border
                drawOutline(
                    outline = outline,
                    color = resolvedFocusColor.copy(alpha = focusAlpha),
                    style = Stroke(width = 3.5.dp.toPx())
                )
                // Crisp white inner rim for clear contrast on dark or bright cards
                drawOutline(
                    outline = outline,
                    color = Color.White.copy(alpha = 0.90f * focusAlpha),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }
}

@Composable
fun BroadcastBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalAppPalette.current
    val currentTheme = LocalAppTheme.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        palette.bgRadialTop,
                        palette.deepNavyBg,
                        palette.midnightBg
                    ),
                    radius = 1600f
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = if (currentTheme == AppTheme.SPACIAL) 56.dp.toPx() else 48.dp.toPx()
            var col = 0
            var x = step / 2f
            while (x < size.width) {
                var row = 0
                var y = step / 2f
                while (y < size.height) {
                    val jitterX = if (currentTheme == AppTheme.SPACIAL) (((col * 37 + row * 17) % 19) - 9).toFloat() else 0f
                    val jitterY = if (currentTheme == AppTheme.SPACIAL) (((row * 29 + col * 13) % 19) - 9).toFloat() else 0f
                    val radiusPx = when {
                        currentTheme == AppTheme.SPACIAL && (col + row * 3) % 7 == 0 -> 2.1.dp.toPx()
                        currentTheme == AppTheme.GOLDY && (col + row) % 5 == 0 -> 1.8.dp.toPx()
                        currentTheme == AppTheme.ALGERIE && (col + row) % 6 == 0 -> 1.9.dp.toPx()
                        else -> 1.2.dp.toPx()
                    }
                    val dotTint = when {
                        currentTheme == AppTheme.ALGERIE && (col + row) % 9 == 0 -> palette.moviesCrimson.copy(alpha = 0.24f)
                        else -> palette.bgDotColor
                    }
                    drawCircle(
                        color = dotTint,
                        radius = radiusPx,
                        center = Offset(x + jitterX, y + jitterY)
                    )
                    row++
                    y += step
                }
                col++
                x += step
            }
            // Top-right atmospheric glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.bgGlowAccent, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.15f),
                    radius = size.maxDimension * 0.48f
                ),
                radius = size.maxDimension * 0.48f,
                center = Offset(size.width * 0.85f, size.height * 0.15f)
            )
        }
        content()
    }
}

@Composable
fun UniversalTvLogo(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 36.dp else 44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(Color(0xFFFAFAFA))
                .border(1.5.dp, ElectricCyan.copy(alpha = 0.75f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.universal_player_icon_fg),
                contentDescription = stringResource(R.string.logo_content_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "UNIVERSAL",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 14.sp else 16.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "PLAYER",
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (compact) 14.sp else 16.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = SeriesAmber
                )
            }
            if (!compact) {
                Text(
                    text = stringResource(R.string.brand_subtitle),
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.0.sp,
                        fontSize = 9.sp
                    ),
                    color = ElectricCyan
                )
            }
        }
    }
}

@Composable
fun ParentalPinDialog(
    title: String = stringResource(R.string.enter_pin),
    subtitle: String = stringResource(R.string.enter_pin_subtitle),
    isCreatingPin: Boolean = false,
    onDismiss: () -> Unit,
    onPinSubmitted: (String) -> Boolean
) {
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var firstPin by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(LockRose.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.parental_lock_desc),
                        tint = LockRose
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isCreatingPin && firstPin != null) stringResource(R.string.confirm_new_pin) else title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isCreatingPin && firstPin != null) {
                        stringResource(R.string.reenter_pin_confirm)
                    } else subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))

                // PIN Dots
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < pin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (filled) ElectricCyan else NavySurfaceElevated)
                                .border(1.5.dp, if (filled) ElectricCyan else NavyBorder, CircleShape)
                        )
                    }
                }

                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LockRose,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )

                fun handleDigit(key: String) {
                    errorMsg = null
                    when (key) {
                        "C" -> pin = ""
                        "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                        else -> {
                            if (pin.length < 4) {
                                pin += key
                                if (pin.length == 4) {
                                    if (isCreatingPin) {
                                        if (firstPin == null) {
                                            firstPin = pin
                                            pin = ""
                                        } else if (firstPin == pin) {
                                            onPinSubmitted(pin)
                                        } else {
                                            errorMsg = context.getString(R.string.pins_mismatch_error)
                                            firstPin = null
                                            pin = ""
                                        }
                                    } else {
                                        val ok = onPinSubmitted(pin)
                                        if (!ok) {
                                            errorMsg = context.getString(R.string.incorrect_pin_error)
                                            pin = ""
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                Surface(
                                    onClick = { handleDigit(key) },
                                    shape = CircleShape,
                                    color = NavySurfaceElevated,
                                    border = BorderStroke(1.dp, NavyBorder),
                                    modifier = Modifier
                                        .size(58.dp)
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = stringResource(R.string.delete),
                                                tint = TextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = if (key == "C") SeriesAmber else TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("pin_cancel_button")
                ) {
                    Text(stringResource(R.string.cancel), color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun AddSourceDialog(
    isSyncing: Boolean,
    syncMessage: String? = null,
    syncError: String?,
    onDismiss: () -> Unit,
    onAddXtream: (name: String, serverUrl: String, username: String, password: String) -> Unit,
    onAddM3uUrl: (name: String, url: String, epgUrl: String) -> Unit,
    onAddM3uFile: (name: String, uri: Uri, epgUrl: String) -> Unit,
    onAddM3uText: (name: String, text: String, epgUrl: String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Xtream, 1 = M3U

    // Xtream fields
    var xtreamName by remember { mutableStateOf("") }
    var xtreamServer by remember { mutableStateOf(NetworkClientFactory.EMBEDDED_SERVER_HOST) }
    var xtreamUser by remember { mutableStateOf("") }
    var xtreamPass by remember { mutableStateOf("") }

    // M3U fields
    var m3uName by remember { mutableStateOf("") }
    var m3uMode by remember { mutableIntStateOf(0) } // 0 = URL, 1 = File, 2 = Paste
    var m3uUrl by remember { mutableStateOf("") }
    var m3uText by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var m3uEpgUrl by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedFileUri = uri
            if (m3uName.isBlank()) {
                m3uName = context.getString(R.string.default_playlist_local_m3u)
            }
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = NavyBorder,
        focusedLabelColor = ElectricCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = ElectricCyan
    )

    Dialog(
        onDismissRequest = { if (!isSyncing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.connect_iptv_source),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    IconButton(onClick = { if (!isSyncing) onDismiss() }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = NavySurfaceElevated,
                    contentColor = ElectricCyan,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp))
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; validationError = null },
                        text = { Text(stringResource(R.string.xtream_codes_api)) },
                        icon = { Icon(Icons.Filled.Router, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; validationError = null },
                        text = { Text(stringResource(R.string.m3u_m3u8)) },
                        icon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = xtreamName,
                        onValueChange = { xtreamName = it },
                        label = { Text(stringResource(R.string.playlist_name_hint_label)) },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = xtreamServer,
                        onValueChange = { xtreamServer = it },
                        label = { Text(stringResource(R.string.server_url_hint_label)) },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = xtreamUser,
                        onValueChange = { xtreamUser = it },
                        label = { Text(stringResource(R.string.login_username_label)) },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_user_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = xtreamPass,
                        onValueChange = { xtreamPass = it },
                        label = { Text(stringResource(R.string.login_password_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("xtream_pass_input")
                    )
                } else {
                    OutlinedTextField(
                        value = m3uName,
                        onValueChange = { m3uName = it },
                        label = { Text(stringResource(R.string.playlist_name_label)) },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_name_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            stringResource(R.string.m3u_url_tab),
                            stringResource(R.string.local_file_tab),
                            stringResource(R.string.paste_m3u_tab)
                        ).forEachIndexed { idx, label ->
                            val selected = m3uMode == idx
                            OutlinedButton(
                                onClick = { m3uMode = idx; validationError = null },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (selected) ElectricCyan.copy(alpha = 0.18f) else Color.Transparent,
                                    contentColor = if (selected) ElectricCyan else TextSecondary
                                ),
                                border = BorderStroke(1.dp, if (selected) ElectricCyan else NavyBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    when (m3uMode) {
                        0 -> {
                            OutlinedTextField(
                                value = m3uUrl,
                                onValueChange = { m3uUrl = it },
                                label = { Text(stringResource(R.string.m3u_url_label)) },
                                singleLine = true,
                                colors = textFieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("m3u_url_input")
                            )
                        }
                        1 -> {
                            Surface(
                                onClick = {
                                    filePicker.launch(arrayOf("audio/x-mpegurl", "application/vnd.apple.mpegurl", "*/*"))
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = NavySurfaceElevated,
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("m3u_pick_file_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.FileOpen, contentDescription = null, tint = ElectricCyan)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = selectedFileUri?.lastPathSegment ?: stringResource(R.string.pick_m3u_prompt),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        else -> {
                            OutlinedTextField(
                                value = m3uText,
                                onValueChange = { m3uText = it },
                                label = { Text(stringResource(R.string.paste_m3u_label)) },
                                minLines = 4,
                                maxLines = 7,
                                colors = textFieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("m3u_text_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = m3uEpgUrl,
                        onValueChange = { m3uEpgUrl = it },
                        label = { Text(stringResource(R.string.optional_epg_url_label)) },
                        singleLine = true,
                        colors = textFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("m3u_epg_input")
                    )
                }

                val err = validationError ?: syncError
                if (!err.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LockRose
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = {
                        validationError = null
                        if (selectedTab == 0) {
                            if (xtreamServer.isBlank() || xtreamUser.isBlank() || xtreamPass.isBlank()) {
                                validationError = context.getString(R.string.validation_xtream_missing)
                            } else {
                                onAddXtream(xtreamName, xtreamServer, xtreamUser, xtreamPass)
                            }
                        } else {
                            when (m3uMode) {
                                0 -> if (m3uUrl.isBlank()) {
                                    validationError = context.getString(R.string.validation_m3u_url_missing)
                                } else {
                                    onAddM3uUrl(m3uName, m3uUrl, m3uEpgUrl)
                                }
                                1 -> {
                                    val uri = selectedFileUri
                                    if (uri == null) {
                                        validationError = context.getString(R.string.validation_m3u_file_missing)
                                    } else {
                                        onAddM3uFile(m3uName, uri, m3uEpgUrl)
                                    }
                                }
                                else -> if (!m3uText.contains("#EXTINF", ignoreCase = true) &&
                                    !m3uText.contains("http", ignoreCase = true)
                                ) {
                                    validationError = context.getString(R.string.validation_m3u_text_invalid)
                                } else {
                                    onAddM3uText(m3uName, m3uText, m3uEpgUrl)
                                }
                            }
                        }
                    },
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BroadcastBlue,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("connect_source_submit_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = TextPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = syncMessage?.takeIf { it.isNotBlank() } ?: stringResource(R.string.syncing_channels_categories),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(stringResource(R.string.connect_load_channels), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AccountInfoDialog(
    source: PlaylistSourceEntity?,
    liveCount: Int,
    movieCount: Int,
    seriesCount: Int,
    onDismiss: () -> Unit,
    onSwitchSource: () -> Unit,
    onLogout: (() -> Unit)? = null
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(stringResource(R.string.account_info), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(modifier = Modifier.height(12.dp))

                if (source == null) {
                    Text(
                        text = stringResource(R.string.no_active_source_connected),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary
                    )
                } else {
                    val localizedType = when (source.type) {
                        SourceType.XTREAM -> stringResource(R.string.source_type_xtream)
                        SourceType.M3U_URL -> stringResource(R.string.source_type_m3u_url)
                        SourceType.M3U_FILE -> stringResource(R.string.source_type_m3u_file)
                        SourceType.M3U_TEXT -> stringResource(R.string.source_type_m3u_text)
                        else -> source.type
                    }
                    val localizedStatus = when {
                        source.accountStatus.equals("Active", ignoreCase = true) -> stringResource(R.string.status_active)
                        source.accountStatus.equals("M3U Active", ignoreCase = true) -> stringResource(R.string.status_m3u_active)
                        else -> source.accountStatus
                    }
                    InfoRow(stringResource(R.string.info_profile), source.name)
                    InfoRow(stringResource(R.string.info_source_type), localizedType)
                    InfoRow(stringResource(R.string.info_status), localizedStatus)
                    InfoRow(stringResource(R.string.info_expiration), formatExpirationDate(context, source.expirationEpochSec))
                    if (source.username.isNotBlank()) {
                        InfoRow(stringResource(R.string.info_username), source.username)
                        InfoRow(stringResource(R.string.info_connections), "${source.activeConnections.ifBlank { "0" }} / ${source.maxConnections.ifBlank { "1" }}")
                    }
                    if (source.serverUrl.isNotBlank()) {
                        InfoRow(stringResource(R.string.info_server), source.serverUrl)
                    }
                    InfoRow(stringResource(R.string.info_catalog), stringResource(R.string.catalog_summary, liveCount, movieCount, seriesCount))
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onSwitchSource()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.manage_playlists_accounts))
                }
                if (source != null && onLogout != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onLogout()
                        },
                        border = BorderStroke(1.dp, LockRose),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_logout_button")
                    ) {
                        Text(stringResource(R.string.sign_out), color = LockRose)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NotificationsDialog(
    source: PlaylistSourceEntity?,
    reminders: List<ProgramReminderEntity>,
    onDismiss: () -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onSyncEpg: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, NavyBorder),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = SeriesAmber)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.alerts_epg_reminders), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (source != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NavySurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (source.lastSyncedEpgAt > 0L) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (source.lastSyncedEpgAt > 0L) LiveEmerald else SeriesAmber
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.epg_guide_status), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = if (source.lastSyncedEpgAt > 0L) {
                                        stringResource(R.string.epg_updated_rel, formatRelativeTime(context, source.lastSyncedEpgAt))
                                    } else {
                                        stringResource(R.string.epg_not_synced)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            IconButton(onClick = onSyncEpg) {
                                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.sync_epg), tint = ElectricCyan)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Text(stringResource(R.string.pinned_reminders), style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                Spacer(modifier = Modifier.height(6.dp))
                if (reminders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_reminders_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                } else {
                    val timeFmt = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }
                    reminders.take(5).forEach { rem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.programTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${rem.channelName} • ${timeFmt.format(Date(rem.startEpochMs))}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            IconButton(onClick = { onDeleteReminder(rem.id) }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove), tint = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatRelativeTime(context: Context, epochMs: Long): String {
    if (epochMs <= 0L) return context.getString(R.string.time_never)
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 5 -> context.getString(R.string.time_1_sec_ago)
        diffSec < 60 -> context.getString(R.string.time_sec_ago, diffSec)
        diffSec < 3600 -> context.getString(R.string.time_min_ago, diffSec / 60)
        diffSec < 86400 -> context.getString(R.string.time_hr_ago, diffSec / 3600)
        else -> context.getString(R.string.time_days_ago, diffSec / 86400)
    }
}

fun formatExpirationDate(context: Context, expSec: Long?): String {
    if (expSec == null || expSec <= 0L) return context.getString(R.string.expiration_unlimited)
    val sdf = SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault())
    return sdf.format(Date(expSec * 1000L))
}

@Composable
fun ThemeOptionCardsRow(
    currentTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppTheme.entries.forEach { theme ->
            val selected = theme == currentTheme
            val previewPalette = paletteFor(theme)
            val swatches = when (theme) {
                AppTheme.ALGERIE -> listOf(
                    Color(0xFF007A3D),
                    Color(0xFFFFFFFF),
                    Color(0xFFD21034)
                )
                AppTheme.GOLDY -> listOf(
                    Color(0xFFFFD54F),
                    Color(0xFF9E6805),
                    Color(0xFF1A1408)
                )
                AppTheme.SPACIAL -> listOf(
                    Color(0xFF00D4FF),
                    Color(0xFF1976FF),
                    Color(0xFF08122E)
                )
            }

            Surface(
                onClick = { onSelectTheme(theme) },
                shape = RoundedCornerShape(16.dp),
                color = previewPalette.navySurface,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) previewPalette.electricCyan else previewPalette.navyBorder
                ),
                modifier = Modifier
                    .weight(1f)
                    .tvFocusHighlight(RoundedCornerShape(16.dp), previewPalette.electricCyan)
                    .testTag("theme_option_${theme.id}")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        swatches.forEach { swatchColor ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = theme.localizedName(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = previewPalette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = theme.localizedSubtitle(),
                        style = MaterialTheme.typography.labelSmall,
                        color = previewPalette.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.selected),
                            tint = previewPalette.electricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeSelectorDialog(
    currentTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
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
                .widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.choose_app_theme),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.choose_app_theme_sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ThemeOptionCardsRow(
                    currentTheme = currentTheme,
                    onSelectTheme = { chosen ->
                        onSelectTheme(chosen)
                        onDismiss()
                    }
                )
            }
        }
    }
}

fun formatRecordingDuration(elapsedSec: Long): String {
    val safe = elapsedSec.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatBytesReadable(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f MB", mb)
}

@Composable
fun FloatingRecordingPill(
    elapsedSec: Long,
    onStop: () -> Unit,
    onOpenDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenDialog,
        shape = RoundedCornerShape(999.dp),
        color = NavySurfaceElevated.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, LockRose),
        shadowElevation = 8.dp,
        modifier = modifier.testTag("floating_recording_pill")
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(LockRose)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.rec_pill_format, formatRecordingDuration(elapsedSec)),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false
            )
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LockRose,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("floating_stop_record_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Stop,
                    contentDescription = stringResource(R.string.stop_recording_desc),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.stop),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
fun ScreenRecordingDialog(
    state: ScreenRecordingState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onPlayClip: (RecordedClip) -> Unit,
    onDeleteClip: (RecordedClip) -> Unit,
    onDismiss: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }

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
                .widthIn(max = 540.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            tint = if (state.isRecording) LockRose else ElectricCyan,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.screen_recording_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (state.isRecording) {
                                    stringResource(R.string.screen_recording_subtitle_active, formatRecordingDuration(state.elapsedSec))
                                } else {
                                    stringResource(R.string.screen_recording_subtitle_idle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isRecording) LockRose else TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        if (state.isRecording) onStopRecording() else onStartRecording()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isRecording) LockRose else BroadcastBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.02f)
                        .testTag("record_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.isRecording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (state.isRecording) {
                            stringResource(R.string.stop_recording_btn, formatRecordingDuration(state.elapsedSec))
                        } else {
                            stringResource(R.string.start_screen_recording_btn)
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LockRose.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, LockRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = NavyBorder)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.saved_recordings_count, state.clips.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (state.clips.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_recordings_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.clips, key = { it.id }) { clip ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = NavySurfaceElevated,
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = clip.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatBytesReadable(clip.sizeBytes)} • ${dateFmt.format(Date(clip.createdAtMs))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onPlayClip(clip) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(CircleShape, LiveEmerald, scaleOnFocus = 1.12f, fillOnFocusAlpha = 0.25f)
                                            .testTag("play_clip_${clip.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.play_recording_desc),
                                            tint = LiveEmerald
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteClip(clip) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .tvFocusHighlight(CircleShape, LockRose, scaleOnFocus = 1.12f, fillOnFocusAlpha = 0.25f)
                                            .testTag("delete_clip_${clip.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.delete_recording_desc),
                                            tint = LockRose
                                        )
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

