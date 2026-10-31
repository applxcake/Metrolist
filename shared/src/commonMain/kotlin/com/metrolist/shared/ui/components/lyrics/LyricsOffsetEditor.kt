/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.lyrics_offset
import com.metrolist.shared.generated.resources.lyrics_offset_decrease
import com.metrolist.shared.generated.resources.lyrics_offset_increase
import com.metrolist.shared.generated.resources.milliseconds_unit
import com.metrolist.shared.generated.resources.reset
import org.jetbrains.compose.resources.stringResource

@Composable
fun LyricsOffsetEditor(
    offsetMs: Int,
    onOffsetChange: (Int) -> Unit,
    onDone: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    title: String = stringResource(Res.string.lyrics_offset),
) {
    var input by remember(offsetMs) { mutableStateOf(offsetMs.toString()) }
    val focusManager = LocalFocusManager.current

    fun setOffset(value: Int) {
        input = value.toString()
        onOffsetChange(value)
    }

    fun adjustOffset(delta: Int) {
        val value = input.toIntOrNull() ?: offsetMs
        setOffset((value.toLong() + delta).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt())
    }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = contentColor.copy(alpha = 0.25f))
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { setOffset(0) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.reset))
            }
            if (onDone != null) {
                TextButton(
                    onClick = {
                        focusManager.clearFocus()
                        onDone()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.done))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { adjustOffset(-50) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.lyrics_offset_decrease, 50))
            }
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    if (value.isEmpty() || value == "-" || value.removePrefix("-").all(Char::isDigit)) {
                        input = value
                        value.toIntOrNull()?.let(onOffsetChange)
                    }
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                isError = input.toIntOrNull() == null,
                suffix = { Text(stringResource(Res.string.milliseconds_unit)) },
                textStyle = MaterialTheme.typography.titleLarge.copy(color = contentColor, textAlign = TextAlign.End),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedTextColor = contentColor,
                        unfocusedTextColor = contentColor,
                        focusedSuffixColor = contentColor.copy(alpha = 0.7f),
                        unfocusedSuffixColor = contentColor.copy(alpha = 0.7f),
                        focusedBorderColor = contentColor.copy(alpha = 0.7f),
                        unfocusedBorderColor = contentColor.copy(alpha = 0.45f),
                    ),
            )
            TextButton(onClick = { adjustOffset(50) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.lyrics_offset_increase, 50))
            }
        }
    }
}
