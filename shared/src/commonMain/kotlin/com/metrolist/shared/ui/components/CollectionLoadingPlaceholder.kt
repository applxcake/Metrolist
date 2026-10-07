package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.utils.rememberReduceVisualEffects
import com.valentinilk.shimmer.shimmer

@Composable
fun CollectionLoadingPlaceholder(
    thumbnail: String?,
    modifier: Modifier = Modifier,
) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val reduceVisualEffects = rememberReduceVisualEffects()
    val animate = !reduceVisualEffects && lifecycleState == Lifecycle.State.RESUMED
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .clearAndSetSemantics { }
            .then(if (animate) Modifier.shimmer() else Modifier),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(color),
        ) {
            if (thumbnail != null) AsyncImage(thumbnail, Modifier.fillMaxSize())
        }
        Spacer(Modifier.fillMaxWidth(0.7f).height(32.dp).background(color))
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(color),
        )
        if (!reduceVisualEffects) {
            repeat(6) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(color))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.fillMaxWidth().height(18.dp).background(color))
                        Spacer(Modifier.fillMaxWidth(0.6f).height(14.dp).background(color))
                    }
                }
            }
        }
    }
}
