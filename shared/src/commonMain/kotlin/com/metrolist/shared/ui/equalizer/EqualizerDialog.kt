/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.equalizer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.equalizer.AutoEqCatalog
import com.metrolist.shared.equalizer.AutoEqEntry
import com.metrolist.shared.equalizer.AutoEqModel
import com.metrolist.shared.equalizer.EqualizerProfiles
import com.metrolist.shared.equalizer.searchAutoEqModels
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.eq_disabled
import com.metrolist.shared.generated.resources.eq_wizard
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.equalizer_autoeq_unavailable
import com.metrolist.shared.generated.resources.equalizer_invalid_profile
import com.metrolist.shared.generated.resources.equalizer_profile_count
import com.metrolist.shared.generated.resources.import_from_file
import com.metrolist.shared.generated.resources.import_profile
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.no_profiles
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.system_equalizer
import com.metrolist.shared.generated.resources.wizard_multiple_variants
import com.metrolist.shared.generated.resources.wizard_no_models
import com.metrolist.shared.ui.components.BasicAlertDialog
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * @param onOpenSystemEqualizer null where the platform has no system equalizer.
 * @param rememberProfilePicker returns a launcher for the platform file picker that hands back the file name and text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerDialog(
    onDismiss: () -> Unit,
    onOpenSystemEqualizer: (() -> Unit)?,
    rememberProfilePicker: @Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit,
) {
    var searchingAutoEq by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<StringResource?>(null) }
    val pickFile =
        rememberProfilePicker { fileName, content ->
            importError =
                runCatching { EqualizerProfiles.importText(fileName, content) }.fold({ null }, { Res.string.equalizer_invalid_profile })
        }
    // The platform default width wraps the two buttons and truncates names on 360dp phones.
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 24.dp).widthIn(max = 560.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            AnimatedContent(
                targetState = searchingAutoEq,
                transitionSpec = {
                    val direction = if (targetState) 1 else -1
                    (slideInHorizontally { direction * it / 6 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -direction * it / 6 } + fadeOut())
                },
            ) { autoEq ->
                if (autoEq) {
                    AutoEqPage(onBack = { searchingAutoEq = false }, onDismiss = onDismiss)
                } else {
                    ProfilesPage(
                        error = importError,
                        onOpenSystemEqualizer = onOpenSystemEqualizer,
                        onImportFile = {
                            importError = null
                            pickFile()
                        },
                        onSearchAutoEq = {
                            importError = null
                            searchingAutoEq = true
                        },
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilesPage(
    error: StringResource?,
    onOpenSystemEqualizer: (() -> Unit)?,
    onImportFile: () -> Unit,
    onSearchAutoEq: () -> Unit,
    onDismiss: () -> Unit,
) {
    val profiles = EqualizerProfiles.profiles
    val activeId = EqualizerProfiles.activeProfileId
    Column(Modifier.padding(vertical = 24.dp)) {
        DialogHeader(
            title = stringResource(Res.string.equalizer),
            subtitle = pluralStringResource(Res.plurals.equalizer_profile_count, profiles.size, profiles.size),
            onBack = null,
            onDismiss = onDismiss,
        )
        if (profiles.isEmpty()) {
            EmptyProfiles()
        } else {
            LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 360.dp)) {
                item {
                    ProfileRow(
                        stringResource(Res.string.eq_disabled),
                        activeId == null,
                        { EqualizerProfiles.setActive(null) },
                        onDelete = null,
                    )
                }
                items(profiles, key = { it.id }) { profile ->
                    ProfileRow(
                        name = profile.name,
                        selected = profile.id == activeId,
                        onSelect = { EqualizerProfiles.setActive(profile.id) },
                        onDelete = { EqualizerProfiles.delete(profile.id) },
                    )
                }
            }
        }
        error?.let {
            Text(
                stringResource(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            onOpenSystemEqualizer?.let {
                FilledTonalButton(onClick = it, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.system_equalizer)) }
            }
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                Button(onClick = { menuOpen = true }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.import_profile)) }
                DropdownMenuPopup(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.eq_wizard)) },
                            leadingIcon = { Icon(MetrolistIcons.Outlined.Headphones, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onSearchAutoEq()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.import_from_file)) },
                            leadingIcon = { Icon(MetrolistIcons.Outlined.UploadFile, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onImportFile()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileRow(
    name: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
        )
        if (onDelete == null) {
            Spacer(Modifier.size(48.dp))
        } else {
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                IconButton(onClick = { menuOpen = true }, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.Outlined.MoreVert, contentDescription = stringResource(Res.string.more_options))
                }
                DropdownMenuPopup(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.delete)) },
                            leadingIcon = { Icon(MetrolistIcons.Outlined.Delete, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmptyProfiles() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(
                        144.dp,
                    ).background(MaterialTheme.colorScheme.secondaryContainer, MaterialShapes.Cookie12Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                MetrolistIcons.Filled.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Text(
            stringResource(Res.string.no_profiles),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AutoEqPage(
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    var models by remember { mutableStateOf<List<AutoEqModel>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var model by remember { mutableStateOf<AutoEqModel?>(null) }
    var loadingEntry by remember { mutableStateOf<AutoEqEntry?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(attempt) {
        failed = false
        try {
            models = AutoEqCatalog.models()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val results = remember(models, query) { models?.let { searchAutoEqModels(it, query) } }
    val goBack = { if (model != null) model = null else onBack() }
    NavigationBackHandler(onBack = goBack)

    fun add(entry: AutoEqEntry) {
        if (loadingEntry != null) return
        loadingEntry = entry
        failed = false
        scope.launch {
            try {
                val profile = AutoEqCatalog.load(entry)
                val nameTaken = EqualizerProfiles.profiles.any { it.name == profile.name && it.id != profile.id }
                EqualizerProfiles.add(if (nameTaken) profile.copy(name = "${profile.name} · ${entry.source}") else profile)
                onBack()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loadingEntry = null
            }
        }
    }

    Column(Modifier.padding(vertical = 24.dp)) {
        val shownModel = model
        DialogHeader(
            title = shownModel?.name ?: stringResource(Res.string.eq_wizard),
            subtitle =
                (shownModel?.entries?.size ?: models?.sumOf { it.entries.size })?.let {
                    pluralStringResource(Res.plurals.equalizer_profile_count, it, it)
                },
            onBack = goBack,
            onDismiss = onDismiss,
        )
        if (shownModel == null) {
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                enabled = models != null,
                placeholder = { Text(stringResource(Res.string.search)) },
                leadingIcon = { Icon(MetrolistIcons.Outlined.Search, contentDescription = null) },
                trailingIcon =
                    if (query.isEmpty()) {
                        null
                    } else {
                        {
                            IconButton(onClick = { query = "" }, shapes = IconButtonDefaults.shapes()) {
                                Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.close))
                            }
                        }
                    },
                shape = CircleShape,
                colors =
                    TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(360.dp)) {
            when {
                models == null && failed -> {
                    AutoEqError(onRetry = { attempt++ })
                }

                results == null -> {
                    SkeletonRows()
                }

                shownModel != null -> {
                    LazyColumn(Modifier.padding(top = 8.dp)) {
                        items(shownModel.entries, key = { it.path }) { entry ->
                            // The header already names the model, so lead with who measured it.
                            val variant =
                                entry.name
                                    .removePrefix(shownModel.name)
                                    .trim()
                                    .removeSurrounding("(", ")")
                            AutoEqRow(
                                title = entry.source,
                                supporting = listOfNotNull(variant.ifEmpty { null }, entry.rig).joinToString(" · ").ifEmpty { null },
                                loading = loadingEntry == entry,
                                showChevron = false,
                            ) { add(entry) }
                        }
                    }
                }

                results.isEmpty() -> {
                    Text(
                        stringResource(Res.string.wizard_no_models),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    LazyColumn {
                        items(results, key = { it.name }) { item ->
                            val single = item.entries.singleOrNull()
                            AutoEqRow(
                                title = item.name,
                                supporting = single?.describe() ?: stringResource(Res.string.wizard_multiple_variants),
                                loading = single != null && loadingEntry == single,
                                showChevron = single == null,
                            ) { if (single != null) add(single) else model = item }
                        }
                    }
                }
            }
        }
        if (failed && models != null) {
            Text(
                stringResource(Res.string.equalizer_autoeq_unavailable),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
        }
    }
}

private fun AutoEqEntry.describe() = listOfNotNull(source, rig).joinToString(" · ")

@Composable
private fun AutoEqRow(
    title: String,
    supporting: String?,
    loading: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = supporting?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        trailingContent =
            when {
                loading -> {
                    { LoadingIndicator(Modifier.size(24.dp)) }
                }

                showChevron -> {
                    { Icon(MetrolistIcons.Outlined.ChevronRight, contentDescription = null) }
                }

                else -> {
                    null
                }
            },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
    ) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun SkeletonRows() {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        repeat(5) { index ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(0.45f + (index % 3) * 0.15f).height(16.dp).background(color, MaterialTheme.shapes.extraSmall))
                Box(Modifier.fillMaxWidth(0.3f).height(12.dp).background(color, MaterialTheme.shapes.extraSmall))
            }
        }
    }
}

@Composable
private fun AutoEqError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(Res.string.equalizer_autoeq_unavailable),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.retry)) }
    }
}

@Composable
private fun DialogHeader(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = if (onBack == null) 24.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let {
            IconButton(onClick = it, shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
        }
        Column(Modifier.weight(1f).padding(start = if (onBack == null) 0.dp else 4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
            Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.close))
        }
    }
}
