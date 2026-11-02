package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.uiEnhanced
import org.jetbrains.compose.resources.stringResource

/** Horizontal screen margin shared by the cover, title block and action row of every collection header. */
val CollectionHeaderHorizontalPadding = 12.dp

/** Corner shape of the cover in the compact album, playlist and auto playlist headers. */
fun collectionCoverShape(): RoundedCornerShape = RoundedCornerShape(uiEnhanced(8.dp, 28.dp))

/** One shared information-card radius for playlist and album headers. */
fun collectionInfoCardShape(): RoundedCornerShape = RoundedCornerShape(uiEnhanced(8.dp, 20.dp))

/** Rounded title and information card; artwork, actions and sorting share the outer margins. */
@Composable
fun CollectionInfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = collectionInfoCardShape(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

val CollectionHeaderNavigationWidth = CollectionHeaderHorizontalPadding + 48.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionHeaderNavigation(
    onBackClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.padding(start = CollectionHeaderHorizontalPadding, top = 16.dp).size(48.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
            }
        }
        Box(Modifier.weight(1f)) { content() }
    }
}
