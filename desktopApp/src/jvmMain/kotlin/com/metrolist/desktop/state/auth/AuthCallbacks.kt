
/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.auth

/**
 * Callbacks for AuthState to decouple from UI and Home state
 */
interface AuthCallbacks {
    fun onSignInRequested(show: Boolean)

    fun onAuthStateChanged(isAuthenticated: Boolean)

    fun onHomeDataRefreshNeeded()

    fun onLibraryDataRefreshNeeded()

    fun onSignOut()
}
