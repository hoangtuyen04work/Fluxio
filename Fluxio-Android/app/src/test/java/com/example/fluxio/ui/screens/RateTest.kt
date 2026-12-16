package com.example.fluxio.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class RateTest {
    @Test fun weightedWindowIncludesOnlyOverlappingTime() {
        val samples = emptyList<Rate>().withRate(2000, 0, 9f).withRate(4000, 2000, 0f)
        assertEquals(9f, samples.first().mean, 0f)
        assertEquals(3f, samples.last().mean, 0f)
    }
    @Test fun oldestHistoryExpiresAndAnIdleWindowReturnsToZero() {
        val samples = emptyList<Rate>().withRate(500, 0, 7f).withRate(16500, 500, 0f)
        assertEquals(1, samples.size)
        assertEquals(0f, samples.last().mean, 0f)
    }
}
