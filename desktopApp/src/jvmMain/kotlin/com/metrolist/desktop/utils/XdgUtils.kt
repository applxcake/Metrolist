/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.io.File
import com.metrolist.shared.utils.XdgUtils as SharedXdgUtils

/**
 * Delegates to [SharedXdgUtils].
 * Prefer using the shared version directly.
 */
object XdgUtils {
    fun getXdgDataHome(): File =
        SharedXdgUtils
            .getXdgDataHome()

    fun getXdgCacheHome(): File =
        SharedXdgUtils
            .getXdgCacheHome()

    fun getXdgStateHome(): File =
        SharedXdgUtils
            .getXdgStateHome()

    fun getXdgConfigHome(): File =
        SharedXdgUtils
            .getXdgConfigHome()
}
