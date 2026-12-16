package com.example.fluxio.diagnostics

import android.content.Context
import android.net.TrafficStats
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.OpenableColumns
import android.util.Log
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class UploadMeasurement(val runId: String, val durationMs: Long, val cpuMs: Long, val peakHeapBytes: Long)

class AppDiagnostics(private val context: Context) {
    private val directory = File(context.getExternalFilesDir(null) ?: context.filesDir, "logs")
        .apply { mkdirs() }
    val systemLogFile = File(directory, "android-system.log")
    val performanceLogFile = File(directory, "upload-performance.csv")
    val traceLogFile = File(directory, "upload-trace.csv")

    init {
        system(
            "INFO",
            "diagnostics initialized; sdk=${Build.VERSION.SDK_INT}; device=${Build.MANUFACTURER} " +
                "${Build.MODEL}; app=${context.packageName}; files=${directory.absolutePath}"
        )
    }

    @Synchronized
    fun system(level: String, message: String, error: Throwable? = null) {
        val safeMessage = message.replace('\n', ' ').replace('\r', ' ')
        val line = buildString {
            append(Instant.now()).append(' ')
            append(level).append(' ')
            append(safeMessage)
            if (error != null) {
                append("; exception=").append(error.javaClass.name)
                append("; detail=").append(error.message.orEmpty().replace('\n', ' ').replace('\r', ' '))
            }
            appendLine()
        }
        systemLogFile.appendText(line)
        when (level) {
            "ERROR" -> Log.e(TAG, safeMessage, error)
            "WARN" -> Log.w(TAG, safeMessage, error)
            else -> Log.i(TAG, safeMessage)
        }
    }

    suspend fun <T> recordUpload(
        mode: String, source: Uri, metadata: Pair<String, Long>? = null,
        measured: (UploadMeasurement) -> Unit = {},
        upload: suspend (UploadTrace) -> T
    ): T {
        val sourceInfo = metadata?.let { SourceInfo(it.first, it.second) } ?: sourceInfo(source)
        val runId = UUID.randomUUID().toString()
        val trace = UploadTrace(traceLogFile, runId, mode)
        val startedAt = Instant.now()
        val startedNanos = System.nanoTime()
        //
        val startedCpuMillis = Process.getElapsedCpuTime()
        val startedTxBytes = TrafficStats.getUidTxBytes(Process.myUid())
        val runtime = Runtime.getRuntime()
        val heapStart = usedHeap(runtime)
        val peakHeap = AtomicLong(heapStart)
        //
        val sampler = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "fluxio-heap-sampler").apply { isDaemon = true }
        }
        sampler.scheduleAtFixedRate(
            { peakHeap.accumulateAndGet(usedHeap(runtime), ::maxOf) },
            0,
            HEAP_SAMPLE_MILLIS,
            TimeUnit.MILLISECONDS
        )
        system("INFO", "upload started; runId=$runId; mode=$mode; file=${sourceInfo.name}; bytes=${sourceInfo.size}")
        trace.event("run_start", bytes = sourceInfo.size, detail = "file=${sourceInfo.name}")

        var status = "SUCCESS"
        var resultText = ""
        var failure: Throwable? = null
        try {
            return upload(trace).also { resultText = it.toString() }
        } catch (error: Throwable) {
            status = if (error is kotlinx.coroutines.CancellationException) "CANCELLED" else "FAILED"
            failure = error
            throw error
        } finally {
            sampler.shutdownNow()
            val durationMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos)
            val cpuMillis = Process.getElapsedCpuTime() - startedCpuMillis
            val heapEnd = usedHeap(runtime)
            peakHeap.accumulateAndGet(heapEnd, ::maxOf)
            measured(UploadMeasurement(runId, durationMillis, cpuMillis, peakHeap.get()))
            val endingTxBytes = TrafficStats.getUidTxBytes(Process.myUid())
            val transmittedBytes = counterDelta(startedTxBytes, endingTxBytes)
            // A failed transfer has no completed-file throughput; reporting the full source size
            // over a short failed attempt produces misleadingly large benchmark numbers.
            val throughputMbps = if (status == "SUCCESS" && durationMillis > 0 && sourceInfo.size > 0) {
                sourceInfo.size * 8.0 / durationMillis / 1_000.0
            } else 0.0
            val cpuPercent = if (durationMillis > 0) cpuMillis * 100.0 / durationMillis else 0.0
            trace.event("run_end", bytes = sourceInfo.size, durationMillis = durationMillis,
                detail = "status=$status;fileId=$resultText;cpuMs=$cpuMillis;uidTxBytes=$transmittedBytes;peakHeapBytes=${peakHeap.get()};error=${failure?.javaClass?.simpleName.orEmpty()}")
            appendPerformance(
                listOf(
                    startedAt.toString(), runId, mode, sourceInfo.name, sourceInfo.size.toString(),
                    durationMillis.toString(), decimal(throughputMbps), cpuMillis.toString(),
                    decimal(cpuPercent), heapStart.toString(), heapEnd.toString(),
                    peakHeap.get().toString(), transmittedBytes.toString(), status, resultText,
                    failure?.javaClass?.simpleName.orEmpty(), ""
                )
            )
            system(
                if (failure == null) "INFO" else "ERROR",
                "upload finished; runId=$runId; mode=$mode; status=$status; durationMs=$durationMillis; " +
                    "throughputMbps=${decimal(throughputMbps)}",
                null
            )
        }
    }

    @Synchronized
    private fun appendPerformance(values: List<String>) {
        if (!performanceLogFile.exists() || performanceLogFile.length() == 0L) {
            performanceLogFile.appendText(COLUMNS.joinToString(",") + "\n")
        }
        performanceLogFile.appendText(values.joinToString(",", postfix = "\n", transform = ::csv))
    }

    private fun sourceInfo(source: Uri): SourceInfo {
        var name = source.lastPathSegment ?: "upload.bin"
        var size = -1L
        context.contentResolver.query(
            source,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { name = cursor.getString(it) }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !cursor.isNull(it) }
                    ?.let { size = cursor.getLong(it) }
            }
        }
        return SourceInfo(name, size)
    }

    private data class SourceInfo(val name: String, val size: Long)

    private companion object {
        const val TAG = "Fluxio"
        const val HEAP_SAMPLE_MILLIS = 100L
        val COLUMNS = listOf(
            "startedAt", "runId", "mode", "fileName", "fileSizeBytes", "durationMillis",
            "throughputMbps", "processCpuMillis", "approxCpuPercent", "heapStartBytes",
            "heapEndBytes", "peakHeapBytes", "uidTxBytes", "status", "fileId",
            "errorType", "errorMessage"
        )

        fun usedHeap(runtime: Runtime): Long = runtime.totalMemory() - runtime.freeMemory()
        fun counterDelta(start: Long, end: Long): Long =
            if (start >= 0 && end >= start) end - start else -1L
        fun decimal(value: Double): String = String.format(Locale.ROOT, "%.3f", value)
        fun csv(value: String): String = if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else value
    }
}
