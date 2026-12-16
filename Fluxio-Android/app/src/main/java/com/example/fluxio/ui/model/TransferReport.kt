package com.example.fluxio.ui.model

import com.example.fluxio.diagnostics.UploadMeasurement
import com.example.fluxio.transfer.upload.UploadProgress

/** One invocation only. A resumed upload never counts bytes accepted on a previous run as goodput. */
data class TransferReport(
    val preset: String,
    val measurement: UploadMeasurement,
    val progress: UploadProgress,
    val lab: Boolean,
    val fault: Boolean,
    val resumed: Boolean,
    val stopMs: Long?,
    val foreground: Boolean
) {
    fun csvRow(item: TransferHistoryItem): String = with(progress) {
        listOf(measurement.runId, if (lab) "HTTP_LAB" else "SERVER", item.modeLabel.substringBefore(" "),
            preset, item.status.name, item.sizeBytes, resumed, fault, foreground, measurement.durationMs,
            measurement.cpuMs, measurement.peakHeapBytes, staged, attempted, confirmed, reusedBytes, partCount,
            confirmedParts, peakWorkers, publications, progressWrites, retries, retryWaitMs, stopMs ?: "")
            .joinToString(",")
    }

    companion object {
        const val HEADER = "runId,environment,flavor,preset,status,sizeBytes,resumed,inject503,foreground," +
            "durationMs,cpuMs,peakHeapBytes,stagedBytes,attemptedBytes,confirmedBytes,reusedBytes,parts," +
            "confirmedParts,peakWorkers,publications,progressWrites,retries,scheduledWaitMs,stopMs"
    }
}
