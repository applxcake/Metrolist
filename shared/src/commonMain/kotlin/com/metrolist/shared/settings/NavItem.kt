/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.settings

import kotlinx.serialization.Serializable

@Serializable
data class NavItem(
    val id: String,
    val label: String,
    val visible: Boolean = true,
)
