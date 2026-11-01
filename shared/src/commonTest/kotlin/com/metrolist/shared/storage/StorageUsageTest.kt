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

    @Test
    fun legacyUnlimitedSongCacheMapsToTheLargestLimit() {
        assertEquals(SongCacheLimitsMb.lastIndex, songCacheLimitIndex(-1))
        assertEquals(SongCacheLimitsMb.indexOf(1024), songCacheLimitIndex(1024))
        assertEquals(16_384, SongCacheLimitsMb.last())
        assertEquals((16_384L + 512 + 256) * 1024 * 1024, cacheAllocationBytes(-1, 512, 256))
    }
}
