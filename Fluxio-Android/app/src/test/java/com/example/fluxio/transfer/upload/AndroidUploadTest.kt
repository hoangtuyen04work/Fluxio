package com.example.fluxio.transfer.upload

import com.example.fluxio.data.remote.CompletedPart
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test

class AndroidUploadTest {
    @Test fun partMapHandlesOutOfOrderAcksAndRetry() {
        var stats = UploadProgress()
        val meter = UploadMeter(40, 0, { stats = it })
        meter.reconcile(10, 4, listOf(2))
        meter.worker(4, true)
        meter.worker(3, true)
        meter.wrote(20)
        assertEquals(".#++", stats.partMap)
        meter.worker(4, false)
        meter.ack(10, 4)
        assertEquals(".#+#", stats.partMap)
        assertEquals(listOf(3), stats.activeParts)
        meter.worker(3, false)
        meter.retry(650)
        meter.reconcile(20, 4, listOf(2, 4))
        assertEquals(".#.#", stats.partMap)
        assertEquals(10L, stats.reusedBytes)
        assertEquals(650L, stats.retryWaitMs)
        assertEquals(2, stats.peakWorkers)
        assertTrue(stats.canPause)
        meter.stopped()
        assertFalse(stats.canPause)
        assertEquals(stats.confirmed, stats.sent)
    }

    @Test fun partMapHasABoundedDisplayWindow() {
        var stats = UploadProgress()
        val meter = UploadMeter(1000, 100, { stats = it })
        meter.reconcile(999, 1000, (1..999).toList())
        assertEquals(96, stats.partMap.length)
        meter.wrote(1)
        meter.ack(1, 1000)
        assertEquals(1000, stats.confirmedParts)
        assertFalse(stats.canPause)
        assertEquals(AndroidUploadPolicy.optimized.copy(workers = 2),
            AndroidUploadPolicy.select("optimized", "TWO_WORKERS"))
    }

    @Test fun copyIsBoundedAndStopsAtRangeEnd() {
        val bytes = ByteArray(200_005) { it.toByte() }
        val input = bytes.inputStream()
        val output = ByteArrayOutputStream()
        copyRange(input, 200_001L, {}) { buffer, count, _ ->
            assertTrue(count <= 65536)
            output.write(buffer, 0, count)
        }
        assertEquals(4, input.available())
        assertArrayEquals(bytes.copyOf(200_001), output.toByteArray())
    }

    @Test(expected = SourceFailure::class)
    fun failsOnTruncatedSource() {
        copyRange(byteArrayOf(1).inputStream(), 2, {}) { _, _, _ -> }
    }

    @Test fun workersCrossBatchBoundaryWhileFirstPartIsSlow() = runBlocking {
        val ranges = ChunkPlanner.plan(70, 1)
        val next = CompletableDeferred<Unit>()
        val peak = AtomicInteger()
        val active = AtomicInteger()
        val results = withTimeout(5000) {
            runPartQueue(ranges, 2, sign = { batch ->
                assertTrue(batch.size <= 32)
                batch.associate { it.partNumber to it.partNumber }
            }) { part, n ->
                peak.accumulateAndGet(active.incrementAndGet(), ::maxOf)
                if (n == 1) next.await()
                if (n == 33) next.complete(Unit)
                active.decrementAndGet()
                CompletedPart(part.partNumber, "etag", part.sizeBytes)
            }
        }
        assertEquals(2, peak.get())
        assertEquals((1..70).toList(), results.map { it.partNumber })
    }

    @Test fun workerFailureCancelsOtherWorkersAndProducer() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        val result = runCatching {
            withTimeout(5000) {
                runPartQueue(ChunkPlanner.plan(100, 1), 2, sign = { batch ->
                    batch.associate { it.partNumber to it.partNumber }
                }) { _, n ->
                    if (n == 1) {
                        waiting.complete(Unit)
                        try { kotlinx.coroutines.awaitCancellation() } finally { closed.complete(Unit) }
                    }
                    waiting.await()
                    throw IOException("transport")
                }
            }
        }
        assertTrue(result.exceptionOrNull() is IOException)
        assertTrue(closed.isCompleted)
    }

    @Test fun coalescingKeepsAckAndRemovesSpeculativeBytesAfterRetry() {
        val output = mutableListOf<UploadProgress>()
        var now = 0L
        val meter = UploadMeter(100, 100, { output.add(it) }) { now }
        meter.reconcile(0)
        repeat(60) { meter.wrote(1) }
        assertEquals(1, output.size)
        meter.ack(40)
        assertEquals(60L, output.last().sent)
        meter.retry()
        assertEquals(40L, output.last().sent)
        meter.reconcile(40)
        now = 101
        meter.wrote(60)
        meter.ack(60)
        assertEquals(100L, output.last().confirmed)
        assertEquals(120L, output.last().attempted)
        assertEquals(1, output.last().retries)
    }

    @Test fun retryDistinguishesAccessDeniedAndExpirationAndHonorsServerMinimum() {
        assertFalse(canRetryUpload(UploadHttpFailure(401)))
        assertFalse(canRetryUpload(UploadHttpFailure(403)))
        assertTrue(canRetryUpload(UploadHttpFailure(403, expiredSignature = true)))
        assertFalse(canRetryUpload(SourceFailure(IOException())))
        assertTrue(canRetryUpload(UploadHttpFailure(429)))
        assertEquals(45000L, parseRetryAfter("45"))
        assertEquals(60000L, parseRetryAfter("Thu, 1 Jan 1970 00:01:00 GMT", 0))
        assertEquals(45000L, UploadRetryPolicy().delayMillis(4, 45000L))
    }

    @Test fun cancellingDuringResponseWaitClosesRealHttpCall() = runBlocking {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            server.soTimeout = 5000
            val call = OkHttpClient().newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/").build())
            val job = launch(Dispatchers.IO) { call.executeUpload(true, false) { fail("Unexpected response") } }
            server.accept().use { peer ->
                peer.soTimeout = 5000
                val reader = peer.getInputStream().bufferedReader()
                while (!reader.readLine().isNullOrEmpty()) { /* read request headers */ }
                withTimeout(3000) { job.cancelAndJoin() }
                assertTrue(call.isCanceled())
                assertEquals(-1, reader.read())
            }
        }
    }

    @Test fun normalCannotBeSwitchedToOptimizedWithAnExtra() {
        assertEquals(AndroidUploadPolicy.normal, AndroidUploadPolicy.select("normal", "FULL"))
        assertEquals(AndroidUploadPolicy.normal, AndroidUploadPolicy.select("optimized", "REFERENCE"))
        val full = AndroidUploadPolicy.optimized
        assertEquals(full.copy(workers = 1), AndroidUploadPolicy.select("optimized", "NO_M2"))
    }
}
