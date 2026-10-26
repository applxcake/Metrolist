@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.update.GitHubRelease
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.updates_release_notes_title
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.rememberMarkdownState
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseNotesSheet(
    release: GitHubRelease,
    onDismiss: () -> Unit,
) {
    val linkedMentions = remember(release.body) { linkGitHubMentions(release.body.orEmpty()) }
    val markdownState by rememberMarkdownState(linkedMentions).state.collectAsState()
    // Measure the parsed notes before choosing the sheet's opening anchor.
    if (markdownState is State.Loading) return

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(Res.string.updates_release_notes_title, release.version),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            item { GitHubMarkdown(markdownState) }
            item {
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.close))
                }
            }
        }
    }
}

@Composable
fun GitHubMarkdown(
    content: String,
    modifier: Modifier = Modifier,
) {
    val linkedMentions = remember(content) { linkGitHubMentions(content) }
    val markdownState by rememberMarkdownState(linkedMentions).state.collectAsState()
    GitHubMarkdown(markdownState, modifier)
}

@Composable
private fun GitHubMarkdown(
    state: State,
    modifier: Modifier = Modifier,
) {
    Markdown(
        state = state,
        modifier = modifier.fillMaxWidth(),
        imageTransformer = Coil3ImageTransformerImpl,
        typography =
            markdownTypography(
                h1 = MaterialTheme.typography.headlineMedium,
                h2 = MaterialTheme.typography.headlineSmall,
                h3 = MaterialTheme.typography.titleLarge,
                h4 = MaterialTheme.typography.titleMedium,
                h5 = MaterialTheme.typography.titleSmall,
                h6 = MaterialTheme.typography.bodyLarge,
            ),
    )
}

private val GitHubMentionRegex = Regex("(?<![A-Za-z0-9_@])@([A-Za-z0-9](?:[A-Za-z0-9-]{0,38}))")

private fun linkGitHubMentions(markdown: String): String {
    var inFence = false
    return markdown.lineSequence().joinToString("\n") { line ->
        if (line.trimStart().startsWith("```")) {
            inFence = !inFence
            line
        } else if (inFence) {
            line
        } else {
            line
                .split('`')
                .mapIndexed { index, segment ->
                    if (index % 2 == 1) {
                        segment
                    } else {
                        segment.replace(GitHubMentionRegex) { match ->
                            val user = match.groupValues[1]
                            "[@$user](https://github.com/$user)"
                        }
                    }
                }.joinToString("`")
        }
    }
}
