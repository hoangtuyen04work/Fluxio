package com.example.fluxio

import org.junit.Assert.assertEquals
import org.junit.Test

class UploadModeTest {
    @Test
    fun flavorMatchesPackageAndLabel() {
        assertEquals("com.example.fluxio.${BuildConfig.FLAVOR}", BuildConfig.APPLICATION_ID)
        assertEquals(BuildConfig.FLAVOR, UploadMode.valueOf(BuildConfig.FLAVOR.uppercase()).label.lowercase())
    }
}
