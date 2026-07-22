/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.io.File

/**
 * Delegates to [com.metrolist.shared.utils.XdgUtils].
 * Prefer using the shared version directly.
 */
object XdgUtils {
    fun getXdgDataHome(): File =
        com.metrolist.shared.utils.XdgUtils
            .getXdgDataHome()

    fun getXdgCacheHome(): File =
        com.metrolist.shared.utils.XdgUtils
            .getXdgCacheHome()

    fun getXdgStateHome(): File =
        com.metrolist.shared.utils.XdgUtils
            .getXdgStateHome()

    fun getXdgConfigHome(): File =
        com.metrolist.shared.utils.XdgUtils
            .getXdgConfigHome()
}
