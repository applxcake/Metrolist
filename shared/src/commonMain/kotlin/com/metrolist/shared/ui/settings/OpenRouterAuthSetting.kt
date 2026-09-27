@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.*
import com.metrolist.shared.settings.Settings
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OpenRouterAuthSetting() {
    val settings = Settings.shared
    val controller = remember { OpenRouterAuthController(settings) }
    var code by remember { mutableStateOf("") }
    val connected = settings.lyricsOpenRouterOAuthKey.isNotBlank()
    DisposableEffect(controller) { onDispose { controller.dispose() } }
    LaunchedEffect(controller.awaitingCode) {
        if (!controller.awaitingCode) code = ""
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(if (connected) Res.string.configured else Res.string.discord_disconnected))
        if (controller.failed) Text(stringResource(Res.string.scrobble_connection_failed), color = MaterialTheme.colorScheme.error)
        if (controller.busy) Text(stringResource(Res.string.discord_authorizing))
        if (controller.awaitingCode) {
            Text(stringResource(Res.string.openrouter_auth_instruction))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text(stringResource(Res.string.openrouter_auth_code)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                enabled = !controller.busy,
                modifier = Modifier.fillMaxWidth(),
            )
            Row {
                TextButton(onClick = { controller.exchange(code) }, enabled = !controller.busy && code.isNotBlank()) {
                    Text(stringResource(Res.string.complete_sign_in))
                }
                TextButton(onClick = { controller.cancel() }, enabled = !controller.busy) { Text(stringResource(Res.string.cancel)) }
            }
        } else {
            TextButton(onClick = { if (connected) controller.disconnect() else controller.start() }) {
                Text(stringResource(if (connected) Res.string.disconnect_cast else Res.string.sign_in))
            }
        }
    }
}
