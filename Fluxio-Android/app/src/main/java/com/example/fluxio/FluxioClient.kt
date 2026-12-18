package com.example.fluxio

import android.content.Context
import com.example.fluxio.diagnostics.UploadTrace
import com.example.fluxio.data.remote.CompletedPart
import com.example.fluxio.transfer.upload.*
import androidx.room.Room
import com.example.fluxio.transfer.persistence.RoomTransferStore
import com.example.fluxio.transfer.persistence.TransferDatabase
import com.example.fluxio.transfer.persistence.TransferEntity
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CancellationException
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
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay

internal class FluxioClient(private val context: Context, private val endpoint: HttpUrl, private val account: String) {
    private val uploadKey = "pending::$endpoint::$account"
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

    data class PendingUpload(val uri: Uri, val name: String, val size: Long, val completing: Boolean)

    fun pendingUpload(): PendingUpload? = recovery.getString(uploadKey, null)?.let { raw ->
        JSONObject(raw).let {
            PendingUpload(Uri.parse(it.getString("uri")), it.getString("name"), it.getLong("size"),
                it.has("completeKey"))
        }
    }

    fun pendingMultipartUri(): Uri? = pendingUpload()?.uri

    private fun discardPendingMultipart() {
        check(recovery.edit().remove(uploadKey).commit()) { "Không thể cập nhật phiên tải lên." }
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

    private val uploadHttp = http.newBuilder().retryOnConnectionFailure(false).build()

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

    suspend fun uploadMultipart(
        token: String, source: Uri, trace: UploadTrace?, policy: AndroidUploadPolicy,
        labFile: LabFile? = null,
        onProgress: (UploadProgress) -> Unit
    ): UUID {
        val saved = recovery.getString(uploadKey, null)?.let(::JSONObject)
        // A complete replay needs only the persisted payload. The source may no longer exist.
        val metadata = if (saved?.has("completeKey") == true) {
            SourceMetadata(saved.getString("name"), "application/octet-stream", saved.getLong("size"))
        } else try {
            sourceMetadata(source)
        } catch (error: Exception) {
            if (saved != null && saved.getString("uri") == source.toString() &&
                (error is SecurityException || error is java.io.FileNotFoundException || error is IllegalArgumentException)) {
                database(context).transfers().setState(saved.getString("createKey"),
                    TransferState.REQUIRES_RESELECTION, System.currentTimeMillis())
                throw SourceFailure(IOException(error))
            }
            throw error
        }
        val meter = UploadMeter(metadata.size, policy.progressIntervalMs, onProgress)
        val retry = UploadRecovery(context, policy.networkAware, endpoint.host == "127.0.0.1", meter, trace)
        require(saved == null || (saved.getString("uri") == source.toString() &&
            saved.getLong("size") == metadata.size && saved.getString("name") == metadata.name)) {
            "Có phiên tải lên chưa hoàn tất. Hãy đăng nhập lại để tiếp tục hoặc hủy phiên đó."
        }
        val draft = saved ?: JSONObject().put("uri", source.toString()).put("name", metadata.name)
            .put("size", metadata.size).put("createKey", UUID.randomUUID().toString())
        if (labFile != null) {
            require(labFile.uri == source && labFile.bytes == metadata.size) { "Tệp đã thay đổi, hãy chọn lại." }
            draft.put("deviceUnit", labFile.unit)
        }
        val deviceUnit = draft.optLong("deviceUnit", 0L)
        if (deviceUnit > 0) check(account == "bq-lab" && endpoint.host == "10.0.2.2")
        fun persist() = check(recovery.edit().putString(uploadKey, draft.toString()).commit())

        suspend fun request(phase: String, request: Request): JSONObject {
            val started = System.nanoTime()
            try {
                return uploadHttp.newCall(request.traced(trace, phase)).executeUpload(policy.cancelHttp, false) {
                    JSONObject(it.body.string())
                }.also {
                    trace?.event("${phase}_ok", durationMillis = UploadTrace.millis(System.nanoTime() - started))
                }
            } catch (error: IOException) {
                trace?.event("${phase}_failed", detail = failureDetail(error))
                throw error
            }
        }

        val localId = draft.getString("createKey")
        val dao = database(context).transfers()
        val store = RoomTransferStore(dao, UUID.fromString(localId))
        val jsonType = "application/json".toMediaType()
        try {
            if (!draft.has("completeKey")) {
                val start = System.nanoTime()
                AndroidUploadSource.prepare(context, source, metadata.size, policy.direct, meter).use { input ->
                    trace?.event("source_ready", bytes = if (input.staged) metadata.size else 0,
                        durationMillis = UploadTrace.millis(System.nanoTime() - start),
                        detail = "staged=${input.staged};fallback=${input.staged && policy.direct}")
                    currentCoroutineContext().ensureActive()
                    if (!draft.has("uploadId")) {
                        persist()
                        val body = JSONObject().put("fileName", metadata.name)
                            .put("contentType", metadata.contentType).put("sizeBytes", metadata.size)
                        if (deviceUnit > 0) body.put("fileName", "lab-device.bin")
                            .put("contentType", "application/octet-stream").put("labPartSizeBytes", deviceUnit)
                        val created = retry.run {
                            request("create", authenticated(api("uploads"), token)
                                .header("Idempotency-Key", localId)
                                .post(body.toString().toRequestBody(jsonType)).build())
                        }
                        if (deviceUnit > 0) check(created.optBoolean("labDevice") &&
                            created.getLong("partSizeBytes") == deviceUnit) { "Hãy cập nhật máy chủ thử." }
                        draft.put("uploadId", created.getString("uploadId"))
                            .put("partSizeBytes", created.getLong("partSizeBytes"))
                            .put("partCount", created.getInt("partCount"))
                        persist()
                    }
                    val id = draft.getString("uploadId")
                    trace?.uploadId = id
                    val partSize = draft.getLong("partSizeBytes")
                    val count = draft.getInt("partCount")
                    check(partSize > 0 && count.toLong() == (metadata.size - 1) / partSize + 1)
                    trace?.event("multipart_plan", bytes = metadata.size,
                        detail = "partSizeBytes=$partSize;partCount=$count;concurrency=${policy.workers}")
                    val now = System.currentTimeMillis()
                    if (dao.transfer(localId) == null) {
                        dao.putTransfer(TransferEntity(localId, id, null, "UPLOAD", source.toString(), null,
                            metadata.name, metadata.size, 0, partSize, null, TransferState.RUNNING, 0,
                            null, true, now, now))
                    }
                    val completed = retry.run {
                        store.setState(TransferState.RECONCILING)
                        val listed = request("list_parts", authenticated(api("uploads", id, "parts"), token)
                            .get().build()).getJSONArray("parts")
                        val server = (0 until listed.length()).map { index ->
                            val part = listed.getJSONObject(index)
                            CompletedPart(part.getInt("partNumber"), part.getString("etag"), part.getLong("sizeBytes"))
                        }
                        val savedParts = if (server.isEmpty()) emptyList() else store.acknowledgedParts()
                        if (server.isNotEmpty()) meter.emit("Đang kiểm tra các phần đã gửi")
                        val plan = MultipartResumePlanner.verifiedPlan(metadata.size, partSize, server,
                            savedParts, input::digestOf)
                        store.reconcile(plan.confirmed)
                        meter.reconcile(plan.confirmed.sumOf { it.sizeBytes }, count, plan.confirmed.map { it.partNumber })
                        trace?.event("reconcile", detail = "server=${server.size};confirmed=${plan.confirmed.size};missing=${plan.missing.size}")
                        store.setState(TransferState.RUNNING)
                        val uploaded = runPartQueue(plan.missing, policy.workers, sign = { batch ->
                            val numbers = JSONArray().also { array -> batch.forEach { array.put(it.partNumber) } }
                            val signed = request("sign_parts", authenticated(api("uploads", id, "part-urls"), token)
                                .post(JSONObject().put("partNumbers", numbers).toString()
                                    .toRequestBody(jsonType)).build()).getJSONArray("parts")
                            (0 until signed.length()).associate { index ->
                                signed.getJSONObject(index).let { it.getInt("partNumber") to it.getString("url") }
                            }
                        }) { range, url ->
                            meter.worker(range.partNumber, true)
                            val confirmed = try {
                                val ack = uploadPart(input, range, metadata.contentType, url, policy, meter, trace) {
                                    dao.saveEstimate(localId, it, System.currentTimeMillis())
                                    meter.checkpointWritten()
                                }
                                store.confirm(ack)
                                ack
                            } finally {
                                meter.worker(range.partNumber, false)
                            }
                            meter.ack(confirmed.sizeBytes, confirmed.partNumber)
                            confirmed
                        }
                        (uploaded + plan.confirmed).sortedBy { it.partNumber }
                    }
                    check(completed.size == count)
                    val parts = JSONArray().also { array -> completed.forEach { part ->
                        array.put(JSONObject().put("partNumber", part.partNumber)
                            .put("etag", part.etag).put("sizeBytes", part.sizeBytes))
                    } }
                    // A response can be lost after the server commits. Replay exactly this payload/key
                    // instead of listing parts on an upload that has already been finalized.
                    draft.put("completeKey", UUID.randomUUID().toString()).put("parts", parts)
                    persist()
                }
            } else {
                val count = draft.getInt("partCount")
                meter.reconcile(metadata.size, count, (1..count).toList())
            }
            val id = draft.getString("uploadId")
            trace?.uploadId = id
            meter.emit("Đang xác nhận tệp")
            val result = retry.run {
                request("complete", authenticated(api("uploads", id, "complete"), token)
                    .header("Idempotency-Key", draft.getString("completeKey"))
                    .post(JSONObject().put("parts", draft.getJSONArray("parts")).toString()
                        .toRequestBody(jsonType)).build())
            }
            val fileId = UUID.fromString(result.getString("fileId"))
            store.setState(TransferState.COMPLETED)
            discardPendingMultipart()
            meter.emit("Hoàn tất")
            return fileId
        } catch (error: Exception) {
            meter.stopped()
            val httpError = error as? UploadHttpFailure
            if (httpError != null && !httpError.partRequest && httpError.status in setOf(404, 410)) {
                discardPendingMultipart()
            }
            withContext(NonCancellable) {
                store.setState(when {
                    error is CancellationException -> TransferState.PAUSED
                    httpError?.status == 401 -> TransferState.AUTH_REQUIRED
                    error is SecurityException || error is SourceFailure ||
                        error is java.io.FileNotFoundException -> TransferState.REQUIRES_RESELECTION
                    else -> TransferState.FAILED
                })
            }
            throw error
        } finally {
            trace?.event("android_metrics", detail = meter.summary())
        }
    }

    suspend fun abortPendingMultipart(token: String, source: Uri) {
        val saved = recovery.getString(uploadKey, null)?.let(::JSONObject) ?: return
        if (saved.getString("uri") != source.toString()) return
        // A completion with an unknown outcome must be replayed, not erased.
        if (saved.has("completeKey")) return
        if (saved.has("uploadId")) {
            val request = authenticated(api("uploads", saved.getString("uploadId")), token).delete().build()
            try {
                val call = uploadHttp.newCall(request)
                call.timeout().timeout(3, TimeUnit.SECONDS)
                call.executeUpload(true, false) { Unit }
            } catch (_: IOException) {
                // Local cancellation still wins. The server expires unreachable sessions.
            }
        }
        discardPendingMultipart()
        database(context).transfers().setState(saved.getString("createKey"), TransferState.CANCELLED,
            System.currentTimeMillis())
    }

    private suspend fun uploadPart(
        input: AndroidUploadSource, range: PartRange, mime: String, url: String,
        policy: AndroidUploadPolicy, meter: UploadMeter, trace: UploadTrace?,
        saveEstimate: (Long) -> Unit
    ): CompletedPart {
        val ctx = currentCoroutineContext()
        val number = range.partNumber
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val body = object : RequestBody() {
            override fun isOneShot() = true
            override fun contentType() = mime.toMediaType()
            override fun contentLength() = range.sizeBytes
            override fun writeTo(sink: BufferedSink) {
                val stream = try {
                    input.open(range.offsetBytes)
                } catch (failure: IOException) {
                    throw SourceFailure(failure)
                }
                stream.use {
                    var lastSaved = 0L
                    copyRange(it, range.sizeBytes, { ctx.ensureActive() }) { buffer, count, copied ->
                        digest.update(buffer, 0, count)
                        sink.write(buffer, 0, count)
                        val bytes = meter.wrote(count)
                        if (!policy.checkpointOnAckOnly && copied - lastSaved >= 256 * 1024) {
                            saveEstimate(bytes)
                            lastSaved = copied
                        }
                    }
                }
            }
        }
        val start = System.nanoTime()
        trace?.event("part_start", number, range.sizeBytes)
        try {
            val call = uploadHttp.newCall(Request.Builder().url(url).put(body).build().traced(trace, "part", number))
            val etag = call.executeUpload(policy.cancelHttp, true) {
                checkNotNull(it.header("ETag")).trim('"').also { tag -> check(tag.isNotBlank()) }
            }
            trace?.event("part_ok", number, range.sizeBytes, UploadTrace.millis(System.nanoTime() - start))
            val checksum = digest.finishBase64()
            if (account == "bq-lab" && endpoint.host == "10.0.2.2") {
                val hash = java.util.Base64.getDecoder().decode(checksum)
                check(java.math.BigInteger(1, hash).toString(16).padStart(64, '0') == etag) {
                    "SHA-256 của phần $number không khớp."
                }
            }
            return CompletedPart(number, etag, range.sizeBytes, checksum)
        } catch (failure: Exception) {
            trace?.event("part_failed", number, range.sizeBytes,
                UploadTrace.millis(System.nanoTime() - start), detail = failureDetail(failure))
            throw failure
        }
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
        @Volatile private var db: TransferDatabase? = null
        fun database(context: Context): TransferDatabase = db ?: synchronized(this) {
            db ?: Room.databaseBuilder(context.applicationContext, TransferDatabase::class.java,
                "fluxio-transfers.db").build().also { db = it }
        }
        fun failureDetail(error: Throwable): String = error.javaClass.simpleName +
            (error.message?.takeIf { it.startsWith("Request failed (HTTP ") }?.let { ":$it" } ?: "")
    }
}
