package com.example.fluxio

import android.content.ContentValues
import android.provider.MediaStore
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.fluxio.transfer.upload.AndroidUploadPolicy
import com.example.fluxio.transfer.upload.UploadProgress
import java.io.BufferedInputStream
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assume.assumeTrue

/** Real ContentResolver, Room and OkHttp. The local server stands in for control plane + object store. */
@RunWith(AndroidJUnit4::class)
class MultipartAndroidTest {
    @Test fun lostCompletionCanBeReplayedWithoutResendingBytes() {
        assumeTrue(android.os.Build.VERSION.SDK_INT >= 29)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val resolver = context.contentResolver
        val bytes = ByteArray(4 * 512 * 1024 + 153) { ((it * 31) xor (it shr 16)).toByte() }
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "bq-test-${UUID.randomUUID()}.bin")
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use { it.write(bytes) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            LocalUploadServer().use { server ->
                val policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR)
                val api = FluxioClient(context, server.endpoint.toHttpUrl(), "bq-test")
                var stats = UploadProgress()
                runBlocking(Dispatchers.IO) {
                    val result = runCatching {
                        api.uploadMultipart("local-test", uri, null, policy) { stats = it }
                    }
                    assertTrue("Expected failed completion, got $result", result.exceptionOrNull() is IOException)
                    assertEquals(uri, api.pendingMultipartUri())
                    assertEquals(bytes.size.toLong(), stats.confirmed)
                    assertEquals(if (policy.direct) 0L else bytes.size.toLong(), stats.staged)
                    assertEquals(if (policy.checkpointOnAckOnly) 0L else 8L, stats.progressWrites)
                    Log.i("FluxioTest", "${BuildConfig.FLAVOR} $stats")
                    assertTrue(api.pendingUpload()!!.completing)
                    assertEquals(1, resolver.delete(uri, null, null))
                    val fresh = FluxioClient(context, server.endpoint.toHttpUrl(), "bq-test")
                    assertEquals(server.fileId, fresh.uploadMultipart("local-test", uri, null, policy) {})
                    assertNull(fresh.pendingMultipartUri())
                }
                assertEquals(5, server.chunks.size)
                assertEquals(5, server.puts.get())
                assertEquals(2, server.completions.size)
                assertEquals(server.completions.first(), server.completions.last())
                val restored = java.io.ByteArrayOutputStream()
                server.chunks.toSortedMap().values.forEach { restored.write(it) }
                assertArrayEquals(bytes, restored.toByteArray())
            }
        } finally {
            resolver.delete(uri, null, null)
        }
    }
}

private class LocalUploadServer : Closeable {
    private val socket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    private val pool = Executors.newFixedThreadPool(6)
    private val first = AtomicBoolean(true)
    val endpoint = "http://127.0.0.1:${socket.localPort}/"
    val fileId: UUID = UUID.randomUUID()
    val chunks = ConcurrentHashMap<Int, ByteArray>()
    val puts = java.util.concurrent.atomic.AtomicInteger()
    val completions = java.util.concurrent.CopyOnWriteArrayList<Pair<String, String>>()

    init {
        pool.execute {
            while (!socket.isClosed) {
                val peer = try { socket.accept() } catch (_: IOException) { break }
                pool.execute { peer.use(::respond) }
            }
        }
    }

    private fun respond(peer: Socket) {
        peer.soTimeout = 10_000
        val input = BufferedInputStream(peer.getInputStream())
        fun line(): String = buildString {
            while (true) {
                val c = input.read()
                if (c < 0 || c == 10) break
                if (c != 13) append(c.toChar())
            }
        }
        val path = line().split(' ')[1]
        val headers = generateSequence { line().takeIf(String::isNotEmpty) }
            .associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() }
        val body = ByteArray(headers["content-length"]?.toInt() ?: 0)
        java.io.DataInputStream(input).readFully(body)
        var status = "200 OK"
        var extra = ""
        val data = when {
            path.endsWith("/uploads") ->
                """{"uploadId":"${UUID.randomUUID()}","partSizeBytes":524288,"partCount":5}"""
            path.endsWith("/parts") -> """{"parts":[]}"""
            path.endsWith("/part-urls") -> {
                val numbers = JSONObject(String(body)).getJSONArray("partNumbers")
                val parts = JSONArray()
                for (i in 0 until numbers.length()) {
                    val number = numbers.getInt(i)
                    parts.put(JSONObject().put("partNumber", number).put("url", "${endpoint}put/$number"))
                }
                JSONObject().put("parts", parts).toString()
            }
            path.startsWith("/put/") -> {
                val n = path.substringAfterLast('/').toInt()
                chunks[n] = body
                puts.incrementAndGet()
                extra = "ETag: part-$n\r\n"
                ""
            }
            path.endsWith("/complete") -> {
                completions.add(headers.getValue("idempotency-key") to String(body))
                // Force a non-retryable auth error so the next client must replay the completion.
                if (first.getAndSet(false)) status = "401 Unauthorized"
                """{"fileId":"$fileId"}"""
            }
            else -> error("Unexpected test request")
        }
        peer.getOutputStream().write(("HTTP/1.1 $status\r\n${extra}Connection: close\r\n" +
            "Content-Length: ${data.toByteArray().size}\r\n\r\n$data").toByteArray())
    }

    override fun close() {
        socket.close()
        pool.shutdownNow()
    }
}
