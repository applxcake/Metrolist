package com.metrolist.android.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.ui.Navigator
import com.metrolist.android.ui.Screen
import com.metrolist.android.ui.SideNavigationRail
import com.metrolist.android.ui.component.BigSeekBar
import com.metrolist.android.ui.component.BottomSheet
import com.metrolist.android.ui.component.BottomSheetMenu
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.ui.component.MenuState
import com.metrolist.android.ui.component.collapsedAnchor
import com.metrolist.android.ui.component.rememberBottomSheetState
import com.metrolist.android.ui.components.MiniPlayerCard
import com.metrolist.android.ui.rememberNavigationState
import com.metrolist.android.ui.screens.ArtistTopBar
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TvFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dpadMovesBetweenFocusableControls() {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    Row {
                        Button(
                            onClick = {},
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp)),
                        ) { Text("First") }
                        Button(
                            onClick = {},
                            modifier = Modifier.tvFocusHighlight(RoundedCornerShape(12.dp)),
                        ) { Text("Second") }
                    }
                }
            }
        }

        composeRule.onNodeWithText("First").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithText("First").performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.onNodeWithText("Second").assertIsFocused()
    }

    @Test
    fun bigSeekBarRespondsToDpad() {
        var progress by mutableFloatStateOf(0f)
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    BigSeekBar(
                        progressProvider = { progress },
                        onProgressChange = { progress = it },
                        modifier = Modifier.testTag("seek"),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("seek").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("seek").performKeyInput { pressKey(Key.DirectionRight) }

        composeRule.runOnIdle { assertTrue(progress > 0f) }
    }

    @Test
    fun tvMenuFocusesFirstAction() {
        val menuState =
            MenuState(isVisible = true) {
                Button(onClick = {}) { Text("First action") }
                Button(onClick = {}) { Text("Second action") }
            }
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme { BottomSheetMenu(state = menuState) }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("First action").assertIsFocused()
    }

    @Test
    fun artistTopBarFocusesBackOnEntry() {
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    ArtistTopBar(
                        title = "Artist",
                        transparent = true,
                        onBackClick = {},
                        onShareClick = {},
                        onRefreshClick = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("artist_back").assertIsFocused()
    }

    @Test
    fun miniPlayerElementsAreIndependentTvTargets() {
        var expandCount = 0
        var playCount = 0
        var subscribeCount = 0
        var likeCount = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    val offsetXAnimatable = remember { Animatable(0f) }
                    val offsetYAnimatable = remember { Animatable(0f) }
                    MiniPlayerCard(
                        currentSong =
                            SongItem(
                                id = "song",
                                title = "Song",
                                thumbnail = null,
                                artists = listOf(ArtistTiny(id = "UCartist", name = "Artist")),
                                album = null,
                            ),
                        effectiveArtworkUrl = null,
                        isPlaying = false,
                        progress = 0f,
                        arcAlpha = 1f,
                        offsetXAnimatable = offsetXAnimatable,
                        offsetYAnimatable = offsetYAnimatable,
                        dismissDistancePx = 1f,
                        reduceVisualEffects = true,
                        onExpand = { expandCount++ },
                        onDpadExpand = { expandCount++ },
                        onTogglePlayPause = { playCount++ },
                        onSubscribe = { subscribeCount++ },
                        onLike = { likeCount++ },
                        focusRequester = null,
                    )
                }
            }
        }

        val miniPlayer = composeRule.onNodeWithTag("mini_player_card")
        miniPlayer.performSemanticsAction(SemanticsActions.RequestFocus)
        miniPlayer.assertIsFocused().assertIsSelected()
        miniPlayer.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.runOnIdle { org.junit.Assert.assertEquals(1, expandCount) }

        val play = composeRule.onNodeWithTag("mini_player_play")
        play.performSemanticsAction(SemanticsActions.RequestFocus)
        play.assertIsFocused()
        play.performKeyInput { pressKey(Key.DirectionCenter) }

        val subscribe = composeRule.onNodeWithTag("mini_player_subscribe")
        subscribe.performSemanticsAction(SemanticsActions.RequestFocus)
        subscribe.assertIsFocused()
        subscribe.performKeyInput { pressKey(Key.DirectionCenter) }

        val like = composeRule.onNodeWithTag("mini_player_like")
        like.performSemanticsAction(SemanticsActions.RequestFocus)
        like.assertIsFocused()
        like.performKeyInput { pressKey(Key.DirectionCenter) }

        composeRule.runOnIdle {
            org.junit.Assert.assertEquals(1, expandCount)
            org.junit.Assert.assertEquals(1, playCount)
            org.junit.Assert.assertEquals(1, subscribeCount)
            org.junit.Assert.assertEquals(1, likeCount)
        }
    }

    @Test
    fun downFromLibraryFocusesMiniPlayerAndEnterExpandsIt() {
        var expandCount = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    val navigationState =
                        rememberNavigationState(
                            startRoute = Screen.Home,
                            topLevelRoutes = setOf(Screen.Home, Screen.Search, Screen.Library),
                        )
                    val railFocusRequester = androidx.compose.runtime.remember { FocusRequester() }
                    val miniPlayerFocusRequester = androidx.compose.runtime.remember { FocusRequester() }
                    val offsetXAnimatable = remember { Animatable(0f) }
                    val offsetYAnimatable = remember { Animatable(0f) }

                    Box(Modifier.fillMaxSize()) {
                        SideNavigationRail(
                            navigator = Navigator(navigationState),
                            navigationState = navigationState,
                            selectedItemFocusRequester = railFocusRequester,
                            bottomExitFocusRequester = miniPlayerFocusRequester,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )
                        Button(
                            onClick = {},
                            modifier =
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .testTag("home_content")
                                    .focusProperties { left = railFocusRequester },
                        ) { Text("Home content") }
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .width(500.dp),
                        ) {
                            MiniPlayerCard(
                                currentSong =
                                    SongItem(
                                        id = "song",
                                        title = "Song",
                                        thumbnail = null,
                                        artists = listOf(ArtistTiny(id = "UCartist", name = "Artist")),
                                        album = null,
                                    ),
                                effectiveArtworkUrl = null,
                                isPlaying = true,
                                progress = 0.5f,
                                arcAlpha = 1f,
                                offsetXAnimatable = offsetXAnimatable,
                                offsetYAnimatable = offsetYAnimatable,
                                dismissDistancePx = 1f,
                                reduceVisualEffects = true,
                                onExpand = { expandCount++ },
                                onDpadExpand = { expandCount++ },
                                onTogglePlayPause = {},
                                onSubscribe = {},
                                onLike = {},
                                focusRequester = miniPlayerFocusRequester,
                            )
                        }
                    }
                }
            }
        }

        val content = composeRule.onNodeWithTag("home_content")
        content.performSemanticsAction(SemanticsActions.RequestFocus)
        content.performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.onNodeWithText("Home").assertIsFocused()
        composeRule.onNodeWithText("Home").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithText("Search").assertIsFocused()
        composeRule.onNodeWithText("Search").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithText("Library").assertIsFocused()
        composeRule.onNodeWithText("Library").performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithTag("mini_player_card").assertIsFocused()
        composeRule.onNodeWithTag("mini_player_card").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.runOnIdle { org.junit.Assert.assertEquals(1, expandCount) }
    }

    @Test
    fun collapsedPlayerContentCannotReceiveFocus() {
        var sheetState: BottomSheetState? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalIsTv provides true) {
                MaterialTheme {
                    val state =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound = 64.dp,
                            expandedBound = 300.dp,
                            initialAnchor = collapsedAnchor,
                        )
                    sheetState = state
                    BottomSheet(
                        state = state,
                        preserveContentWhenCollapsed = true,
                        collapsedContent = {
                            Button(
                                onClick = {},
                                modifier = Modifier.testTag("collapsed_player"),
                            ) { Text("Mini player") }
                        },
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier.testTag("hidden_player_action"),
                        ) { Text("Hidden player action") }
                    }
                }
            }
        }

        composeRule.waitUntil { sheetState?.isCollapsed == true }
        composeRule
            .onNodeWithTag("hidden_player_action")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("hidden_player_action").assertIsNotFocused()

        composeRule.runOnIdle { sheetState?.snapTo(300.dp) }
        composeRule.waitUntil { sheetState?.isExpanded == true }
        composeRule
            .onNodeWithTag("hidden_player_action")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("hidden_player_action").assertIsFocused()

        composeRule.runOnIdle { sheetState?.snapTo(64.dp) }
        composeRule.waitUntil { sheetState?.isCollapsed == true }
        composeRule.onNodeWithTag("hidden_player_action").assertIsNotFocused()
        composeRule
            .onNodeWithTag("collapsed_player")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("collapsed_player").assertIsFocused()
    }
}
