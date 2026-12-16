package com.example.fluxio

import android.content.ContentValues
import android.content.Intent
import android.provider.DocumentsContract
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.os.Trace
import android.provider.MediaStore
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.fluxio.diagnostics.AppDiagnostics
import com.example.fluxio.transfer.upload.*
import com.example.fluxio.ui.model.ActiveTransferUi
import com.example.fluxio.ui.model.TransferDirectionUi
import com.example.fluxio.ui.screens.ActiveTransferCard
import com.example.fluxio.ui.theme.FluxioTheme
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport
import kotlin.math.ceil
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Explicit, disposable emulator only. No test-only delays or simulated requests in the app. */
@RunWith(AndroidJUnit4::class)
class DeviceProbeTest {
    private val runner = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val context = runner.targetContext
    private val resolver = context.contentResolver
    private val base = "http://10.0.2.2:18081/"
    private val http = OkHttpClient.Builder().retryOnConnectionFailure(false)
        .connectTimeout(2, TimeUnit.SECONDS).readTimeout(3, TimeUnit.SECONDS).build()

    @Before fun requireTemporaryDevice() {
        assumeTrue(args.getString("bq_probe") == "isolated")
        check(BuildConfig.BUILD_TYPE == "benchmark" && BuildConfig.FLAVOR == "optimized")
        check(android.os.Build.VERSION.SDK_INT >= 31 && android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
    }

    private fun result(kind: String, vararg values: Any) {
        runner.sendStatus(2, Bundle().apply { putString("stream", "\nBQ_$kind," + values.joinToString(",") + "\n") })
    }

    private data class Frame(val startNs: Long, val totalNs: Long, val budgetNs: Long, val lost: Int)

    private fun withCard(size: Long, measure: (MutableStateFlow<UploadProgress>, List<Frame>) -> Unit) {
        val handler = HandlerThread("bq-frame-metrics").apply { start() }
        val samples = Collections.synchronizedList(mutableListOf<Frame>())
        val listener = Window.OnFrameMetricsAvailableListener { _, f, dropped ->
            samples.add(Frame(f.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP),
                f.getMetric(FrameMetrics.TOTAL_DURATION), f.getMetric(FrameMetrics.DEADLINE), dropped))
        }
        val state = MutableStateFlow(UploadProgress())
        val transfer = ActiveTransferUi("bq-progress.bin", TransferDirectionUi.UPLOAD,
            "Multipart", size, "Đang tải lên", System.currentTimeMillis())
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.window.addOnFrameMetricsAvailableListener(listener, Handler(handler.looper))
                    activity.setContent {
                        FluxioTheme { ActiveTransferCard(state, transfer) {} }
                    }
                }
                runner.waitForIdleSync()
                try {
                    measure(state, samples)
                } finally {
                    scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
                }
            }
        } finally { handler.quitSafely() }
    }

    private fun frameStats(samples: List<Frame>, start: Long, end: Long): List<Int> {
        SystemClock.sleep(500) // Drain callbacks before selecting by vsync, not by delivery time.
        val frames = synchronized(samples) {
            samples.filter { it.startNs in start..end && it.totalNs > 0 && it.budgetNs > 0 }
        }
        check(frames.isNotEmpty()) { "No valid FrameMetrics. Check that the AVD screen is awake." }
        val ordered = frames.map { it.totalNs }.sorted()
        fun percentile(q: Double) = (ordered[ceil(ordered.size * q).toInt() - 1] / 1000).toInt()
        return listOf(frames.size, frames.count { it.totalNs > it.budgetNs },
            percentile(.5), percentile(.95), frames.sumOf { it.lost })
    }

    @Test fun frames() {
        val size = 24L * 1024 * 1024
        withCard(size) { state, samples ->
            // Replay identical 384 buffer events and four ACKs in 3 s for both configurations.
            // The introduction and end of the card, warm-up and drain are outside the measurement.
            val sequence = listOf("FULL","NO_M3","NO_M3","FULL","FULL","NO_M3","NO_M3","FULL","FULL","NO_M3")
            sequence.forEachIndexed { index, name ->
                val policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, name)
                val meter = UploadMeter(size, policy.progressIntervalMs, { state.value = it })
                meter.reconcile(0)
                SystemClock.sleep(350)
                val start = System.nanoTime()
                Trace.beginSection("bq-progress-$index-$name")
                try {
                    for (event in 1..384) {
                        val target = start + event * 3_000_000_000L / 384
                        var remaining = target - System.nanoTime()
                        while (remaining > 0) {
                            LockSupport.parkNanos(remaining)
                            remaining = target - System.nanoTime()
                        }
                        meter.wrote(65536)
                        if (event % 96 == 0) meter.ack(size / 4)
                    }
                } finally {
                    Trace.endSection()
                }
                val end = System.nanoTime()
                assertEquals(size, state.value.confirmed)
                result("M3", index, if (index < 2) "warmup" else "pair", name, (end-start)/1000000,
                    state.value.publications, *frameStats(samples, start, end).toTypedArray())
            }
        }
    }

    // Same APK, client, URI and visible card. Reverse each block to balance order effects.
    @Test fun liveUpload() {
        val parts = 36
        val size = parts * 1048576L
        val api = client()
        assertNull(api.pendingUpload())
        val diagnostics = AppDiagnostics(context)
        val first = listOf("FULL", "NO_M1", "NO_M2", "NO_M3", "NO_M4")
        val second = listOf("NO_M3", "NO_M4", "FULL", "NO_M1", "NO_M2")
        val blocks = listOf(listOf("FULL", "NO_M3"), first, first.reversed(), second, second.reversed())
        val uri = fixture(parts = parts)
        try {
            withCard(size) { state, samples ->
                blocks.forEachIndexed { block, presets ->
                    presets.forEachIndexed { position, name ->
                        val policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, name)
                        state.value = UploadProgress()
                        SystemClock.sleep(350)
                        var id = ""
                        val start = System.nanoTime()
                        runBlocking(Dispatchers.IO) {
                            withTimeout(90000) {
                                diagnostics.recordUpload(BuildConfig.FLAVOR, uri) { trace ->
                                    id = trace.runId
                                    api.uploadMultipart("fixture", uri, trace, policy) { state.value = it }
                                }
                            }
                        }
                        val frames = frameStats(samples, start, System.nanoTime())
                        val stats = state.value
                        assertNull(api.pendingUpload())
                        assertEquals(size, stats.confirmed)
                        assertEquals(size, stats.attempted)
                        assertEquals(0, stats.retries)
                        assertEquals(if (policy.direct) 0L else size, stats.staged)
                        assertEquals(if (policy.checkpointOnAckOnly) 0L else parts * 4L, stats.progressWrites)
                        // Fixture filenames contain no CSV delimiters. Only read fixed prefix fields.
                        val perf = diagnostics.performanceLogFile.useLines { lines ->
                            lines.last { it.contains(",$id,") }.split(',')
                        }
                        check(perf[13] == "SUCCESS")
                        val events = diagnostics.traceLogFile.useLines { lines ->
                            lines.filter { it.contains(",$id,") }.map { it.split(',', limit = 12) }.toList()
                        }
                        val peak = events.single { it[5] == "android_metrics" }[11]
                            .substringAfter("peakWorkers=").substringBefore(';').toInt()
                        check(peak in 1..policy.workers)
                        val signed = events.withIndex().filter { it.value[5] == "sign_parts_ok" }
                        assertEquals(2, signed.size)
                        val accepted = events.filter { it[5] == "part_ok" }
                        assertEquals((1..parts).toList(), accepted.map { it[6].toInt() }.sorted())
                        val beforeSecond = events.take(signed.last().index).count { it[5] == "part_ok" }
                        val prepareMs = events.single { it[5] == "source_ready" }[8]
                        result("LIVE", block, position, name, id, stats.confirmed, perf[5], perf[7],
                            prepareMs, stats.staged, peak, beforeSecond, stats.publications, stats.progressWrites,
                            *frames.toTypedArray())
                    }
                }
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }

    @Test fun cancellation() = runBlocking(Dispatchers.IO) {
        val client = http.newBuilder().readTimeout(1500, TimeUnit.MILLISECONDS).build()
        val variants = listOf("NO_M6","FULL","FULL","NO_M6","NO_M6","FULL","FULL","NO_M6")
        variants.forEachIndexed { index, name ->
            val policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, name)
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 8000
                val call = client.newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/part")
                    .put(ByteArray(65536).toRequestBody()).build())
                val job = launch(Dispatchers.IO) {
                    try {
                        call.executeUpload(policy.cancelHttp, true) { fail("Unexpected response") }
                    } catch (error: IOException) {
                        currentCoroutineContext().ensureActive()
                        throw error
                    }
                }
                server.accept().use { peer ->
                    peer.soTimeout = 8000
                    val stream = java.io.DataInputStream(peer.getInputStream().buffered())
                    // Wait until the peer has received the entire PUT. Never send response headers.
                    var header = 0
                    while (header != 0x0d0a0d0a) header = (header shl 8) or stream.readUnsignedByte()
                    stream.readFully(ByteArray(65536))
                    check(job.isActive)
                    val start = System.nanoTime()
                    job.cancelAndJoin()
                    val stopped = System.nanoTime()
                    assertTrue(job.isCancelled)
                    assertEquals(-1, stream.read())
                    if (policy.cancelHttp) assertTrue(call.isCanceled())
                    result("M6", index, name, (stopped-start)/1000, (System.nanoTime()-start)/1000, call.isCanceled())
                }
            }
        }
    }

    private fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(runner.uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText().trim() }

    private suspend fun probe(): Boolean {
        val request = Request.Builder().url(base + "probe").put(ByteArray(65536).toRequestBody()).build()
        return http.newCall(request).executeUpload(true, true) { it.code == 200 }
    }

    @Test fun network() = runBlocking(Dispatchers.IO) {
        val manager = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
        fun online() = manager.activeNetwork != null
        check(shell("cmd connectivity airplane-mode") == "disabled" && online())
        check(probe())
        val order = listOf("NO_M5", "FULL", "FULL", "NO_M5")
        order.forEachIndexed { index, name ->
            val strategy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, name)
            var attempts = 0
            var offlineAttempts = 0
            var waiting = false
            var last = UploadProgress()
            val meter = UploadMeter(65536, 100, {
                if (it.phase == "Chờ kết nối mạng") waiting = true
                last = it
            })
            val retry = UploadRecovery(context, strategy.networkAware, false, meter, null)
            val restored = AtomicLong()
            try {
                shell("cmd connectivity airplane-mode enable")
                withTimeout(20000) { while (online()) delay(50) }
                val start = System.nanoTime()
                val restore = launch {
                    delay(7500)
                    shell("cmd connectivity airplane-mode disable")
                    withTimeout(30000) { while (!online()) delay(20) }
                    restored.set(System.nanoTime())
                }
                withTimeout(50000) {
                    retry.run {
                        attempts++
                        if (!online()) offlineAttempts++
                        check(probe())
                    }
                }
                val done = System.nanoTime()
                restore.join()
                check(offlineAttempts > 0 && last.retries > 0)
                check(waiting == strategy.networkAware)
                result("M5", index, name, attempts, offlineAttempts, last.retries, waiting,
                    (restored.get()-start)/1000000, (done-start)/1000000, (done-restored.get())/1000000)
            } finally {
                shell("cmd connectivity airplane-mode disable")
            }
        }
    }

    private val scenarioPrefs get() = context.getSharedPreferences("bq-probe", Context.MODE_PRIVATE)
    private fun client() = FluxioClient(context, base.toHttpUrl(), "bq-device")
    private fun fixture(name: String = "bq-test-${UUID.randomUUID()}.bin", parts: Int = 4): Uri {
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        checkNotNull(resolver.openOutputStream(uri)).use { out ->
            repeat(parts) { n -> out.write(ByteArray(1048576) { (it * 31 + n).toByte() }) }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return uri
    }

    // Downloads rows can lose transient access between instrumentation processes. Exercise
    // ACTION_OPEN_DOCUMENT and retain the read grant in exactly the same way as the app.
    private fun selectDocument(): Uri {
        val name = "bq-${UUID.randomUUID().toString().take(7)}.bin"
        fixture(name)
        val selected = CompletableDeferred<Uri>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val launcher = activity.activityResultRegistry.register(
                    "bq-pick", ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    val uri = result.data?.data
                    if (uri == null) selected.completeExceptionally(IOException("Selection cancelled"))
                    else selected.complete(uri)
                }
                launcher.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(
                        "com.android.externalstorage.documents", "primary:Download"))
                })
            }
            val uri = runBlocking {
                withTimeout(45000) {
                    var clicked = false
                    while (!clicked && !selected.isCompleted) {
                        delay(400)
                        val root = runner.uiAutomation.rootInActiveWindow ?: continue
                        if (root.packageName?.toString()?.endsWith("documentsui") != true) continue
                        var node = root.findAccessibilityNodeInfosByText(name).firstOrNull {
                            it.text?.toString() == name || it.contentDescription?.toString() == name
                        }
                        while (node != null && !node.isClickable) node = node.parent
                        clicked = node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                    }
                    selected.await()
                }
            }
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            check(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
            return uri
        }
    }

    @Test fun processStart() {
        assumeTrue(args.getString("bq_kill") == "after_two_acks")
        val api = client()
        check(api.pendingUpload() == null)
        val uri = selectDocument()
        runBlocking(Dispatchers.IO) {
            // Stage so that the restart also exercises orphan cleanup on a cold process.
            api.uploadMultipart("fixture", uri, null, AndroidUploadPolicy.optimized.copy(workers=1,direct=false)) {
                if (it.confirmed == 2097152L) {
                    check(scenarioPrefs.edit().putString("uri", uri.toString()).putInt("pid", Process.myPid()).commit())
                    Process.killProcess(Process.myPid())
                }
            }
        }
        fail("Expected process termination")
    }

    @Test fun processResume() {
        val oldPid = scenarioPrefs.getInt("pid", -1)
        check(oldPid > 0 && oldPid != Process.myPid())
        val api = client()
        val uri = checkNotNull(api.pendingMultipartUri())
        check(uri.toString() == scenarioPrefs.getString("uri", null))
        check(resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission })
        fun staged() = context.cacheDir.listFiles().orEmpty().count { it.name.startsWith("bq-upload-") }
        val before = staged()
        try {
            var final = UploadProgress()
            runBlocking(Dispatchers.IO) {
                api.uploadMultipart("fixture", uri, null, AndroidUploadPolicy.optimized) { final = it }
            }
            assertEquals(4194304L, final.confirmed)
            assertEquals(2097152L, final.attempted)
            assertNull(api.pendingUpload())
            assertEquals(0, staged())
            result("RESTART", oldPid, Process.myPid(), final.attempted, final.confirmed, before, staged())
        } finally {
            resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            scenarioPrefs.edit().clear().commit()
        }
    }

    @Test fun missingSource() = runBlocking(Dispatchers.IO) {
        val api = client()
        val uri = fixture()
        try {
            val job = launch {
                api.uploadMultipart("fixture", uri, null, AndroidUploadPolicy.optimized.copy(workers=1)) {
                    if (it.confirmed > 0) cancel()
                }
            }
            job.join()
            check(job.isCancelled && api.pendingMultipartUri() == uri)
            check(resolver.delete(uri, null, null) == 1)
            val error = runCatching { api.uploadMultipart("fixture", uri, null, AndroidUploadPolicy.optimized) {} }
                .exceptionOrNull()
            check(error is SourceFailure || error is java.io.FileNotFoundException || error is SecurityException)
            assertFalse(checkNotNull(api.pendingUpload()).completing)
            api.abortPendingMultipart("fixture", uri)
            assertNull(api.pendingUpload())
            result("SOURCE", error.javaClass.simpleName, "cleared")
        } finally {
            resolver.delete(uri, null, null)
        }
    }
}
