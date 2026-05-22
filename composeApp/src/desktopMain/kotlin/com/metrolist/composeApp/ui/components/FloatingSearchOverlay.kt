package com.metrolist.composeApp.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.SearchState
import kotlinx.coroutines.delay

@Composable
fun FloatingSearchOverlay(
    colorScheme: ColorScheme,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var selectedIndex by remember { mutableIntStateOf(-1) }
    
    // Internal state to trigger exit animations before actual dismissal
    var isVisible by remember { mutableStateOf(false) }
    
    val items = SearchState.searchHistory
    
    // Minimal history: show up to 5 items when empty, or matches when typing
    val historyToDisplay = remember(query, items) {
        if (query.isEmpty()) {
            items.take(5)
        } else {
            items.filter { 
                it.contains(query, ignoreCase = true) && it.lowercase() != query.lowercase() 
            }.take(3)
        }
    }

    // Trigger entrance animation and focus
    LaunchedEffect(Unit) {
        isVisible = true
    }

    // Handle dismissal and focus with animation
    LaunchedEffect(isVisible) {
        if (isVisible) {
            delay(100) // Small delay to ensure TextField is ready for focus
            focusRequester.requestFocus()
        } else {
            delay(150) // Wait for exit animation duration
            onDismiss()
        }
    }

    // Handle dismissal with animation
    val animateDismiss = {
        isVisible = false
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Scrim / Background Dim
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = animateDismiss
                    )
            )
        }

        // Spotlight Card
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(tween(300)) + scaleIn(
                animationSpec = tween(300, easing = EaseOutBack),
                initialScale = 0.92f
            ),
            exit = fadeOut(tween(150)) + scaleOut(
                animationSpec = tween(150),
                targetScale = 0.95f
            ),
        ) {
            Surface(
                modifier = Modifier
                    .width(640.dp)
                    .onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.Escape -> { animateDismiss(); true }
                                Key.DirectionDown -> {
                                    if (historyToDisplay.isNotEmpty()) {
                                        selectedIndex = (selectedIndex + 1).coerceAtMost(historyToDisplay.size - 1)
                                    }
                                    true
                                }
                                Key.DirectionUp -> {
                                    selectedIndex = (selectedIndex - 1).coerceAtLeast(-1)
                                    true
                                }
                                Key.Enter -> {
                                    val finalQuery = if (selectedIndex in historyToDisplay.indices) historyToDisplay[selectedIndex] else query
                                    if (finalQuery.isNotBlank()) {
                                        SearchState.addSearchQuery(finalQuery)
                                        SearchState.search(finalQuery)
                                        animateDismiss()
                                    }
                                    true
                                }
                                else -> false
                            }
                        } else false
                    },
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerHigh,
                shadowElevation = 32.dp,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.animateContentSize(spring(stiffness = Spring.StiffnessLow))) {
                    // Search Bar Section
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.Search, 
                            null, 
                            Modifier.size(24.dp), 
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Spacer(Modifier.width(16.dp))
                        Box(Modifier.weight(1f)) {
                            BasicTextField(
                                value = query,
                                onValueChange = { 
                                    query = it
                                    selectedIndex = -1 
                                },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    color = colorScheme.onSurface,
                                    fontWeight = FontWeight.Normal,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester),
                                singleLine = true,
                                cursorBrush = SolidColor(colorScheme.primary),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                "Search for music...",
                                                style = MaterialTheme.typography.titleLarge,
                                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, "Clear", Modifier.size(18.dp), tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                            }
                        }
                    }

                    // Results / History Section
                    if (historyToDisplay.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth(),
                            thickness = 1.dp,
                            color = colorScheme.outlineVariant.copy(alpha = 0.2f)
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 300.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 6.dp),
                        ) {
                            historyToDisplay.forEachIndexed { index, entry ->
                                val isSelected = index == selectedIndex
                                val bg = if (isSelected) colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent
                                
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(bg)
                                        .clickable {
                                            SearchState.addSearchQuery(entry)
                                            SearchState.search(entry)
                                            animateDismiss()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.History, 
                                        null,
                                        Modifier.size(18.dp),
                                        tint = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        entry,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                    )
                                    IconButton(
                                        onClick = { SearchState.removeSearchQuery(entry) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close, 
                                            "Remove",
                                            Modifier.size(14.dp),
                                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
