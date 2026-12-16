package com.example.fluxio.transfer.upload

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import java.io.IOException
import java.net.ProtocolException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLException
import kotlin.random.Random
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Response
import com.example.fluxio.diagnostics.UploadTrace

internal class UploadHttpFailure(
    val status: Int,
    val retryAfter: Long? = null,
    val expiredSignature: Boolean = false,
    val partRequest: Boolean = false
) : IOException("Request failed (HTTP $status).")

internal fun parseRetryAfter(value: String?, now: Long = System.currentTimeMillis()): Long? {
    val text = value?.trim() ?: return null
    text.toLongOrNull()?.let {
        return if (it < 0) null else it.coerceAtMost(Long.MAX_VALUE / 1000) * 1000
    }
    return runCatching {
        (ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now)
            .coerceAtLeast(0)
    }.getOrNull()
}

// Caller is already on Dispatchers.IO. Register before execute(), keep this coroutine alive
// until the socket, response and source descriptor have all unwound, even on cancellation.
internal suspend fun <T> Call.executeUpload(cancelHttp: Boolean, part: Boolean, read: (Response) -> T): T {
    currentCoroutineContext().ensureActive()
    fun perform(): T = execute().use {
        if (!it.isSuccessful) {
            val expired = part && it.code == 403 && it.peekBody(4096).string().let { xml ->
                "<Code>ExpiredToken</Code>" in xml || "<Message>Request has expired" in xml
            }
            throw UploadHttpFailure(it.code, parseRetryAfter(it.header("Retry-After")), expired, part)
        }
        read(it)
    }
    if (!cancelHttp) return perform()
    return suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        continuation.resumeWith(runCatching { perform() })
    }
}

internal fun canRetryUpload(error: IOException): Boolean = when (error) {
    is SourceFailure, is SSLException, is ProtocolException -> false
    is UploadHttpFailure -> error.expiredSignature || UploadRetryPolicy().isRetryable(error.status)
    else -> true
}

internal class UploadRecovery(
    private val context: Context,
    private val networkAware: Boolean,
    private val loopback: Boolean,
    private val meter: UploadMeter,
    private val trace: UploadTrace?
) {
    private val policy = UploadRetryPolicy()
    private var failures = 0

    suspend fun <T> run(operation: suspend () -> T): T {
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                return operation()
            } catch (error: IOException) {
                currentCoroutineContext().ensureActive()
                if (!canRetryUpload(error) || !policy.shouldAttempt(++failures + 1)) throw error
                val http = error as? UploadHttpFailure
                val minimum = http?.retryAfter ?: 0L
                // Never poll earlier than Retry-After. Preserve the session for very long waits.
                if (minimum > 120_000L) throw error
                val wait = if (networkAware) {
                    maxOf(minimum, policy.delayMillis(failures, null) + Random.nextLong(250))
                } else maxOf(minimum, 5000L)
                meter.retry(wait)
                trace?.event("recovery_wait", detail =
                    "failure=$failures;http=${http?.status};delayMs=$wait;cause=${error.javaClass.simpleName}")
                delay(wait)
                if (networkAware && !loopback && http == null) awaitDefaultNetwork()
            }
        }
    }

    private suspend fun awaitDefaultNetwork() {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        if (manager.activeNetwork != null) return
        meter.emit("Chờ kết nối mạng")
        val available = withTimeoutOrNull(120_000L) {
            callbackFlow {
                val observer = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) { trySend(true) }
                }
                manager.registerDefaultNetworkCallback(observer)
                awaitClose { manager.unregisterNetworkCallback(observer) }
            }.first()
        }
        if (available == null) throw IOException("Chưa có mạng. Đăng nhập lại để tiếp tục.")
        trace?.event("network_available")
    }
}
