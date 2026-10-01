package com.metrolist.shared.ui.utils

import androidx.compose.runtime.Composable

/** True on devices where heavy blur and continuous animations should be toned down. */
@Composable
expect fun rememberReduceVisualEffects(): Boolean
