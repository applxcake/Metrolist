/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.desktop.listentogether.ListenTogetherClient
import com.metrolist.desktop.listentogether.ListenTogetherManager

object ListenTogetherState {
    val listenTogetherManager = ListenTogetherManager(ListenTogetherClient())
}
