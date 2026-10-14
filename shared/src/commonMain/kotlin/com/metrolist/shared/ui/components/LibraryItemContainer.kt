package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.ThumbnailCornerRadius
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.uiEnhanced
import org.jetbrains.compose.resources.stringResource

@Composable
fun LibraryItemContainer(
    isGridView: Boolean,
    onMenuClick: (() -> Unit)?,
    useLargeCorners: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Clip before the caller's click handling so the press ripple follows the cell's rounded corners.
    val shape =
        if (useLargeCorners) {
            RoundedCornerShape(20.dp)
        } else if (isGridView) {
            RoundedCornerShape(
                uiEnhanced(ThumbnailCornerRadius, 12.dp),
            )
        } else {
            RoundedCornerShape(uiEnhanced(8.dp, 12.dp))
        }
    Row(Modifier.clip(shape).then(modifier).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Grid captions sit flush with the cell bottom; keep descenders clear of the rounded clip.
        Box(Modifier.weight(1f).then(if (isGridView) Modifier.padding(bottom = 6.dp) else Modifier)) { content() }
        if (!isGridView && onMenuClick != null) {
            IconButton(onClick = onMenuClick, modifier = Modifier.width(60.dp).height(48.dp)) {
                Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(Res.string.more_options))
            }
        }
    }
}
