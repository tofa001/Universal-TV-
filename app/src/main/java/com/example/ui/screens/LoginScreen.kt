package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.UniversalTvLogo
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    isSyncing: Boolean,
    syncMessage: String?,
    syncError: String?,
    onClearError: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onSubmitLogin: (username: String, password: String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val passwordFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun attemptSubmit() {
        if (isSyncing) return
        localError = null
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        if (cleanUser.isEmpty() || cleanPass.isEmpty()) {
            localError = context.getString(R.string.login_empty_error)
            return
        }
        keyboardController?.hide()
        onSubmitLogin(cleanUser, cleanPass)
    }

    BroadcastBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val isWide = maxWidth >= 700.dp

            // Top-right theme picker pill
            IconButton(
                onClick = onOpenThemePicker,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.12f, fillOnFocusAlpha = 0.25f)
                    .testTag("login_theme_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = stringResource(R.string.login_select_theme),
                    tint = ElectricCyan
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isWide) 8.dp else 44.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 900.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LoginBrandPanel(
                            modifier = Modifier.weight(0.46f)
                        )
                        LoginFormCard(
                            username = username,
                            password = password,
                            passwordVisible = passwordVisible,
                            isSyncing = isSyncing,
                            syncMessage = syncMessage,
                            errorText = localError ?: syncError,
                            passwordFocusRequester = passwordFocusRequester,
                            onUsernameChange = {
                                username = it
                                localError = null
                                onClearError()
                            },
                            onPasswordChange = {
                                password = it
                                localError = null
                                onClearError()
                            },
                            onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                            onSubmit = ::attemptSubmit,
                            modifier = Modifier.weight(0.54f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        UniversalTvLogo(compact = false)
                        LoginFormCard(
                            username = username,
                            password = password,
                            passwordVisible = passwordVisible,
                            isSyncing = isSyncing,
                            syncMessage = syncMessage,
                            errorText = localError ?: syncError,
                            passwordFocusRequester = passwordFocusRequester,
                            onUsernameChange = {
                                username = it
                                localError = null
                                onClearError()
                            },
                            onPasswordChange = {
                                password = it
                                localError = null
                                onClearError()
                            },
                            onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                            onSubmit = ::attemptSubmit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoginBrandPanel(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        UniversalTvLogo(compact = false)

        Text(
            text = stringResource(R.string.login_hero_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = TextPrimary
        )
        Text(
            text = stringResource(R.string.login_hero_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(4.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeaturePill(icon = Icons.Filled.LiveTv, label = stringResource(R.string.login_pill_live), tint = ElectricCyan)
            FeaturePill(icon = Icons.Filled.Movie, label = stringResource(R.string.login_pill_vod), tint = SeriesAmber)
            FeaturePill(icon = Icons.Filled.GridView, label = stringResource(R.string.login_pill_quad), tint = LiveEmerald)
            FeaturePill(icon = Icons.Filled.VerifiedUser, label = stringResource(R.string.login_pill_multi_engine), tint = ElectricCyan)
        }
    }
}

@Composable
private fun FeaturePill(
    icon: ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NavySurfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, NavyBorder)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
        }
    }
}

@Composable
private fun LoginFormCard(
    username: String,
    password: String,
    passwordVisible: Boolean,
    isSyncing: Boolean,
    syncMessage: String?,
    errorText: String?,
    passwordFocusRequester: FocusRequester,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = NavyBorder,
        focusedLabelColor = ElectricCyan,
        unfocusedLabelColor = TextSecondary,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLeadingIconColor = ElectricCyan,
        unfocusedLeadingIconColor = TextSecondary,
        cursorColor = ElectricCyan
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NavySurface.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, NavyBorder),
        tonalElevation = 6.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.login_card_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }

            Text(
                text = stringResource(R.string.login_card_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                enabled = !isSyncing,
                label = { Text(stringResource(R.string.login_username_label)) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = stringResource(R.string.login_username_label)) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { runCatching { passwordFocusRequester.requestFocus() } }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.01f, fillOnFocusAlpha = 0.04f)
                    .testTag("login_username_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                enabled = !isSyncing,
                label = { Text(stringResource(R.string.login_password_label)) },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.login_password_label)) },
                trailingIcon = {
                    IconButton(
                        onClick = onTogglePasswordVisible,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(if (passwordVisible) R.string.login_hide_password else R.string.login_show_password),
                            tint = TextSecondary
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmit() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(passwordFocusRequester)
                    .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.01f, fillOnFocusAlpha = 0.04f)
                    .testTag("login_password_input")
            )

            AnimatedVisibility(visible = !errorText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LockRose.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LockRose),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LockRose,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isSyncing) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(
                        color = ElectricCyan,
                        trackColor = NavySurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                    )
                    if (!syncMessage.isNullOrBlank()) {
                        Text(
                            text = syncMessage,
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Button(
                onClick = onSubmit,
                enabled = !isSyncing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BroadcastBlue,
                    contentColor = TextPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.03f, fillOnFocusAlpha = 0.14f)
                    .testTag("login_submit_button")
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = TextPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.login_verifying_loading),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Login,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.login_submit_button),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
