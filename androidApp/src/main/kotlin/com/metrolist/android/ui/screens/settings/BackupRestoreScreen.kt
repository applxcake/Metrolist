package com.metrolist.android.ui.screens.settings

import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.res.Resources
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.metrolist.android.R
import com.metrolist.android.backup.BackupRestoreManager
import com.metrolist.android.playlistimport.AmazonMusicLoginScreen
import com.metrolist.android.playlistimport.AndroidPlaylistImportTransfer
import com.metrolist.android.playlistimport.AppleMusicLoginScreen
import com.metrolist.android.playlistimport.DeezerLoginScreen
import com.metrolist.android.playlistimport.PlaylistImportPreparationType
import com.metrolist.android.playlistimport.TidalLoginScreen
import com.metrolist.android.playlistimport.readCsv
import com.metrolist.android.spotifyimport.SpotifyLoginScreen
import com.metrolist.android.spotifyimport.SpotifyPlaylistPickerSheet
import com.metrolist.android.spotifyimport.SpotifyPlaylistPreviewSheet
import com.metrolist.android.spotifyimport.androidSpotifyImportManager
import com.metrolist.shared.amazonmusicimport.AmazonMusicImportManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.deezerimport.DeezerImportManager
import com.metrolist.shared.playlistimport.AppleMusicPlaylistImporter
import com.metrolist.shared.playlistimport.ImportErrorKey
import com.metrolist.shared.playlistimport.ImportException
import com.metrolist.shared.playlistimport.ImportProgressState
import com.metrolist.shared.playlistimport.ImportSourceType
import com.metrolist.shared.playlistimport.ImportedPlaylistData
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportProgressCard
import com.metrolist.shared.playlistimport.PlaylistImportStatusManager
import com.metrolist.shared.playlistimport.UnifiedPlaylistImporter
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.tidalimport.TidalImportManager
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import meow.nyx.spotlib.PlaylistMeta
import org.koin.compose.koinInject
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

enum class DestinationType {
    LOCAL,
    FAVORITES,
    SYNCED,
}

private data class ApplePlaylistPreparation(
    val token: String,
    val playlists: List<PlaylistMeta>,
)

private fun resolveImportError(
    throwable: Throwable?,
    resources: Resources,
): String {
    val key = (throwable as? ImportException)?.errorKey ?: (throwable?.cause as? ImportException)?.errorKey
    return when (key) {
        ImportErrorKey.EmptyInput -> resources.getString(R.string.import_error_empty_input)
        ImportErrorKey.YouTubeDedicatedFlow -> resources.getString(R.string.import_error_youtube_dedicated_flow)
        ImportErrorKey.InvalidYouTubeUrl -> resources.getString(R.string.import_error_empty_playlist)
        ImportErrorKey.NoTracksRecognized -> resources.getString(R.string.import_error_no_tracks_recognized)
        ImportErrorKey.NoTracksToImport -> resources.getString(R.string.import_error_no_tracks_to_import)
        ImportErrorKey.NoLibraryMatches -> resources.getString(R.string.import_error_no_library_matches)
        ImportErrorKey.UnsupportedPlaylistEntries -> resources.getString(R.string.import_error_unsupported_playlist_entries)
        ImportErrorKey.LocalFilesRequireLocalPlaylist -> resources.getString(R.string.import_error_local_files_require_local_playlist)
        ImportErrorKey.FileReadFailed -> resources.getString(R.string.import_error_file_read_failed)
        ImportErrorKey.Generic -> resources.getString(R.string.import_error_generic)
        null -> throwable?.message ?: resources.getString(R.string.import_error_unsupported_link)
    }
}

@Composable
@Suppress("FunctionName")
fun BackupRestoreScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val database: MusicDatabase = koinInject()
    val applicationScope: CoroutineScope = koinInject()
    val scope = rememberCoroutineScope()

    val manager =
        remember(context, database, applicationScope) {
            BackupRestoreManager(context.applicationContext, database, applicationScope)
        }
    val playlistImportManager =
        remember(database) {
            PlaylistImportManager(database, GlobalYouTubeRepository.instance)
        }
    val spotifyImportManager = androidSpotifyImportManager

    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists = remember(playlists) { playlists.filter { it.isEditable } }

    var isBusy by remember { mutableStateOf(false) }
    val activeImport by PlaylistImportStatusManager.activeImport.collectAsState()
    val controlsEnabled = !isBusy && activeImport?.isRunning != true

    var isRestoring by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var showBackupWarning by remember { mutableStateOf(false) }
    var warningSeconds by remember { mutableIntStateOf(5) }

    var inputDialogTitle by remember { mutableStateOf<String?>(null) }
    var inputDialogPrompt by remember { mutableStateOf<String?>(null) }
    var inputDialogHint by remember { mutableStateOf<String?>(null) }
    var inputDialogValue by remember { mutableStateOf("") }
    var inputDialogIsMultiline by remember { mutableStateOf(false) }
    var onInputSubmitted by remember { mutableStateOf<((String) -> Unit)?>(null) }

    var pendingImportData by remember { mutableStateOf<ImportedPlaylistData?>(null) }
    var retainedPreparationRequestId by remember { mutableStateOf<String?>(null) }
    var showDestinationPicker by remember { mutableStateOf(false) }
    var destinationType by remember { mutableStateOf(DestinationType.LOCAL) }
    var selectedDestinationPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var customPlaylistTitle by remember { mutableStateOf("") }

    var errorDetails by remember { mutableStateOf<Pair<String, List<PlaylistImportManager.CsvTrack>>?>(null) }

    var duplicateWarning by remember { mutableStateOf<ImportProgressState.DuplicateDetected?>(null) }
    var pendingDuplicateDestination by remember { mutableStateOf<PlaylistImportManager.Destination?>(null) }

    var showSpotifyProviderDialog by remember { mutableStateOf(false) }
    var spotifyInputUrl by remember { mutableStateOf("") }
    var showSpotifyLogin by remember { mutableStateOf(false) }
    var isSpotifyAuthenticating by remember { mutableStateOf(false) }
    var spotifyAuthenticationError by remember { mutableStateOf<String?>(null) }
    var showSpotifyPlaylistPicker by remember { mutableStateOf(false) }
    var spotifyPlaylistMetas by remember { mutableStateOf<List<PlaylistMeta>?>(null) }
    var selectedSpotifyPlaylistUris by remember { mutableStateOf(emptySet<String>()) }
    var showSpotifyPreviewSheet by remember { mutableStateOf(false) }
    var loadedSpotifyPlaylists by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>?>(null) }
    var previewSelectedUri by remember { mutableStateOf<String?>(null) }

    var showAppleMusicProviderDialog by remember { mutableStateOf(false) }
    var appleMusicInputUrl by remember { mutableStateOf("") }
    var showAppleMusicLogin by remember { mutableStateOf(false) }
    var isAppleMusicAuthenticating by remember { mutableStateOf(false) }
    var appleMusicAuthenticationError by remember { mutableStateOf<String?>(null) }
    var appleMusicUserToken by remember { mutableStateOf<String?>(null) }
    var showAppleMusicPlaylistPicker by remember { mutableStateOf(false) }
    var appleMusicPlaylistMetas by remember { mutableStateOf<List<PlaylistMeta>?>(null) }
    var selectedAppleMusicPlaylistUris by remember { mutableStateOf(emptySet<String>()) }
    var showAppleMusicPreviewSheet by remember { mutableStateOf(false) }
    var loadedAppleMusicPlaylists by remember { mutableStateOf<List<SpotifyImportManager.LoadedPlaylist>?>(null) }
    var appleMusicPreviewSelectedUri by remember { mutableStateOf<String?>(null) }

    var showDeezerProviderDialog by remember { mutableStateOf(false) }
    var deezerInputUrl by remember { mutableStateOf("") }
    var showDeezerLogin by remember { mutableStateOf(false) }
    var isDeezerAuthenticating by remember { mutableStateOf(false) }
    var deezerAuthenticationError by remember { mutableStateOf<String?>(null) }
    var showTidalProviderDialog by remember { mutableStateOf(false) }
    var tidalInputUrl by remember { mutableStateOf("") }
    var showTidalLogin by remember { mutableStateOf(false) }
    var isTidalAuthenticating by remember { mutableStateOf(false) }
    var tidalAuthenticationError by remember { mutableStateOf<String?>(null) }
    var showAmazonProviderDialog by remember { mutableStateOf(false) }
    var amazonInputUrl by remember { mutableStateOf("") }
    var showAmazonLogin by remember { mutableStateOf(false) }
    var isAmazonAuthenticating by remember { mutableStateOf(false) }
    var amazonAuthenticationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(showBackupWarning) {
        if (showBackupWarning) {
            warningSeconds = 5
            while (warningSeconds > 0) {
                delay(1_000.milliseconds)
                warningSeconds--
            }
        }
    }

    val backupSuccess = stringResource(R.string.backup_create_success)
    val backupFailed = stringResource(R.string.backup_create_failed)
    val fileSource = stringResource(R.string.import_provider_file)
    val spotifySource = stringResource(R.string.import_provider_spotify)
    val appleMusicSource = stringResource(R.string.import_provider_apple_music)
    val youtubeSource = stringResource(R.string.import_provider_youtube)
    val deezerSource = stringResource(R.string.import_provider_deezer)
    val tidalSource = stringResource(R.string.import_provider_tidal)
    val amazonSource = stringResource(R.string.import_provider_amazon)

    fun clearRetainedPreparationResult() {
        retainedPreparationRequestId?.let(AndroidPlaylistImportTransfer::clearPreparationResult)
        retainedPreparationRequestId = null
    }

    fun reportPreparationStartFailure(
        result: Result<String>,
        showError: Boolean = true,
        onFailure: (Throwable) -> Unit = {},
    ) {
        result.exceptionOrNull()?.let { error ->
            onFailure(error)
            if (showError) errorDetails = resolveImportError(error, resources) to emptyList()
        }
    }

    val createBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/zip"),
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    isBusy = true
                    val result = manager.backup(uri)
                    isBusy = false
                    Toast.makeText(context, if (result.isSuccess) backupSuccess else backupFailed, Toast.LENGTH_SHORT).show()
                }
            }
        }

    val restoreLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                restoreUri = uri
            }
        }

    val filePickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                val fullFileName = context.getDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/')
                val baseName =
                    fullFileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                        ?: resources.getString(R.string.imported_playlist)
                reportPreparationStartFailure(
                    AndroidPlaylistImportTransfer.prepareForeground(
                        context = context,
                        playlistTitle = baseName,
                        source = fileSource,
                        type = PlaylistImportPreparationType.IMPORT_DATA,
                    ) {
                        ImportedPlaylistData(
                            title = baseName,
                            tracks = readCsv(context, uri).getOrThrow(),
                            source = fileSource,
                        )
                    },
                )
            }
        }

    fun startUnifiedImport(
        data: ImportedPlaylistData,
        destination: PlaylistImportManager.Destination,
        ignoreDuplicate: Boolean = false,
    ) {
        val targetTitle = customPlaylistTitle.ifBlank { data.title }
        applicationScope.launch(Dispatchers.Main.immediate) {
            isBusy = true
            try {
                if (!ignoreDuplicate) {
                    val dup = UnifiedPlaylistImporter.checkForDuplicate(database, targetTitle, destination)
                    if (dup != null) {
                        duplicateWarning = dup
                        pendingDuplicateDestination = destination
                        return@launch
                    }
                }
                pendingImportData = null
                PlaylistImportStatusManager.activeImport.value
                    ?.id
                    ?.let(PlaylistImportStatusManager::dismiss)
                clearRetainedPreparationResult()
                AndroidPlaylistImportTransfer
                    .start(context, playlistImportManager, data, targetTitle, destination)
                    .onFailure { error ->
                        val message = resolveImportError(error, resources)
                        errorDetails = message to emptyList()
                    }
            } finally {
                isBusy = false
            }
        }
    }

    fun openLinkOrTextInput(
        titleRes: Int,
        promptRes: Int,
        hintRes: Int,
        isMultiline: Boolean = false,
        onSubmit: (String) -> Unit,
    ) {
        inputDialogTitle = resources.getString(titleRes)
        inputDialogPrompt = resources.getString(promptRes)
        inputDialogHint = resources.getString(hintRes)
        inputDialogIsMultiline = isMultiline
        inputDialogValue = ""
        onInputSubmitted = onSubmit
    }

    fun loadSpotifyLibrary() {
        reportPreparationStartFailure(
            AndroidPlaylistImportTransfer.prepareForeground(
                context = context,
                playlistTitle = spotifySource,
                source = spotifySource,
                type = PlaylistImportPreparationType.SPOTIFY_PLAYLISTS,
            ) { spotifyImportManager.loadPlaylists() },
        )
    }

    fun loadAppleMusicLibrary(token: String) {
        reportPreparationStartFailure(
            AndroidPlaylistImportTransfer.prepareForeground(
                context = context,
                playlistTitle = appleMusicSource,
                source = appleMusicSource,
                type = PlaylistImportPreparationType.APPLE_PLAYLISTS,
            ) {
                ApplePlaylistPreparation(token, AppleMusicPlaylistImporter.loadUserPlaylists(token).getOrThrow())
            },
        )
    }

    fun handleLinkOrTextSubmitted(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return

        if (trimmed.contains("collection/tracks")) {
            if (spotifyImportManager.isAuthenticated) {
                loadSpotifyLibrary()
            } else {
                showSpotifyLogin = true
            }
            return
        }

        val sourceType = UnifiedPlaylistImporter.detectSource(trimmed)
        val initialSource =
            when (sourceType) {
                ImportSourceType.SPOTIFY -> spotifySource
                ImportSourceType.APPLE_MUSIC -> appleMusicSource
                ImportSourceType.YOUTUBE -> youtubeSource
                ImportSourceType.DEEZER -> deezerSource
                ImportSourceType.TIDAL -> tidalSource
                ImportSourceType.AMAZON -> amazonSource
                else -> fileSource
            }
        val guessedTitle =
            trimmed
                .substringAfterLast('/')
                .substringBefore('?')
                .take(30)
                .ifBlank { resources.getString(R.string.playlist) }
        reportPreparationStartFailure(
            AndroidPlaylistImportTransfer.prepareForeground(
                context = context,
                playlistTitle = guessedTitle,
                source = initialSource,
                type = PlaylistImportPreparationType.IMPORT_DATA,
            ) { update ->
                val ytId = PlaylistImportManager.parsePlaylistId(trimmed)
                if (ytId != null && (trimmed.contains("youtube.com") || trimmed.contains("youtu.be"))) {
                    update(ImportProgressState.FetchingMetadata(youtubeSource))
                    val (title, songs) = playlistImportManager.loadYouTubePlaylist(trimmed).getOrThrow()
                    ImportedPlaylistData(
                        title = title,
                        tracks =
                            songs.map {
                                PlaylistImportManager.CsvTrack(
                                    it.title,
                                    it.artists.joinToString { artist -> artist.name },
                                    it.id,
                                )
                            },
                        source = youtubeSource,
                    )
                } else {
                    UnifiedPlaylistImporter
                        .parseFromInput(trimmed) { loaded, total ->
                            update(ImportProgressState.LoadingTracks(initialSource, loaded, total))
                        }.getOrThrow()
                }
            },
        )
    }

    LaunchedEffect(Unit) {
        AndroidPlaylistImportTransfer.preparationResult.collect { available ->
            if (available == null) {
                retainedPreparationRequestId = null
                return@collect
            }
            val outcome =
                AndroidPlaylistImportTransfer.currentPreparationResult(available.requestId)
                    ?: return@collect
            retainedPreparationRequestId = outcome.requestId
            isSpotifyAuthenticating = false
            isAppleMusicAuthenticating = false
            isDeezerAuthenticating = false
            isTidalAuthenticating = false
            isAmazonAuthenticating = false
            showSpotifyLogin = false
            showAppleMusicLogin = false
            showDeezerLogin = false
            showTidalLogin = false
            showAmazonLogin = false
            outcome.result.exceptionOrNull()?.let { error ->
                Timber.e(error, "Playlist import preparation failed")
                errorDetails = resolveImportError(error, resources) to emptyList()
                return@collect
            }
            when (outcome.type) {
                PlaylistImportPreparationType.IMPORT_DATA -> {
                    val data = outcome.result.getOrThrow() as ImportedPlaylistData
                    if (data.tracks.isEmpty()) {
                        errorDetails = resources.getString(R.string.import_error_empty_playlist) to emptyList()
                    } else {
                        customPlaylistTitle = data.title
                        pendingImportData = data
                        showDestinationPicker = true
                    }
                }

                PlaylistImportPreparationType.SPOTIFY_PLAYLISTS -> {
                    @Suppress("UNCHECKED_CAST")
                    val playlists = outcome.result.getOrThrow() as List<PlaylistMeta>
                    spotifyPlaylistMetas = playlists
                    selectedSpotifyPlaylistUris = emptySet()
                    showSpotifyLogin = false
                    showSpotifyPlaylistPicker = true
                }

                PlaylistImportPreparationType.SPOTIFY_TRACKS -> {
                    val loaded = (outcome.result.getOrThrow() as SpotifyImportManager.LoadedPlaylists).playlists
                    loadedSpotifyPlaylists = loaded
                    previewSelectedUri = loaded.firstOrNull()?.uri
                    showSpotifyPreviewSheet = true
                }

                PlaylistImportPreparationType.APPLE_PLAYLISTS -> {
                    val preparation = outcome.result.getOrThrow() as ApplePlaylistPreparation
                    appleMusicUserToken = preparation.token
                    appleMusicPlaylistMetas = preparation.playlists
                    selectedAppleMusicPlaylistUris = emptySet()
                    showAppleMusicLogin = false
                    showAppleMusicPlaylistPicker = true
                }

                PlaylistImportPreparationType.APPLE_TRACKS -> {
                    @Suppress("UNCHECKED_CAST")
                    val loaded = outcome.result.getOrThrow() as List<SpotifyImportManager.LoadedPlaylist>
                    loadedAppleMusicPlaylists = loaded
                    appleMusicPreviewSelectedUri = loaded.firstOrNull()?.uri
                    showAppleMusicPreviewSheet = true
                }
            }
        }
    }

    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text(stringResource(R.string.backup_sensitive_title)) },
            text = {
                Text(
                    stringResource(R.string.backup_sensitive_message),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = warningSeconds == 0,
                    onClick = {
                        showBackupWarning = false
                        runCatching { createBackupLauncher.launch("metrolist-backup.zip") }
                    },
                ) {
                    Text(
                        if (warningSeconds == 0) {
                            stringResource(R.string.action_backup)
                        } else {
                            "${stringResource(R.string.action_backup)} ($warningSeconds)"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupWarning = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        restoreUri = null
                        scope.launch {
                            isBusy = true
                            isRestoring = true
                            val result = manager.restore(uri)
                            isBusy = false
                            isRestoring = false
                            result.exceptionOrNull()?.let { error ->
                                restoreError = error.restoreMessage(context)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreUri = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    restoreError?.let { message ->
        AlertDialog(
            onDismissRequest = { restoreError = null },
            title = { Text(stringResource(R.string.restore_failed)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { restoreError = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    if (isRestoring) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = MaterialTheme.shapes.extraLarge) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(
                        stringResource(R.string.restore_in_progress),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (inputDialogTitle != null && onInputSubmitted != null) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = {
                inputDialogTitle = null
                onInputSubmitted = null
            },
            title = { Text(inputDialogTitle.orEmpty()) },
            text = {
                Column {
                    inputDialogPrompt?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    OutlinedTextField(
                        value = inputDialogValue,
                        onValueChange = { inputDialogValue = it },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(if (inputDialogIsMultiline) Modifier.heightIn(min = 120.dp, max = 240.dp) else Modifier),
                        placeholder = { Text(inputDialogHint.orEmpty()) },
                        singleLine = !inputDialogIsMultiline,
                        maxLines = if (inputDialogIsMultiline) 12 else 1,
                    )
                    if (clipboard?.hasPrimaryClip() == true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                val item = clipboard.primaryClip?.getItemAt(0)
                                val text = item?.text?.toString()
                                if (!text.isNullOrBlank()) {
                                    inputDialogValue = text
                                }
                            },
                        ) {
                            Text(stringResource(android.R.string.paste))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = inputDialogValue.isNotBlank(),
                    onClick = {
                        val callback = onInputSubmitted
                        val value = inputDialogValue
                        inputDialogTitle = null
                        onInputSubmitted = null
                        callback?.invoke(value)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        inputDialogTitle = null
                        onInputSubmitted = null
                    },
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showSpotifyProviderDialog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = { showSpotifyProviderDialog = false },
            title = { Text(stringResource(R.string.import_provider_spotify)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        onClick = {
                            showSpotifyProviderDialog = false
                            if (spotifyImportManager.isAuthenticated) {
                                loadSpotifyLibrary()
                            } else {
                                showSpotifyLogin = true
                            }
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text =
                                    stringResource(
                                        if (spotifyImportManager.isAuthenticated) {
                                            R.string.import_spotify_account_playlists
                                        } else {
                                            R.string.import_connect_spotify_account
                                        },
                                    ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.import_provider_spotify_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.import_paste_spotify_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = spotifyInputUrl,
                            onValueChange = { spotifyInputUrl = it },
                            placeholder = { Text(stringResource(R.string.import_paste_spotify_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (clipboard?.hasPrimaryClip() == true) {
                            TextButton(
                                onClick = {
                                    val item = clipboard.primaryClip?.getItemAt(0)
                                    val text = item?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        spotifyInputUrl = text
                                    }
                                },
                            ) {
                                Text(stringResource(android.R.string.paste))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = spotifyInputUrl.isNotBlank(),
                    onClick = {
                        val url = spotifyInputUrl
                        showSpotifyProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSpotifyProviderDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showAppleMusicProviderDialog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = { showAppleMusicProviderDialog = false },
            title = { Text(stringResource(R.string.import_provider_apple_music)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        onClick = {
                            showAppleMusicProviderDialog = false
                            val token = appleMusicUserToken
                            if (token != null) {
                                loadAppleMusicLibrary(token)
                            } else {
                                showAppleMusicLogin = true
                            }
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text =
                                    stringResource(
                                        if (appleMusicUserToken != null) {
                                            R.string.import_apple_music_account_playlists
                                        } else {
                                            R.string.import_connect_apple_music_account
                                        },
                                    ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.import_provider_apple_music_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.import_paste_apple_music_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = appleMusicInputUrl,
                            onValueChange = { appleMusicInputUrl = it },
                            placeholder = { Text(stringResource(R.string.import_paste_apple_music_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (clipboard?.hasPrimaryClip() == true) {
                            TextButton(
                                onClick = {
                                    val item = clipboard.primaryClip?.getItemAt(0)
                                    val text = item?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        appleMusicInputUrl = text
                                    }
                                },
                            ) {
                                Text(stringResource(android.R.string.paste))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = appleMusicInputUrl.isNotBlank(),
                    onClick = {
                        val url = appleMusicInputUrl
                        showAppleMusicProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppleMusicProviderDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    pendingImportData?.let { data ->
        if (showDestinationPicker) {
            val canManagePlaylists = GlobalYouTubeRepository.instance.canManagePlaylists()
            AlertDialog(
                onDismissRequest = {
                    showDestinationPicker = false
                    pendingImportData = null
                    clearRetainedPreparationResult()
                },
                title = { Text(stringResource(R.string.import_playlist)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            stringResource(R.string.import_large_playlist_notice, data.tracks.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        OutlinedTextField(
                            value =
                                if (destinationType == DestinationType.FAVORITES) {
                                    stringResource(R.string.import_destination_favorites)
                                } else {
                                    customPlaylistTitle
                                },
                            onValueChange = { customPlaylistTitle = it },
                            label = { Text(stringResource(R.string.playlist_name)) },
                            enabled = selectedDestinationPlaylist == null && destinationType != DestinationType.FAVORITES,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedDestinationPlaylist == null && destinationType == DestinationType.LOCAL,
                                onClick = {
                                    selectedDestinationPlaylist = null
                                    destinationType = DestinationType.LOCAL
                                },
                                label = { Text(stringResource(R.string.local_playlist)) },
                            )
                            FilterChip(
                                selected = selectedDestinationPlaylist == null && destinationType == DestinationType.FAVORITES,
                                onClick = {
                                    selectedDestinationPlaylist = null
                                    destinationType = DestinationType.FAVORITES
                                },
                                label = { Text(stringResource(R.string.import_destination_favorites)) },
                            )
                            if (canManagePlaylists) {
                                FilterChip(
                                    selected = selectedDestinationPlaylist == null && destinationType == DestinationType.SYNCED,
                                    onClick = {
                                        selectedDestinationPlaylist = null
                                        destinationType = DestinationType.SYNCED
                                    },
                                    label = { Text(stringResource(R.string.youtube_music)) },
                                )
                            }
                        }

                        if (editablePlaylists.isNotEmpty()) {
                            Text(
                                stringResource(R.string.or_choose_existing_playlist),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyColumn(modifier = Modifier.heightIn(max = 160.dp)) {
                                items(editablePlaylists) { playlist ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .selectable(
                                                    selected = selectedDestinationPlaylist?.id == playlist.id,
                                                    onClick = { selectedDestinationPlaylist = playlist },
                                                    role = Role.RadioButton,
                                                ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(
                                            selected = selectedDestinationPlaylist?.id == playlist.id,
                                            onClick = null,
                                        )
                                        Text(playlist.name, modifier = Modifier.padding(start = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled =
                            selectedDestinationPlaylist != null ||
                                destinationType == DestinationType.FAVORITES ||
                                customPlaylistTitle.isNotBlank(),
                        onClick = {
                            val destination =
                                when {
                                    selectedDestinationPlaylist != null -> {
                                        PlaylistImportManager.Destination.EXISTING(
                                            selectedDestinationPlaylist!!,
                                        )
                                    }

                                    destinationType == DestinationType.FAVORITES -> {
                                        PlaylistImportManager.Destination.Favorites
                                    }

                                    destinationType == DestinationType.SYNCED -> {
                                        PlaylistImportManager.Destination.NewSynced
                                    }

                                    else -> {
                                        PlaylistImportManager.Destination.NewLocal
                                    }
                                }
                            showDestinationPicker = false
                            startUnifiedImport(data, destination)
                        },
                    ) {
                        Text(stringResource(R.string.import_action_start))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDestinationPicker = false
                            pendingImportData = null
                            PlaylistImportStatusManager.activeImport.value
                                ?.id
                                ?.let(PlaylistImportStatusManager::dismiss)
                            clearRetainedPreparationResult()
                        },
                    ) {
                        Text(stringResource(android.R.string.cancel))
                    }
                },
            )
        }
    }

    errorDetails?.let { (message, unimported) ->
        AlertDialog(
            onDismissRequest = {
                errorDetails = null
                clearRetainedPreparationResult()
            },
            title = { Text(stringResource(R.string.import_error_details_title)) },
            text = {
                Column {
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                    if (unimported.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                        ) {
                            items(unimported) { track ->
                                Text(
                                    text = "• ${track.artist.ifBlank { resources.getString(R.string.unknown) }} - ${track.title}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        errorDetails = null
                        clearRetainedPreparationResult()
                    },
                ) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    duplicateWarning?.let { dup ->
        AlertDialog(
            onDismissRequest = {
                duplicateWarning = null
                pendingDuplicateDestination = null
                pendingImportData = null
                clearRetainedPreparationResult()
            },
            title = { Text(stringResource(R.string.import_duplicate_playlist_title)) },
            text = {
                Text(
                    stringResource(R.string.import_duplicate_playlist_message, dup.existingPlaylistName, dup.trackCount),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val dest = pendingDuplicateDestination ?: return@TextButton
                        val data = pendingImportData ?: return@TextButton
                        duplicateWarning = null
                        pendingDuplicateDestination = null
                        startUnifiedImport(data, dest, ignoreDuplicate = true)
                    },
                ) {
                    Text(stringResource(R.string.import_duplicate_playlist_import_anyway))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        duplicateWarning = null
                        pendingDuplicateDestination = null
                        pendingImportData = null
                        clearRetainedPreparationResult()
                    },
                ) {
                    Text(stringResource(R.string.import_duplicate_playlist_skip))
                }
            },
        )
    }

    if (showSpotifyLogin) {
        SpotifyLoginScreen(
            isAuthenticating = isSpotifyAuthenticating,
            authenticationError = spotifyAuthenticationError,
            onClearAuthenticationError = { spotifyAuthenticationError = null },
            onSessionCookie = { cookie ->
                if (!isSpotifyAuthenticating) {
                    isSpotifyAuthenticating = true
                    spotifyAuthenticationError = null
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = spotifySource,
                            source = spotifySource,
                            type = PlaylistImportPreparationType.SPOTIFY_PLAYLISTS,
                        ) {
                            spotifyImportManager.authenticate(cookie)
                            spotifyImportManager.loadPlaylists()
                        },
                        showError = false,
                    ) { error ->
                        isSpotifyAuthenticating = false
                        spotifyAuthenticationError = resolveImportError(error, resources)
                    }
                }
            },
            onNavigateBack = {
                showSpotifyLogin = false
                isSpotifyAuthenticating = false
                spotifyAuthenticationError = null
            },
        )
    }

    spotifyPlaylistMetas?.let { metas ->
        if (showSpotifyPlaylistPicker) {
            SpotifyPlaylistPickerSheet(
                playlists = metas,
                selectedUris = selectedSpotifyPlaylistUris,
                onSelectionChange = { selectedSpotifyPlaylistUris = it },
                onReview = {
                    showSpotifyPlaylistPicker = false
                    val selectedMetas = metas.filter { it.uri in selectedSpotifyPlaylistUris }
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = spotifySource,
                            source = spotifySource,
                            type = PlaylistImportPreparationType.SPOTIFY_TRACKS,
                            replaceRetainedResult = true,
                        ) { update ->
                            spotifyImportManager.loadPlaylistsForImport(
                                playlists = selectedMetas,
                                onTrackProgress = { _, _, loaded, total ->
                                    update(ImportProgressState.LoadingTracks(spotifySource, loaded, total))
                                },
                            )
                        },
                    )
                },
                onDismiss = {
                    showSpotifyPlaylistPicker = false
                    clearRetainedPreparationResult()
                },
            )
        }
    }

    loadedSpotifyPlaylists?.let { loaded ->
        if (showSpotifyPreviewSheet) {
            SpotifyPlaylistPreviewSheet(
                playlists = loaded,
                selectedPlaylistUri = previewSelectedUri,
                onPlaylistSelected = { previewSelectedUri = it },
                onBack = {
                    showSpotifyPreviewSheet = false
                    clearRetainedPreparationResult()
                },
                onContinue = {
                    showSpotifyPreviewSheet = false
                    val allTracks =
                        loaded.flatMap { pl ->
                            pl.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                        }
                    val spotifyDefaultName = resources.getString(R.string.import_provider_spotify)
                    val name = if (loaded.size == 1) loaded.first().name else spotifyDefaultName
                    customPlaylistTitle = name
                    val data =
                        ImportedPlaylistData(
                            title = name,
                            tracks = allTracks,
                            source = spotifySource,
                            provider = ImportSourceType.SPOTIFY,
                        )
                    pendingImportData = data
                    AndroidPlaylistImportTransfer.replacePreparationResult(
                        PlaylistImportPreparationType.IMPORT_DATA,
                        data,
                    )
                    showDestinationPicker = true
                },
            )
        }
    }

    if (showAppleMusicLogin) {
        AppleMusicLoginScreen(
            isAuthenticating = isAppleMusicAuthenticating,
            authenticationError = appleMusicAuthenticationError,
            onClearAuthenticationError = { appleMusicAuthenticationError = null },
            onSessionToken = { token ->
                showAppleMusicLogin = false
                loadAppleMusicLibrary(token)
            },
            onNavigateBack = {
                showAppleMusicLogin = false
                isAppleMusicAuthenticating = false
                appleMusicAuthenticationError = null
            },
        )
    }

    appleMusicPlaylistMetas?.let { metas ->
        if (showAppleMusicPlaylistPicker) {
            SpotifyPlaylistPickerSheet(
                title = stringResource(R.string.import_provider_apple_music),
                playlists = metas,
                selectedUris = selectedAppleMusicPlaylistUris,
                onSelectionChange = { selectedAppleMusicPlaylistUris = it },
                onReview = {
                    showAppleMusicPlaylistPicker = false
                    val token = appleMusicUserToken ?: return@SpotifyPlaylistPickerSheet
                    val selectedMetas = metas.filter { it.uri in selectedAppleMusicPlaylistUris }
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = appleMusicSource,
                            source = appleMusicSource,
                            type = PlaylistImportPreparationType.APPLE_TRACKS,
                            replaceRetainedResult = true,
                        ) { update ->
                            selectedMetas.mapIndexed { index, meta ->
                                update(ImportProgressState.LoadingTracks(appleMusicSource, index + 1, selectedMetas.size))
                                val importedData =
                                    AppleMusicPlaylistImporter
                                        .loadUserPlaylistTracks(
                                            userToken = token,
                                            playlistUriOrId = meta.uri,
                                            playlistName = meta.name,
                                            onProgress = { current, total ->
                                                update(
                                                    ImportProgressState.LoadingTracks(
                                                        appleMusicSource,
                                                        current,
                                                        total,
                                                    ),
                                                )
                                            },
                                        ).getOrThrow()
                                SpotifyImportManager.LoadedPlaylist(
                                    uri = meta.uri,
                                    name = meta.name,
                                    image = meta.image,
                                    tracks = importedData.tracks.map { SpotifyImportManager.ImportTrack(it.title, it.artist) },
                                    reachedTrackLimit = false,
                                )
                            }
                        },
                    )
                },
                onDismiss = {
                    showAppleMusicPlaylistPicker = false
                    clearRetainedPreparationResult()
                },
            )
        }
    }

    loadedAppleMusicPlaylists?.let { loaded ->
        if (showAppleMusicPreviewSheet) {
            val appleMusicDefaultName = resources.getString(R.string.import_provider_apple_music)
            SpotifyPlaylistPreviewSheet(
                playlists = loaded,
                selectedPlaylistUri = appleMusicPreviewSelectedUri,
                onPlaylistSelected = { appleMusicPreviewSelectedUri = it },
                onBack = {
                    showAppleMusicPreviewSheet = false
                    clearRetainedPreparationResult()
                },
                onContinue = {
                    showAppleMusicPreviewSheet = false
                    val allTracks =
                        loaded.flatMap { pl ->
                            pl.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                        }
                    val name = if (loaded.size == 1) loaded.first().name else appleMusicDefaultName
                    customPlaylistTitle = name
                    val data =
                        ImportedPlaylistData(
                            title = name,
                            tracks = allTracks,
                            source = appleMusicSource,
                            provider = ImportSourceType.APPLE_MUSIC,
                        )
                    pendingImportData = data
                    AndroidPlaylistImportTransfer.replacePreparationResult(
                        PlaylistImportPreparationType.IMPORT_DATA,
                        data,
                    )
                    showDestinationPicker = true
                },
            )
        }
    }

    if (showDeezerProviderDialog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = { showDeezerProviderDialog = false },
            title = { Text(stringResource(R.string.import_provider_deezer)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        onClick = {
                            showDeezerProviderDialog = false
                            showDeezerLogin = true
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.import_connect_deezer_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.import_provider_deezer_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.import_paste_deezer_link),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = deezerInputUrl,
                            onValueChange = { deezerInputUrl = it },
                            placeholder = { Text(stringResource(R.string.import_paste_deezer_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (clipboard?.hasPrimaryClip() == true) {
                            TextButton(
                                onClick = {
                                    val item = clipboard.primaryClip?.getItemAt(0)
                                    val text = item?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        deezerInputUrl = text
                                    }
                                },
                            ) {
                                Text(stringResource(android.R.string.paste))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = deezerInputUrl.isNotBlank(),
                    onClick = {
                        val url = deezerInputUrl
                        showDeezerProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeezerProviderDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showDeezerLogin) {
        DeezerLoginScreen(
            isAuthenticating = isDeezerAuthenticating,
            authenticationError = deezerAuthenticationError,
            onClearAuthenticationError = { deezerAuthenticationError = null },
            onSessionToken = { arl ->
                if (!isDeezerAuthenticating) {
                    isDeezerAuthenticating = true
                    deezerAuthenticationError = null
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = deezerSource,
                            source = deezerSource,
                            type = PlaylistImportPreparationType.IMPORT_DATA,
                        ) { update ->
                            val manager = DeezerImportManager()
                            manager.authenticate(arl)
                            val playlists = manager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val tracks =
                                playlists.filter { it.id != "liked" }.flatMapIndexed { index, playlist ->
                                    update(ImportProgressState.LoadingTracks(deezerSource, index + 1, playlists.size))
                                    manager.loadPlaylist(playlist).tracks
                                }
                            ImportedPlaylistData(deezerSource, tracks, source = deezerSource, provider = ImportSourceType.DEEZER)
                        },
                        showError = false,
                    ) { error ->
                        isDeezerAuthenticating = false
                        deezerAuthenticationError = resolveImportError(error, resources)
                    }
                }
            },
            onNavigateBack = {
                showDeezerLogin = false
                isDeezerAuthenticating = false
                deezerAuthenticationError = null
            },
        )
    }

    if (showTidalProviderDialog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = { showTidalProviderDialog = false },
            title = { Text(stringResource(R.string.import_provider_tidal)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        onClick = {
                            showTidalProviderDialog = false
                            showTidalLogin = true
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.import_connect_tidal_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.import_provider_tidal_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.import_paste_tidal_prompt),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = tidalInputUrl,
                            onValueChange = { tidalInputUrl = it },
                            placeholder = { Text(stringResource(R.string.import_paste_tidal_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (clipboard?.hasPrimaryClip() == true) {
                            TextButton(
                                onClick = {
                                    val item = clipboard.primaryClip?.getItemAt(0)
                                    val text = item?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        tidalInputUrl = text
                                    }
                                },
                            ) {
                                Text(stringResource(android.R.string.paste))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = tidalInputUrl.isNotBlank(),
                    onClick = {
                        val url = tidalInputUrl
                        showTidalProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTidalProviderDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showTidalLogin) {
        TidalLoginScreen(
            isAuthenticating = isTidalAuthenticating,
            authenticationError = tidalAuthenticationError,
            onClearAuthenticationError = { tidalAuthenticationError = null },
            onSessionAuthenticated = { sid, uid ->
                if (!isTidalAuthenticating) {
                    isTidalAuthenticating = true
                    tidalAuthenticationError = null
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = tidalSource,
                            source = tidalSource,
                            type = PlaylistImportPreparationType.IMPORT_DATA,
                        ) { update ->
                            val manager = TidalImportManager()
                            manager.authenticate(sid, uid)
                            val playlists = manager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val selected = playlists.filter { it.id != "favorites" }
                            val tracks =
                                selected.flatMapIndexed { index, playlist ->
                                    update(ImportProgressState.LoadingTracks(tidalSource, index + 1, selected.size))
                                    manager.loadPlaylist(playlist).tracks
                                }
                            ImportedPlaylistData(tidalSource, tracks, source = tidalSource, provider = ImportSourceType.TIDAL)
                        },
                        showError = false,
                    ) { error ->
                        isTidalAuthenticating = false
                        tidalAuthenticationError = resolveImportError(error, resources)
                    }
                }
            },
            onNavigateBack = {
                showTidalLogin = false
                isTidalAuthenticating = false
                tidalAuthenticationError = null
            },
        )
    }

    if (showAmazonProviderDialog) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        AlertDialog(
            onDismissRequest = { showAmazonProviderDialog = false },
            title = { Text(stringResource(R.string.import_provider_amazon)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        onClick = {
                            showAmazonProviderDialog = false
                            showAmazonLogin = true
                        },
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.import_connect_amazon_music_account),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.import_provider_amazon_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.or),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.import_paste_amazon_prompt),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        OutlinedTextField(
                            value = amazonInputUrl,
                            onValueChange = { amazonInputUrl = it },
                            placeholder = { Text(stringResource(R.string.import_paste_amazon_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (clipboard?.hasPrimaryClip() == true) {
                            TextButton(
                                onClick = {
                                    val item = clipboard.primaryClip?.getItemAt(0)
                                    val text = item?.text?.toString()
                                    if (!text.isNullOrBlank()) {
                                        amazonInputUrl = text
                                    }
                                },
                            ) {
                                Text(stringResource(android.R.string.paste))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = amazonInputUrl.isNotBlank(),
                    onClick = {
                        val url = amazonInputUrl
                        showAmazonProviderDialog = false
                        handleLinkOrTextSubmitted(url)
                    },
                ) {
                    Text(stringResource(R.string.import_action_start))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAmazonProviderDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showAmazonLogin) {
        AmazonMusicLoginScreen(
            isAuthenticating = isAmazonAuthenticating,
            authenticationError = amazonAuthenticationError,
            onClearAuthenticationError = { amazonAuthenticationError = null },
            onSessionToken = { cookies ->
                if (!isAmazonAuthenticating) {
                    isAmazonAuthenticating = true
                    amazonAuthenticationError = null
                    reportPreparationStartFailure(
                        AndroidPlaylistImportTransfer.prepareForeground(
                            context = context,
                            playlistTitle = amazonSource,
                            source = amazonSource,
                            type = PlaylistImportPreparationType.IMPORT_DATA,
                        ) { update ->
                            val manager = AmazonMusicImportManager()
                            manager.authenticate(cookies)
                            val playlists = manager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val selected = playlists.filter { it.id != "liked" }
                            val tracks =
                                selected.flatMapIndexed { index, playlist ->
                                    update(ImportProgressState.LoadingTracks(amazonSource, index + 1, selected.size))
                                    manager.loadPlaylist(playlist).tracks
                                }
                            ImportedPlaylistData(amazonSource, tracks, source = amazonSource, provider = ImportSourceType.AMAZON)
                        },
                        showError = false,
                    ) { error ->
                        isAmazonAuthenticating = false
                        amazonAuthenticationError = resolveImportError(error, resources)
                    }
                }
            },
            onNavigateBack = {
                showAmazonLogin = false
                isAmazonAuthenticating = false
                amazonAuthenticationError = null
            },
        )
    }

    SettingsSubScreen(
        title = stringResource(R.string.backup_restore_title),
        onNavigateBack = onNavigateBack,
        persistentHeader = { PlaylistImportProgressCard() },
    ) {
        SettingsSubScreenGroup(
            title = stringResource(R.string.backup_restore_title),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_backup),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_export_desc)
                            },
                        enabled = controlsEnabled,
                        onClick = { showBackupWarning = true },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.action_restore),
                        description =
                            if (isBusy) {
                                stringResource(
                                    R.string.backup_restore_busy,
                                )
                            } else {
                                stringResource(R.string.backup_restore_import_desc)
                            },
                        enabled = controlsEnabled,
                        onClick = { runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } },
                    ),
                ),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.playlist_imports_title),
            description = stringResource(R.string.playlist_imports_description),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_spotify),
                        description = stringResource(R.string.import_provider_spotify_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            spotifyInputUrl = ""
                            showSpotifyProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_apple_music),
                        description = stringResource(R.string.import_provider_apple_music_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            appleMusicInputUrl = ""
                            showAppleMusicProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_youtube),
                        description = stringResource(R.string.import_provider_youtube_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            openLinkOrTextInput(
                                titleRes = R.string.import_provider_youtube,
                                promptRes = R.string.import_paste_youtube_link,
                                hintRes = R.string.import_paste_youtube_hint,
                                isMultiline = false,
                                onSubmit = ::handleLinkOrTextSubmitted,
                            )
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_deezer),
                        description = stringResource(R.string.import_provider_deezer_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            deezerInputUrl = ""
                            showDeezerProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_tidal),
                        description = stringResource(R.string.import_provider_tidal_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            tidalInputUrl = ""
                            showTidalProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_amazon),
                        description = stringResource(R.string.import_provider_amazon_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            amazonInputUrl = ""
                            showAmazonProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_file),
                        description = stringResource(R.string.import_provider_file_desc),
                        enabled = controlsEnabled,
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "text/plain",
                                    "application/json",
                                    "audio/x-mpegurl",
                                    "audio/mpegurl",
                                    "*/*",
                                ),
                            )
                        },
                    ),
                ),
        )
    }
}

private fun Throwable.restoreMessage(context: Context): String =
    when (this) {
        is BackupRestoreManager.IncompatibleBackupException -> {
            context.getString(
                R.string.restore_database_incompatible,
                backupVersion,
                currentVersion,
            )
        }

        is BackupRestoreManager.RestoreFailedException -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(stage.descriptionResource),
                cause?.message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }

        else -> {
            context.getString(
                R.string.restore_failed_detail,
                context.getString(R.string.restore_stage_reading_backup),
                message?.takeIf(String::isNotBlank) ?: context.getString(R.string.restore_error_unknown),
            )
        }
    }

private val BackupRestoreManager.RestoreStage.descriptionResource: Int
    get() =
        when (this) {
            BackupRestoreManager.RestoreStage.READING_BACKUP -> R.string.restore_stage_reading_backup
            BackupRestoreManager.RestoreStage.READING_SETTINGS -> R.string.restore_stage_reading_settings
            BackupRestoreManager.RestoreStage.VALIDATING_DATABASE -> R.string.restore_stage_validating_database
            BackupRestoreManager.RestoreStage.CONVERTING_DATABASE -> R.string.restore_stage_converting_database
            BackupRestoreManager.RestoreStage.STOPPING_APP -> R.string.restore_stage_stopping_app
            BackupRestoreManager.RestoreStage.INSTALLING_DATABASE -> R.string.restore_stage_installing_database
            BackupRestoreManager.RestoreStage.VERIFYING_DATABASE -> R.string.restore_stage_verifying_database
            BackupRestoreManager.RestoreStage.APPLYING_SETTINGS -> R.string.restore_stage_applying_settings
            BackupRestoreManager.RestoreStage.RESTARTING_APP -> R.string.restore_stage_restarting_app
        }

private fun Context.getDisplayName(uri: Uri): String? {
    if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) cursor.getString(index) else cursor.getString(0)
                } else {
                    null
                }
            }
        }.getOrNull()?.let { return it }
    }
    return uri.lastPathSegment?.substringAfterLast('/')
}
