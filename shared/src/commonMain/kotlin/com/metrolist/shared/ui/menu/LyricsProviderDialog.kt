package com.metrolist.shared.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_lyrics
import com.metrolist.shared.generated.resources.lyrics_providers_loading
import com.metrolist.shared.generated.resources.lyrics_timing_line_synced
import com.metrolist.shared.generated.resources.lyrics_timing_unsynced
import com.metrolist.shared.generated.resources.lyrics_timing_word_synced
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.Material3MenuGroup
import com.metrolist.shared.ui.components.Material3MenuItemData
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LyricsProviderDialog(
    results: List<LyricsProviderResult>,
    isLoading: Boolean,
    noResultsText: String,
    onDismiss: () -> Unit,
    onSelect: (LyricsProviderResult) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.choose_lyrics)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isLoading) {
                    val loadingLabel = stringResource(Res.string.lyrics_providers_loading)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ContainedLoadingIndicator(label = loadingLabel)
                        Text(loadingLabel, modifier = Modifier.weight(1f))
                    }
                }
                if (results.isNotEmpty()) {
                    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
                    Material3MenuGroup(
                        items =
                            results.map { result ->
                                Material3MenuItemData(
                                    title = { Text(result.providerName) },
                                    description = {
                                        Text(
                                            stringResource(
                                                when (result.timingKind) {
                                                    LyricsTimingKind.UNSYNCED -> Res.string.lyrics_timing_unsynced
                                                    LyricsTimingKind.LINE_SYNCED -> Res.string.lyrics_timing_line_synced
                                                    LyricsTimingKind.WORD_SYNCED -> Res.string.lyrics_timing_word_synced
                                                },
                                            ),
                                        )
                                    },
                                    cardColors = colors,
                                    onClick = { onSelect(result) },
                                )
                            },
                    )
                } else if (!isLoading) {
                    Text(noResultsText)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
