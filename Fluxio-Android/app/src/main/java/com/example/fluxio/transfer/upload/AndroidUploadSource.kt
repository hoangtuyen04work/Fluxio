package com.example.fluxio.transfer.upload

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class SourceFailure(cause: IOException) : IOException("Không đọc được nguồn hoặc cache.", cause)

/** Keep both paths bounded in RAM. Each part opens a new descriptor and owns its position. */
internal class AndroidUploadSource private constructor(
    private val context: Context,
    private val uri: Uri,
    private val cache: File?
) : Closeable {
    val staged get() = cache != null

    fun open(offset: Long): FileInputStream {
        val input = cache?.inputStream() ?: ParcelFileDescriptor.AutoCloseInputStream(
            context.contentResolver.openFileDescriptor(uri, "r") ?: throw IOException("Source unavailable")
        )
        try {
            input.channel.position(offset)
            return input
        } catch (failure: Throwable) {
            input.close()
            throw failure
        }
    }

    override fun close() {
        cache?.let { release(it) }
    }

    companion object {
        // Only this process stages files. A killed process cannot execute finally.
        private val activeFiles = mutableSetOf<File>()
        private val stageName = Regex("bq-upload-[0-9-]+[.]part")

        @Synchronized private fun cleanOrphans(directory: File) {
            directory.listFiles()?.forEach { file ->
                if (file !in activeFiles && file.isFile && stageName.matches(file.name)) file.delete()
            }
        }

        @Synchronized private fun allocate(directory: File): File =
            File.createTempFile("bq-upload-", ".part", directory).also { activeFiles.add(it) }

        @Synchronized private fun release(file: File) {
            activeFiles.remove(file)
            file.delete()
        }

        suspend fun prepare(context: Context, uri: Uri, size: Long, direct: Boolean, meter: UploadMeter): AndroidUploadSource {
            val resolver = context.contentResolver
            cleanOrphans(context.cacheDir)
            if (direct && resolver.openFileDescriptor(uri, "r")?.use {
                    try {
                        Os.lseek(it.fileDescriptor, 0L, OsConstants.SEEK_SET) == 0L
                    } catch (_: android.system.ErrnoException) {
                        false
                    }
                } == true) return AndroidUploadSource(context, uri, null)

            check(context.cacheDir.usableSpace >= size) { "Không đủ dung lượng cache cho tệp." }
            val file = allocate(context.cacheDir)
            try {
                val ctx = currentCoroutineContext()
                val input = resolver.openInputStream(uri) ?: throw IOException("Source unavailable")
                input.use {
                    file.outputStream().use { output ->
                        copyRange(it, size, { ctx.ensureActive() }) { buffer, count, copied ->
                            output.write(buffer, 0, count)
                            if (copied % (1024 * 1024) == 0L || copied == size) meter.stage(copied)
                        }
                    }
                    check(it.read() == -1) { "Kích thước nguồn đã thay đổi." }
                }
                return AndroidUploadSource(context, uri, file)
            } catch (failure: Throwable) {
                release(file)
                throw failure
            }
        }
    }
}

internal fun MessageDigest.finishBase64(): String = Base64.getEncoder().encodeToString(digest())

internal suspend fun AndroidUploadSource.digestOf(range: PartRange): String {
    val ctx = currentCoroutineContext()
    val digest = MessageDigest.getInstance("SHA-256")
    try {
        open(range.offsetBytes).use {
            copyRange(it, range.sizeBytes, { ctx.ensureActive() }) { bytes, count, _ ->
                digest.update(bytes, 0, count)
            }
        }
    } catch (error: IOException) {
        throw SourceFailure(error)
    }
    return digest.finishBase64()
}

internal inline fun copyRange(
    input: InputStream, length: Long, checkActive: () -> Unit,
    write: (buffer: ByteArray, count: Int, copied: Long) -> Unit
) {
    val buffer = ByteArray(64 * 1024)
    var copied = 0L
    while (copied < length) {
        checkActive()
        val n = try {
            input.read(buffer, 0, minOf(length - copied, buffer.size.toLong()).toInt())
        } catch (error: IOException) {
            throw SourceFailure(error)
        }
        if (n <= 0) throw SourceFailure(IOException("Unexpected end of source"))
        copied += n
        write(buffer, n, copied)
    }
}
