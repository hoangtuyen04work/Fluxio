package com.example.fluxio.diagnostics

import java.io.File
import java.time.Instant
import java.util.concurrent.TimeUnit

/** One row per upload phase or part; times use a monotonic clock. Never records signed URLs or credentials. */
class UploadTrace(private val file: File, val runId: String, private val mode: String) {
    private val startedNanos = System.nanoTime()
    @Volatile var uploadId: String = ""

    @Synchronized
    fun event(
        phase: String,
        partNumber: Int? = null,
        bytes: Long? = null,
        durationMillis: Long? = null,
        readMillis: Long? = null,
        writeMillis: Long? = null,
        detail: String = ""
    ) {
        if (!file.exists() || file.length() == 0L) {
            file.appendText("timestamp,runId,mode,uploadId,elapsedMillis,phase,partNumber,bytes,durationMillis,readMillis,writeMillis,detail\n")
        }
        val values = listOf(Instant.now().toString(), runId, mode, uploadId,
            millis(System.nanoTime() - startedNanos).toString(), phase, partNumber?.toString().orEmpty(),
            bytes?.toString().orEmpty(), durationMillis?.toString().orEmpty(),
            readMillis?.toString().orEmpty(), writeMillis?.toString().orEmpty(), detail)
        file.appendText(values.joinToString(",", postfix = "\n") { value ->
            if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' })
                "\"${value.replace("\"", "\"\"")}\"" else value
        })
    }

    companion object {
        fun millis(nanos: Long): Long = TimeUnit.NANOSECONDS.toMillis(nanos)
    }
}
