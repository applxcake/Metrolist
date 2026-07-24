package com.metrolist.android.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.metrolist.android.BuildConfig
import com.metrolist.android.R
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.BuildConfig as SharedBuildConfig

@Composable
internal fun OnboardingContent(content: OnboardingPageContent) {
    EditorialLayout(content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditorialLayout(content: OnboardingPageContent) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 20.dp),
        ) {
            HeroMark(content, size = 72)
            AnimatedPageCopy(content)
            content.error?.let { ErrorText(it) }
            if (content.isWorking) {
                ContainedLoadingIndicator(Modifier.padding(top = 28.dp).size(48.dp))
            }
        }
        OnboardingBottomActions(content, Modifier.padding(horizontal = 24.dp, vertical = 18.dp))
    }
}

@Composable
private fun EditorialFeature(
    page: OnboardingPage,
    accounts: List<OnboardingAccount>,
) {
    if (page == OnboardingPage.MIGRATION || page == OnboardingPage.MIGRATION_COMPLETE) {
        MigratedAccountsCard(accounts, migrated = page == OnboardingPage.MIGRATION_COMPLETE)
        return
    }
    val label =
        when (page) {
            OnboardingPage.CRASH_REPORTS -> stringResource(R.string.onboarding_feature_private_diagnostics)
            OnboardingPage.NOTIFICATIONS -> stringResource(R.string.onboarding_feature_playback_controls)
            else -> return
        }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 42.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(MetrolistIcons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun MigratedAccountsCard(
    accounts: List<OnboardingAccount>,
    migrated: Boolean,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
    ) {
        if (accounts.isEmpty()) {
            Text(
                stringResource(R.string.onboarding_no_saved_accounts),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(22.dp),
            )
        } else {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                accounts.forEach { account -> OnboardingAccountRow(account, migrated) }
            }
        }
    }
}

@Composable
private fun OnboardingAccountRow(
    account: OnboardingAccount,
    migrated: Boolean,
) {
    val resolvedImage by
        produceState(account.imageUrl, account.service, account.displayName) {
            if (value.isNullOrBlank() && account.fetchGoogleImage && Settings.shared.innerTubeCookie.isNotBlank()) {
                GlobalYouTube.updateCookie(Settings.shared.innerTubeCookie)
                value = GlobalYouTubeRepository.instance.getAccountInfo()?.thumbnailUrl
                if (!value.isNullOrBlank()) Settings.shared.accountThumbnail = value.orEmpty()
            }
            if (value.isNullOrBlank() && account.fetchLastFmImage && SharedBuildConfig.LASTFM_API_KEY.isNotBlank()) {
                value =
                    LastFM
                        .getUserInfo(GlobalYouTube.client, account.displayName, SharedBuildConfig.LASTFM_API_KEY)
                        .getOrNull()
                        ?.image
                        ?.lastOrNull { it.url.isNotBlank() }
                        ?.url
            }
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(54.dp)) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(50.dp).align(Alignment.Center),
            ) {
                if (resolvedImage.isNullOrBlank()) {
                    Icon(account.fallbackIcon, contentDescription = null, modifier = Modifier.padding(13.dp))
                } else {
                    SubcomposeAsyncImage(
                        model = resolvedImage,
                        contentDescription = stringResource(R.string.onboarding_account_picture, account.service),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = { Icon(account.fallbackIcon, contentDescription = null, modifier = Modifier.padding(13.dp)) },
                        error = { Icon(account.fallbackIcon, contentDescription = null, modifier = Modifier.padding(13.dp)) },
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = if (migrated) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                contentColor = if (migrated) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(21.dp).align(Alignment.BottomEnd),
            ) {
                Icon(
                    if (migrated) MetrolistIcons.Filled.Check else MetrolistIcons.Filled.Info,
                    contentDescription = stringResource(if (migrated) R.string.migrated else R.string.ready_to_migrate),
                    modifier = Modifier.padding(4.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(account.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(account.service, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class OnboardingCopy(
    val page: OnboardingPage,
    val eyebrow: String,
    val title: String,
    val description: String,
    val accounts: List<OnboardingAccount>,
)

@Composable
private fun AnimatedPageCopy(content: OnboardingPageContent) {
    val copy = OnboardingCopy(content.page, content.eyebrow, content.title, content.description, content.accounts)
    AnimatedContent(
        targetState = copy,
        transitionSpec = {
            val forward = targetState.page.ordinal > initialState.page.ordinal
            val enter = slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { if (forward) it / 8 else -it / 8 }
            val exit = slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { if (forward) -it / 10 else it / 10 }
            (enter + fadeIn()) togetherWith (exit + fadeOut())
        },
        label = "onboarding-page-copy",
    ) { target ->
        Column {
            Text(
                target.eyebrow,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(target.title, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 20.dp))
            Text(
                target.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp).widthIn(max = 680.dp),
            )
            EditorialFeature(target.page, target.accounts)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingBottomActions(
    content: OnboardingPageContent,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        content.onBack?.let { onBack ->
            TextButton(onClick = onBack, enabled = !content.isWorking) { Text(stringResource(R.string.back)) }
        }
        Spacer(Modifier.weight(1f))
        val secondaryLabel = content.secondaryLabel
        if (secondaryLabel != null) {
            val buttonHeight = 60.dp
            @Suppress("DEPRECATION")
            SplitButtonLayout(
                leadingButton = {
                    SplitButtonDefaults.LeadingButton(
                        onClick = content.onSecondary ?: {},
                        enabled = !content.isWorking,
                        colors = ButtonDefaults.outlinedButtonColors(),
                        elevation = null,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shapes = SplitButtonDefaults.leadingButtonShapesFor(buttonHeight),
                        contentPadding = SplitButtonDefaults.leadingButtonContentPaddingFor(buttonHeight),
                        modifier = Modifier.widthIn(min = 104.dp).height(buttonHeight),
                    ) { Text(secondaryLabel) }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = content.onPrimary,
                        enabled = !content.isWorking,
                        shapes = SplitButtonDefaults.trailingButtonShapesFor(buttonHeight),
                        contentPadding = SplitButtonDefaults.trailingButtonContentPaddingFor(buttonHeight),
                        modifier = Modifier.widthIn(min = 104.dp).height(buttonHeight),
                    ) { Text(content.primaryLabel) }
                },
            )
        } else {
            Button(
                onClick = content.onPrimary,
                enabled = !content.isWorking,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = 60.dp).widthIn(min = 168.dp),
            ) { Text(content.primaryLabel) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroMark(
    content: OnboardingPageContent,
    size: Int,
) {
    AnimatedContent(
        targetState = content.page,
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.86f)) togetherWith (fadeOut() + scaleOut(targetScale = 1.08f))
        },
        label = "onboarding-mark",
    ) { page ->
        val shape =
            when (page) {
                OnboardingPage.WELCOME -> MaterialShapes.Cookie9Sided
                OnboardingPage.MIGRATION -> MaterialShapes.Cookie6Sided
                OnboardingPage.MIGRATION_COMPLETE -> MaterialShapes.Burst
                OnboardingPage.CRASH_REPORTS -> MaterialShapes.PuffyDiamond
                OnboardingPage.NOTIFICATIONS -> MaterialShapes.Sunny
                OnboardingPage.FINISH -> MaterialShapes.Gem
            }.toShape()
        Surface(
            color =
                if (page ==
                    OnboardingPage.WELCOME
                ) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = shape,
            modifier = Modifier.size(size.dp),
        ) {
            if (page == OnboardingPage.WELCOME) {
                val iconRes =
                    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
                        R.drawable.app_icon_zenith_white_foreground
                    } else {
                        R.drawable.app_icon_zenith_black_foreground
                    }
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.padding((size / 5).dp),
                )
            } else {
                Icon(content.icon, contentDescription = null, modifier = Modifier.padding((size / 4).dp))
            }
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}
