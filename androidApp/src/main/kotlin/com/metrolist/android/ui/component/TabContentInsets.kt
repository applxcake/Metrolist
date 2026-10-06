package com.metrolist.android.ui.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val TabTopBarHeight = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun tabContentTopPadding(scrollBehavior: TopAppBarScrollBehavior?): Dp {
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarOffset = with(LocalDensity.current) { (scrollBehavior?.state?.heightOffset ?: 0f).toDp() }
    return (statusBarPadding + TabTopBarHeight + topBarOffset).coerceAtLeast(statusBarPadding)
}
