package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart

data class MultipartResumePlan(val confirmed: List<CompletedPart>, val missing: List<PartRange>)

object MultipartResumePlanner {
    /** Server presence alone cannot prove that the current URI still contains the same bytes. */
    internal suspend fun verifiedPlan(
        totalBytes: Long,
        partSizeBytes: Long,
        serverParts: List<CompletedPart>,
        localParts: List<CompletedPart>,
        digestOf: suspend (PartRange) -> String
    ): MultipartResumePlan {
        val remote = plan(totalBytes, partSizeBytes, serverParts)
        if (remote.confirmed.isEmpty()) return remote
        val local = localParts.associateBy { it.partNumber }
        val verified = remote.confirmed.mapNotNull { part ->
            val ack = local[part.partNumber] ?: return@mapNotNull null
            if (ack.etag != part.etag || ack.sizeBytes != part.sizeBytes || ack.checksumSha256.isNullOrBlank())
                return@mapNotNull null
            val range = PartRange(part.partNumber, (part.partNumber - 1L) * partSizeBytes, part.sizeBytes)
            ack.takeIf { it.checksumSha256 == digestOf(range) }
        }
        return plan(totalBytes, partSizeBytes, verified)
    }

    fun plan(totalBytes: Long, partSizeBytes: Long, serverParts: List<CompletedPart>): MultipartResumePlan {
        val ranges = ChunkPlanner.plan(totalBytes, partSizeBytes)
        val byNumber = serverParts.associateBy { it.partNumber }
        require(byNumber.size == serverParts.size) { "Duplicate server part" }
        for (part in serverParts) {
            val range = ranges.getOrNull(part.partNumber - 1)
            require(range != null && range.sizeBytes == part.sizeBytes && part.etag.isNotBlank()) {
                "Server part does not match the selected file"
            }
        }
        return MultipartResumePlan(serverParts.sortedBy { it.partNumber },
            ranges.filterNot { byNumber.containsKey(it.partNumber) })
    }
}
