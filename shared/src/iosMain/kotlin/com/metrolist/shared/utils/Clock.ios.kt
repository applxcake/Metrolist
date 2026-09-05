package com.metrolist.shared.utils

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

actual object MetrolistClock {
    actual fun nowMs(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

    actual fun gc() {}
}
