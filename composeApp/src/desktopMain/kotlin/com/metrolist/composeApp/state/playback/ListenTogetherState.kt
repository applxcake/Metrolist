/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state

import com.metrolist.composeApp.listentogether.ListenTogetherClient
import com.metrolist.composeApp.listentogether.ListenTogetherManager

object ListenTogetherState {
    val listenTogetherManager = ListenTogetherManager(ListenTogetherClient())
}
