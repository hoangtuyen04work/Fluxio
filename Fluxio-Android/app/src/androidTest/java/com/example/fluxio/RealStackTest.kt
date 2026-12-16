package com.example.fluxio

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fluxio.diagnostics.AppDiagnostics
import com.example.fluxio.transfer.upload.AndroidUploadPolicy
import com.example.fluxio.transfer.upload.UploadProgress
import com.example.fluxio.transfer.upload.finishBase64
import java.security.MessageDigest
import java.util.Random
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Opt-in only. The host provides an isolated server and disposable account through adb reverse. */
@RunWith(AndroidJUnit4::class)
class RealStackTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val context = runner.targetContext
    private val resolver = context.contentResolver
    private val size = 24 * 1024 * 1024
    private val endpoint = "http://127.0.0.1:18080/".toHttpUrl()

    @Test fun roundTrip() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("bq_real") == "1")
        require(android.os.Build.VERSION.SDK_INT >= 29 && BuildConfig.BUILD_TYPE == "benchmark")
        val secret = requireNotNull(args.getString("bq_session"))
        val preset = requireNotNull(args.getString("bq_preset"))
        val mutate = preset == "RESUME"
        val policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, if (mutate) "FULL" else preset)
        val api = FluxioClient(context, endpoint, "bqtest")
        val diagnostics = AppDiagnostics(context)
        val created = mutableListOf<Uri>()
        fun fixture(): Uri {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "bq-${UUID.randomUUID()}.bin")
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            return checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)).also {
                created.add(it)
            }
        }
        fun checksum(uri: Uri): String {
            val hash = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(65536)
            var bytes = 0
            checkNotNull(resolver.openInputStream(uri)).use { input ->
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    hash.update(buffer, 0, n)
                    bytes += n
                }
            }
            assertEquals(size, bytes)
            return hash.finishBase64()
        }
        try {
            runBlocking(Dispatchers.IO) {
                withTimeout(180_000) {
                    val token = api.login("bqtest", secret)
                    assertNull("Use a clean test account/device", api.pendingMultipartUri())
                    val source = fixture()
                    val destination = fixture()
                    val random = Random(20261216)
                    val buffer = ByteArray(65536)
                    checkNotNull(resolver.openOutputStream(source)).use { out ->
                        repeat(size / buffer.size) {
                            random.nextBytes(buffer)
                            out.write(buffer)
                        }
                    }
                    resolver.update(source, ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }, null, null)
                    val originalHash = checksum(source)
                    if (mutate) {
                        // Cancel after exactly two durable ACKs. Keep part 2 unchanged, edit part 1.
                        val interrupted = launch {
                            api.uploadMultipart(token, source, null, policy.copy(workers = 1)) {
                                if (it.confirmed == size / 2L) cancel()
                            }
                        }
                        interrupted.join()
                        assertTrue(interrupted.isCancelled)
                        assertEquals(source, api.pendingMultipartUri())
                        val oldByte = checkNotNull(resolver.openInputStream(source)).use { it.read() }
                        checkNotNull(resolver.openOutputStream(source, "rw")).use { it.write(oldByte xor 255) }
                    }
                    val expected = if (mutate) checksum(source) else originalHash
                    if (mutate) assertNotEquals(originalHash, expected)
                    val client = if (mutate) FluxioClient(context, endpoint, "bqtest") else api
                    var stats = UploadProgress()
                    var runId = ""
                    val fileId = diagnostics.recordUpload(BuildConfig.FLAVOR, source) { trace ->
                        runId = trace.runId
                        trace.event("configuration", detail = "preset=$preset;$policy")
                        client.uploadMultipart(token, source, trace, policy) { stats = it }
                    }
                    assertNull(client.pendingMultipartUri())
                    assertEquals(size.toLong(), stats.confirmed)
                    if (mutate) assertEquals(size * 3L / 4, stats.attempted)
                    client.downloadResumable(token, fileId, destination, "bq-restored.bin")
                    assertNull(client.pendingDownload())
                    assertEquals(expected, checksum(destination))
                    val perf = diagnostics.performanceLogFile.useLines { lines ->
                        lines.last { it.contains(",$runId,") }.split(',')
                    }
                    check(perf[13] == "SUCCESS")
                    val events = diagnostics.traceLogFile.useLines { rows ->
                        rows.filter { it.contains(",$runId,") }.toList()
                    }
                    val peak = Regex("peakWorkers=(\\d+)").find(events.last { ",android_metrics," in it })!!
                        .groupValues[1]
                    val row = listOf(BuildConfig.FLAVOR, preset, runId, size, expected, perf[5], perf[7],
                        perf[11], perf[12], stats.staged, stats.attempted, stats.confirmed, stats.publications,
                        stats.progressWrites, stats.retries, peak, events.count { ",part_ok," in it })
                    runner.sendStatus(2, Bundle().apply { putString("stream", "\nBQ_RESULT," + row.joinToString(",") + "\n") })
                }
            }
        } finally {
            created.forEach { resolver.delete(it, null, null) }
        }
    }
}
