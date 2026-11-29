package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart

data class MultipartResumePlan(val confirmed: List<CompletedPart>, val missing: List<PartRange>)

object MultipartResumePlanner {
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
