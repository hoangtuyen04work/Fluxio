package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal data class AndroidUploadPolicy(
    val direct: Boolean = false,
    val workers: Int = 1,
    val progressIntervalMs: Long = 0,
    val checkpointOnAckOnly: Boolean = false,
    val networkAware: Boolean = false,
    val cancelHttp: Boolean = false
) {
    init {
        require(workers in 1..4 && progressIntervalMs >= 0)
    }

    companion object {
        val normal = AndroidUploadPolicy()
        val optimized = AndroidUploadPolicy(true, 4, 100, true, true, true)

        // An experiment changes just one variable inside the optimized benchmark APK.
        fun select(flavor: String, preset: String = "FULL"): AndroidUploadPolicy {
            if (flavor == "normal") return normal
            require(flavor == "optimized")
            return when (preset) {
                "REFERENCE" -> normal
                "NO_M1" -> optimized.copy(direct = false)
                "NO_M2" -> optimized.copy(workers = 1)
                "TWO_WORKERS" -> optimized.copy(workers = 2)
                "NO_M3" -> optimized.copy(progressIntervalMs = 0)
                "NO_M4" -> optimized.copy(checkpointOnAckOnly = false)
                "NO_M5" -> optimized.copy(networkAware = false)
                "NO_M6" -> optimized.copy(cancelHttp = false)
                else -> optimized
            }
        }
    }
}

/** Only the producer signs URLs. A slow part never blocks other workers at a batch boundary. */
internal suspend fun <T> runPartQueue(
    missing: List<PartRange>,
    workers: Int,
    sign: suspend (List<PartRange>) -> Map<Int, T>,
    upload: suspend (PartRange, T) -> CompletedPart
): List<CompletedPart> = coroutineScope {
    require(workers in 1..4)
    val queue = Channel<Pair<PartRange, T>>(capacity = workers)
    launch(Dispatchers.IO) {
        try {
            for (batch in missing.chunked(32)) {
                val urls = sign(batch)
                for (range in batch) queue.send(range to urls.getValue(range.partNumber))
            }
        } finally {
            queue.close()
        }
    }
    List(minOf(missing.size, workers)) {
        async(Dispatchers.IO) {
            val done = mutableListOf<CompletedPart>()
            for ((range, url) in queue) {
                val ack = upload(range, url)
                check(ack.partNumber == range.partNumber && ack.sizeBytes == range.sizeBytes && ack.etag.isNotBlank())
                done.add(ack)
            }
            done
        }
    }.awaitAll().flatten().sortedBy { it.partNumber }
}

data class UploadProgress(
    val sent: Long = 0,
    val confirmed: Long = 0,
    val attempted: Long = 0,
    val staged: Long = 0,
    val publications: Long = 0,
    val progressWrites: Long = 0,
    val retries: Int = 0,
    val phase: String = "Đang chuẩn bị",
    val partCount: Int = 0,
    val confirmedParts: Int = 0,
    val activeParts: List<Int> = emptyList(),
    val partMap: String = "",
    val peakWorkers: Int = 0,
    val reusedBytes: Long = 0,
    val retryWaitMs: Long = 0,
    val canPause: Boolean = false
)

/** A single lock covers only counter updates and the StateFlow assignment, never disk/network I/O. */
internal class UploadMeter(
    private val total: Long,
    private val intervalMs: Long,
    private val publish: (UploadProgress) -> Unit,
    private val timeMs: () -> Long = { System.nanoTime() / 1_000_000 }
) {
    private var state = UploadProgress()
    private var lastTime: Long? = null
    private var buffered = 0L
    private var attempted = 0L
    private var events = 0L
    private var active = 0
    private var peak = 0
    private var writes = 0L
    private val running = mutableSetOf<Int>()
    private var slots = CharArray(0)
    private var initialized = false

    @Synchronized fun stage(bytes: Long) {
        state = state.copy(staged = bytes)
        emit("Đang sao chép vào cache")
    }

    @Synchronized fun reconcile(bytes: Long, count: Int = 0, confirmed: List<Int> = emptyList()) {
        require(bytes in 0..total)
        require(confirmed.size <= count && confirmed.all { it in 1..count })
        slots = CharArray(count.coerceAtMost(96)) { '.' }
        confirmed.forEach { if (it <= slots.size) slots[it - 1] = '#' }
        buffered = 0
        state = state.copy(confirmed = bytes, partCount = count, confirmedParts = confirmed.size,
            partMap = slots.concatToString(), reusedBytes = if (initialized) state.reusedBytes else bytes,
            canPause = count > confirmed.size)
        initialized = true
        emit("Đang tải lên")
    }

    @Synchronized fun worker(number: Int, started: Boolean) {
        if (started) running.add(number) else running.remove(number)
        if (number in 1..slots.size) slots[number - 1] = if (started) '+' else '.'
        active = running.size
        peak = maxOf(peak, active)
        state = state.copy(activeParts = running.sorted(), peakWorkers = peak, partMap = slots.concatToString())
    }

    @Synchronized fun wrote(bytes: Int): Long {
        buffered += bytes
        attempted += bytes
        events++
        val now = timeMs()
        if (intervalMs == 0L || lastTime == null || now - lastTime!! >= intervalMs) emit("Đang tải lên")
        return state.confirmed + buffered
    }

    @Synchronized fun ack(bytes: Long, number: Int = 0) {
        require(bytes in 1..buffered)
        if (number in 1..slots.size) slots[number - 1] = '#'
        buffered -= bytes
        state = state.copy(confirmed = state.confirmed + bytes, confirmedParts = state.confirmedParts + 1,
            canPause = state.confirmed + bytes < total, partMap = slots.concatToString())
        emit("Đang tải lên")
    }

    @Synchronized fun checkpointWritten() { writes++ }

    @Synchronized fun retry(waitMs: Long = 0) {
        state = state.copy(retries = state.retries + 1, retryWaitMs = state.retryWaitMs + waitMs)
        buffered = 0
        emit("Đang chờ thử lại")
    }

    @Synchronized fun emit(phase: String) {
        lastTime = timeMs()
        state = state.copy(sent = state.confirmed + buffered, attempted = attempted,
            phase = phase, publications = state.publications + 1, progressWrites = writes)
        publish(state)
    }

    @Synchronized fun stopped() {
        buffered = 0
        state = state.copy(canPause = false)
        emit("Đã dừng")
    }

    @Synchronized fun summary() =
        "stagedBytes=${state.staged};attemptedBytes=$attempted;confirmedBytes=${state.confirmed};" +
            "bufferEvents=$events;publications=${state.publications};progressWrites=$writes;" +
            "peakWorkers=$peak;retries=${state.retries}"
}
