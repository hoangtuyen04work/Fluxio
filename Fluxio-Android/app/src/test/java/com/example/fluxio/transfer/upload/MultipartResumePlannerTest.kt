package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlinx.coroutines.runBlocking

class MultipartResumePlannerTest {
    @Test fun neverSkipsChangedBytesOrAnUnverifiableServerAck() = runBlocking {
        val remote = (1..5).map { CompletedPart(it, "etag-$it", if (it == 5) 2 else 8) }
        val local = listOf(remote[0].copy(checksumSha256 = "old"),
            remote[1].copy(checksumSha256 = "same"), remote[2].copy(etag = "stale", checksumSha256 = "x"),
            remote[4].copy(checksumSha256 = "tail"))
        val reads = mutableListOf<Long>()
        val plan = MultipartResumePlanner.verifiedPlan(34, 8, remote, local) {
            reads.add(it.offsetBytes)
            when (it.offsetBytes) {
                0L -> "changed"
                8L -> "same"
                else -> "tail"
            }
        }
        assertEquals(listOf(0L, 8L, 32L), reads)
        assertEquals(listOf(1, 3, 4), plan.missing.map { it.partNumber })
        assertEquals(listOf(2, 5), plan.confirmed.map { it.partNumber })
        assertEquals("tail", plan.confirmed.last().checksumSha256)
    }

    @Test fun freshTransferDoesNotReadTheSourceForVerification() = runBlocking {
        val plan = MultipartResumePlanner.verifiedPlan(20, 8, emptyList(), emptyList()) {
            error("Should not scan a new upload")
        }
        assertEquals(3, plan.missing.size)
    }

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
