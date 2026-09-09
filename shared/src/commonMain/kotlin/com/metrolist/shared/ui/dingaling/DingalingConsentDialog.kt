package com.metrolist.shared.ui.dingaling

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.metrolist.shared.api.dingaling.DingalingClient
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.brand_dingaling
import com.metrolist.shared.generated.resources.copy_code
import com.metrolist.shared.generated.resources.dingaling_accept
import com.metrolist.shared.generated.resources.dingaling_account_body
import com.metrolist.shared.generated.resources.dingaling_balance
import com.metrolist.shared.generated.resources.dingaling_consent_body
import com.metrolist.shared.generated.resources.dingaling_consent_title
import com.metrolist.shared.generated.resources.dingaling_decline
import com.metrolist.shared.generated.resources.dingaling_entitled
import com.metrolist.shared.generated.resources.dingaling_github_code
import com.metrolist.shared.generated.resources.dingaling_not_entitled
import com.metrolist.shared.generated.resources.dingaling_open_github
import com.metrolist.shared.generated.resources.dingaling_resume_sharing
import com.metrolist.shared.generated.resources.dingaling_sign_in
import com.metrolist.shared.generated.resources.dingaling_sign_in_failed
import com.metrolist.shared.generated.resources.dingaling_signed_in_as
import com.metrolist.shared.generated.resources.dingaling_stop_sharing
import com.metrolist.shared.generated.resources.dismiss
import com.metrolist.shared.generated.resources.logout
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Suppress("DEPRECATION", "FunctionName")
@Composable
fun DingalingConsentDialog(client: DingalingClient = koinInject()) {
    val state by client.state.collectAsState()
    val auth by client.auth.collectAsState()
    val requested by client.dialogRequested.collectAsState()
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val consentNeeded = state.consent == "UNKNOWN"
    if (!consentNeeded && !requested) return

    if (consentNeeded) {
        AlertDialog(
            onDismissRequest = client::declineSharing,
            title = { Text(stringResource(Res.string.dingaling_consent_title)) },
            text = { Text(stringResource(Res.string.dingaling_consent_body)) },
            confirmButton = {
                TextButton(onClick = client::acceptSharing) {
                    Text(stringResource(Res.string.dingaling_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = client::declineSharing) {
                    Text(stringResource(Res.string.dingaling_decline))
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = client::dismissDialog,
        title = { Text(stringResource(Res.string.brand_dingaling)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val account = state.account
                if (account == null) {
                    Text(stringResource(Res.string.dingaling_account_body))
                    if (auth.userCode.isNotBlank()) {
                        Text(
                            stringResource(Res.string.dingaling_github_code, auth.userCode),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(auth.userCode)) }) {
                                Text(stringResource(Res.string.copy_code))
                            }
                            TextButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(auth.userCode))
                                    uriHandler.openUri(auth.verificationUri)
                                },
                            ) {
                                Text(stringResource(Res.string.dingaling_open_github))
                            }
                        }
                    }
                } else {
                    Text(stringResource(Res.string.dingaling_signed_in_as, account.login))
                    Text(
                        stringResource(
                            if (account.entitled) Res.string.dingaling_entitled else Res.string.dingaling_not_entitled,
                        ),
                    )
                    Text(stringResource(Res.string.dingaling_balance, formatMicroUsd(account.balanceMicroUsd)))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(onClick = { if (state.sharing) client.stopSharing() else client.acceptSharing() }) {
                            Text(
                                stringResource(
                                    if (state.sharing) Res.string.dingaling_stop_sharing else Res.string.dingaling_resume_sharing,
                                ),
                            )
                        }
                        TextButton(onClick = client::logout) { Text(stringResource(Res.string.logout)) }
                    }
                }
                if (state.error) {
                    Text(stringResource(Res.string.dingaling_sign_in_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (state.account == null) {
                TextButton(onClick = client::beginSignIn, enabled = !auth.waiting) {
                    Text(stringResource(Res.string.dingaling_sign_in))
                }
            } else {
                TextButton(onClick = client::dismissDialog) { Text(stringResource(Res.string.dismiss)) }
            }
        },
        dismissButton = {
            if (state.account == null) {
                TextButton(onClick = client::dismissDialog) { Text(stringResource(Res.string.dismiss)) }
            }
        },
    )
}

private fun formatMicroUsd(value: Long): String {
    val whole = value / 1_000_000
    val fraction =
        (value % 1_000_000)
            .toString()
            .padStart(6, '0')
            .trimEnd('0')
            .padEnd(2, '0')
    return "$$whole.$fraction"
}
