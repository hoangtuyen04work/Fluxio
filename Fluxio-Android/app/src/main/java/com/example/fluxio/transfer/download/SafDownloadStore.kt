package com.example.fluxio.transfer.download

import android.content.ContentResolver
import android.content.SharedPreferences
import android.net.Uri
import com.example.fluxio.transfer.upload.TransferState
import java.io.Closeable
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.UUID
import org.json.JSONObject

/** The destination length is the durable offset, so a new process can resume without replaying bytes. */
class SafDownloadStore(
    private val resolver: ContentResolver,
    private val preferences: SharedPreferences,
    private val preferenceKey: String,
    private val fileId: UUID,
    destination: Uri
) : DownloadStore, Closeable {
    private val descriptor = requireNotNull(resolver.openFileDescriptor(destination, "rw")) {
        "Could not open the download destination."
    }
    private val channel: FileChannel = FileOutputStream(descriptor.fileDescriptor).channel
    private var lastForced = 0L

    override suspend fun load(id: UUID): DownloadWork {
        require(id == fileId)
        val saved = JSONObject(requireNotNull(preferences.getString(preferenceKey, null)))
        require(saved.getString("fileId") == id.toString())
        val length = channel.size()
        val total = saved.optLong("sizeBytes", 0L)
        if (total > 0 && length > total) throw DownloadDestinationException("Download destination is larger than the source")
        channel.position(length)
        return DownloadWork(id.toString(), total, length, saved.optString("objectVersion").ifBlank { null })
    }

    override suspend fun reset(objectVersion: String, totalBytes: Long) {
        try {
            channel.truncate(0).position(0)
            channel.force(true)
            val saved = JSONObject(requireNotNull(preferences.getString(preferenceKey, null)))
            saved.put("objectVersion", objectVersion).put("sizeBytes", totalBytes)
            if (!preferences.edit().putString(preferenceKey, saved.toString()).commit()) {
                throw IOException("Could not save download version")
            }
            lastForced = 0
        } catch (error: IOException) {
            throw DownloadDestinationException("Could not reset download destination", error)
        }
    }

    override suspend fun write(bytes: ByteArray, count: Int) {
        try {
            val buffer = ByteBuffer.wrap(bytes, 0, count)
            while (buffer.hasRemaining()) channel.write(buffer)
        } catch (error: IOException) {
            throw DownloadDestinationException("Could not write download destination", error)
        }
    }

    override suspend fun recordProgress(transferredBytes: Long) {
        if (transferredBytes - lastForced >= 1024 * 1024) {
            try { channel.force(false) } catch (error: IOException) {
                throw DownloadDestinationException("Could not sync download destination", error)
            }
            lastForced = transferredBytes
        }
    }

    override suspend fun setState(state: TransferState) {
        if (state == TransferState.COMPLETED) {
            try { channel.force(true) } catch (error: IOException) {
                throw DownloadDestinationException("Could not sync completed download", error)
            }
            if (!preferences.edit().remove(preferenceKey).commit()) {
                throw DownloadDestinationException("Could not clear completed download state")
            }
        }
    }

    override fun close() {
        channel.close()
        descriptor.close()
    }
}

class DownloadDestinationException(message: String, cause: Throwable? = null) : IOException(message, cause)
