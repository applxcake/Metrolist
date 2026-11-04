package com.metrolist.shared.ui.navigation

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.CollectionPreviews
import kotlin.math.abs
import kotlin.uuid.Uuid

val LocalAlbumArtworkSource = staticCompositionLocalOf<String?> { null }

class AlbumArtworkSource(
    private val album: AlbumItem,
    val token: String,
    private val navigate: () -> Unit,
) {
    fun select() {
        CollectionPreviews.record(album)
        navigate()
    }

    /** Draws and clips the artwork; the corner radius animates to the one of the album's other artwork. */
    @Composable
    fun modifier(cornerRadius: Dp): Modifier =
        Modifier.navigationPageSource(token).albumArtworkTransition(album.id, AlbumArtworkRole.Card, cornerRadius, token)
}

@Composable
fun rememberAlbumArtworkSource(
    item: YTItem,
    onClick: (() -> Unit)?,
): AlbumArtworkSource? {
    if (onClick == null || item !is AlbumItem ||
        navigationPattern(LocalNavigationRoute.current, Screen.Album(item.id)) != NavigationPattern.Expressive
    ) {
        return null
    }
    val token = remember(item.id) { Uuid.random().toString() }
    return AlbumArtworkSource(item, token, onClick)
}

enum class AlbumArtworkRole { Card, Header }

/**
 * Artwork in the overlay escapes its scrolling container, so a card cut off by a row's edge would land whole, over its
 * neighbours. The clip starts at the part of the card that is visible and opens with the distance from its resting place.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
private class ScrollContainerOverlayClip(
    private val overlay: NavOverlayCoordinates,
) : SharedTransitionScope.OverlayClip {
    var element: LayoutCoordinates? = null

    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? {
        val root = overlay.coordinates?.takeIf { it.isAttached } ?: return null
        val resting = element?.takeIf { it.isAttached } ?: return null
        val full = root.localBoundingBoxOf(resting, clipBounds = false)
        val visible = root.localBoundingBoxOf(resting)
        val distance =
            maxOf(
                abs(bounds.left - full.left),
                abs(bounds.top - full.top),
                abs(bounds.right - full.right),
                abs(bounds.bottom - full.bottom),
            )
        val content = overlay.contentCoordinates?.takeIf { it.isAttached }?.let { root.localBoundingBoxOf(it) }
        val clip = content?.let { visible.inflate(distance).intersect(it) } ?: visible.inflate(distance)
        return Path().apply { if (!clip.isEmpty) addRect(clip) }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.albumArtworkTransition(
    albumId: String,
    role: AlbumArtworkRole,
    cornerRadius: Dp,
    source: String? = LocalAlbumArtworkSource.current,
): Modifier {
    val scope = LocalNavSharedTransitionScope.current
    val visibility = LocalNavVisibilityScope.current
    val overlay = LocalNavOverlayCoordinates.current
    if (source == null || scope == null || visibility == null || overlay == null ||
        !rememberNavigationMotion().enabled
    ) {
        return clip(RoundedCornerShape(cornerRadius))
    }
    val key = "album-artwork-$albumId:$source"
    val other = if (role == AlbumArtworkRole.Card) AlbumArtworkRole.Header else AlbumArtworkRole.Card
    DisposableEffect(overlay, key, role, cornerRadius) {
        overlay.radii["$key/$role"] = cornerRadius
        onDispose { overlay.radii.remove("$key/$role") }
    }
    val otherRadius = overlay.radii["$key/$other"] ?: cornerRadius
    // Corners follow the screen transition: the shared artwork starts with the other side's radius and ends with its own.
    val spatialSpec = MotionScheme.expressive().defaultSpatialSpec<Dp>()
    val radius =
        visibility.transition.animateDp(
            transitionSpec = { spatialSpec },
            label = "albumArtworkCorner",
        ) { state -> if (state == EnterExitState.Visible) cornerRadius else otherRadius }
    val overlayClip = remember(overlay) { ScrollContainerOverlayClip(overlay) }
    return onPlaced { overlayClip.element = it }
        .expressiveNavigationElement(key, RoundedCornerShape(cornerRadius), overlayClip)
        .graphicsLayer {
            shape = RoundedCornerShape(radius.value)
            this.clip = true
        }
}
