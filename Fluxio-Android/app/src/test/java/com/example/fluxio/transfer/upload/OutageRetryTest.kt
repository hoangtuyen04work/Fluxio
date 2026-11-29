package com.example.fluxio.transfer.upload

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutageRetryTest {
    @Test fun retriesOnlyTemporaryHttpFailures() {
        assertTrue(OutageRetry.shouldRetry("Request failed (HTTP 503)."))
        assertTrue(OutageRetry.shouldRetry("Request failed (HTTP 429)."))
        assertFalse(OutageRetry.shouldRetry("Request failed (HTTP 401)."))
        assertFalse(OutageRetry.shouldRetry("Request failed (HTTP 404)."))
    }

    @Test fun retriesConnectionFailuresWithoutHttpStatus() {
        assertTrue(OutageRetry.shouldRetry("Failed to connect to 10.0.2.2"))
    }
}
