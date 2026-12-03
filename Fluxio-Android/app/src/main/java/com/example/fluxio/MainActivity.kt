package com.example.fluxio

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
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
    NORMAL("Upload bình thường — single PUT"),
    OPTIMIZED("Upload tối ưu — multipart")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[TransferViewModel::class.java]
        setContent {
            FluxioTheme {
                FluxioApp(model)
            }
        }
    }
}

class TransferViewModel(application: Application) : AndroidViewModel(application) {
    private val debug = application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
    private val preferences = application.getSharedPreferences("fluxio-transfers", 0)
    private var client: FluxioClient? = null
    private var token: String? by mutableStateOf(null)
    private var historyKey = ""
    private var pendingDownload: UUID? = null
    private var pendingDownloadName: String = "restored-file"
    private var currentJob: Job? = null
    private var pendingResume: Uri? = null
    private var pendingDownloadResume: FluxioClient.PendingDownload? = null
    private val diagnostics = AppDiagnostics(application)

    var endpoint by mutableStateOf(if (debug) "http://10.0.2.2:8080/" else "")
    var username by mutableStateOf("fluxio")
    var password by mutableStateOf("")
    var fileId by mutableStateOf("")
    var uploadMode by mutableStateOf(UploadMode.NORMAL)
    var autoCopyFileId by mutableStateOf(true)
    var activeTab by mutableStateOf(AppTab.FILES)
    var searchQuery by mutableStateOf("")
    var fileModeFilter by mutableStateOf<UploadMode?>(null)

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
            val matchesFilter = fileModeFilter == null || item.uploadMode == fileModeFilter
            val matchesQuery = query.isEmpty() ||
                item.fileName.lowercase().contains(query) ||
                item.fileId.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }

    fun login() = runTask("Signing in...") {
        val url = endpoint.trim().toHttpUrl()
        require(
            url.username.isEmpty() && url.password.isEmpty() &&
                url.query == null && url.fragment == null
        ) { "Enter a server base URL." }
        require(url.isHttps || (debug && url.host == "10.0.2.2")) {
            "Use HTTPS for the server URL."
        }
        val account = username.trim()
        val secret = password
        val api = FluxioClient(getApplication(), url, account)
        //
        val session = withContext(Dispatchers.IO) { api.login(account, secret) }
        client = api
        token = session
        pendingResume = api.pendingMultipartUri()
        pendingDownloadResume = api.pendingDownload()
        password = ""
        historyKey = "$url\n$account"
        fileId = preferences.getString(historyKey, "").orEmpty()
        storedFiles = loadStoredFiles(historyKey)
        activeTab = AppTab.FILES
        isError = false
        status = "Signed in."
        diagnostics.system("INFO", "sign in succeeded; backend=$url; username=$account")
    }

    fun signOut() {
        diagnostics.system("INFO", "signed out")
        currentJob?.cancel()
        currentJob = null
        activeTransfer = null
        token = null
        client = null
        pendingDownloadResume = null
        storedFiles = emptyList()
        transferHistory = emptyList()
        isError = false
        status = ""
    }

    fun upload(source: Uri, resume: Boolean = false) {
        if (busy) return
        val mode = uploadMode
        if (mode == UploadMode.OPTIMIZED && !resume) {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                source, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val modeLabel = if (mode == UploadMode.NORMAL) "Single PUT" else "Multipart"
        val meta = readLocalMetadata(source)
        val startedAt = System.currentTimeMillis()
        activeTransfer = ActiveTransferUi(
            fileName = meta.first,
            direction = TransferDirectionUi.UPLOAD,
            modeLabel = modeLabel,
            sizeBytes = meta.second,
            message = if (mode == UploadMode.NORMAL) "Uploading with single PUT..." else "Uploading with multipart...",
            startedAtMillis = startedAt
        )
        runTask(activeTransfer!!.message) {
            try {
                val api = checkNotNull(client)
                val session = checkNotNull(token)
                val id = withContext(Dispatchers.IO) {
                    diagnostics.recordUpload(mode.name, source) { trace ->
                        if (mode == UploadMode.NORMAL) api.uploadSingle(session, source, trace)
                        else api.uploadMultipart(session, source, trace)
                    }
                }
                val idStr = id.toString()
                fileId = idStr
                preferences.edit().putString(historyKey, idStr).apply()
                val newFile = StoredFileItem(
                    fileId = idStr,
                    fileName = meta.first,
                    sizeBytes = meta.second,
                    uploadMode = mode,
                    uploadedAtMillis = System.currentTimeMillis()
                )
                storedFiles = listOf(newFile) + storedFiles.filterNot { it.fileId == idStr }
                saveStoredFiles(historyKey, storedFiles)
                recordHistory(
                    fileName = meta.first,
                    fileId = idStr,
                    sizeBytes = meta.second,
                    direction = TransferDirectionUi.UPLOAD,
                    modeLabel = modeLabel,
                    status = TransferStatusUi.COMPLETED,
                    message = "Upload hoàn tất",
                    startedAt = startedAt
                )
                isError = false
                status = "Upload complete. Keep the file ID to restore it later."
                if (autoCopyFileId) {
                    copyTextToClipboard(idStr)
                    snackbarEvent = "Đã tải lên ${meta.first} & sao chép File ID."
                } else {
                    snackbarEvent = "Đã tải lên ${meta.first} thành công."
                }
            } catch (cancelled: CancellationException) {
                recordHistory(
                    fileName = meta.first,
                    fileId = null,
                    sizeBytes = meta.second,
                    direction = TransferDirectionUi.UPLOAD,
                    modeLabel = modeLabel,
                    status = TransferStatusUi.CANCELLED,
                    message = "Người dùng đã hủy tác vụ",
                    startedAt = startedAt
                )
                isError = false
                status = "Upload cancelled."
                snackbarEvent = "Đã hủy tải lên."
                throw cancelled
            } catch (error: Exception) {
                recordHistory(
                    fileName = meta.first,
                    fileId = null,
                    sizeBytes = meta.second,
                    direction = TransferDirectionUi.UPLOAD,
                    modeLabel = modeLabel,
                    status = TransferStatusUi.FAILED,
                    message = error.localizedMessage ?: "Upload failed.",
                    startedAt = startedAt
                )
                throw error
            } finally {
                activeTransfer = null
            }
        }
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
        if (activeTransfer?.direction == TransferDirectionUi.UPLOAD && uploadMode == UploadMode.OPTIMIZED) {
            client?.discardPendingMultipart()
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
                if (source != null) {
                    pendingResume = null
                    uploadMode = UploadMode.OPTIMIZED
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
        startedAt: Long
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
            durationMillis = (now - startedAt).coerceAtLeast(1L)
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

    if (!model.signedIn) {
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
                                text = "Fluxio · ${model.username}",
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
