package com.metrolist.shared.ui.utils

import android.os.Build

internal actual val renderEffectBlurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
