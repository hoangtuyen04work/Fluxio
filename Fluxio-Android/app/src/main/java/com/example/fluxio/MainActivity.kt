package com.example.fluxio

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import com.example.fluxio.transfer.upload.AndroidUploadPolicy
import com.example.fluxio.transfer.upload.UploadProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import com.example.fluxio.ui.model.TransferReport
import com.example.fluxio.ui.screens.ExperimentScreen
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.fluxio.ui.model.ActiveTransferUi
import com.example.fluxio.ui.model.AppTab
import com.example.fluxio.ui.model.StoredFileItem
import com.example.fluxio.ui.model.TransferDirectionUi
import com.example.fluxio.ui.model.TransferHistoryItem
import com.example.fluxio.ui.model.TransferStatusUi
import com.example.fluxio.diagnostics.AppDiagnostics
import com.example.fluxio.ui.screens.AccountScreen
import com.example.fluxio.ui.screens.FilesScreen
import com.example.fluxio.ui.screens.LoginScreen
import com.example.fluxio.ui.screens.TransfersScreen
import com.example.fluxio.ui.theme.FluxioTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class UploadMode(val label: String) {
    NORMAL("Normal"),
    OPTIMIZED("Optimized")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[TransferViewModel::class.java]
        if (savedInstanceState == null && BuildConfig.BUILD_TYPE == "benchmark" && BuildConfig.FLAVOR == "optimized") {
            model.configureExperiment(intent.getStringExtra("bq_preset") ?: "FULL")
        }
        setContent {
            FluxioTheme {
                FluxioApp(model)
            }
        }
    }
}

class TransferViewModel(application: Application) : AndroidViewModel(application) {
    private val localBuild = BuildConfig.DEBUG || BuildConfig.BUILD_TYPE == "benchmark"
    private val preferences = application.getSharedPreferences("fluxio-transfers", 0)
    private var client: FluxioClient? = null
    private var token: String? by mutableStateOf(null)
    private var historyKey = ""
    private var pendingDownload: UUID? = null
    private var pendingDownloadName: String = "restored-file"
    private var currentJob: Job? = null
    private var pendingResume: Uri? = null
    internal var recoverable by mutableStateOf<FluxioClient.PendingUpload?>(null)
        private set
    private var pendingDownloadResume: FluxioClient.PendingDownload? = null
    private val diagnostics = AppDiagnostics(application)

    var endpoint by mutableStateOf(if (localBuild) BuildConfig.BACKEND_BASE_URL else "")
    var username by mutableStateOf("fluxio")
    var password by mutableStateOf("")
    var fileId by mutableStateOf("")
    val uploadMode = UploadMode.valueOf(BuildConfig.FLAVOR.uppercase())
    internal var policy by mutableStateOf(AndroidUploadPolicy.select(BuildConfig.FLAVOR))
        private set
    var preset by mutableStateOf(if (uploadMode == UploadMode.NORMAL) "REFERENCE" else "FULL")
        private set
    var lab by mutableStateOf(false)
        private set
    var simulate503 by mutableStateOf(false)
        private set
    // MiB per part. Keep the sample generator and HTTP fixture in agreement.
    val sampleSizes = linkedMapOf(10 to 1, 36 to 1, 100 to 4, 500 to 10, 1024 to 16)
    var sampleMiB by mutableStateOf(36)
        private set
    internal var labFile by mutableStateOf<LabFile?>(null)
        private set

    fun selectLabFile(uri: Uri) {
        if (!lab || busy || recoverable != null) return
        labFile = null
        runTask("Đang đọc thông tin tệp…") {
            labFile = withContext(Dispatchers.IO) {
                val (name, bytes) = readLocalMetadata(uri)
                LabFile(uri, name, bytes)
            }
        }
    }

    fun selectUnit(mib: Int?) {
        if (lab && !busy && recoverable == null) labFile = labFile?.copy(manualMiB = mib)
    }

    fun selectSample(size: Int) {
        if (lab && !busy && recoverable == null && size in sampleSizes) {
            labFile = null
            sampleMiB = size
        }
    }
    private var execution: UploadExecution? = null
    var stopping by mutableStateOf(false)
        private set
    var uploadProgress by mutableStateOf(MutableStateFlow(UploadProgress()).asStateFlow())
        private set
    private var cancelRequested = false

    internal fun configureExperiment(name: String) {
        if (busy || recoverable != null || activeTransfer != null || BuildConfig.BUILD_TYPE != "benchmark" ||
            uploadMode != UploadMode.OPTIMIZED) return
        if (name in listOf("FULL", "REFERENCE", "TWO_WORKERS") || name in (1..6).map { "NO_M$it" }) {
            preset = name
            policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, name)
        }
    }

    fun toggleFault() {
        if (lab && !busy && recoverable == null) simulate503 = !simulate503
    }

    // Mốc 7. End on the first committed frame containing an enabled run button.
    private var tracingLab = false

    fun onLabButtonPlaced(view: android.view.View) {
        if (!tracingLab || busy || android.os.Build.VERSION.SDK_INT < 29) return
        tracingLab = false
        // Register during layout, before Android collects callbacks for this draw.
        view.viewTreeObserver.registerFrameCommitCallback {
            android.os.Trace.endAsyncSection("FluxioLabReady", 7)
        }
        view.postInvalidateOnAnimation()
    }

    fun enterLab() {
        if (busy || signedIn || BuildConfig.BUILD_TYPE != "benchmark") return
        if (android.os.Build.VERSION.SDK_INT >= 29 && android.os.Trace.isEnabled()) {
            tracingLab = true
            android.os.Trace.beginAsyncSection("FluxioLabReady", 7)
        }
        val api = FluxioClient(getApplication(), "http://10.0.2.2:18081/".toHttpUrl(), "bq-lab")
        historyKey = "bq-lab"
        lab = true
        client = api
        recoverable = api.pendingUpload()
        simulate503 = preferences.getBoolean("lab-fault", false)
        val active = UploadService.active?.takeIf { it.owner == historyKey }
        configureExperimentForLab(active?.preset ?: preferences.getString("lab-preset", "FULL")!!)
        if (active != null) upload(active.source, resume = true)
    }

    private fun configureExperimentForLab(saved: String) {
        if (uploadMode == UploadMode.OPTIMIZED) {
            preset = saved
            policy = AndroidUploadPolicy.select(BuildConfig.FLAVOR, saved)
        }
    }

    fun startSample() {
        if (!lab || busy || recoverable != null) return
        preferences.edit().putBoolean("lab-fault", simulate503).putString("lab-preset", preset).apply()
        labFile?.let { upload(it.uri); return }
        val size = sampleMiB
        val part = sampleSizes.getValue(size)
        val copies = if (policy.direct) 1L else 2L
        runTask("Đang tạo tệp mẫu…") {
            val source = withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                val folder = java.io.File(app.cacheDir, "bq-lab")
                folder.mkdirs()
                val file = java.io.File(folder, "Fluxio-${size}MiB.bin")
                // No pending or active transfer can use a previous lab sample here.
                sampleSizes.keys.filter { it != size }.forEach {
                    java.io.File(folder, "Fluxio-${it}MiB.bin").delete()
                }
                val length = size * 1048576L
                check(folder.usableSpace + file.length() >= copies * length + 64L * 1048576) {
                    "Thiếu chỗ trống. Chọn tệp nhỏ hơn hoặc giải phóng bộ nhớ máy."
                }
                if (file.length() != length) {
                    try {
                        file.outputStream().buffered().use { out ->
                            val buffer = ByteArray(65536)
                            repeat(size / part) { n ->
                                for (i in buffer.indices) buffer[i] = (i * 31 + n).toByte()
                                repeat(16 * part) {
                                    if (!isActive) throw CancellationException()
                                    out.write(buffer)
                                }
                            }
                        }
                    } catch (error: Exception) {
                        file.delete()
                        throw error
                    }
                }
                androidx.core.content.FileProvider.getUriForFile(app, app.packageName + ".lab", file)
            }
            pendingSample = source
        }
    }

    private var pendingSample: Uri? = null

    fun exportResults(uri: Uri) {
        val rows = transferHistory.mapNotNull { it.report?.csvRow(it) }
        runTask("Xuất CSV") {
            withContext(Dispatchers.IO) {
                checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                    .bufferedWriter().use { out ->
                        out.appendLine(TransferReport.HEADER)
                        rows.asReversed().forEach { out.appendLine(it) }
                    }
            }
            snackbarEvent = "Đã xuất ${rows.size} lượt đo."
        }
    }

    var autoCopyFileId by mutableStateOf(true)
    var activeTab by mutableStateOf(AppTab.FILES)
    var searchQuery by mutableStateOf("")

    var status by mutableStateOf("")
        private set
    var isError by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var storedFiles by mutableStateOf<List<StoredFileItem>>(emptyList())
        private set
    var transferHistory by mutableStateOf<List<TransferHistoryItem>>(emptyList())
        private set
    var activeTransfer by mutableStateOf<ActiveTransferUi?>(null)
        private set
    var snackbarEvent by mutableStateOf<String?>(null)
        private set

    val signedIn get() = token != null

    fun consumeSnackbar() {
        snackbarEvent = null
    }

    fun filteredStoredFiles(): List<StoredFileItem> {
        val query = searchQuery.trim().lowercase()
        return storedFiles.filter { item ->
            val matchesQuery = query.isEmpty() ||
                item.fileName.lowercase().contains(query) ||
                item.fileId.lowercase().contains(query)
            matchesQuery
        }
    }

    fun login() = runTask("Signing in...") {
        val url = endpoint.trim().toHttpUrl()
        require(
            url.username.isEmpty() && url.password.isEmpty() &&
                url.query == null && url.fragment == null
        ) { "Enter a server base URL." }
        require(url.isHttps || (localBuild && url.host in setOf("10.0.2.2", "127.0.0.1"))) {
            "Use HTTPS for the server URL."
        }
        val account = username.trim()
        val secret = password
        val api = FluxioClient(getApplication(), url, account)
        //
        val session = withContext(Dispatchers.IO) { api.login(account, secret) }
        client = api
        token = session
        recoverable = withContext(Dispatchers.IO) { api.pendingUpload() }
        pendingResume = UploadService.active?.takeIf { it.owner == "$url\n$account" }?.source ?: recoverable?.uri
        pendingDownloadResume = api.pendingDownload()
        password = ""
        historyKey = "$url\n$account"
        fileId = preferences.getString(historyKey, "").orEmpty()
        storedFiles = loadStoredFiles(historyKey)
        acceptReceipt()
        activeTab = AppTab.FILES
        isError = false
        status = "Signed in."
        diagnostics.system("INFO", "sign in succeeded")
    }

    fun signOut() {
        if (busy) return
        if (lab && uploadMode == UploadMode.OPTIMIZED) configureExperimentForLab("FULL")
        labFile = null
        lab = false
        simulate503 = false
        historyKey = ""
        fileId = ""
        diagnostics.system("INFO", "signed out")
        currentJob?.cancel()
        currentJob = null
        activeTransfer = null
        token = null
        client = null
        pendingResume = null
        recoverable = null
        pendingDownloadResume = null
        storedFiles = emptyList()
        transferHistory = emptyList()
        isError = false
        status = ""
    }

    fun retryPendingUpload() {
        recoverable?.uri?.let { upload(it, resume = true) }
    }

    fun abandonPendingUpload() {
        val pending = recoverable ?: return
        if (pending.completing || busy) return
        val api = client ?: return
        val session = if (lab) labSession() else token ?: return
        runTask("Đang bỏ phiên tải lên…") {
            withContext(Dispatchers.IO) { api.abortPendingMultipart(session, pending.uri) }
            recoverable = api.pendingUpload()
            if (recoverable == null) snackbarEvent = "Đã bỏ phiên cũ. Bạn có thể chọn lại tệp."
        }
    }

    fun pauseUpload() {
        val run = execution ?: return
        if (!run.progress.value.canPause || stopping || run.result.isCompleted) return
        stopping = true
        run.stop(false)
    }

    fun upload(source: Uri, resume: Boolean = false) {
        if (busy || (!lab && !signedIn)) return
        val existing = UploadService.active
        if (existing != null && (existing.owner != historyKey || existing.source != source)) {
            snackbarEvent = "Đã có một lượt tải lên đang chạy."
            return
        }
        if (!resume && recoverable != null) {
            activeTab = AppTab.TRANSFERS
            snackbarEvent = "Hãy xử lý phiên tải lên đang chờ trước khi chọn tệp mới."
            return
        }
        val api = client ?: return
        val session = if (lab) labSession() else token ?: return
        val modeLabel = "${uploadMode.label} · ${existing?.preset ?: preset}"
        var meta = "Đang mở tệp…" to 0L
        cancelRequested = false
        stopping = false
        uploadProgress = MutableStateFlow(UploadProgress()).asStateFlow()
        activeTab = AppTab.TRANSFERS
        val startedAt = System.currentTimeMillis()
        activeTransfer = ActiveTransferUi(meta.first, TransferDirectionUi.UPLOAD, modeLabel, 0,
            "Multipart · $preset", startedAt)
        runTask(activeTransfer!!.message) {
            fun save(status: TransferStatusUi, message: String, id: String? = null) {
                val run = execution
                val report = run?.measurement?.let {
                    TransferReport(run.preset, it, run.progress.value, run.lab, run.fault, run.resume,
                        run.stoppedAfterMs, run.foreground)
                }
                recordHistory(meta.first, id, meta.second, TransferDirectionUi.UPLOAD, modeLabel,
                    status, message, startedAt, report)
            }
            try {
                meta = existing?.metadata ?: withContext(Dispatchers.IO) {
                    if ((!lab || labFile?.uri == source) && !resume) getApplication<Application>().contentResolver.takePersistableUriPermission(
                        source, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    val pending = if (resume) api.pendingUpload() else null
                    if (pending != null) pending.name to pending.size else readLocalMetadata(source)
                }
                activeTransfer = activeTransfer?.copy(fileName = meta.first, sizeBytes = meta.second)
                val run = existing ?: UploadExecution(historyKey, source, meta, preset, policy, lab, resume,
                    lab && simulate503, labFile = labFile?.takeIf { lab && !resume && it.uri == source }).also { it.start(getApplication(), viewModelScope, api, session, diagnostics) }
                execution = run
                uploadProgress = run.progress.asStateFlow()
                val idStr = run.result.await().toString()
                if (!lab) {
                    acceptReceipt()
                    if (autoCopyFileId) copyTextToClipboard(idStr)
                }
                save(TransferStatusUi.COMPLETED, if (lab) "Máy chủ thử đã kiểm tra SHA-256 từng phần."
                    else "Máy chủ đã xác nhận tệp.", if (lab) null else idStr)
                isError = false
                status = "Đã tải lên thành công."
                if (!lab) snackbarEvent = if (autoCopyFileId) "Đã tải lên và sao chép File ID." else status
            } catch (cancelled: CancellationException) {
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) throw cancelled
                val pending = api.pendingUpload()
                val paused = pending != null
                val detail = when {
                    pending?.completing == true -> "Cần xác nhận lại kết quả với máy chủ."
                    paused -> "Đã giữ phiên. Các phần được đối soát khi tiếp tục."
                    cancelRequested -> "Đã hủy tải lên."
                    else -> "Tác vụ đã dừng trước khi lưu phiên."
                }
                save(if (paused) TransferStatusUi.PAUSED else TransferStatusUi.CANCELLED, detail)
                status = detail
                if (!paused) snackbarEvent = detail
                throw cancelled
            } catch (error: Exception) {
                val detail = if (lab) "Kiểm tra máy chủ thử tại cổng 18081. ${error.javaClass.simpleName}"
                    else error.localizedMessage ?: "Tải lên thất bại."
                save(TransferStatusUi.FAILED, detail)
                throw IllegalStateException(detail, error)
            } finally {
                recoverable = api.pendingUpload()
                execution = null
                stopping = false
                activeTransfer = null
            }
        }
    }

    private fun labSession() = if (simulate503) "lab-retry" else "lab"

    private fun acceptReceipt() {
        val key = "receipt::$historyKey"
        val receipt = preferences.getString(key, null)?.let(::JSONObject) ?: return
        fileId = receipt.getString("id")
        val item = StoredFileItem(fileId, receipt.getString("name"), receipt.getLong("size"), uploadMode,
            receipt.getLong("time"))
        storedFiles = listOf(item) + storedFiles.filterNot { it.fileId == item.fileId }
        saveStoredFiles(historyKey, storedFiles)
        preferences.edit().putString(historyKey, fileId).remove(key).apply()
    }
    fun prepareDownload(): Boolean {
        val input = fileId.trim()
        pendingDownload = runCatching { UUID.fromString(input) }.getOrNull()
            ?.takeIf { it.toString().equals(input, ignoreCase = true) }
        if (pendingDownload == null) {
            isError = true
            status = "Enter a valid file ID."
            snackbarEvent = "File ID không hợp lệ."
        } else {
            pendingDownloadName = storedFiles.firstOrNull { it.fileId.equals(input, ignoreCase = true) }
                ?.fileName ?: "restored-file"
        }
        return pendingDownload != null
    }

    fun prepareDownloadFor(item: StoredFileItem): Boolean {
        fileId = item.fileId
        pendingDownloadName = item.fileName
        return prepareDownload()
    }

    fun suggestedDownloadName(): String = pendingDownloadName

    fun preparedDownloadDestination(): Uri? = pendingDownload?.let { id ->
        client?.pendingDownload()?.takeIf { it.fileId == id }?.destination
    }

    fun download(destination: Uri?) {
        if (busy) return
        val id = pendingDownload
        val fileName = pendingDownloadName
        pendingDownload = null
        if (id == null || destination == null) return
        val api = checkNotNull(client)
        if (api.pendingDownload()?.destination != destination) {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                destination, android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        val startedAt = System.currentTimeMillis()
        val knownSize = storedFiles.firstOrNull { it.fileId.equals(id.toString(), ignoreCase = true) }?.sizeBytes ?: 0L
        activeTransfer = ActiveTransferUi(
            fileName = fileName,
            direction = TransferDirectionUi.DOWNLOAD,
            modeLabel = "Restore",
            sizeBytes = knownSize,
            message = "Downloading with resume...",
            startedAtMillis = startedAt
        )
        runTask("Downloading with resume...") {
            try {
                val session = checkNotNull(token)
                withContext(Dispatchers.IO) { api.downloadResumable(session, id, destination, fileName) }
                recordHistory(
                    fileName = fileName,
                    fileId = id.toString(),
                    sizeBytes = knownSize,
                    direction = TransferDirectionUi.DOWNLOAD,
                    modeLabel = "Restore",
                    status = TransferStatusUi.COMPLETED,
                    message = "Khôi phục tệp thành công",
                    startedAt = startedAt
                )
                isError = false
                status = "File restored."
                snackbarEvent = "Đã tải xuống và khôi phục $fileName."
            } catch (cancelled: CancellationException) {
                recordHistory(
                    fileName = fileName,
                    fileId = id.toString(),
                    sizeBytes = knownSize,
                    direction = TransferDirectionUi.DOWNLOAD,
                    modeLabel = "Restore",
                    status = TransferStatusUi.CANCELLED,
                    message = "Người dùng đã hủy tải xuống",
                    startedAt = startedAt
                )
                isError = false
                status = "Download cancelled."
                snackbarEvent = "Đã hủy tải xuống."
                throw cancelled
            } catch (error: Exception) {
                recordHistory(
                    fileName = fileName,
                    fileId = id.toString(),
                    sizeBytes = knownSize,
                    direction = TransferDirectionUi.DOWNLOAD,
                    modeLabel = "Restore",
                    status = TransferStatusUi.FAILED,
                    message = error.localizedMessage ?: "Download failed.",
                    startedAt = startedAt
                )
                throw error
            } finally {
                activeTransfer = null
            }
        }
    }

    fun cancelCurrentTransfer() {
        if (activeTransfer?.direction == TransferDirectionUi.UPLOAD) {
            if (stopping) return
            cancelRequested = true
            execution?.let {
                stopping = true
                it.stop(true)
                return
            }
        }
        if (activeTransfer?.direction == TransferDirectionUi.DOWNLOAD) client?.discardPendingDownload()
        currentJob?.cancel()
    }

    fun removeStoredFile(targetFileId: String) {
        storedFiles = storedFiles.filterNot { it.fileId == targetFileId }
        saveStoredFiles(historyKey, storedFiles)
        snackbarEvent = "Đã xóa khỏi danh sách cục bộ."
    }

    fun clearHistory() {
        transferHistory = emptyList()
    }

    private fun runTask(message: String, task: suspend () -> Unit) {
        if (busy) return
        busy = true
        isError = false
        status = message
        currentJob = viewModelScope.launch {
            try {
                task()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                isError = true
                status = error.localizedMessage ?: "Operation failed."
                snackbarEvent = status
            } finally {
                busy = false
                currentJob = null
                val source = pendingResume
                val sample = pendingSample
                if (sample != null) {
                    pendingSample = null
                    upload(sample)
                } else if (source != null) {
                    pendingResume = null
                    upload(source, resume = true)
                } else {
                    pendingDownloadResume?.let { saved ->
                        pendingDownloadResume = null
                        pendingDownload = saved.fileId
                        pendingDownloadName = saved.fileName
                        download(saved.destination)
                    }
                }
            }
        }
    }

    private fun recordHistory(
        fileName: String,
        fileId: String?,
        sizeBytes: Long,
        direction: TransferDirectionUi,
        modeLabel: String,
        status: TransferStatusUi,
        message: String,
        startedAt: Long,
        report: TransferReport? = null
    ) {
        val now = System.currentTimeMillis()
        val entry = TransferHistoryItem(
            id = UUID.randomUUID().toString(),
            fileName = fileName,
            fileId = fileId,
            sizeBytes = sizeBytes,
            direction = direction,
            modeLabel = modeLabel,
            status = status,
            message = message,
            timestampMillis = now,
            durationMillis = report?.measurement?.durationMs ?: (now - startedAt).coerceAtLeast(1L),
            report = report
        )
        transferHistory = listOf(entry) + transferHistory.take(49)
    }

    private fun readLocalMetadata(uri: Uri): Pair<String, Long> {
        var name = "upload.bin"
        var size = 0L
        val resolver = getApplication<Application>().contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }
                    ?.let { idx -> cursor.getString(idx)?.let { name = it } }
                cursor.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 }
                    ?.let { idx -> if (!cursor.isNull(idx)) size = cursor.getLong(idx) }
            }
        }
        return name to size
    }

    private fun copyTextToClipboard(text: String) {
        val clipboard = getApplication<Application>().getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Fluxio File ID", text))
    }

    private fun storedFilesKey(accountKey: String) = "files::$accountKey"

    private fun loadStoredFiles(accountKey: String): List<StoredFileItem> {
        val raw = preferences.getString(storedFilesKey(accountKey), null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        StoredFileItem(
                            fileId = obj.getString("fileId"),
                            fileName = obj.getString("fileName"),
                            sizeBytes = obj.getLong("sizeBytes"),
                            uploadMode = UploadMode.valueOf(obj.getString("uploadMode")),
                            uploadedAtMillis = obj.getLong("uploadedAtMillis")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveStoredFiles(accountKey: String, items: List<StoredFileItem>) {
        if (accountKey.isBlank()) return
        val array = JSONArray()
        items.take(100).forEach { item ->
            array.put(
                JSONObject()
                    .put("fileId", item.fileId)
                    .put("fileName", item.fileName)
                    .put("sizeBytes", item.sizeBytes)
                    .put("uploadMode", item.uploadMode.name)
                    .put("uploadedAtMillis", item.uploadedAtMillis)
            )
        }
        preferences.edit().putString(storedFilesKey(accountKey), array.toString()).apply()
    }
}

@Composable
private fun FluxioApp(model: TransferViewModel) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { model.upload(it) }
    }
    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
        model::download
    )

    LaunchedEffect(model.snackbarEvent) {
        model.snackbarEvent?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            model.consumeSnackbar()
        }
    }

    val copyFileId: (String) -> Unit = { id ->
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Fluxio File ID", id))
        scope.launch { snackbarHostState.showSnackbar("Đã sao chép File ID: $id") }
    }

    if (model.lab) {
        Scaffold(snackbarHost = { SnackbarHost(hostState = snackbarHostState) }) { padding ->
            ExperimentScreen(model, Modifier.padding(padding))
        }
    } else if (!model.signedIn) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { padding ->
            LoginScreen(model = model, modifier = Modifier.padding(padding))
        }
    } else {
        SignedInShell(
            model = model,
            snackbarHostState = snackbarHostState,
            onPickFileToUpload = { uploadLauncher.launch(arrayOf("*/*")) },
            onDownloadStoredFile = { item ->
                if (model.prepareDownloadFor(item)) {
                    model.preparedDownloadDestination()?.let(model::download)
                        ?: downloadLauncher.launch(model.suggestedDownloadName())
                }
            },
            onManualDownload = {
                if (model.prepareDownload()) {
                    model.preparedDownloadDestination()?.let(model::download)
                        ?: downloadLauncher.launch(model.suggestedDownloadName())
                }
            },
            onCopyFileId = copyFileId
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignedInShell(
    model: TransferViewModel,
    snackbarHostState: SnackbarHostState,
    onPickFileToUpload: () -> Unit,
    onDownloadStoredFile: (StoredFileItem) -> Unit,
    onManualDownload: () -> Unit,
    onCopyFileId: (String) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = model.activeTab.label,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Fluxio ${model.uploadMode.label} · ${model.username}",
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (model.activeTransfer != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(end = 12.dp),
                                onClick = { model.activeTab = AppTab.TRANSFERS }
                            ) {
                                Text(
                                    text = "Đang truyền tải…",
                                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface
                    )
                )
            },
            floatingActionButton = {
                if (model.activeTab == AppTab.FILES && !model.busy) {
                    ExtendedFloatingActionButton(
                        onClick = onPickFileToUpload,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("+ Tải lên")
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val badge = if (tab == AppTab.TRANSFERS && model.activeTransfer != null) " •" else ""
                            NavigationBarItem(
                                selected = model.activeTab == tab,
                                onClick = { model.activeTab = tab },
                                icon = {
                                    Text(
                                        text = tab.shortTag.take(1),
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                label = { Text("${tab.label}$badge") }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppTab.entries.forEach { tab ->
                                NavigationRailItem(
                                    selected = model.activeTab == tab,
                                    onClick = { model.activeTab = tab },
                                    icon = {
                                        Text(
                                            text = tab.shortTag.take(1),
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    label = { Text(tab.shortTag) }
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (model.activeTab) {
                        AppTab.FILES -> FilesScreen(
                            model = model,
                            onPickFileToUpload = onPickFileToUpload,
                            onDownloadFile = onDownloadStoredFile,
                            onCopyFileId = onCopyFileId
                        )
                        AppTab.TRANSFERS -> TransfersScreen(
                            model = model,
                            onCopyFileId = onCopyFileId
                        )
                        AppTab.ACCOUNT -> AccountScreen(
                            model = model,
                            onManualDownload = onManualDownload
                        )
                    }
                }
            }
        }
    }
}
