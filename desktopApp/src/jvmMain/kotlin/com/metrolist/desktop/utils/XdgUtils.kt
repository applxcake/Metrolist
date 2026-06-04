/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.utils

import java.io.File

/**
 * Helper functions for XDG Base Directory specification compliance.
 * See https://specifications.freedesktop.org/basedir-spec/basedir-spec-latest.html
 */
object XdgUtils {
    /**
     * Returns the XDG_DATA_HOME directory.
     * If the environment variable is not set, defaults to ~/.local/share
     */
    fun getXdgDataHome(): File {
        val env = System.getenv("XDG_DATA_HOME")
        return if (env != null && !env.isEmpty()) {
            File(env)
        } else {
            File(System.getProperty("user.home"), ".local/share")
        }
    }

    /**
     * Returns the XDG_CACHE_HOME directory.
     * If the environment variable is not set, defaults to ~/.cache
     */
    fun getXdgCacheHome(): File {
        val env = System.getenv("XDG_CACHE_HOME")
        return if (env != null && !env.isEmpty()) {
            File(env)
        } else {
            File(System.getProperty("user.home"), ".cache")
        }
    }

    /**
     * Returns the XDG_STATE_HOME directory.
     * If the environment variable is not set, defaults to ~/.local/state
     */
    fun getXdgStateHome(): File {
        val env = System.getenv("XDG_STATE_HOME")
        return if (env != null && !env.isEmpty()) {
            File(env)
        } else {
            File(System.getProperty("user.home"), ".local/state")
        }
    }

    /**
     * Returns the XDG_CONFIG_HOME directory.
     * If the environment variable is not set, defaults to ~/.config
     */
    fun getXdgConfigHome(): File {
        val env = System.getenv("XDG_CONFIG_HOME")
        return if (env != null && !env.isEmpty()) {
            File(env)
        } else {
            File(System.getProperty("user.home"), ".config")
        }
    }
}