package com.metrolist.shared.storage

import kotlin.test.Test
import kotlin.test.assertEquals

class StorageUsageTest {
    @Test
    fun usageHandlesUnavailableCapacityDisabledCachesAndOverBudgetUsage() {
        assertEquals(0f, storageUsageFraction(512, 0))
        assertEquals(0f, storageUsageFraction(512, -1))
        assertEquals(0f, storageUsageFraction(-1, 1024))
        assertEquals(0.5f, storageUsageFraction(512, 1024))
        assertEquals(1f, storageUsageFraction(2048, 1024))
        assertEquals(1f, storageUsageFraction(Long.MAX_VALUE, Long.MAX_VALUE))
    }
}
