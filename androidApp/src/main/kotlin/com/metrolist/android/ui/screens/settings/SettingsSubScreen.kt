/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalShowIconContainer
import com.metrolist.android.R
import com.metrolist.android.ui.screens.SettingsSearchHighlightState
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Settings sub-screen container that follows Material 3 Expressive design.
 * Similar to the main settings screen but without icons on items.
 *
 * @param title The title displayed in the top app bar
 * @param onNavigateBack Callback when user navigates back
 * @param content The content of the sub-screen, use [SettingsSubScreenGroup] to organize items
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSubScreen(
    title: String,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    floatingActionButton: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    contentScrollable: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Use exit-until-collapsed scroll behavior for a collapsing large top app bar
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = title,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = actions,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            Box(modifier = Modifier.padding(bottom = miniPlayerInset)) {
                floatingActionButton()
            }
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .then(
                        if (contentScrollable) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        },
                    ).focusGroup()
                    .padding(PaddingValues(top = 16.dp, bottom = 16.dp + miniPlayerInset)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}

/**
 * A group of settings items within a sub-screen.
 * Follows Material 3 Expressive design with rounded corners and grouped cards.
 *
 * @param title Optional group title displayed in primary color
 * @param isBeta Whether this category is in BETA - shows [BETA] tag after title
 * @param items List of settings items to display
 */
@Composable
fun SettingsSubScreenGroup(
    title: String? = null,
    description: String? = null,
    isBeta: Boolean = false,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().focusGroup(),
    ) {
        title?.let {
            Text(
                text = if (isBeta) "$it ${stringResource(R.string.beta_tag)}" else it,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
                modifier =
                    Modifier.padding(
                        bottom = if (description == null) 12.dp else 4.dp,
                        top = 24.dp,
                        start = 16.dp,
                        end = 32.dp,
                    ),
            )
        }

        description?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier =
                    Modifier.padding(
                        bottom = 12.dp,
                        start = 16.dp,
                        end = 24.dp,
                    ),
            )
        }

        content()
    }
}

/**
 * A group of settings items within a sub-screen.
 * Follows Material 3 Expressive design with rounded corners and grouped cards.
 *
 * @param title Optional group title displayed in primary color
 * @param isBeta Whether this category is in BETA - shows [BETA] tag after title
 * @param items List of settings items to display
 */
@Composable
fun SettingsSubScreenGroup(
    title: String? = null,
    isBeta: Boolean = false,
    items: List<SettingsSubScreenItem>,
) {
    SettingsSubScreenGroup(
        title = title,
        isBeta = isBeta,
    ) {
        if (items.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEachIndexed { index, item ->
                    SettingsSubScreenItemRow(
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
 * Individual settings item row without icons
 */
@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun SettingsSubScreenItemRow(
    item: SettingsSubScreenItem,
    isFirst: Boolean = false,
    isLast: Boolean = false,
) {
    val cornerRadius = 20.dp
    val reducedRadius = 5.dp

    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) cornerRadius else reducedRadius,
            topEnd = if (isFirst) cornerRadius else reducedRadius,
            bottomStart = if (isLast) cornerRadius else reducedRadius,
            bottomEnd = if (isLast) cornerRadius else reducedRadius,
        )

    val showIconContainer = LocalShowIconContainer.current
    val isTv = LocalIsTv.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlightTarget = SettingsSearchHighlightState.target
    val isSearchHighlighted = SettingsSearchHighlightState.matches(item.title, item.description)
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    LaunchedEffect(highlightTarget, isSearchHighlighted) {
        if (isSearchHighlighted && highlightTarget != null) {
            delay(120.milliseconds)
            bringIntoViewRequester.bringIntoView()
            delay(2_200.milliseconds)
            SettingsSearchHighlightState.clearIf(highlightTarget)
        }
    }

    val backgroundColor by animateColorAsState(
        targetValue =
            if (isSearchHighlighted) {
                MaterialTheme.colorScheme.primaryContainer
            } else if (isPressed) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            },
        label = "backgroundColor",
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bringIntoViewRequester)
                .focusProperties { canFocus = item.enabled && item.onClick != null }
                .padding(horizontal = 16.dp)
                .background(
                    color = backgroundColor,
                    shape = shape,
                ).tvFocusHighlight(shape)
                .then(
                    if (item.checked != null) {
                        Modifier.toggleable(
                            value = item.checked,
                            enabled = item.enabled && item.onClick != null,
                            role = Role.Switch,
                            onValueChange = { item.onClick?.invoke() },
                        )
                    } else {
                        Modifier.clickable(
                            enabled = item.enabled && item.onClick != null,
                            onClick = { item.onClick?.invoke() },
                        )
                    },
                ).padding(
                    horizontal = 16.dp,
                    vertical = 16.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item.icon?.let { icon ->
            if (showIconContainer) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = if (item.isBeta) "${item.title} ${stringResource(R.string.beta_tag)}" else item.title,
                style =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.W500,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        letterSpacing = 0.15.sp,
                        color =
                            if (!item.enabled) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    ),
            )

            item.description?.let { desc ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.W400,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            letterSpacing = 0.4.sp,
                            color =
                                if (!item.enabled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        ),
                )
            }
        }

        item.trailingContent?.let { trailing ->
            Spacer(modifier = Modifier.width(8.dp))
            androidx.compose.runtime.CompositionLocalProvider(LocalSettingsRowIsTv provides isTv) { trailing() }
        }
    }
}

internal val LocalSettingsRowIsTv = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Data class for settings sub-screen items (no icons)
 */
data class SettingsSubScreenItem(
    val title: String,
    val description: String? = null,
    val icon: ImageVector? = null,
    val trailingContent: (@Composable () -> Unit)? = null,
    val enabled: Boolean = true,
    val isBeta: Boolean = false,
    val checked: Boolean? = null,
    val onClick: (() -> Unit)? = null,
)
