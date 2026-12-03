package com.example.fluxio

import android.content.Context
import com.example.fluxio.diagnostics.UploadTrace
import com.example.fluxio.data.remote.CompletedPart
import com.example.fluxio.transfer.upload.MultipartResumePlanner
import com.example.fluxio.transfer.upload.OutageRetry
import com.example.fluxio.data.remote.DownloadTicket
import com.example.fluxio.data.remote.FileMetadata
import com.example.fluxio.transfer.download.DownloadControlPlane
import com.example.fluxio.transfer.download.DownloadDestinationException
import com.example.fluxio.transfer.download.DownloadRangeException
import com.example.fluxio.transfer.download.ResumableDownloadEngine
import com.example.fluxio.transfer.download.SafDownloadStore
import com.example.fluxio.transfer.download.StreamingRangeDownloader
import android.net.Uri
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody
import okio.BufferedSink
import android.provider.OpenableColumns
import org.json.JSONArray
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay

internal class FluxioClient(private val context: Context, private val endpoint: HttpUrl, private val account: String) {
    private val recovery = context.getSharedPreferences("fluxio-upload-recovery", Context.MODE_PRIVATE)
    private val downloadRecovery = context.getSharedPreferences("fluxio-download-recovery", Context.MODE_PRIVATE)
    private val downloadKey = "pending::$endpoint::$account"

    data class PendingDownload(val fileId: UUID, val destination: Uri, val fileName: String)

    fun pendingDownload(): PendingDownload? = downloadRecovery.getString(downloadKey, null)?.let { raw ->
        runCatching {
            JSONObject(raw).let { PendingDownload(UUID.fromString(it.getString("fileId")),
                Uri.parse(it.getString("destination")), it.getString("fileName")) }
        }.getOrNull()
    }

    fun discardPendingDownload() {
        downloadRecovery.edit().remove(downloadKey).apply()
    }

    fun pendingMultipartUri(): Uri? = recovery.getString("pending", null)?.let {
        runCatching { Uri.parse(JSONObject(it).getString("uri")) }.getOrNull()
    }

    fun discardPendingMultipart() {
        recovery.edit().remove("pending").apply()
    }
    private val http = OkHttpClient.Builder()
        .followRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .eventListenerFactory { call ->
            val tag = call.request().tag(TraceRequest::class.java)
            if (tag == null) EventListener.NONE else UploadHttpEvents(tag)
        }
        .build()

    private data class TraceRequest(val trace: UploadTrace, val phase: String, val partNumber: Int?)

    private class UploadHttpEvents(private val tag: TraceRequest) : EventListener() {
        private val started = System.nanoTime()
        private fun mark(name: String, bytes: Long? = null, detail: String = "") =
            tag.trace.event("http_${tag.phase}_$name", tag.partNumber, bytes,
                UploadTrace.millis(System.nanoTime() - started), detail = detail)

        override fun connectionAcquired(call: Call, connection: Connection) = mark("connection")
        override fun requestBodyEnd(call: Call, byteCount: Long) = mark("request_sent", byteCount)
        override fun responseHeadersStart(call: Call) = mark("response_start")
        override fun callEnd(call: Call) = mark("call_end")
        override fun callFailed(call: Call, ioe: IOException) =
            mark("call_failed", detail = ioe.javaClass.simpleName)
    }

    private fun Request.traced(trace: UploadTrace?, phase: String, partNumber: Int? = null): Request =
        if (trace == null) this else newBuilder()
            .tag(TraceRequest::class.java, TraceRequest(trace, phase, partNumber)).build()

    fun login(username: String, password: String): String {
        val body = JSONObject().put("username", username).put("password", password)
            .toString().toRequestBody("application/json".toMediaType())
        return json(Request.Builder().url(api("auth", "login")).post(body).build())
            .getString("accessToken")
    }

    fun upload(token: String, source: Uri): UUID {
        val ticket = json(
            authenticated(api("mvp", "files"), token)
                .post(ByteArray(0).toRequestBody()).build()
        )
        val id = UUID.fromString(ticket.getString("fileId"))
        val encrypted = File.createTempFile("fluxio-", ".enc", context.cacheDir)
        try {
            val input = checkNotNull(context.contentResolver.openInputStream(source)) {
                "Could not open the selected file."
            }
            input.use { content ->
                encrypted.outputStream().buffered().use { output ->
                    EncryptedFile.encrypt(id, content, output, DeviceKeys.wrappingKey(create = true))
                }
            }
            val body = encrypted.asRequestBody("application/octet-stream".toMediaType())
            execute(Request.Builder().url(ticket.getString("url")).put(body).build()) {}
            return id
        } finally {
            encrypted.delete()
        }
    }

    fun uploadSingle(token: String, source: Uri, trace: UploadTrace? = null): UUID {
        val metadata = sourceMetadata(source)
        trace?.event("source_metadata", bytes = metadata.size)
        val requestJson = JSONObject()
            .put("fileName", metadata.name)
            .put("contentType", metadata.contentType)
            .put("sizeBytes", metadata.size)
        val ticket = tracedJson(trace, "create", authenticated(api("single-uploads"), token)
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .post(requestJson.toString().toRequestBody("application/json".toMediaType())).build())
        val put = ticket.getJSONObject("put")
        val uploadId = ticket.getString("uploadId")
        trace?.uploadId = uploadId
        val putStarted = System.nanoTime()
        try {
            execute(Request.Builder().url(put.getString("url"))
                .put(uriBody(source, 0, metadata.size, metadata.contentType, trace)).build()
                .traced(trace, "put")) {}
            trace?.event("put_ok", bytes = metadata.size, durationMillis = UploadTrace.millis(System.nanoTime() - putStarted))
        } catch (error: Throwable) {
            trace?.event("put_failed", bytes = metadata.size, durationMillis = UploadTrace.millis(System.nanoTime() - putStarted), detail = failureDetail(error))
            throw error
        }
        val completed = tracedJson(trace, "complete", authenticated(api("single-uploads", uploadId, "complete"), token)
            .header("Idempotency-Key", UUID.randomUUID().toString())
            .post(ByteArray(0).toRequestBody()).build())
        return UUID.fromString(completed.getString("fileId"))
    }

    suspend fun uploadMultipart(token: String, source: Uri, trace: UploadTrace? = null): UUID {
        val metadata = sourceMetadata(source)
        trace?.event("source_metadata", bytes = metadata.size)
        val saved = recovery.getString("pending", null)?.let(::JSONObject)
        require(saved == null || (saved.getString("uri") == source.toString() &&
            saved.getString("endpoint") == endpoint.toString() &&
            saved.getLong("size") == metadata.size && saved.getString("name") == metadata.name)) {
            "Another multipart upload is pending recovery. Sign in and resume it first."
        }

        val draft = saved ?: JSONObject().put("uri", source.toString())
            .put("endpoint", endpoint.toString()).put("name", metadata.name)
            .put("size", metadata.size).put("createKey", UUID.randomUUID().toString())
            .also { check(recovery.edit().putString("pending", it.toString()).commit()) }
        val session = if (draft.has("uploadId")) draft else {
            val create = JSONObject().put("fileName", metadata.name)
                .put("contentType", metadata.contentType).put("sizeBytes", metadata.size)
            val created = retryAfterOutage(trace) {
                tracedJson(trace, "create", authenticated(api("uploads"), token)
                    .header("Idempotency-Key", draft.getString("createKey"))
                    .post(create.toString().toRequestBody("application/json".toMediaType())).build())
            }
            draft.put("uploadId", created.getString("uploadId"))
                .put("partSizeBytes", created.getLong("partSizeBytes"))
                .put("partCount", created.getInt("partCount"))
                .also { check(recovery.edit().putString("pending", it.toString()).commit()) }
        }

        val uploadId = session.getString("uploadId")
        trace?.uploadId = uploadId
        val partSize = session.getLong("partSizeBytes")
        val partCount = session.getInt("partCount")
        trace?.event("multipart_plan", bytes = metadata.size, detail = "partSizeBytes=$partSize;partCount=$partCount;concurrency=$OPTIMIZED_UPLOAD_CONCURRENCY")
        check(partCount.toLong() == (metadata.size + partSize - 1) / partSize)
        var completed: List<CompletedPart>

        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                val listed = tracedJson(trace, "list_parts", authenticated(api("uploads", uploadId, "parts"), token).get().build())
                    .getJSONArray("parts")
                val serverParts = (0 until listed.length()).map { index ->
                    val part = listed.getJSONObject(index)
                    CompletedPart(part.getInt("partNumber"), part.getString("etag"), part.getLong("sizeBytes"))
                }

                val plan = MultipartResumePlanner.plan(metadata.size, partSize, serverParts)
                trace?.event("reconcile", detail = "confirmed=${plan.confirmed.size};missing=${plan.missing.size}")
                if (plan.missing.isEmpty()) {
                    completed = plan.confirmed
                    break
                }
                val acknowledged = plan.confirmed.toMutableList()

                for (batch in plan.missing.chunked(32)) {
                    val numbers = JSONArray().also { array -> batch.forEach { array.put(it.partNumber) } }
                    val signed = tracedJson(trace, "sign_parts", authenticated(api("uploads", uploadId, "part-urls"), token)
                        .post(JSONObject().put("partNumbers", numbers).toString()
                            .toRequestBody("application/json".toMediaType())).build()).getJSONArray("parts")
                    val partsByNumber = (0 until signed.length()).associate { index ->
                        signed.getJSONObject(index).let { it.getInt("partNumber") to it }
                    }

                    val uploadSlots = Semaphore(OPTIMIZED_UPLOAD_CONCURRENCY)
                    acknowledged += coroutineScope {
                        batch.map { range -> async(Dispatchers.IO) {
                            uploadSlots.withPermit {
                                uploadStreamingPart(source, metadata, partSize,
                                    requireNotNull(partsByNumber[range.partNumber]), trace)
                            }
                        } }.awaitAll()
                    }
                }
                completed = acknowledged.sortedBy { it.partNumber }
                break
            } catch (error: IOException) {
                if (!OutageRetry.shouldRetry(error.message)) {
                    discardExpiredSession(error)
                    throw error
                }
                trace?.event("recovery_wait", detail = failureDetail(error))
                delay(5_000)
            }
        }

        val completedParts = JSONArray().also { array -> completed.forEach { part ->
            array.put(JSONObject().put("partNumber", part.partNumber)
                .put("etag", part.etag).put("sizeBytes", part.sizeBytes))
        } }
        val completeKey = session.optString("completeKey").ifBlank { UUID.randomUUID().toString().also {
            session.put("completeKey", it)
            check(recovery.edit().putString("pending", session.toString()).commit())
        } }
        val result = retryAfterOutage(trace) {
            tracedJson(trace, "complete", authenticated(api("uploads", uploadId, "complete"), token)
                .header("Idempotency-Key", completeKey)
                .post(JSONObject().put("parts", completedParts).toString()
                    .toRequestBody("application/json".toMediaType())).build())
        }
        recovery.edit().remove("pending").apply()
        return UUID.fromString(result.getString("fileId"))
    }

    private suspend fun <T> retryAfterOutage(trace: UploadTrace?, request: () -> T): T {
        while (true) {
            currentCoroutineContext().ensureActive()
            try { return request() } catch (error: IOException) {
                if (!OutageRetry.shouldRetry(error.message)) {
                    discardExpiredSession(error)
                    throw error
                }
                trace?.event("recovery_wait", detail = failureDetail(error))
                delay(5_000)
            }
        }
    }

    private fun discardExpiredSession(error: IOException) {
        if (error.message?.contains("HTTP 404") == true ||
            error.message?.contains("HTTP 410") == true) discardPendingMultipart()
    }

    private fun uploadStreamingPart(
        source: Uri,
        metadata: SourceMetadata,
        partSize: Long,
        part: JSONObject,
        trace: UploadTrace?
    ): CompletedPart {
        val number = part.getInt("partNumber")
        val offset = (number - 1L) * partSize
        val length = minOf(partSize, metadata.size - offset)
        var etag = ""
        val started = System.nanoTime()
        try {
            execute(Request.Builder().url(part.getString("url"))
                .put(seekableUriBody(source, offset, length, metadata.contentType, trace, number)).build()
                .traced(trace, "part", number)) { response ->
                etag = checkNotNull(response.header("ETag")).replace("\"", "")
            }
            trace?.event("part_ok", partNumber = number, bytes = length,
                durationMillis = UploadTrace.millis(System.nanoTime() - started))
        } catch (error: Throwable) {
            trace?.event("part_failed", partNumber = number, bytes = length,
                durationMillis = UploadTrace.millis(System.nanoTime() - started),
                detail = failureDetail(error))
            throw error
        }
        return CompletedPart(number, etag, length)
    }

    private data class SourceMetadata(val name: String, val contentType: String, val size: Long)

    private fun sourceMetadata(source: Uri): SourceMetadata {
        var name = "upload.bin"
        var size = -1L
        context.contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = cursor.getString(it) }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }?.let { if (!cursor.isNull(it)) size = cursor.getLong(it) }
            }
        }
        require(size > 0) { "The selected file must report an exact positive size." }
        return SourceMetadata(name, context.contentResolver.getType(source) ?: "application/octet-stream", size)
    }

    private fun uriBody(source: Uri, offset: Long, length: Long, contentType: String,
                        trace: UploadTrace? = null) = object : RequestBody() {
        override fun contentType() = contentType.toMediaType()
        override fun contentLength() = length
        override fun writeTo(sink: BufferedSink) {
            val bodyStarted = System.nanoTime()
            var readNanos = 0L
            var writeNanos = 0L
            var transferred = 0L
            //
            val input = checkNotNull(context.contentResolver.openInputStream(source))
            input.use {
                var skipped = 0L
                while (skipped < offset) {
                    val count = it.skip(offset - skipped)
                    check(count > 0) { "Source cannot seek to upload offset" }
                    skipped += count
                }
                //
                val buffer = ByteArray(64 * 1024)
                var remaining = length
                while (remaining > 0) {
                    val readStarted = System.nanoTime()
                    val count = it.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                    readNanos += System.nanoTime() - readStarted
                    check(count >= 0) { "Source ended before declared size" }
                    val writeStarted = System.nanoTime()
                    sink.write(buffer, 0, count)
                    writeNanos += System.nanoTime() - writeStarted
                    remaining -= count
                    transferred += count
                }
            }
            trace?.event("body_written", bytes = transferred,
                durationMillis = UploadTrace.millis(System.nanoTime() - bodyStarted),
                readMillis = UploadTrace.millis(readNanos), writeMillis = UploadTrace.millis(writeNanos))
        }
    }

    /**
     * Opens an independent file descriptor for every multipart worker and seeks directly to the
     * part offset. Workers never share a channel or file position, so no application-level I/O
     * lock is required and later parts do not scan through earlier bytes with InputStream.skip().
     */
    private fun seekableUriBody(
        source: Uri,
        offset: Long,
        length: Long,
        contentType: String,
        trace: UploadTrace? = null,
        partNumber: Int? = null
    ) = object : RequestBody() {
        override fun contentType() = contentType.toMediaType()
        override fun contentLength() = length
        override fun writeTo(sink: BufferedSink) {
            val bodyStarted = System.nanoTime()
            var readNanos = 0L
            var writeNanos = 0L
            var transferred = 0L
            val openStarted = System.nanoTime()
            val descriptor = checkNotNull(context.contentResolver.openFileDescriptor(source, "r")) {
                "Could not open the selected file for random access."
            }
            descriptor.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    input.channel.position(offset)
                    val openMillis = UploadTrace.millis(System.nanoTime() - openStarted)
                    val buffer = ByteArray(64 * 1024)
                    var remaining = length
                    while (remaining > 0) {
                        val readStarted = System.nanoTime()
                        val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        readNanos += System.nanoTime() - readStarted
                        check(count >= 0) { "Source ended before declared part size" }
                        val writeStarted = System.nanoTime()
                        sink.write(buffer, 0, count)
                        writeNanos += System.nanoTime() - writeStarted
                        remaining -= count
                        transferred += count
                    }
                    trace?.event("body_written", partNumber = partNumber, bytes = transferred,
                        durationMillis = UploadTrace.millis(System.nanoTime() - bodyStarted),
                        readMillis = UploadTrace.millis(readNanos), writeMillis = UploadTrace.millis(writeNanos),
                        detail = "openSeekMs=$openMillis")
                }
            }
        }
    }

    suspend fun downloadResumable(token: String, id: UUID, destination: Uri, fileName: String) {
        val previous = pendingDownload()
        require(previous == null || (previous.fileId == id && previous.destination == destination)) {
            "Another download is pending. Resume or cancel it first."
        }
        if (previous == null) {
            val pending = JSONObject().put("fileId", id.toString())
                .put("destination", destination.toString()).put("fileName", fileName)
            check(downloadRecovery.edit().putString(downloadKey, pending.toString()).commit()) {
                "Could not save download state"
            }
        }
        val control = DownloadControlPlane {
            val response = json(authenticated(api("files", id.toString(), "download-ticket"), token)
                .post(ByteArray(0).toRequestBody()).build())
            val file = response.getJSONObject("file")
            DownloadTicket(FileMetadata(file.getString("fileId"), file.getString("fileName"),
                file.optString("contentType").ifBlank { null }, file.getLong("sizeBytes"),
                file.getString("objectVersion"), file.getString("createdAt")),
                response.getString("url"), response.getString("expiresAt"), response.getBoolean("rangeSupported"))
        }
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                SafDownloadStore(context.contentResolver, downloadRecovery, downloadKey, id, destination).use { store ->
                    ResumableDownloadEngine(store, control, StreamingRangeDownloader(http)).run(id)
                }
                return
            } catch (error: IOException) {
                if (error is DownloadDestinationException || error is DownloadRangeException ||
                    !OutageRetry.shouldRetry(error.message)) throw error
                delay(5_000)
            }
        }
    }

    private fun api(vararg segments: String): HttpUrl = endpoint.newBuilder()
        .addPathSegments("api/v1").apply { segments.forEach { addPathSegment(it) } }.build()

    private fun authenticated(url: HttpUrl, token: String): Request.Builder =
        Request.Builder().url(url).header("Authorization", "Bearer $token")

    private fun json(request: Request): JSONObject = execute(request) {
        JSONObject(checkNotNull(it.body).string())
    }

    private fun tracedJson(trace: UploadTrace?, phase: String, request: Request): JSONObject {
        val started = System.nanoTime()
        return try {
            json(request.traced(trace, phase)).also {
                trace?.event("${phase}_ok", durationMillis = UploadTrace.millis(System.nanoTime() - started))
            }
        } catch (error: Throwable) {
            trace?.event("${phase}_failed", durationMillis = UploadTrace.millis(System.nanoTime() - started),
                detail = failureDetail(error))
            throw error
        }
    }

    private fun <T> execute(request: Request, read: (Response) -> T): T =
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Request failed (HTTP ${response.code}).")
            read(response)
        }

    private companion object {
        const val OPTIMIZED_UPLOAD_CONCURRENCY = 4
        fun failureDetail(error: Throwable): String = error.javaClass.simpleName +
            (error.message?.takeIf { it.startsWith("Request failed (HTTP ") }?.let { ":$it" } ?: "")
    }
}
