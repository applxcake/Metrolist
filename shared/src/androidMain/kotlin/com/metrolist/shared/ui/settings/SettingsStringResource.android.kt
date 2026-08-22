package com.metrolist.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import org.jetbrains.compose.resources.StringResource

@Composable
actual fun stringResource(
    resource: StringResource,
    vararg formatArgs: Any,
): String {
    val resources = LocalResources.current
    val packageName = AndroidContextProvider.applicationContext.packageName
    val resourceId =
        remember(resources, packageName, resource.key) {
            resources.getIdentifier(resource.key, "string", packageName)
        }
    require(resourceId != 0) { "Missing Android string resource: ${resource.key}" }
    return resources.getString(resourceId, *formatArgs)
}
