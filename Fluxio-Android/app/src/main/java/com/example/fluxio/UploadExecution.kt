package com.example.fluxio

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.os.SystemClock
import com.example.fluxio.diagnostics.AppDiagnostics
import com.example.fluxio.diagnostics.UploadMeasurement
import com.example.fluxio.transfer.upload.AndroidUploadPolicy
import com.example.fluxio.transfer.upload.UploadProgress
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject

/** Keeps the source and HTTP session in process only. Room and the pending draft handle cold recovery. */
internal class UploadExecution(
    val owner: String,
    val source: Uri,
    val metadata: Pair<String, Long>,
    val preset: String,
    val policy: AndroidUploadPolicy,
    val lab: Boolean,
    val resume: Boolean,
    val fault: Boolean,
    private val labFile: LabFile? = null,
    val progress: MutableStateFlow<UploadProgress> = MutableStateFlow(UploadProgress())
) {
    val executionId = UUID.randomUUID().toString()
    val ready = CompletableDeferred<Unit>()
    lateinit var result: Deferred<UUID>
    @Volatile var measurement: UploadMeasurement? = null
        private set
    @Volatile var stopAt: Long? = null
        private set
    @Volatile var stoppedAfterMs: Long? = null
        private set
    var abort = false
        private set
    val foreground get() = BuildConfig.FLAVOR == "optimized" && policy.cancelHttp

    fun stop(discard: Boolean) {
        if (stopAt != null || result.isCompleted) return
        abort = discard
        stopAt = SystemClock.elapsedRealtime()
        result.cancel()
    }

    fun start(context: Context, uiScope: CoroutineScope, api: FluxioClient, token: String, diagnostics: AppDiagnostics) {
        val app = context.applicationContext
        val scope = if (foreground) CoroutineScope(SupervisorJob() + Dispatchers.IO) else uiScope
        result = scope.async(Dispatchers.IO) {
            if (foreground) withTimeout(15000) { ready.await() }
            try {
                val id = diagnostics.recordUpload(BuildConfig.FLAVOR, source, metadata, { measurement = it }) { trace ->
                    trace.event("configuration", detail = "preset=$preset;lab=$lab;fault=$fault;$policy")
                    api.uploadMultipart(token, source, trace, policy, labFile) { progress.value = it }
                }
                // A completed upload must remain discoverable if the Activity went away.
                if (!lab) {
                    val receipt = JSONObject().put("id", id.toString()).put("name", metadata.first)
                        .put("size", metadata.second).put("time", System.currentTimeMillis())
                    app.getSharedPreferences("fluxio-transfers", 0).edit()
                        .putString("receipt::$owner", receipt.toString()).apply()
                }
                id
            } finally {
                stopAt?.let { stoppedAfterMs = SystemClock.elapsedRealtime() - it }
                if (abort) withContext(NonCancellable) { api.abortPendingMultipart(token, source) }
            }
        }
        if (foreground) {
            result.invokeOnCompletion { scope.cancel() }
            try {
                UploadService.submit(app, this)
            } catch (e: Exception) {
                result.cancel()
                throw e
            }
        }
    }
}

/** The service owns the lifetime of a user-started optimized upload, never the Activity. */
class UploadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var current: UploadExecution? = null
    private var notifications: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val run = active
        if (run == null || run.executionId != intent?.getStringExtra("run")) {
            if (run == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        current = run
        val manager = getSystemService(NotificationManager::class.java)
        try {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Truyền tệp", NotificationManager.IMPORTANCE_LOW))
            startForeground(ID, buildNotification(run))
        } catch (e: Exception) {
            run.ready.completeExceptionally(e)
            current = null
            stopSelf(startId)
            return START_NOT_STICKY
        }
        run.ready.complete(Unit)
        notifications?.cancel()
        notifications = scope.launch {
            while (isActive) {
                delay(1000)
                manager.notify(ID, buildNotification(run))
            }
        }
        scope.launch {
            run.result.join()
            if (current === run) {
                notifications?.cancel()
                current = null
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(run: UploadExecution): Notification {
        val state = run.progress.value
        val percent = (state.confirmed * 100 / run.metadata.second.coerceAtLeast(1L)).coerceIn(0, 100).toInt()
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Fluxio · " + state.phase)
            .setContentText("Đã xác nhận $percent%")
            .setProgress(100, percent, state.partCount == 0)
            .setOnlyAlertOnce(true).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .build()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        current?.stop(false)
        stopSelf(startId)
    }

    override fun onDestroy() {
        current?.stop(false)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "fluxio-upload"
        private const val ID = 719
        @Volatile internal var active: UploadExecution? = null
            private set

        @Synchronized internal fun submit(context: Context, run: UploadExecution) {
            check(active == null) { "Đã có một lượt tải lên đang chạy." }
            active = run
            try {
                context.startForegroundService(Intent(context, UploadService::class.java).putExtra("run", run.executionId))
                run.result.invokeOnCompletion {
                    synchronized(this) { if (active === run) active = null }
                }
            } catch (e: Exception) {
                active = null
                throw e
            }
        }
    }
}
