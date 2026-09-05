package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource as composeStringResource

@Composable
actual fun stringResource(
    resource: StringResource,
    vararg formatArgs: Any,
): String = composeStringResource(resource, *formatArgs)
