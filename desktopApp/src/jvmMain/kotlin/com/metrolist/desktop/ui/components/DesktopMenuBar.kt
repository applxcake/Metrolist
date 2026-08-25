/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import com.metrolist.desktop.input.triggerSearchShortcut
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.LyricsState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.DownloadState
import com.metrolist.desktop.utils.MacMenuBarTemplateHelper
import com.metrolist.desktop.utils.ThemeUtils
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.menu_about_metrolist
import com.metrolist.shared.generated.resources.menu_account
import com.metrolist.shared.generated.resources.menu_add_to_playlist
import com.metrolist.shared.generated.resources.menu_add_to_queue
import com.metrolist.shared.generated.resources.menu_application_logs
import com.metrolist.shared.generated.resources.menu_back
import com.metrolist.shared.generated.resources.menu_close_window
import com.metrolist.shared.generated.resources.menu_controls
import com.metrolist.shared.generated.resources.menu_copy
import com.metrolist.shared.generated.resources.menu_copy_link
import com.metrolist.shared.generated.resources.menu_create_station
import com.metrolist.shared.generated.resources.menu_cut
import com.metrolist.shared.generated.resources.menu_decrease_volume
import com.metrolist.shared.generated.resources.menu_download
import com.metrolist.shared.generated.resources.menu_edit
import com.metrolist.shared.generated.resources.menu_enter_full_screen
import com.metrolist.shared.generated.resources.menu_exit_full_screen
import com.metrolist.shared.generated.resources.menu_file
import com.metrolist.shared.generated.resources.menu_forward
import com.metrolist.shared.generated.resources.menu_fullscreen_player
import com.metrolist.shared.generated.resources.menu_go_to_current_song
import com.metrolist.shared.generated.resources.menu_help
import com.metrolist.shared.generated.resources.menu_hide_lyrics
import com.metrolist.shared.generated.resources.menu_hide_playing_next
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.menu_increase_volume
import com.metrolist.shared.generated.resources.menu_keyboard_shortcuts
import com.metrolist.shared.generated.resources.menu_library
import com.metrolist.shared.generated.resources.menu_love_song
import com.metrolist.shared.generated.resources.menu_minimize
import com.metrolist.shared.generated.resources.menu_miniplayer
import com.metrolist.shared.generated.resources.menu_mute
import com.metrolist.shared.generated.resources.menu_new_playlist
import com.metrolist.shared.generated.resources.menu_next
import com.metrolist.shared.generated.resources.menu_paste
import com.metrolist.shared.generated.resources.menu_pause
import com.metrolist.shared.generated.resources.menu_play
import com.metrolist.shared.generated.resources.menu_play_next
import com.metrolist.shared.generated.resources.menu_previous
import com.metrolist.shared.generated.resources.menu_redo
import com.metrolist.shared.generated.resources.menu_reload
import com.metrolist.shared.generated.resources.menu_remove_download
import com.metrolist.shared.generated.resources.menu_repeat
import com.metrolist.shared.generated.resources.menu_repeat_all
import com.metrolist.shared.generated.resources.menu_repeat_off
import com.metrolist.shared.generated.resources.menu_repeat_one
import com.metrolist.shared.generated.resources.menu_report_issue
import com.metrolist.shared.generated.resources.menu_select_all
import com.metrolist.shared.generated.resources.menu_set_volume_maximum
import com.metrolist.shared.generated.resources.menu_set_volume_minimum
import com.metrolist.shared.generated.resources.menu_share
import com.metrolist.shared.generated.resources.menu_show_album_in_library
import com.metrolist.shared.generated.resources.menu_show_artist_in_library
import com.metrolist.shared.generated.resources.menu_show_in_youtube_music
import com.metrolist.shared.generated.resources.menu_show_lyrics
import com.metrolist.shared.generated.resources.menu_show_playing_next
import com.metrolist.shared.generated.resources.menu_shuffle
import com.metrolist.shared.generated.resources.menu_shuffle_off
import com.metrolist.shared.generated.resources.menu_shuffle_on
import com.metrolist.shared.generated.resources.menu_sign_in
import com.metrolist.shared.generated.resources.menu_sign_out
import com.metrolist.shared.generated.resources.menu_song
import com.metrolist.shared.generated.resources.menu_stats
import com.metrolist.shared.generated.resources.menu_stop
import com.metrolist.shared.generated.resources.menu_switch_account
import com.metrolist.shared.generated.resources.menu_undo
import com.metrolist.shared.generated.resources.menu_unlove_song
import com.metrolist.shared.generated.resources.menu_unmute
import com.metrolist.shared.generated.resources.menu_view
import com.metrolist.shared.generated.resources.menu_window
import com.metrolist.shared.generated.resources.menu_zoom
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.settings
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.ui.icons.LyricsIcon
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.PictureInPictureIcon
import com.metrolist.shared.utils.OsUtil
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import java.awt.Desktop
import java.net.URI

@Composable
private fun rememberMenuPainter(
    image: ImageVector,
    tint: Color,
): Painter {
    val vectorPainter = rememberVectorPainter(image)
    return remember(vectorPainter, tint) {
        object : Painter() {
            override val intrinsicSize: Size
                get() = vectorPainter.intrinsicSize

            override fun DrawScope.onDraw() {
                with(vectorPainter) {
                    draw(size = size, colorFilter = ColorFilter.tint(tint))
                }
            }
        }
    }
}

@Composable
fun FrameWindowScope.DesktopMenuBar(
    windowState: WindowState,
    toggleWindowFullscreen: () -> Unit,
    onRefresh: () -> Unit,
    onCloseWindow: () -> Unit,
) {
    val currentTrack = PlayerState.currentTrack
    val isTrackActive = currentTrack != null
    val isLiked =
        currentTrack?.let {
            PlayerState.isLiked(it.id)
        } == true
    val isDownloaded =
        currentTrack?.let {
            LibraryState.downloadStates[it.id] == DownloadState.DOWNLOADED
        } == true

    // Dynamically match appearance (light vs dark mode)
    val isDark = Settings.shared.systemInDarkTheme || ThemeUtils.getCurrentThemeIsDark()
    val iconColor = if (isDark) Color(0xFFE8E8E8) else Color(0xFF242424)
    val likedColor = Color(0xFFFF2D55)

    // Tinted painters for menu icons (used on non-macOS platforms)
    val newPlaylistPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, iconColor)
    val searchPainter = rememberMenuPainter(MetrolistIcons.Outlined.Search, iconColor)
    val reloadPainter = rememberMenuPainter(MetrolistIcons.Outlined.Refresh, iconColor)
    val settingsPainter = rememberMenuPainter(MetrolistIcons.Outlined.Settings, iconColor)
    val playPainter = rememberMenuPainter(MetrolistIcons.Outlined.PlayArrow, iconColor)
    val pausePainter = rememberMenuPainter(MetrolistIcons.Filled.Pause, iconColor)
    val stopPainter = rememberMenuPainter(MetrolistIcons.Filled.Pause, iconColor)
    val nextPainter = rememberMenuPainter(MetrolistIcons.Filled.SkipNext, iconColor)
    val previousPainter = rememberMenuPainter(MetrolistIcons.Rounded.SkipPrevious, iconColor)
    val musicNotePainter = rememberMenuPainter(MetrolistIcons.Outlined.MusicNote, iconColor)
    val volumeUpPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Outlined.VolumeUp, iconColor)
    val volumeDownPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Outlined.VolumeDown, iconColor)
    val volumeOffPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Outlined.VolumeOff, iconColor)
    val shufflePainter = rememberMenuPainter(MetrolistIcons.Outlined.Shuffle, iconColor)
    val repeatPainter = rememberMenuPainter(MetrolistIcons.Outlined.Repeat, iconColor)
    val backPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft, iconColor)
    val forwardPainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight, iconColor)
    val sharePainter = rememberMenuPainter(MetrolistIcons.Outlined.Share, iconColor)
    val queuePainter = rememberMenuPainter(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, iconColor)
    val sensorsPainter = rememberMenuPainter(MetrolistIcons.Outlined.Sensors, iconColor)
    val personPainter = rememberMenuPainter(MetrolistIcons.Outlined.Person, iconColor)
    val albumPainter = rememberMenuPainter(MetrolistIcons.Outlined.Album, iconColor)
    val favoriteFilledPainter = rememberMenuPainter(MetrolistIcons.Filled.Favorite, likedColor)
    val favoriteBorderPainter = rememberMenuPainter(MetrolistIcons.Outlined.FavoriteBorder, iconColor)
    val downloadPainter = rememberMenuPainter(MetrolistIcons.Outlined.Download, iconColor)
    val offlinePinPainter = rememberMenuPainter(MetrolistIcons.Outlined.OfflinePin, iconColor)
    val lyricsPainter = rememberMenuPainter(LyricsIcon, iconColor)
    val homePainter = rememberMenuPainter(MetrolistIcons.Outlined.Home, iconColor)
    val libraryPainter = rememberMenuPainter(MetrolistIcons.Outlined.LibraryMusic, iconColor)
    val historyPainter = rememberMenuPainter(MetrolistIcons.Outlined.History, iconColor)
    val statsPainter = rememberMenuPainter(MetrolistIcons.Outlined.BarChart, iconColor)
    val fullscreenPainter = rememberMenuPainter(MetrolistIcons.Outlined.Fullscreen, iconColor)
    val miniplayerPainter = rememberMenuPainter(PictureInPictureIcon, iconColor)
    val infoPainter = rememberMenuPainter(MetrolistIcons.Outlined.Info, iconColor)

    val isMac = OsUtil.isMac

    fun menuIcon(painter: Painter): Painter? = if (isMac) null else painter

    // Sync native macOS SF Symbols whenever any player, navigation, or account state updates
    LaunchedEffect(
        currentTrack?.id,
        isLiked,
        isDownloaded,
        PlayerState.isPlaying,
        PlayerState.volume,
        PlayerState.repeatMode,
        PlayerState.shuffleEnabled,
        PlayerState.isExpanded,
        UiState.showLyricsDrawer,
        UiState.showPersistentPlayerDrawer,
        NavigationState.canGoBack,
        NavigationState.canGoForward,
        AuthState.isSignedIn,
        AuthState.profilePicUrl,
        windowState.placement,
        Settings.shared.systemInDarkTheme,
    ) {
        MacMenuBarTemplateHelper.applyNativeIconsAndTemplates()
    }

    MenuBar {
        // 1. File Menu
        Menu(stringResource(Res.string.menu_file)) {
            Item(
                text = stringResource(Res.string.menu_new_playlist),
                icon = menuIcon(newPlaylistPainter),
                onClick = {
                    navigateToMainTab(1)
                },
                shortcut = KeyShortcut(Key.N, meta = true),
            )
            Item(
                text = stringResource(Res.string.search),
                icon = menuIcon(searchPainter),
                onClick = { triggerSearchShortcut() },
                shortcut = KeyShortcut(Key.K, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_reload),
                icon = menuIcon(reloadPainter),
                onClick = onRefresh,
                shortcut = KeyShortcut(Key.R, meta = true),
            )
            Separator()
            Item(
                text = stringResource(Res.string.settings),
                icon = menuIcon(settingsPainter),
                onClick = { UiState.showSettings = true },
                shortcut = KeyShortcut(Key.Comma, meta = true),
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_close_window),
                onClick = onCloseWindow,
                shortcut = KeyShortcut(Key.W, meta = true),
            )
        }

        // 2. Edit Menu
        Menu(stringResource(Res.string.menu_edit)) {
            Item(
                text = stringResource(Res.string.menu_undo),
                onClick = {},
                shortcut = KeyShortcut(Key.Z, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_redo),
                onClick = {},
                shortcut = KeyShortcut(Key.Z, meta = true, shift = true),
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_cut),
                onClick = {},
                shortcut = KeyShortcut(Key.X, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_copy),
                onClick = {},
                shortcut = KeyShortcut(Key.C, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_paste),
                onClick = {},
                shortcut = KeyShortcut(Key.V, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_select_all),
                onClick = {},
                shortcut = KeyShortcut(Key.A, meta = true),
            )
        }

        // 3. Song Menu (Apple Music style)
        Menu(stringResource(Res.string.menu_song)) {
            Item(
                text = stringResource(Res.string.menu_add_to_playlist),
                icon = menuIcon(newPlaylistPainter),
                onClick = {
                    currentTrack?.let { PlayerState.showAddToPlaylistSong = it }
                },
                enabled = isTrackActive,
            )
            Menu(stringResource(Res.string.menu_share), enabled = isTrackActive) {
                Item(
                    text = stringResource(Res.string.menu_copy_link),
                    icon = menuIcon(sharePainter),
                    onClick = {
                        currentTrack?.let { AppState.copyToClipboard("https://music.youtube.com/watch?v=${it.id}") }
                    },
                )
            }
            Separator()
            Item(
                text = stringResource(Res.string.menu_play_next),
                icon = menuIcon(queuePainter),
                onClick = {
                    currentTrack?.let { PlayerState.playNext(it) }
                },
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_add_to_queue),
                icon = menuIcon(queuePainter),
                onClick = {
                    currentTrack?.let { PlayerState.addToQueue(it) }
                },
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_create_station),
                icon = menuIcon(sensorsPainter),
                onClick = {
                    currentTrack?.let { PlayerState.startRadio(it) }
                },
                enabled = isTrackActive,
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_show_artist_in_library),
                icon = menuIcon(personPainter),
                onClick = {
                    currentTrack?.artists?.firstOrNull { it.id != null }?.let {
                        ArtistState.fetchArtistData(it.id!!)
                    }
                },
                enabled = currentTrack?.artists?.any { it.id != null } == true,
            )
            Item(
                text = stringResource(Res.string.menu_show_album_in_library),
                icon = menuIcon(albumPainter),
                onClick = {
                    currentTrack?.album?.id?.let {
                        PlaylistAlbumState.fetchAlbumData(it)
                    }
                },
                enabled = currentTrack?.album?.id != null,
            )
            Item(
                text = stringResource(Res.string.menu_show_in_youtube_music),
                icon = menuIcon(musicNotePainter),
                onClick = {
                    currentTrack?.let {
                        try {
                            Desktop.getDesktop().browse(URI("https://music.youtube.com/watch?v=${it.id}"))
                        } catch (_: Exception) {
                        }
                    }
                },
                enabled = isTrackActive,
            )
            Separator()
            Item(
                text =
                    if (isLiked) {
                        stringResource(Res.string.menu_unlove_song)
                    } else {
                        stringResource(Res.string.menu_love_song)
                    },
                icon = menuIcon(if (isLiked) favoriteFilledPainter else favoriteBorderPainter),
                onClick = {
                    currentTrack?.let { PlayerState.toggleLike(it) }
                },
                enabled = isTrackActive,
            )
            Item(
                text =
                    if (isDownloaded) {
                        stringResource(Res.string.menu_remove_download)
                    } else {
                        stringResource(Res.string.menu_download)
                    },
                icon = menuIcon(if (isDownloaded) offlinePinPainter else downloadPainter),
                onClick = {
                    currentTrack?.let {
                        if (isDownloaded) {
                            DownloadManager.deleteDownload(it.id)
                            LibraryState.downloadedFiles = DownloadManager.getDownloadedFiles()
                            LibraryState.downloadStates = DownloadManager.downloadStates.value
                        } else {
                            DownloadManager.download(it)
                        }
                    }
                },
                enabled = isTrackActive,
            )
        }

        // 4. View Menu
        Menu(stringResource(Res.string.menu_view)) {
            Item(
                text =
                    if (UiState.showLyricsDrawer) {
                        stringResource(Res.string.menu_hide_lyrics)
                    } else {
                        stringResource(Res.string.menu_show_lyrics)
                    },
                icon = menuIcon(lyricsPainter),
                onClick = { LyricsState.toggleLyricsDrawer() },
                shortcut = KeyShortcut(Key.L),
            )
            Item(
                text =
                    if (UiState.showPersistentPlayerDrawer) {
                        stringResource(Res.string.menu_hide_playing_next)
                    } else {
                        stringResource(Res.string.menu_show_playing_next)
                    },
                icon = menuIcon(queuePainter),
                onClick = { UiState.showPersistentPlayerDrawer = !UiState.showPersistentPlayerDrawer },
                shortcut = KeyShortcut(Key.Q),
            )
            Item(
                text = stringResource(Res.string.menu_fullscreen_player),
                icon = menuIcon(fullscreenPainter),
                onClick = { PlayerState.isExpanded = !PlayerState.isExpanded },
                shortcut = KeyShortcut(Key.F),
            )
            Separator()
            Item(
                text = stringResource(Res.string.home),
                icon = menuIcon(homePainter),
                onClick = { navigateToMainTab(0) },
            )
            Item(
                text = stringResource(Res.string.menu_library),
                icon = menuIcon(libraryPainter),
                onClick = { navigateToMainTab(1) },
            )
            Item(
                text = stringResource(Res.string.menu_history),
                icon = menuIcon(historyPainter),
                onClick = { navigateToMainTab(2) },
            )
            Item(
                text = stringResource(Res.string.menu_stats),
                icon = menuIcon(statsPainter),
                onClick = { navigateToMainTab(3) },
            )
            Separator()
            Item(
                text =
                    if (windowState.placement == WindowPlacement.Fullscreen) {
                        stringResource(Res.string.menu_exit_full_screen)
                    } else {
                        stringResource(Res.string.menu_enter_full_screen)
                    },
                icon = menuIcon(fullscreenPainter),
                onClick = toggleWindowFullscreen,
                shortcut = KeyShortcut(Key.F, meta = true, ctrl = true),
            )
        }

        // 5. Controls Menu (Apple Music style)
        Menu(stringResource(Res.string.menu_controls)) {
            Item(
                text =
                    if (PlayerState.isPlaying) {
                        stringResource(Res.string.menu_pause)
                    } else {
                        stringResource(Res.string.menu_play)
                    },
                icon = menuIcon(if (PlayerState.isPlaying) pausePainter else playPainter),
                onClick = { PlayerState.togglePlay() },
                shortcut = KeyShortcut(Key.Spacebar),
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_stop),
                icon = menuIcon(stopPainter),
                onClick = {
                    if (PlayerState.isPlaying) PlayerState.togglePlay()
                    PlayerState.seekToPosition(0L)
                },
                shortcut = KeyShortcut(Key.Period, meta = true),
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_next),
                icon = menuIcon(nextPainter),
                onClick = { PlayerState.skipNext() },
                shortcut = KeyShortcut(Key.DirectionRight, meta = true),
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_previous),
                icon = menuIcon(previousPainter),
                onClick = { PlayerState.skipPrevious() },
                shortcut = KeyShortcut(Key.DirectionLeft, meta = true),
                enabled = isTrackActive,
            )
            Item(
                text = stringResource(Res.string.menu_go_to_current_song),
                icon = menuIcon(musicNotePainter),
                onClick = {
                    if (isTrackActive) {
                        PlayerState.isExpanded = true
                    }
                },
                shortcut = KeyShortcut(Key.L, meta = true),
                enabled = isTrackActive,
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_set_volume_maximum),
                icon = menuIcon(volumeUpPainter),
                onClick = { PlayerState.setVolumeLevel(1f) },
                shortcut = KeyShortcut(Key.DirectionUp, meta = true, shift = true),
            )
            Item(
                text = stringResource(Res.string.menu_set_volume_minimum),
                icon = menuIcon(volumeOffPainter),
                onClick = { PlayerState.setVolumeLevel(0f) },
                shortcut = KeyShortcut(Key.DirectionDown, meta = true, shift = true),
            )
            Item(
                text = stringResource(Res.string.menu_increase_volume),
                icon = menuIcon(volumeUpPainter),
                onClick = { PlayerState.setVolumeLevel((PlayerState.volume + 0.1f).coerceIn(0f, 1f)) },
                shortcut = KeyShortcut(Key.DirectionUp, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_decrease_volume),
                icon = menuIcon(volumeDownPainter),
                onClick = { PlayerState.setVolumeLevel((PlayerState.volume - 0.1f).coerceIn(0f, 1f)) },
                shortcut = KeyShortcut(Key.DirectionDown, meta = true),
            )
            Item(
                text =
                    if (PlayerState.volume > 0f) {
                        stringResource(Res.string.menu_mute)
                    } else {
                        stringResource(Res.string.menu_unmute)
                    },
                icon = menuIcon(if (PlayerState.volume > 0f) volumeOffPainter else volumeUpPainter),
                onClick = {
                    if (PlayerState.volume > 0f) {
                        PlayerState.previousVolume = PlayerState.volume
                        PlayerState.setVolumeLevel(0f)
                    } else {
                        PlayerState.setVolumeLevel(PlayerState.previousVolume)
                    }
                },
                shortcut = KeyShortcut(Key.M),
            )
            Separator()
            Menu(stringResource(Res.string.menu_shuffle)) {
                RadioButtonItem(
                    text = stringResource(Res.string.menu_shuffle_off),
                    icon = menuIcon(shufflePainter),
                    selected = !PlayerState.shuffleEnabled,
                    onClick = {
                        if (PlayerState.shuffleEnabled) PlayerState.toggleShuffle()
                    },
                )
                RadioButtonItem(
                    text = stringResource(Res.string.menu_shuffle_on),
                    icon = menuIcon(shufflePainter),
                    selected = PlayerState.shuffleEnabled,
                    onClick = {
                        if (!PlayerState.shuffleEnabled) PlayerState.toggleShuffle()
                    },
                )
            }
            Menu(stringResource(Res.string.menu_repeat)) {
                RadioButtonItem(
                    text = stringResource(Res.string.menu_repeat_off),
                    icon = menuIcon(repeatPainter),
                    selected = PlayerState.repeatMode == RepeatMode.OFF,
                    onClick = { PlayerState.repeatMode = RepeatMode.OFF },
                )
                RadioButtonItem(
                    text = stringResource(Res.string.menu_repeat_all),
                    icon = menuIcon(repeatPainter),
                    selected = PlayerState.repeatMode == RepeatMode.ALL,
                    onClick = { PlayerState.repeatMode = RepeatMode.ALL },
                )
                RadioButtonItem(
                    text = stringResource(Res.string.menu_repeat_one),
                    icon = menuIcon(repeatPainter),
                    selected = PlayerState.repeatMode == RepeatMode.ONE,
                    onClick = { PlayerState.repeatMode = RepeatMode.ONE },
                )
            }
            Separator()
            Item(
                text = stringResource(Res.string.menu_back),
                icon = menuIcon(backPainter),
                onClick = {
                    restoreNavigationEntry(NavigationState.goBack())
                },
                shortcut = KeyShortcut(Key.LeftBracket, meta = true),
                enabled = NavigationState.canGoBack,
            )
            Item(
                text = stringResource(Res.string.menu_forward),
                icon = menuIcon(forwardPainter),
                onClick = {
                    restoreNavigationEntry(NavigationState.goForward())
                },
                shortcut = KeyShortcut(Key.RightBracket, meta = true),
                enabled = NavigationState.canGoForward,
            )
        }

        // 6. Account Menu
        Menu(stringResource(Res.string.menu_account)) {
            if (AuthState.isSignedIn) {
                val accountDisplayName =
                    Settings.shared.accountName.ifBlank {
                        Settings.shared.accountEmail.ifBlank { "User" }
                    }
                val accountSubtitle =
                    Settings.shared.accountChannelHandle.ifBlank {
                        Settings.shared.accountEmail
                    }

                Item(
                    text = accountDisplayName,
                    icon = menuIcon(personPainter),
                    onClick = {
                        navigateToMainTab(1)
                    },
                )
                if (accountSubtitle.isNotBlank() && accountSubtitle != accountDisplayName) {
                    Item(
                        text = accountSubtitle,
                        onClick = {},
                        enabled = false,
                    )
                }
                Separator()
                Item(
                    text = stringResource(Res.string.menu_switch_account),
                    onClick = { UiState.showSwitchChannel = true },
                )
                Item(
                    text = stringResource(Res.string.settings),
                    icon = menuIcon(settingsPainter),
                    onClick = {
                        UiState.showSettings = true
                    },
                )
                Separator()
                Item(
                    text = stringResource(Res.string.menu_sign_out),
                    onClick = {
                        AppState.scope.launch {
                            AuthState.signOut()
                        }
                    },
                )
            } else {
                Item(
                    text = stringResource(Res.string.menu_sign_in),
                    icon = menuIcon(personPainter),
                    onClick = { UiState.showSignIn = true },
                )
            }
        }

        // 7. Window Menu
        Menu(stringResource(Res.string.menu_window)) {
            Item(
                text = stringResource(Res.string.menu_minimize),
                onClick = { windowState.isMinimized = true },
                shortcut = KeyShortcut(Key.M, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_zoom),
                onClick = {
                    windowState.placement =
                        if (windowState.placement == WindowPlacement.Maximized) {
                            WindowPlacement.Floating
                        } else {
                            WindowPlacement.Maximized
                        }
                },
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_miniplayer),
                icon = menuIcon(miniplayerPainter),
                onClick = { PlayerState.showMiniplayer = !PlayerState.showMiniplayer },
                shortcut = KeyShortcut(Key.M, meta = true, shift = true),
            )
        }

        // 8. Help Menu
        Menu(stringResource(Res.string.menu_help)) {
            Item(
                text = stringResource(Res.string.menu_keyboard_shortcuts),
                onClick = { UiState.showShortcutsDialog = true },
                shortcut = KeyShortcut(Key.Slash, meta = true),
            )
            Item(
                text = stringResource(Res.string.menu_application_logs),
                onClick = { UiState.showLogViewer = true },
                shortcut = KeyShortcut(Key.L, meta = true, shift = true),
            )
            Separator()
            Item(
                text = stringResource(Res.string.menu_report_issue),
                onClick = {
                    try {
                        Desktop.getDesktop().browse(URI("https://github.com/MetrolistGroup/Metrolist-KMP/issues"))
                    } catch (_: Exception) {
                    }
                },
            )
            Item(
                text = stringResource(Res.string.menu_about_metrolist),
                icon = menuIcon(infoPainter),
                onClick = {
                    UiState.showSettings = true
                    UiState.showAboutSettings = true
                },
            )
        }
    }
}

private fun navigateToMainTab(tabIndex: Int) {
    BrowseState.clear()
    PlaylistAlbumState.selectedLocalPlaylist = null
    ArtistState.selectedArtistId = null
    PlaylistAlbumState.selectedPlaylistId = null
    PlaylistAlbumState.selectedAlbumId = null
    PodcastState.clear()
    UiState.pendingNavTabIndex = tabIndex
    NavigationState.navigateTo(mainTabIndex = tabIndex)
}

private fun restoreNavigationEntry(entry: NavigationState.NavEntry?) {
    if (entry == null) return
    UiState.showSignIn = false
    UiState.showSwitchChannel = false
    UiState.showIntegrations = false
    entry.browseId?.let { browseId ->
        BrowseState.fetchBrowseData(browseId, entry.browseParams, entry.browseTitle, addToHistory = false)
    } ?: BrowseState.clear()
    PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
    ArtistState.selectedArtistId = entry.artistId
    PlaylistAlbumState.selectedPlaylistId = entry.playlistId
    PlaylistAlbumState.selectedAlbumId = entry.albumId
    entry.podcastId?.let { PodcastState.fetch(it, addToHistory = false) } ?: PodcastState.clear()
    entry.mainTabIndex?.let { idx ->
        if (entry.artistId == null && entry.playlistId == null && entry.albumId == null &&
            entry.browseId == null && entry.podcastId == null && entry.localPlaylist == null
        ) {
            UiState.pendingNavTabIndex = idx
        }
    }
}
