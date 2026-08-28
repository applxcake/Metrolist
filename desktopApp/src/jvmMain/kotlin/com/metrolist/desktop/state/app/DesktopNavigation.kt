package com.metrolist.desktop.state

import com.metrolist.shared.ui.navigation.Navigator
import com.metrolist.shared.ui.navigation.Screen

object DesktopNavigation {
    // ponytail: bridge for legacy desktop state objects; remove as shared screens receive Navigator directly.
    private var boundNavigator: Navigator? = null

    val navigator: Navigator
        get() = checkNotNull(boundNavigator) { "Desktop navigation is not bound" }

    fun bind(navigator: Navigator) {
        boundNavigator = navigator
    }

    fun unbind(navigator: Navigator) {
        if (boundNavigator === navigator) boundNavigator = null
    }

    fun navigate(route: Screen) {
        navigator.navigate(route)
    }
}
