/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.utils

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun ShowOffsetDialog(
    initialOffsetMs: Int,
    onOffsetChange: (Int) -> Unit,
    onValidityChange: (Boolean) -> Unit = {},
) {
    var lyricsOffset by rememberSaveable(initialOffsetMs) { mutableIntStateOf(initialOffsetMs.coerceIn(-3000, 3000)) }
    var textFieldValue by rememberSaveable(initialOffsetMs) { mutableStateOf(initialOffsetMs.toString()) }
    val parsedOffset = textFieldValue.toIntOrNull()
    val inputError =
        when {
            parsedOffset == null -> stringResource(R.string.lyrics_offset_invalid_format)
            parsedOffset !in -3000..3000 -> stringResource(R.string.lyrics_offset_out_of_range)
            else -> null
        }

    LaunchedEffect(inputError) {
        onValidityChange(inputError == null)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Icon(
            imageVector = MetrolistIcons.Default.Speed,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.lyrics_offset),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            TextField(
                value = textFieldValue,
                onValueChange = { newText ->
                    textFieldValue = newText
                    newText.toIntOrNull()?.takeIf { it in -3000..3000 }?.let {
                        lyricsOffset = it
                        onOffsetChange(it)
                    }
                },
                isError = inputError != null,
                supportingText =
                    inputError?.let { error ->
                        {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    },
                singleLine = true,
                textStyle =
                    MaterialTheme.typography.displaySmall.copy(
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                    ),
                modifier = Modifier.widthIn(min = 120.dp, max = 160.dp),
                colors =
                    TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                        unfocusedIndicatorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        disabledIndicatorColor = Color.Transparent,
                        errorIndicatorColor = MaterialTheme.colorScheme.error,
                    ),
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = stringResource(R.string.ms_unit),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )

            if (lyricsOffset != 0) {
                Spacer(Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        lyricsOffset = 0
                        textFieldValue = "0"
                        onOffsetChange(0)
                    },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.Refresh,
                        tint = MaterialTheme.colorScheme.primary,
                        contentDescription = stringResource(R.string.reset),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(
                onClick = {
                    lyricsOffset = (lyricsOffset - 50).coerceIn(-3000, 3000)
                    textFieldValue = lyricsOffset.toString()
                    onOffsetChange(lyricsOffset)
                },
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.Remove,
                    contentDescription = stringResource(R.string.decrease),
                )
            }

            Slider(
                value = lyricsOffset.toFloat(),
                onValueChange = { newValue ->
                    val rounded = (newValue / 100).toInt() * 100
                    lyricsOffset = rounded
                    textFieldValue = rounded.toString()
                    onOffsetChange(rounded)
                },
                valueRange = -3000f..3000f,
                steps = 59,
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = {
                    lyricsOffset = (lyricsOffset + 50).coerceIn(-3000, 3000)
                    textFieldValue = lyricsOffset.toString()
                    onOffsetChange(lyricsOffset)
                },
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.Add,
                    contentDescription = stringResource(R.string.increase),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
        ) {
            Text(
                text = stringResource(R.string.offset_ms, -3000),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.offset_ms, 3000),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
