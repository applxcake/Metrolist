/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import timber.log.Timber

/**
 * Android 16 style Material 3 Expressive settings group - enhanced version
 * @param title The title of the settings group (displayed in teal/cyan color)
 * @param items List of settings items to display
 */
@Composable
fun ExpressiveSettingsGroup(
    title: String? = null,
    items: List<ExpressiveSettingsItem>,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        title?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier.padding(
                        bottom = 12.dp,
                        top = 8.dp,
                        start = 16.dp,
                        end = 32.dp,
                    ),
            )
        }

        // Android 16 style - grouped cards with dynamic rounding and minimal spacing
        if (items.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEachIndexed { index, item ->
                    ExpressiveSettingsItemRow(
                        item = item,
                        isFirst = index == 0,
                        isLast = index == items.lastIndex,
                    )
                }
            }
        }
    }
}

/**
 * Individual settings item row with grouped card rounding - Material 3 Expressive style
 */
@Composable
private fun ExpressiveSettingsItemRow(
    item: ExpressiveSettingsItem,
    isFirst: Boolean = false,
    isLast: Boolean = false,
) {
    // Define corner radius based on position in group - larger radius for Android 16 style
    val cornerRadius = 24.dp
    val reducedRadius = 4.dp

    // Create shape based on position
    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else reducedRadius,
            topEnd = if (isFirst) cornerRadius else reducedRadius,
            bottomStart = if (isLast) cornerRadius else reducedRadius,
            bottomEnd = if (isLast) cornerRadius else reducedRadius,
        )

    val showIconContainer = LocalShowIconContainer.current
    val hapticManager = rememberHapticManager()

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = shape,
                ).tvFocusHighlight(shape)
                .clickable(
                    enabled = item.enabled && item.onClick != null,
                    onClick = {
                        Timber.tag("Haptics").d("Trigger ExpressiveSettingsGroup item click")
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        item.onClick?.invoke()
                    },
                ).padding(
                    horizontal = 16.dp,
                    vertical = 16.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.leadingContent != null) {
            item.leadingContent.invoke()
            Spacer(modifier = Modifier.width(16.dp))
        } else if (item.icon != null) {
            if (showIconContainer) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(
                                item.iconContainerColor ?: MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (item.isHighlighted) 0.15f else 0.1f,
                                ),
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveIconWithBadge(item)
                }
            } else {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint =
                            item.iconTint ?: if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
        ) {
            ProvideTextStyle(
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Normal,
                    color =
                        if (!item.enabled) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                ),
            ) {
                item.title()
            }

            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(4.dp)) // Slightly more space
                ProvideTextStyle(
                    MaterialTheme.typography.bodyMedium.copy(
                        color =
                            if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    ),
                ) {
                    desc()
                }
            }
        }

        // Trailing content
        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(12.dp)) // More space for switch
            trailing()
        }
    }
}

@Composable
private fun ExpressiveIconWithBadge(item: ExpressiveSettingsItem) {
    if (item.showBadge) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                )
            },
        ) {
            Icon(
                item.icon!!,
                contentDescription = null,
                tint =
                    item.iconTint ?: if (!item.enabled) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    } else if (item.isHighlighted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                    },
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        Icon(
            item.icon!!,
            contentDescription = null,
            tint =
                item.iconTint ?: if (!item.enabled) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                } else if (item.isHighlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                },
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * Data class for Material 3 Expressive settings item
 */
data class ExpressiveSettingsItem(
    val icon: ImageVector? = null,
    val leadingContent: (@Composable () -> Unit)? = null,
    val title: @Composable () -> Unit,
    val description: (@Composable () -> Unit)? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val showBadge: Boolean = false,
    val isHighlighted: Boolean = false,
    val enabled: Boolean = true,
    val iconContainerColor: Color? = null,
    val iconTint: Color? = null,
    val onClick: (() -> Unit)? = null,
)
