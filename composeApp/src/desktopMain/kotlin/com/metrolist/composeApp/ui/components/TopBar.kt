/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.metrolist.composeApp.ui.components
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.AuthState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuOpen
import androidx.compose.material.icons.automirrored.outlined.NavigateNext
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upgrade
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.WindowScope
import com.metrolist.composeApp.constants.RepeatMode
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.ui.layouts.TokenEditDialog
import com.metrolist.shared.api.innertube.utils.parseCookieString
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.NavigationState
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.SearchState

@Composable
fun WindowScope.CustomTitleBar(
    title: String,
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    isSidebarExpanded: Boolean = true,
    onToggleSidebar: () -> Unit = {},
    isEditingSidebar: Boolean = false,
    onToggleEdit: () -> Unit = {},
    selectedNavIndex: Int = 0,
    onNavSelect: (Int) -> Unit = {},
    hideSearch: Boolean = false,
) {
    var isSearchFocused by remember { mutableStateOf(false) }
    var showAccountPanel by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    val searchWidth = 420.dp

    WindowDraggableArea {
        val frosted = Settings.shared.useFrostedGlassChrome
        val topColor = colorScheme.surface.copy(alpha = 0.88f)
        val midColor = colorScheme.surface.copy(alpha = 0.78f)
        val bgColor =
            when {
                PlayerState.isExpanded -> Color.Transparent
                frosted -> Color.Transparent
                else -> colorScheme.surfaceContainer
            }
        Box(
            modifier = Modifier.fillMaxWidth().height(48.dp).background(bgColor),
        ) {
            if (frosted) {
                Canvas(Modifier.fillMaxSize()) {
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(topColor, midColor, Color.Transparent),
                            ),
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (getEffectiveOS() == OperatingSystem.MACOS) {
                        WindowControls(
                            onClose = onClose,
                            onMinimize = onMinimize,
                            onMaximize = onMaximize,
                            colorScheme = colorScheme,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    Box {
                        IconButton(
                            onClick = { showAccountPanel = !showAccountPanel },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Filled.MoreHoriz,
                                contentDescription = "Menu",
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        if (showAccountPanel) {
                            AccountMenuPanel(
                                colorScheme = colorScheme,
                                onDismiss = { showAccountPanel = false },
                                onShowAuthDialog = {
                                    showAccountPanel = false
                                    showAuthDialog = true
                                },
                            )
                        }
                    }

                    if (showAuthDialog) {
                        var tokenText by remember { mutableStateOf("") }
                        var errorText by remember { mutableStateOf("") }

                        fun parseToken(token: String): Triple<String, String, String> {
                            val cookieRegex =
                                Regex(
                                    """\*\*\*INNERTUBE COOKIE\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""",
                                    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
                                )
                            val visitorDataRegex =
                                Regex(
                                    """\*\*\*VISITOR DATA\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""",
                                    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
                                )
                            val dataSyncIdRegex =
                                Regex(
                                    """\*\*\*DATASYNC ID\*\*\*\s*=?\s*(.*?)(?=\n\*\*\*|$)""",
                                    setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
                                )

                            val cookie =
                                cookieRegex
                                    .find(
                                        token,
                                    )?.groupValues
                                    ?.get(1)
                                    ?.trim()
                                    ?.removePrefix("Cookie:")
                                    ?.trim()
                                    ?.removeSuffix(";")
                                    ?.trim()
                                    ?: ""
                            val visitorData =
                                visitorDataRegex
                                    .find(token)
                                    ?.groupValues
                                    ?.get(1)
                                    ?.trim()
                                    ?.removePrefix("=")
                                    ?.trim() ?: ""
                            val dataSyncId =
                                dataSyncIdRegex
                                    .find(token)
                                    ?.groupValues
                                    ?.get(1)
                                    ?.trim()
                                    ?.substringBefore("||")
                                    ?.trim() ?: ""

                            return Triple(cookie, visitorData, dataSyncId)
                        }

                        fun hasAuthCookie(cookie: String): Boolean {
                            val cookieMap = parseCookieString(cookie)
                            return cookieMap.containsKey("SAPISID") ||
                                cookieMap.containsKey("APISID") ||
                                cookieMap.containsKey("__Secure-3PAPISID") ||
                                cookieMap.containsKey("__Secure-1PAPISID")
                        }

                        AlertDialog(
                            onDismissRequest = { showAuthDialog = false },
                            title = { Text("Login with Token") },
                            text = {
                                Column {
                                    Text(
                                        "Paste your full token below. It should contain INNERTUBE COOKIE, VISITOR DATA, and DATASYNC ID sections.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = tokenText,
                                        onValueChange = {
                                            tokenText = it
                                            errorText = ""
                                        },
                                        label = { Text("Token") },
                                        placeholder = { Text("Paste token here...") },
                                        singleLine = false,
                                        modifier = Modifier.fillMaxWidth().height(120.dp),
                                    )
                                    if (errorText.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(errorText, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            },
                            confirmButton = {
                                Button(onClick = {
                                    val (parsedCookie, parsedVisitorData, parsedDataSyncId) = parseToken(tokenText)
                                    if (parsedCookie.isBlank()) {
                                        errorText = "No valid cookie found in token."
                                        return@Button
                                    }
                                    if (!hasAuthCookie(parsedCookie)) {
                                        errorText = "Cookie must contain SAPISID, APISID, or __Secure-3PAPISID."
                                        return@Button
                                    }
                                    AuthState.updateAuth(parsedCookie, parsedVisitorData, parsedDataSyncId)
                                    showAuthDialog = false
                                }) { Text("Login") }
                            },
                            dismissButton = {
                                OutlinedButton(onClick = { showAuthDialog = false }) { Text("Cancel") }
                            },
                        )
                    }

                    IconButton(
                        onClick = {
                            NavigationState.goBack()?.let { entry ->

                                PlayerState.isExpanded = false
                                UiState.showSignIn = false
                                UiState.showSettings = false
                                UiState.showIntegrations = false

                                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                                ArtistState.selectedArtistId = entry.artistId
                                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                                PlaylistAlbumState.selectedAlbumId = entry.albumId
                            }
                        },
                        enabled = NavigationState.canGoBack,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Go back",
                            tint =
                                if (NavigationState.canGoBack) {
                                    colorScheme.onSurfaceVariant
                                } else {
                                    colorScheme.onSurfaceVariant.copy(
                                        alpha = 0.38f,
                                    )
                                },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            NavigationState.goForward()?.let { entry ->

                                PlayerState.isExpanded = false
                                UiState.showSignIn = false
                                UiState.showSettings = false
                                UiState.showIntegrations = false

                                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                                ArtistState.selectedArtistId = entry.artistId
                                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                                PlaylistAlbumState.selectedAlbumId = entry.albumId
                            }
                        },
                        enabled = NavigationState.canGoForward,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Go forward",
                            tint =
                                if (NavigationState.canGoForward) {
                                    colorScheme.onSurfaceVariant
                                } else {
                                    colorScheme.onSurfaceVariant.copy(
                                        alpha = 0.38f,
                                    )
                                },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = onToggleSidebar,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            if (isSidebarExpanded) Icons.AutoMirrored.Filled.MenuOpen else Icons.Filled.Menu,
                            contentDescription = "Toggle Sidebar",
                            tint = if (isSidebarExpanded) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    if (isSidebarExpanded) {
                        IconButton(
                            onClick = onToggleEdit,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                if (isEditingSidebar) Icons.Default.Check else Icons.Default.Edit,
                                contentDescription = if (isEditingSidebar) "Done editing" else "Edit sidebar",
                                tint = if (isEditingSidebar) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                }

                if (!hideSearch) {
                    Box(
                        modifier = Modifier.align(Alignment.Center),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box {
                            BasicTextField(
                                value = searchText,
                                onValueChange = onSearchChange,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                                modifier =
                                    Modifier
                                        .width(searchWidth)
                                        .height(32.dp)
                                        .background(colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .onFocusChanged {
                                            if (Settings.shared.floatingSearch && it.isFocused) {
                                                UiState.showFloatingSearch = true
                                                focusManager.clearFocus()
                                            } else {
                                                isSearchFocused = it.isFocused
                                                onSearchFocusChange(it.isFocused)
                                                UiState.isSearchFocused = it.isFocused
                                            }
                                        }.onKeyEvent {
                                            if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                                                PlayerState.isExpanded = false
                                                SearchState.addSearchQuery(searchText)
                                                SearchState.search(searchText)
                                                focusManager.clearFocus()
                                                false
                                            } else {
                                                false
                                            }
                                        },
                                singleLine = true,
                                cursorBrush = SolidColor(colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions =
                                    KeyboardActions(onSearch = {
                                        PlayerState.isExpanded = false
                                        SearchState.addSearchQuery(searchText)
                                        SearchState.search(searchText)
                                        focusManager.clearFocus()
                                    }),
                                decorationBox = { innerTextField ->
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Default.Search,
                                            null,
                                            modifier = Modifier.size(18.dp),
                                            tint = colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                            if (searchText.isEmpty()) {
                                                Text(
                                                    "Search music...",
                                                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            }
                                            innerTextField()
                                        }
                                        if (searchText.isNotEmpty()) {
                                            Icon(
                                                Icons.Default.Close,
                                                null,
                                                modifier = Modifier.size(16.dp).clickable {
                                                    onSearchChange("")
                                                    SearchState.searchSummaryPage = null
                                                    SearchState.searchResultPage = null
                                                    SearchState.selectedSearchFilter = null
                                                    SearchState.currentSearchQuery = ""
                                                },
                                                tint = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                            )

                            DropdownMenu(
                                expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty(),
                                onDismissRequest = { isSearchFocused = false },
                                properties =
                                    androidx.compose.ui.window
                                        .PopupProperties(focusable = false),
                                modifier = Modifier.width(searchWidth).background(colorScheme.surfaceContainerHigh),
                            ) {
                                SearchState.searchHistory.forEach { query ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    PlayerState.isExpanded = false
                                                    onSearchChange(query)
                                                    SearchState.addSearchQuery(query)
                                                    SearchState.search(query)
                                                    isSearchFocused = false
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            Icon(
                                                Icons.Default.History,
                                                null,
                                                modifier = Modifier.size(18.dp),
                                                tint = colorScheme.onSurfaceVariant,
                                            )
                                            Text(query, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        }
                                        IconButton(
                                            onClick = { 
                                                SearchState.removeSearchQuery(query)
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp), tint = colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (getEffectiveOS() != OperatingSystem.MACOS) {
                    Box(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WindowControlButton(Icons.Default.HorizontalRule, onMinimize, colorScheme.onSurfaceVariant)
                            WindowControlButton(Icons.Default.CropSquare, onMaximize, colorScheme.onSurfaceVariant)
                            WindowControlButton(Icons.Default.Close, onClose, colorScheme.error, isClose = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountMenuPanel(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
    onShowAuthDialog: () -> Unit,
) {
    var showToken by remember { mutableStateOf(false) }

    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, 4),
        onDismissRequest = onDismiss,
        properties =
            androidx.compose.ui.window
                .PopupProperties(focusable = false),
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
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Close,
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
                                    Icons.Outlined.AccountCircle,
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
                                    onDismiss()
                                    AuthState.signOut()
                                },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) {
                                Text("Log out", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = {
                                    onDismiss()
                                    UiState.showSignIn = true
                                    UiState.showSettings = false
                                    UiState.showIntegrations = false
                                    PlayerState.isExpanded = false
                                },
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            ) {
                                Text("Sign in", style = MaterialTheme.typography.labelMedium)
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
                                        if (!AuthState.isSignedIn) {
                                            onShowAuthDialog()
                                        } else {
                                            showTokenEditor = true
                                        }
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.VpnKey,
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

                        if (showTokenEditor && AuthState.isSignedIn) {
                            val currentCookie = Settings.shared.innerTubeCookie
                            val currentVisitorData = Settings.shared.visitorData
                            val currentDataSyncId = Settings.shared.dataSyncId

                            TokenEditDialog(
                                initialCookie = currentCookie,
                                initialVisitorData = currentVisitorData,
                                initialDataSyncId = currentDataSyncId,
                                onDismiss = { showTokenEditor = false },
                                onSave = { cookie, visitorData, dataSyncId ->
                                    AuthState.updateAuth(cookie, visitorData, dataSyncId)
                                    showTokenEditor = false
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
                                Icons.Outlined.Cached,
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
                                        imageVector = if (Settings.shared.useLoginForBrowse) Icons.Filled.Check else Icons.Filled.Close,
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
                                Icons.Outlined.Sync,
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
                                        imageVector = if (Settings.shared.ytmSync) Icons.Filled.Check else Icons.Filled.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(SwitchDefaults.IconSize),
                                    )
                                },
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
                                        onDismiss()
                                        UiState.showIntegrationsSettings = true
                                        UiState.showSettings =
                                            false
                                        UiState.showSignIn = false
                                        PlayerState.isExpanded = false
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Extension,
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
                                Icons.AutoMirrored.Outlined.NavigateNext,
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
                                        onDismiss()
                                        UiState.showSettings = true
                                        UiState.showSignIn =
                                            false
                                        UiState.showIntegrations = false
                                        PlayerState.isExpanded = false
                                    }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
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
                                Icons.AutoMirrored.Outlined.NavigateNext,
                                null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        val pendingUpdate = UiState.availableUpdate
                        if (pendingUpdate != null) {
                            HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onDismiss()
                                            try {
                                                java.awt.Desktop
                                                    .getDesktop()
                                                    .browse(
                                                        java.net.URI(
                                                            "https://github.com/LampDelivery/Metrolist-Desktop/releases/latest",
                                                        ),
                                                    )
                                            } catch (_: Exception) {
                                            }
                                        }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Upgrade,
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
                                    Icons.AutoMirrored.Outlined.NavigateNext,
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
}

@Composable
fun WindowControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    color: Color,
    isClose: Boolean = false,
) {
    var isHovered by remember { mutableStateOf(false) }
    val backgroundColor =
        if (isHovered) {
            if (isClose) Color.Red.copy(alpha = 0.8f) else Color.LightGray.copy(alpha = 0.2f)
        } else {
            Color.Transparent
        }
    val contentColor = if (isHovered && isClose) Color.White else color

    Box(
        modifier =
            Modifier
                .size(46.dp, 32.dp)
                .background(backgroundColor)
                .clickable(onClick = onClick)
                .onPointerEvent(PointerEventType.Enter) { isHovered = true }
                .onPointerEvent(PointerEventType.Exit) { isHovered = false },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = contentColor,
        )
    }
}

@Composable
fun WindowScope.TopBarWithPlayer(
    colorScheme: ColorScheme,
    searchText: String,
    onSearchChange: (String) -> Unit,
    onSearchFocusChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    showSearchInTopBar: Boolean = true,
    showAccountPanel: Boolean = false,
    onShowAccountPanel: () -> Unit = {},
    onDismissAccountPanel: () -> Unit = {},
) {
    val currentTrack = PlayerState.currentTrack
    val isPlaying = PlayerState.isPlaying
    val position by PlayerState.player.currentPosition.collectAsState()
    val duration by PlayerState.player.duration.collectAsState()
    val progress = if (duration > 0) position.toFloat() / duration.toFloat() else 0f
    val swapControls = PlayerState.swapPlayerControls

    val backInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isBackPressed by backInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val playPauseWeight by animateFloatAsState(
        targetValue =
            if (isPlayPausePressed) {
                2.2f
            } else if (isBackPressed || isNextPressed) {
                1.2f
            } else {
                1.8f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val backButtonWeight by animateFloatAsState(
        targetValue =
            if (isBackPressed) {
                0.65f
            } else if (isPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) {
                0.65f
            } else if (isPlayPausePressed) {
                0.35f
            } else {
                0.45f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )

    WindowDraggableArea {
        val bgColor = colorScheme.surfaceContainer
        Box(
            modifier = Modifier.fillMaxWidth().height(48.dp).background(bgColor),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onShowAccountPanel,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.Filled.MoreHoriz,
                            contentDescription = "Menu",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            NavigationState.goBack()?.let { entry ->
                                PlayerState.isExpanded = false
                                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                                ArtistState.selectedArtistId = entry.artistId
                                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                                PlaylistAlbumState.selectedAlbumId = entry.albumId
                            }
                        },
                        enabled = NavigationState.canGoBack,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint =
                                if (NavigationState.canGoBack) {
                                    colorScheme.onSurfaceVariant
                                } else {
                                    colorScheme.onSurfaceVariant.copy(
                                        alpha = 0.38f,
                                    )
                                },
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    IconButton(
                        onClick = {
                            NavigationState.goForward()?.let { entry ->
                                PlayerState.isExpanded = false
                                PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
                                ArtistState.selectedArtistId = entry.artistId
                                PlaylistAlbumState.selectedPlaylistId = entry.playlistId
                                PlaylistAlbumState.selectedAlbumId = entry.albumId
                            }
                        },
                        enabled = NavigationState.canGoForward,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Forward",
                            tint =
                                if (NavigationState.canGoForward) {
                                    colorScheme.onSurfaceVariant
                                } else {
                                    colorScheme.onSurfaceVariant.copy(
                                        alpha = 0.38f,
                                    )
                                },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                if (currentTrack != null) {
                    Row(
                        modifier = Modifier.weight(2f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (swapControls) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors =
                                    CardDefaults.cardColors(
                                        containerColor = colorScheme.primaryContainer.copy(alpha = 0.9f),
                                    ),
                                modifier = Modifier.weight(1.5f),
                            ) {
                                Column {
                                    Row(
                                        modifier =
                                            Modifier.padding(
                                                start = 8.dp,
                                                end = 8.dp,
                                                top = 8.dp,
                                                bottom = 4.dp,
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                                            AsyncImage(
                                                url = currentTrack.thumbnail ?: "",
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                currentTrack.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = colorScheme.onPrimaryContainer,
                                            )
                                            Text(
                                                currentTrack.artists.joinToString { it.name },
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .background(colorScheme.onPrimaryContainer.copy(alpha = 0.2f)),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(progress)
                                                    .background(colorScheme.onPrimaryContainer),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                FilledTonalButton(
                                    onClick = { PlayerState.skipPrevious() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = backInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.surfaceContainerHighest,
                                            contentColor = colorScheme.onSurface,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    modifier = Modifier.height(36.dp).weight(backButtonWeight),
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(18.dp))
                                }

                                Spacer(Modifier.width(4.dp))

                                FilledTonalButton(
                                    onClick = { PlayerState.togglePlay() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = playPauseInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    modifier = Modifier.height(36.dp).weight(playPauseWeight),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (isPlaying) "Pause" else "Play",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(4.dp))

                                FilledTonalButton(
                                    onClick = { PlayerState.skipNext() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = nextInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.surfaceContainerHighest,
                                            contentColor = colorScheme.onSurface,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    modifier = Modifier.height(36.dp).weight(nextButtonWeight),
                                ) {
                                    Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                IconButton(
                                    onClick = { PlayerState.shuffleEnabled = !PlayerState.shuffleEnabled },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (PlayerState.shuffleEnabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                Spacer(Modifier.width(4.dp))

                                FilledTonalButton(
                                    onClick = { PlayerState.skipPrevious() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = backInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.surfaceContainerHighest,
                                            contentColor = colorScheme.onSurface,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    modifier = Modifier.height(36.dp).weight(backButtonWeight),
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(18.dp))
                                }

                                Spacer(Modifier.width(4.dp))

                                FilledTonalButton(
                                    onClick = { PlayerState.togglePlay() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = playPauseInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    modifier = Modifier.height(36.dp).weight(playPauseWeight),
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (isPlaying) "Pause" else "Play",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }

                                Spacer(Modifier.width(4.dp))

                                FilledTonalButton(
                                    onClick = { PlayerState.skipNext() },
                                    shape = RoundedCornerShape(18.dp),
                                    interactionSource = nextInteractionSource,
                                    colors =
                                        ButtonDefaults.filledTonalButtonColors(
                                            containerColor = colorScheme.surfaceContainerHighest,
                                            contentColor = colorScheme.onSurface,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    modifier = Modifier.height(36.dp).weight(nextButtonWeight),
                                ) {
                                    Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(18.dp))
                                }

                                Spacer(Modifier.width(4.dp))

                                IconButton(
                                    onClick = { PlayerState.cycleRepeatMode() },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        if (PlayerState.repeatMode == RepeatMode.ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                                        contentDescription = "Repeat",
                                        tint =
                                            if (PlayerState.repeatMode !=
                                                RepeatMode.OFF
                                            ) {
                                                colorScheme.primary
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors =
                                    CardDefaults.cardColors(
                                        containerColor = colorScheme.primaryContainer.copy(alpha = 0.9f),
                                    ),
                                modifier = Modifier.weight(1.5f),
                            ) {
                                Column {
                                    Row(
                                        modifier =
                                            Modifier.padding(
                                                start = 8.dp,
                                                end = 8.dp,
                                                top = 8.dp,
                                                bottom = 4.dp,
                                            ),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                                            AsyncImage(
                                                url = currentTrack.thumbnail ?: "",
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            Text(
                                                currentTrack.title,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = colorScheme.onPrimaryContainer,
                                            )
                                            Text(
                                                currentTrack.artists.joinToString { it.name },
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(3.dp)
                                                .background(colorScheme.onPrimaryContainer.copy(alpha = 0.2f)),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxHeight()
                                                    .fillMaxWidth(progress)
                                                    .background(colorScheme.onPrimaryContainer),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(4.dp))

                            val isLyricsOpen = UiState.showLyricsDrawer
                            IconButton(
                                onClick = {
                                    if (UiState.showLyricsDrawer) {
                                        UiState.showLyricsDrawer = false
                                    } else {
                                        UiState.showPersistentPlayerDrawer = false
                                        UiState.showLyricsDrawer = true
                                    }
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.FormatAlignCenter,
                                    contentDescription = "Lyrics",
                                    tint = if (isLyricsOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            val isQueueOpen = UiState.showPersistentPlayerDrawer
                            IconButton(
                                onClick = {
                                    if (UiState.showPersistentPlayerDrawer) {
                                        UiState.showPersistentPlayerDrawer = false
                                    } else {
                                        UiState.showLyricsDrawer = false
                                        UiState.showPersistentPlayerDrawer = true
                                    }
                                },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.QueueMusic,
                                    contentDescription = "Queue",
                                    tint = if (isQueueOpen) colorScheme.primary else colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            IconButton(
                                onClick = { PlayerState.isExpanded = !PlayerState.isExpanded },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    if (PlayerState.isExpanded) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                    contentDescription = if (PlayerState.isExpanded) "Exit fullscreen" else "Fullscreen",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(2f))
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    WindowControlButton(Icons.Default.HorizontalRule, onMinimize, colorScheme.onSurfaceVariant)
                    WindowControlButton(
                        Icons.Default.CropSquare,
                        onMaximize,
                        colorScheme.onSurfaceVariant,
                    )
                    WindowControlButton(Icons.Default.Close, onClose, colorScheme.error, isClose = true)
                }
            }
        }
    }
}
