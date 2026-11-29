package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart
import org.junit.Assert.assertEquals
import org.junit.Test

class MultipartResumePlannerTest {
    @Test fun uploadsOnlyMissingPartsAfterReconciliation() {
        val actual = listOf(CompletedPart(1, "etag-1", 8), CompletedPart(3, "etag-3", 8))
        val plan = MultipartResumePlanner.plan(32, 8, actual)
        assertEquals(listOf(2, 4), plan.missing.map { it.partNumber })
        assertEquals(listOf(1, 3), plan.confirmed.map { it.partNumber })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncorrectServerPartSizeInsteadOfSkippingIt() {
        MultipartResumePlanner.plan(32, 8, listOf(CompletedPart(1, "etag", 7)))
    }
}
