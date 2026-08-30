package com.metrolist.shared.utils

actual object MetrolistClock {
    actual fun nowMs(): Long = System.currentTimeMillis()
}
