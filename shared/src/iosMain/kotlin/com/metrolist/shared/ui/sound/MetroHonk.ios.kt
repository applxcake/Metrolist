/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.sound

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private val noMetroHonk: () -> Unit = {}

@Composable
internal actual fun rememberMetroHonk(): () -> Unit = remember { noMetroHonk }
