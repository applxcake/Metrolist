package com.metrolist.shared.ui.onboarding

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class OnboardingPage {
    WELCOME,
    MIGRATION,
    MIGRATION_COMPLETE,
    CRASH_REPORTS,
    NOTIFICATIONS,
    FINISH,
}

data class OnboardingPageContent(
    val page: OnboardingPage,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val step: Int,
    val stepCount: Int,
    val primaryLabel: String,
    val secondaryLabel: String?,
    val isWorking: Boolean,
    val error: String?,
    val backLabel: String,
    val onPrimary: () -> Unit,
    val onSecondary: (() -> Unit)?,
    val onBack: (() -> Unit)?,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingContent(
    content: OnboardingPageContent,
    welcomeContent: @Composable (Modifier) -> Unit,
    featureContent: @Composable (OnboardingPage) -> Unit,
    modifier: Modifier = Modifier,
    preferredActionModifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(content.page) { scrollState.scrollTo(0) }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        val useWideLayout = maxWidth > maxHeight && maxWidth >= 600.dp
        val useBoundedStage = maxWidth >= 840.dp && maxHeight >= 600.dp
        val stageWidth =
            when {
                !useBoundedStage -> maxWidth
                useWideLayout -> minOf(maxWidth, 1200.dp)
                else -> minOf(maxWidth, 720.dp)
            }
        val stageHeight = if (useBoundedStage) minOf(maxHeight, 760.dp) else maxHeight
        Column(
            modifier =
                Modifier
                    .width(stageWidth)
                    .height(stageHeight)
                    .align(Alignment.Center),
        ) {
            if (useWideLayout) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(
                        modifier =
                            Modifier
                                .weight(0.42f)
                                .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        HeroMark(content, size = 104, welcomeContent = welcomeContent)
                    }
                    Column(
                        modifier =
                            Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(scrollState)
                                .padding(horizontal = 40.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        AnimatedPageCopy(content, 0.dp, featureContent)
                        content.error?.let { ErrorText(it) }
                    }
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalArrangement = if (useBoundedStage) Arrangement.Center else Arrangement.Top,
                ) {
                    HeroMark(content, size = 72, welcomeContent = welcomeContent)
                    AnimatedPageCopy(content, 20.dp, featureContent)
                    content.error?.let { ErrorText(it) }
                }
            }
            OnboardingBottomActions(
                content = content,
                preferredActionModifier = preferredActionModifier,
                modifier =
                    Modifier.padding(
                        start = if (useWideLayout) stageWidth * 0.42f + 40.dp else 24.dp,
                        end = if (useWideLayout) 40.dp else 24.dp,
                        top = 18.dp,
                        bottom = 18.dp,
                    ),
            )
        }
    }
}

private data class OnboardingCopy(
    val page: OnboardingPage,
    val title: String,
    val description: String,
)

@Composable
private fun AnimatedPageCopy(
    content: OnboardingPageContent,
    titleTopPadding: Dp,
    featureContent: @Composable (OnboardingPage) -> Unit,
) {
    val copy = OnboardingCopy(content.page, content.title, content.description)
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
                target.title,
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(top = titleTopPadding),
            )
            Text(
                target.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp).widthIn(max = 680.dp),
            )
            featureContent(target.page)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingBottomActions(
    content: OnboardingPageContent,
    modifier: Modifier = Modifier,
    preferredActionModifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val secondaryLabel = content.secondaryLabel
        val stackedActionWidth = 360.dp * LocalDensity.current.fontScale
        if (maxWidth <= stackedActionWidth) {
            Column(Modifier.fillMaxWidth()) {
                content.onBack?.let { onBack ->
                    TextButton(onClick = onBack, enabled = !content.isWorking) { Text(content.backLabel) }
                }
                if (secondaryLabel == null) {
                    Button(
                        onClick = content.onPrimary,
                        enabled = !content.isWorking,
                        modifier = preferredActionModifier.fillMaxWidth().heightIn(min = 56.dp),
                    ) { Text(content.primaryLabel) }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = content.onSecondary ?: {},
                            enabled = !content.isWorking,
                            modifier = preferredActionModifier.weight(1f).heightIn(min = 56.dp),
                        ) { Text(secondaryLabel) }
                        Button(
                            onClick = content.onPrimary,
                            enabled = !content.isWorking,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) { Text(content.primaryLabel) }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                content.onBack?.let { onBack ->
                    TextButton(onClick = onBack, enabled = !content.isWorking) { Text(content.backLabel) }
                }
                Spacer(Modifier.weight(1f))
                if (secondaryLabel == null) {
                    Button(
                        onClick = content.onPrimary,
                        enabled = !content.isWorking,
                        shapes = ButtonDefaults.shapes(),
                        modifier = preferredActionModifier.heightIn(min = 60.dp).widthIn(min = 168.dp),
                    ) { Text(content.primaryLabel) }
                } else {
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
                                modifier = preferredActionModifier.widthIn(min = 104.dp).height(buttonHeight),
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
                }
            }
        }
    }
}

private data class OnboardingHero(
    val page: OnboardingPage,
    val icon: ImageVector,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroMark(
    content: OnboardingPageContent,
    size: Int,
    welcomeContent: @Composable (Modifier) -> Unit,
) {
    AnimatedContent(
        targetState = OnboardingHero(content.page, content.icon),
        transitionSpec = {
            (fadeIn() + scaleIn(initialScale = 0.86f)) togetherWith (fadeOut() + scaleOut(targetScale = 1.08f))
        },
        label = "onboarding-mark",
    ) { hero ->
        val page = hero.page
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
                if (page == OnboardingPage.WELCOME) {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = shape,
            modifier = Modifier.size(size.dp),
        ) {
            if (page == OnboardingPage.WELCOME) {
                welcomeContent(Modifier.fillMaxSize().padding((size / 5).dp))
            } else {
                Icon(hero.icon, contentDescription = null, modifier = Modifier.padding((size / 4).dp))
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
