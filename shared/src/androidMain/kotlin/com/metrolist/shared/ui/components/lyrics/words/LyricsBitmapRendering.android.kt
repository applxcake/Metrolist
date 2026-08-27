package com.metrolist.shared.ui.components.lyrics.words

import android.os.Build

internal actual val isLyricsBitmapRenderingRequired: Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.P
