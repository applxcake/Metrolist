package com.metrolist.shared.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayCountTextTest {
    @Test
    fun removesMetricLabelsWithoutChangingCounts() {
        mapOf(
            "615K views" to "615K",
            "46K plays" to "46K",
            "1 view" to "1",
            "1.2M VIEWS" to "1.2M",
            "1,2 M\u00a0views" to "1,2 M",
            "١٬٢٣٤ views" to "١٬٢٣٤",
            "24K" to "24K",
            "" to "",
        ).forEach { (input, expected) -> assertEquals(expected, input.withoutPlaybackCountLabel()) }
    }
}
