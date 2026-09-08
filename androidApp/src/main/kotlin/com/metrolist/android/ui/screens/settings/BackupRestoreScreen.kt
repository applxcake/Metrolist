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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.metrolist.android.playlistimport.AndroidPlaylistImportNotifier
import com.metrolist.android.playlistimport.AppleMusicLoginScreen
import com.metrolist.android.playlistimport.DeezerLoginScreen
import com.metrolist.android.playlistimport.TidalLoginScreen
import com.metrolist.android.playlistimport.readCsv
import com.metrolist.android.spotifyimport.SpotifyLoginScreen
import com.metrolist.android.spotifyimport.SpotifyPlaylistPickerSheet
import com.metrolist.android.spotifyimport.SpotifyPlaylistPreviewSheet
import com.metrolist.android.spotifyimport.createAndroidSpotifyImportManager
import com.metrolist.shared.amazonmusicimport.AmazonMusicImportManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.deezerimport.DeezerImportManager
import com.metrolist.shared.playlistimport.AppleMusicPlaylistImporter
import com.metrolist.shared.playlistimport.ImportErrorKey
import com.metrolist.shared.playlistimport.ImportException
import com.metrolist.shared.playlistimport.ImportProgressState
import com.metrolist.shared.playlistimport.ImportedPlaylistData
import com.metrolist.shared.playlistimport.PlaylistImportManager
import com.metrolist.shared.playlistimport.PlaylistImportProgressCard
import com.metrolist.shared.playlistimport.PlaylistImportStatusManager
import com.metrolist.shared.playlistimport.UnifiedPlaylistImporter
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.tidalimport.TidalImportManager
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
        ImportErrorKey.Generic -> resources.getString(R.string.import_error_generic)
        null -> throwable?.message ?: resources.getString(R.string.import_error_unsupported_link)
    }
}

@Composable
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
    val spotifyImportManager = remember { createAndroidSpotifyImportManager() }

    val playlists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists = remember(playlists) { playlists.filter { it.isEditable } }

    var isBusy by remember { mutableStateOf(false) }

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

    var currentImportJob by remember { mutableStateOf<Job?>(null) }
    var liveProgressState by remember { mutableStateOf<ImportProgressState>(ImportProgressState.Idle) }

    var pendingImportData by remember { mutableStateOf<ImportedPlaylistData?>(null) }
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

    DisposableEffect(spotifyImportManager) {
        onDispose(spotifyImportManager::close)
    }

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
                scope.launch {
                    isBusy = true
                    liveProgressState = ImportProgressState.FetchingMetadata("File")
                    val readResult = playlistImportManager.readCsv(context, uri)
                    isBusy = false
                    liveProgressState = ImportProgressState.Idle
                    readResult
                        .onSuccess { tracks ->
                            if (tracks.isEmpty()) {
                                errorDetails = resources.getString(R.string.import_error_empty_playlist) to emptyList()
                            } else {
                                val fullFileName = context.getDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/')
                                val baseName =
                                    fullFileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                                        ?: resources.getString(R.string.imported_playlist)
                                val extension = fullFileName?.substringAfterLast('.', "")?.uppercase()?.takeIf { it.isNotBlank() }
                                val source = if (extension != null) "File ($extension)" else "File"
                                customPlaylistTitle = baseName
                                pendingImportData =
                                    ImportedPlaylistData(
                                        title = baseName,
                                        tracks = tracks,
                                        source = source,
                                    )
                                showDestinationPicker = true
                            }
                        }.onFailure { err ->
                            errorDetails = resolveImportError(err, resources) to emptyList()
                        }
                }
            }
        }

    fun startUnifiedImport(
        data: ImportedPlaylistData,
        destination: PlaylistImportManager.Destination,
        ignoreDuplicate: Boolean = false,
    ) {
        val targetTitle = customPlaylistTitle.ifBlank { data.title }
        val job =
            applicationScope.launch(Dispatchers.Main.immediate) {
                isBusy = true
                try {
                    if (!ignoreDuplicate) {
                        val dup = UnifiedPlaylistImporter.checkForDuplicate(database, targetTitle, destination)
                        if (dup != null) {
                            duplicateWarning = dup
                            pendingDuplicateDestination = destination
                            isBusy = false
                            return@launch
                        }
                    }

                    AndroidPlaylistImportNotifier.showProgress(
                        context = context,
                        playlistTitle = targetTitle,
                        statusText = resources.getString(R.string.import_status_fetching_metadata),
                        current = 0,
                        total = data.tracks.size,
                    )

                    val result =
                        UnifiedPlaylistImporter.executeImport(
                            manager = playlistImportManager,
                            title = targetTitle,
                            tracks = data.tracks,
                            destination = destination,
                        ) { state ->
                            liveProgressState = state
                            PlaylistImportStatusManager.updateProgress(state)
                            when (state) {
                                is ImportProgressState.ResolvingTracks -> {
                                    val text =
                                        resources.getString(
                                            R.string.import_status_matching_tracks,
                                            state.resolved,
                                            state.total,
                                            state.currentTrackTitle,
                                        )
                                    AndroidPlaylistImportNotifier.showProgress(
                                        context = context,
                                        playlistTitle = targetTitle,
                                        statusText = text,
                                        current = state.resolved,
                                        total = state.total,
                                    )
                                }

                                is ImportProgressState.SavingToLibrary -> {
                                    val text =
                                        resources.getString(
                                            R.string.import_status_saving_tracks,
                                            state.saved,
                                            state.total,
                                        )
                                    AndroidPlaylistImportNotifier.showProgress(
                                        context = context,
                                        playlistTitle = targetTitle,
                                        statusText = text,
                                        current = state.saved,
                                        total = state.total,
                                    )
                                }

                                is ImportProgressState.Completed -> {
                                    AndroidPlaylistImportNotifier.showSuccess(
                                        context = context,
                                        playlistTitle = state.playlistTitle,
                                        importedCount = state.importedTracks,
                                        unimportedTracks = state.unresolvedTracks,
                                    )
                                }

                                is ImportProgressState.Failed -> {
                                    AndroidPlaylistImportNotifier.showFailure(
                                        context = context,
                                        playlistTitle = targetTitle,
                                        errorMessage = state.message,
                                    )
                                }

                                else -> {}
                            }
                        }

                    result
                        .onSuccess { completed ->
                            PlaylistImportStatusManager.complete(completed)
                            if (completed.unresolvedTracks.isNotEmpty()) {
                                errorDetails =
                                    resources.getString(
                                        R.string.import_error_details_summary,
                                        completed.unresolvedTracks.size,
                                    ) to completed.unresolvedTracks
                            }
                        }.onFailure { err ->
                            val failMsg = resolveImportError(err, resources)
                            PlaylistImportStatusManager.fail(ImportProgressState.Failed(failMsg, err))
                            errorDetails = failMsg to emptyList()
                        }
                } catch (e: CancellationException) {
                    AndroidPlaylistImportNotifier.cancelProgress(context)
                    PlaylistImportStatusManager.cancel()
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Playlist import failed")
                    val failMsg = resolveImportError(e, resources)
                    AndroidPlaylistImportNotifier.showFailure(
                        context = context,
                        playlistTitle = targetTitle,
                        errorMessage = failMsg,
                    )
                    PlaylistImportStatusManager.fail(ImportProgressState.Failed(failMsg, e))
                    errorDetails = failMsg to emptyList()
                } finally {
                    isBusy = false
                    liveProgressState = ImportProgressState.Idle
                }
            }
        currentImportJob = job
        PlaylistImportStatusManager.startImport(
            playlistTitle = targetTitle,
            source = data.source,
            job = job,
        )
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
        scope.launch {
            isBusy = true
            liveProgressState = ImportProgressState.FetchingMetadata("Spotify")
            try {
                val metas = spotifyImportManager.loadPlaylists()
                spotifyPlaylistMetas = metas
                selectedSpotifyPlaylistUris = emptySet()
                showSpotifyPlaylistPicker = true
            } catch (e: Exception) {
                Timber.e(e, "Failed to load Spotify playlists")
                errorDetails = resolveImportError(e, resources) to emptyList()
            } finally {
                isBusy = false
                liveProgressState = ImportProgressState.Idle
            }
        }
    }

    fun loadAppleMusicLibrary(token: String) {
        appleMusicUserToken = token
        scope.launch {
            isBusy = true
            liveProgressState = ImportProgressState.FetchingMetadata("Apple Music")
            try {
                val result = AppleMusicPlaylistImporter.loadUserPlaylists(token)
                val metas = result.getOrThrow()
                appleMusicPlaylistMetas = metas
                selectedAppleMusicPlaylistUris = emptySet()
                showAppleMusicPlaylistPicker = true
            } catch (e: Exception) {
                Timber.e(e, "Failed to load Apple Music playlists")
                errorDetails = resolveImportError(e, resources) to emptyList()
            } finally {
                isBusy = false
                liveProgressState = ImportProgressState.Idle
            }
        }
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

        scope.launch {
            isBusy = true
            val initialSource = UnifiedPlaylistImporter.detectSource(trimmed).name.replace('_', ' ')
            val guessedTitle =
                trimmed
                    .substringAfterLast('/')
                    .substringBefore('?')
                    .take(30)
                    .ifBlank { resources.getString(R.string.playlist) }
            PlaylistImportStatusManager.startImport(
                playlistTitle = guessedTitle,
                source = initialSource,
            )
            liveProgressState = ImportProgressState.FetchingMetadata(initialSource)
            try {
                val ytId = PlaylistImportManager.parsePlaylistId(trimmed)
                if (ytId != null && (trimmed.contains("youtube.com") || trimmed.contains("youtu.be"))) {
                    PlaylistImportStatusManager.updateProgress(ImportProgressState.FetchingMetadata("YouTube Music"))
                    val ytResult = playlistImportManager.loadYouTubePlaylist(trimmed)
                    ytResult
                        .onSuccess { (title, songs) ->
                            customPlaylistTitle = title
                            val tracks =
                                songs.map {
                                    PlaylistImportManager.CsvTrack(
                                        it.title,
                                        it.artists.joinToString { a -> a.name },
                                        it.id,
                                    )
                                }
                            pendingImportData =
                                ImportedPlaylistData(
                                    title = title,
                                    tracks = tracks,
                                    source = "YouTube Music",
                                )
                            showDestinationPicker = true
                        }.onFailure { err ->
                            val msg = resolveImportError(err, resources)
                            PlaylistImportStatusManager.fail(ImportProgressState.Failed(msg, err))
                            errorDetails = msg to emptyList()
                        }
                } else {
                    val parsedResult =
                        UnifiedPlaylistImporter.parseFromInput(trimmed) { loaded, total ->
                            val state = ImportProgressState.LoadingTracks(initialSource, loaded, total)
                            liveProgressState = state
                            PlaylistImportStatusManager.updateProgress(state)
                        }
                    parsedResult
                        .onSuccess { data ->
                            customPlaylistTitle = data.title
                            pendingImportData = data
                            showDestinationPicker = true
                        }.onFailure { err ->
                            val msg = resolveImportError(err, resources)
                            PlaylistImportStatusManager.fail(ImportProgressState.Failed(msg, err))
                            errorDetails = msg to emptyList()
                        }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to parse playlist from input")
                if (e !is CancellationException) {
                    val msg = resolveImportError(e, resources)
                    PlaylistImportStatusManager.fail(ImportProgressState.Failed(msg, e))
                    errorDetails = msg to emptyList()
                }
            } finally {
                isBusy = false
                liveProgressState = ImportProgressState.Idle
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
                            PlaylistImportStatusManager.dismiss()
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
            onDismissRequest = { errorDetails = null },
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
                Button(onClick = { errorDetails = null }) {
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
                    scope.launch {
                        try {
                            spotifyImportManager.authenticate(cookie)
                            showSpotifyLogin = false
                            loadSpotifyLibrary()
                        } catch (e: Exception) {
                            Timber.e(e, "Spotify login error")
                            spotifyAuthenticationError = e.message ?: resources.getString(R.string.spotify_import_error_sign_in_failed)
                        } finally {
                            isSpotifyAuthenticating = false
                        }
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
                    scope.launch {
                        isBusy = true
                        liveProgressState = ImportProgressState.FetchingMetadata("Spotify")
                        try {
                            val selectedMetas = metas.filter { it.uri in selectedSpotifyPlaylistUris }
                            val loadResult =
                                spotifyImportManager.loadPlaylistsForImport(
                                    playlists = selectedMetas,
                                    onTrackProgress = { _, _, loaded, tracksTot ->
                                        liveProgressState = ImportProgressState.LoadingTracks("Spotify", loaded, tracksTot)
                                    },
                                )
                            loadedSpotifyPlaylists = loadResult.playlists
                            previewSelectedUri = loadResult.playlists.firstOrNull()?.uri
                            showSpotifyPreviewSheet = true
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to load Spotify tracks")
                            errorDetails = (e.message ?: resources.getString(R.string.spotify_import_error_load_playlists)) to emptyList()
                        } finally {
                            isBusy = false
                            liveProgressState = ImportProgressState.Idle
                        }
                    }
                },
                onDismiss = { showSpotifyPlaylistPicker = false },
            )
        }
    }

    loadedSpotifyPlaylists?.let { loaded ->
        if (showSpotifyPreviewSheet) {
            SpotifyPlaylistPreviewSheet(
                playlists = loaded,
                selectedPlaylistUri = previewSelectedUri,
                onPlaylistSelected = { previewSelectedUri = it },
                onBack = { showSpotifyPreviewSheet = false },
                onContinue = {
                    showSpotifyPreviewSheet = false
                    val allTracks =
                        loaded.flatMap { pl ->
                            pl.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                        }
                    val spotifyDefaultName = resources.getString(R.string.import_provider_spotify)
                    val name = if (loaded.size == 1) loaded.first().name else spotifyDefaultName
                    customPlaylistTitle = name
                    pendingImportData =
                        ImportedPlaylistData(
                            title = name,
                            tracks = allTracks,
                            source = "Spotify",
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
                    scope.launch {
                        isBusy = true
                        liveProgressState = ImportProgressState.FetchingMetadata("Apple Music")
                        try {
                            val selectedMetas = metas.filter { it.uri in selectedAppleMusicPlaylistUris }
                            val loaded = mutableListOf<SpotifyImportManager.LoadedPlaylist>()
                            selectedMetas.forEachIndexed { index, meta ->
                                liveProgressState = ImportProgressState.LoadingTracks("Apple Music", index + 1, selectedMetas.size)
                                val tracksRes =
                                    AppleMusicPlaylistImporter.loadUserPlaylistTracks(
                                        userToken = token,
                                        playlistUriOrId = meta.uri,
                                        playlistName = meta.name,
                                        onProgress = { current, total ->
                                            liveProgressState = ImportProgressState.LoadingTracks("Apple Music", current, total ?: 0)
                                        },
                                    )
                                val importedData = tracksRes.getOrThrow()
                                loaded.add(
                                    SpotifyImportManager.LoadedPlaylist(
                                        uri = meta.uri,
                                        name = meta.name,
                                        image = meta.image,
                                        tracks = importedData.tracks.map { SpotifyImportManager.ImportTrack(it.title, it.artist) },
                                        reachedTrackLimit = false,
                                    ),
                                )
                            }
                            loadedAppleMusicPlaylists = loaded
                            appleMusicPreviewSelectedUri = loaded.firstOrNull()?.uri
                            showAppleMusicPreviewSheet = true
                        } catch (e: Exception) {
                            Timber.e(e, "Failed to load Apple Music tracks")
                            errorDetails = resolveImportError(e, resources) to emptyList()
                        } finally {
                            isBusy = false
                            liveProgressState = ImportProgressState.Idle
                        }
                    }
                },
                onDismiss = { showAppleMusicPlaylistPicker = false },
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
                onBack = { showAppleMusicPreviewSheet = false },
                onContinue = {
                    showAppleMusicPreviewSheet = false
                    val allTracks =
                        loaded.flatMap { pl ->
                            pl.tracks.map { PlaylistImportManager.CsvTrack(it.title, it.artist, null) }
                        }
                    val name = if (loaded.size == 1) loaded.first().name else appleMusicDefaultName
                    customPlaylistTitle = name
                    pendingImportData =
                        ImportedPlaylistData(
                            title = name,
                            tracks = allTracks,
                            source = "Apple Music",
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
                    scope.launch {
                        try {
                            val deezerManager = DeezerImportManager()
                            deezerManager.authenticate(arl)
                            val playlists = deezerManager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val allTracks = mutableListOf<PlaylistImportManager.CsvTrack>()
                            for (playlist in playlists.filter { it.id != "liked" }) {
                                val data = deezerManager.loadPlaylist(playlist)
                                allTracks.addAll(data.tracks)
                            }
                            val name = resources.getString(R.string.import_provider_deezer)
                            customPlaylistTitle = name
                            pendingImportData =
                                ImportedPlaylistData(
                                    title = name,
                                    tracks = allTracks,
                                    source = "Deezer",
                                )
                            showDeezerLogin = false
                            showDestinationPicker = true
                        } catch (e: Exception) {
                            Timber.e(e, "Deezer import error")
                            deezerAuthenticationError = e.message ?: resources.getString(R.string.deezer_login_failed)
                        } finally {
                            isDeezerAuthenticating = false
                        }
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
                    scope.launch {
                        try {
                            val tidalManager = TidalImportManager()
                            tidalManager.authenticate(sid, uid)
                            val playlists = tidalManager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val allTracks = mutableListOf<PlaylistImportManager.CsvTrack>()
                            for (playlist in playlists.filter { it.id != "favorites" }) {
                                val data = tidalManager.loadPlaylist(playlist)
                                allTracks.addAll(data.tracks)
                            }
                            val name = resources.getString(R.string.import_provider_tidal)
                            customPlaylistTitle = name
                            pendingImportData =
                                ImportedPlaylistData(
                                    title = name,
                                    tracks = allTracks,
                                    source = "Tidal",
                                )
                            showTidalLogin = false
                            showDestinationPicker = true
                        } catch (e: Exception) {
                            Timber.e(e, "Tidal import error")
                            tidalAuthenticationError = e.message ?: resources.getString(R.string.tidal_login_failed)
                        } finally {
                            isTidalAuthenticating = false
                        }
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
                    scope.launch {
                        try {
                            val amazonManager = AmazonMusicImportManager()
                            amazonManager.authenticate(cookies)
                            val playlists = amazonManager.loadPlaylists(likedSongsName = resources.getString(R.string.liked_songs))
                            val allTracks = mutableListOf<PlaylistImportManager.CsvTrack>()
                            for (playlist in playlists.filter { it.id != "liked" }) {
                                val data = amazonManager.loadPlaylist(playlist)
                                allTracks.addAll(data.tracks)
                            }
                            val name = resources.getString(R.string.import_provider_amazon)
                            customPlaylistTitle = name
                            pendingImportData =
                                ImportedPlaylistData(
                                    title = name,
                                    tracks = allTracks,
                                    source = "Amazon Music",
                                )
                            showAmazonLogin = false
                            showDestinationPicker = true
                        } catch (e: Exception) {
                            Timber.e(e, "Amazon Music import error")
                            amazonAuthenticationError = e.message ?: resources.getString(R.string.amazon_music_login_failed)
                        } finally {
                            isAmazonAuthenticating = false
                        }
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
                        enabled = !isBusy,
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
                        enabled = !isBusy,
                        onClick = { runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } },
                    ),
                ),
        )

        PlaylistImportProgressCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )

        SettingsSubScreenGroup(
            title = stringResource(R.string.playlist_imports_title),
            description = stringResource(R.string.playlist_imports_description),
            items =
                listOf(
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_spotify),
                        description = stringResource(R.string.import_provider_spotify_desc),
                        enabled = !isBusy,
                        onClick = {
                            spotifyInputUrl = ""
                            showSpotifyProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_apple_music),
                        description = stringResource(R.string.import_provider_apple_music_desc),
                        enabled = !isBusy,
                        onClick = {
                            appleMusicInputUrl = ""
                            showAppleMusicProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_youtube),
                        description = stringResource(R.string.import_provider_youtube_desc),
                        enabled = !isBusy,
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
                        enabled = !isBusy,
                        onClick = {
                            deezerInputUrl = ""
                            showDeezerProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_tidal),
                        description = stringResource(R.string.import_provider_tidal_desc),
                        enabled = !isBusy,
                        onClick = {
                            tidalInputUrl = ""
                            showTidalProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_amazon),
                        description = stringResource(R.string.import_provider_amazon_desc),
                        enabled = !isBusy,
                        onClick = {
                            amazonInputUrl = ""
                            showAmazonProviderDialog = true
                        },
                    ),
                    SettingsSubScreenItem(
                        title = stringResource(R.string.import_provider_file),
                        description = stringResource(R.string.import_provider_file_desc),
                        enabled = !isBusy,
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
