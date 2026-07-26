/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.sanitizeAuthUser
import kotlinx.coroutines.launch

@Composable
fun AccountMenu(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
) {
    var showToken by remember { mutableStateOf(false) }
    var showLoginDialog by remember { mutableStateOf(false) }
    var loginToken by remember { mutableStateOf("") }
    var loginError by remember { mutableStateOf("") }
    var logoutError by remember { mutableStateOf<String?>(null) }
    var isLoggingOut by remember { mutableStateOf(false) }
    var isVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        isVisible = true
    }

    LaunchedEffect(isVisible) {
        if (!isVisible) {
            kotlinx.coroutines.delay(160L)
            onDismiss()
        }
    }

    val animateDismiss: () -> Unit = {
        isVisible = false
    }

    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, 4),
        onDismissRequest = { if (!isLoggingOut) animateDismiss() },
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = true),
    ) {
        AnimatedVisibility(
            visible = isVisible,
            enter =
                fadeIn(animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f)) +
                    scaleIn(
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 350f),
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
            exit =
                fadeOut(animationSpec = tween(150)) +
                    scaleOut(
                        animationSpec = tween(150),
                        targetScale = 0.90f,
                        transformOrigin = TransformOrigin(1f, 0f),
                    ),
        ) {
            Card(
                modifier =
                    Modifier
                        .width(360.dp)
                        .heightIn(max = 640.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(12.dp)
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            "Metrolist",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.primary,
                        )
                        IconButton(onClick = animateDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                MetrolistIcons.Default.Close,
                                null,
                                modifier = Modifier.size(16.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainerHighest) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (AuthState.isSignedIn && AuthState.profilePicUrl != null) {
                                AsyncImage(
                                    url = AuthState.profilePicUrl ?: "",
                                    modifier = Modifier.size(46.dp).clip(CircleShape),
                                    shape = CircleShape,
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(46.dp).background(colorScheme.surfaceVariant, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        MetrolistIcons.Outlined.AccountCircle,
                                        null,
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                if (AuthState.isSignedIn) {
                                    Text(
                                        text = GlobalYouTubeRepository.instance.lastAccountInfo?.name ?: "User",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val email = GlobalYouTubeRepository.instance.lastAccountInfo?.email
                                    if (email != null) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                } else {
                                    Text(
                                        "Not signed in",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (AuthState.isSignedIn) {
                                OutlinedButton(
                                    onClick = {
                                        if (!isLoggingOut) {
                                            isLoggingOut = true
                                            scope.launch {
                                                val failure = AuthState.signOut()
                                                isLoggingOut = false
                                                if (failure == null) {
                                                    animateDismiss()
                                                } else {
                                                    logoutError = failure.message ?: "The WebView login profile could not be removed."
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoggingOut,
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                ) {
                                    Text(if (isLoggingOut) "Logging out..." else "Log out", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = {
                                        animateDismiss()
                                        UiState.showSignIn = true
                                        UiState.showSwitchChannel = false
                                        UiState.showSettings = false
                                        UiState.showIntegrations = false
                                        PlayerState.exitFullscreen()
                                    },
                                    modifier = Modifier.height(32.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                ) {
                                    Text("Sign in", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    logoutError?.let { error ->
                        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.errorContainer) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "Signed out, but the WebView login profile could not be removed.",
                                    color = colorScheme.onErrorContainer,
                                )
                                Text(error, style = MaterialTheme.typography.bodySmall, color = colorScheme.onErrorContainer)
                                FilledTonalButton(
                                    onClick = {
                                        if (!isLoggingOut) {
                                            isLoggingOut = true
                                            scope.launch {
                                                val failure = AuthState.signOut()
                                                isLoggingOut = false
                                                if (failure == null) {
                                                    logoutError = null
                                                    animateDismiss()
                                                } else {
                                                    logoutError = failure.message ?: "The WebView login profile could not be removed."
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isLoggingOut,
                                ) {
                                    Text(if (isLoggingOut) "Cleaning up..." else "Retry cleanup")
                                }
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                        Column {
                            var showTokenEditor by remember { mutableStateOf(false) }

                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onDismiss()
                                            UiState.showTokenLogin = true
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.VpnKey,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = if (!AuthState.isSignedIn) "Login with token" else "Tap to view or edit tokens",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val enabledAlpha = if (AuthState.isSignedIn) 1f else 0.4f
                                Icon(
                                    MetrolistIcons.Outlined.Cached,
                                    null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = enabledAlpha),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "More content",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    color = colorScheme.onSurface.copy(alpha = enabledAlpha),
                                )
                                Switch(
                                    checked = Settings.shared.useLoginForBrowse,
                                    onCheckedChange = { if (AuthState.isSignedIn) Settings.shared.useLoginForBrowse = it },
                                    enabled = AuthState.isSignedIn,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (Settings.shared.useLoginForBrowse) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val enabledAlpha = if (AuthState.isSignedIn) 1f else 0.4f
                                Icon(
                                    MetrolistIcons.Outlined.Extension,
                                    null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = enabledAlpha),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Auto sync with account",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    color = colorScheme.onSurface.copy(alpha = enabledAlpha),
                                )
                                Switch(
                                    checked = Settings.shared.ytmSync,
                                    onCheckedChange = { if (AuthState.isSignedIn) Settings.shared.ytmSync = it },
                                    enabled = AuthState.isSignedIn,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (Settings.shared.ytmSync) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(SwitchDefaults.IconSize),
                                        )
                                    },
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = AuthState.isSignedIn) {
                                            animateDismiss()
                                            UiState.showSwitchChannel = true
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val enabledAlpha = if (AuthState.isSignedIn) 1f else 0.4f
                                Icon(
                                    MetrolistIcons.Outlined.AccountCircle,
                                    null,
                                    tint = colorScheme.onSurfaceVariant.copy(alpha = enabledAlpha),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Switch YouTube channel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    color = colorScheme.onSurface.copy(alpha = enabledAlpha),
                                )
                            }
                        }
                    }

                    Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                        Column {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            UiState.showIntegrationsSettings = true
                                            UiState.showSettings =
                                                false
                                            UiState.showSignIn = false
                                            UiState.showSwitchChannel = false
                                            PlayerState.exitFullscreen()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Extension,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Integrations",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            UiState.showSettings = true
                                            UiState.showSignIn =
                                                false
                                            UiState.showSwitchChannel = false
                                            UiState.showIntegrations = false
                                            PlayerState.exitFullscreen()
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Settings,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "Settings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    val pendingUpdate = UiState.availableUpdate
                    if (pendingUpdate != null) {
                        Surface(shape = RoundedCornerShape(12.dp), color = colorScheme.surfaceContainer) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            animateDismiss()
                                            try {
                                                java.awt.Desktop
                                                    .getDesktop()
                                                    .browse(
                                                        java.net.URI(
                                                            "https://github.com/MetrolistGroup/Metrolist-KMP/releases",
                                                        ),
                                                    )
                                            } catch (_: Exception) {
                                            }
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    MetrolistIcons.Outlined.Upgrade,
                                    null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    "v$pendingUpdate available",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.NavigateNext,
                                    null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLoginDialog) {
        AlertDialog(
            onDismissRequest = { showLoginDialog = false },
            title = { Text("Login with Token") },
            text = {
                Column {
                    Text(
                        "Paste your cookie string below. The app will extract SAPISID, VISITOR_DATA, and DATASYNC_ID automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = loginToken,
                        onValueChange = {
                            loginToken = it
                            loginError = ""
                        },
                        label = { Text("Cookie String") },
                        placeholder = { Text("Paste cookie string here...") },
                        singleLine = false,
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                    )
                    if (loginError.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(loginError, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cookieString = loginToken.trim()
                    if (cookieString.isBlank()) {
                        loginError = "Please paste a cookie string."
                        return@Button
                    }

                    val cookieMap = parseCookieString(cookieString)
                    val hasAuth =
                        cookieMap.containsKey("SAPISID") ||
                            cookieMap.containsKey("APISID") ||
                            cookieMap.containsKey("__Secure-3PAPISID") ||
                            cookieMap.containsKey("__Secure-1PAPISID")

                    if (!hasAuth) {
                        loginError = "Cookie must contain SAPISID, APISID, or __Secure-3PAPISID."
                        return@Button
                    }

                    // Extract visitor data and data sync id from the token string
                    val visitorDataRegex =
                        Regex("""VISITOR[_ ]?DATA\s*[:=]\s*["']?([^"'\s;]+)""", RegexOption.IGNORE_CASE)
                    val dataSyncIdRegex =
                        Regex("""DATASYNC[_ ]?ID\s*[:=]\s*["']?([^"'\s;]+)""", RegexOption.IGNORE_CASE)
                    val authUserRegex =
                        Regex("""(?:AUTH[_ ]?USER|x-goog-authuser|SESSION_INDEX)["']?\s*[:=]\s*["']?([0-9]+)""", RegexOption.IGNORE_CASE)

                    val visitorData =
                        visitorDataRegex
                            .find(cookieString)
                            ?.groupValues
                            ?.get(1)
                            ?.trim() ?: ""
                    val dataSyncId =
                        dataSyncIdRegex
                            .find(cookieString)
                            ?.groupValues
                            ?.get(1)
                            ?.trim()
                            ?.substringBefore("||") ?: ""
                    val authUser =
                        authUserRegex
                            .find(cookieString)
                            ?.groupValues
                            ?.get(1)
                            ?.let(::sanitizeAuthUser) ?: "0"

                    AuthState.updateAuth(cookieString, visitorData, dataSyncId, authUser)
                    showLoginDialog = false
                    onDismiss()
                }) { Text("Login") }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLoginDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun TokenEditDialog(
    initialCookie: String = "",
    initialVisitorData: String = "",
    initialDataSyncId: String = "",
    onDismiss: () -> Unit,
    onSave: (cookie: String, visitorData: String, dataSyncId: String) -> Unit,
) {
    var cookie by remember { mutableStateOf(initialCookie) }
    var visitorData by remember { mutableStateOf(initialVisitorData) }
    var dataSyncId by remember { mutableStateOf(initialDataSyncId) }
    var showAdvanced by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Tokens") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    label = { Text("INNERTUBE COOKIE") },
                    placeholder = { Text("Paste cookie here...") },
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    maxLines = 4,
                )

                Row(
                    modifier = Modifier.fillMaxWidth().clickable { showAdvanced = !showAdvanced },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (showAdvanced) "Hide advanced" else "Show advanced",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (showAdvanced) {
                    OutlinedTextField(
                        value = visitorData,
                        onValueChange = { visitorData = it },
                        label = { Text("VISITOR DATA") },
                        placeholder = { Text("Paste visitor data here...") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dataSyncId,
                        onValueChange = { dataSyncId = it },
                        label = { Text("DATASYNC ID") },
                        placeholder = { Text("Paste data sync ID here...") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(cookie, visitorData, dataSyncId) }) { Text("Save") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
