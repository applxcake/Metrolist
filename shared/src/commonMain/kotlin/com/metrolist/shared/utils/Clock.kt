package com.metrolist.shared.utils

expect object MetrolistClock {
    fun nowMs(): Long

    fun gc()
}
