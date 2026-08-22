package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource

@Composable
expect fun stringResource(
    resource: StringResource,
    vararg formatArgs: Any,
): String
