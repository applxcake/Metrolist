/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.utils

import java.text.DecimalFormat
import com.metrolist.shared.utils.formatFileSize as sharedFormatFileSize

fun formatFileSize(sizeBytes: Long): String = sharedFormatFileSize(sizeBytes)

fun numberFormatter(n: Int) =
    DecimalFormat("#,###")
        .format(n)
        .replace(",", ".")
