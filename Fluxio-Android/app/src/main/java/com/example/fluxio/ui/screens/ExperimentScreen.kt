package com.example.fluxio.ui.screens

import android.Manifest
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.fluxio.TransferViewModel
import com.example.fluxio.UploadMode
import com.example.fluxio.transfer.upload.UploadProgress
import com.example.fluxio.ui.model.ActiveTransferUi
import com.example.fluxio.ui.model.TransferReport
import com.example.fluxio.ui.model.formatDuration
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private val navy = Color(0xFF102843)
private val deep = Color(0xFF143955)
private val mint = Color(0xFF67E3C9)
private val muted = Color(0xFFBBD2E4)
private val gold = Color(0xFFFFC97A)
private const val MIB = 1048576.0
private fun decimal(n: Double) = String.format(Locale.US, "%.1f", n)
private fun mib(bytes: Long) = decimal(bytes / MIB) + " MiB"

private val choices = linkedMapOf(
    "FULL" to "Bật đủ sáu cơ chế",
    "REFERENCE" to "Cấu hình Normal",
    "NO_M1" to "Sao chép vào cache",
    "NO_M2" to "Một tác vụ",
    "TWO_WORKERS" to "Hai tác vụ",
    "NO_M3" to "Phát từng buffer",
    "NO_M4" to "Ghi tạm mỗi 256 KiB",
    "NO_M5" to "Chờ cố định khi lỗi",
    "NO_M6" to "ViewModel, không hủy HTTP"
)

@Composable
internal fun ExperimentScreen(model: TransferViewModel, modifier: Modifier) {
    val active = model.activeTransfer
    val history = model.transferHistory
    val list = rememberLazyListState()
    LaunchedEffect(active != null, history.firstOrNull()?.id) { list.scrollToItem(0) }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("FLUXIO   /   ${model.uploadMode.label.uppercase()}", style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, letterSpacing = 1.4.sp)
                Text("Thực nghiệm Android", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = model::signOut, enabled = !model.busy) { Text("Thoát") }
        }
        LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxWidth(), state = list,
            verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(14.dp)) {
            item {
                when {
                    active != null -> ActiveTransferCard(model.uploadProgress, active, model::pauseUpload,
                        model.stopping, model::cancelCurrentTransfer)
                    model.recoverable != null -> PendingUploadCard(model)
                    else -> ExperimentControls(model)
                }
            }
            if (history.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Kết quả · ${history.size}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        ExportButton(model)
                        TextButton(onClick = model::clearHistory, enabled = !model.busy) { Text("Xóa") }
                    }
                }
                items(history, key = { it.id }) { HistoryItemCard(it) {} }
            }
            item {
                Text("Máy chủ thử HTTP · 10.0.2.2:18081\nDùng máy ảo và chạy bq_device_fixture.py trên máy tính. " +
                    "Chỉ dùng tệp không nhạy cảm. Hãy xuất CSV trước khi thoát.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ExportButton(model: TransferViewModel) {
    if (model.transferHistory.none { it.report != null }) return
    val writer = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        it?.let(model::exportResults)
    }
    TextButton(onClick = { writer.launch("Fluxio-${model.uploadMode.label}-${System.currentTimeMillis()}.csv") },
        enabled = !model.busy) { Text("Xuất CSV") }
}

@Composable
private fun ExperimentControls(model: TransferViewModel) {
    fun label(key: String) = if (key.startsWith("NO_M")) "Tắt Mốc ${key.removePrefix("NO_M")}" else key
    var menu by remember { mutableStateOf(false) }
    var sizeMenu by remember { mutableStateOf(false) }
    val file = model.labFile
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::selectLabFile)
    }
    var unitMenu by remember { mutableStateOf(false) }
    val size = model.sampleMiB
    val part = model.sampleSizes.getValue(size)
    val policy = model.policy
    val context = LocalContext.current
    val view = LocalView.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.startSample()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(navy, deep)),
            RoundedCornerShape(22.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("MULTIPART    /    ${label(model.preset)}", color = mint, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium, letterSpacing = 1.5.sp)
            Box {
                OutlinedButton(onClick = { sizeMenu = true }, enabled = !model.busy,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()) {
                    Text(if (file != null) "Quay lại tệp mẫu   ▾" else "Tệp mẫu   ·   ${if (size == 1024) "1 GiB" else "$size MiB"}   ▾", fontWeight = FontWeight.Bold)
                }
                DropdownMenu(expanded = sizeMenu, onDismissRequest = { sizeMenu = false }) {
                    model.sampleSizes.forEach { (amount, unit) ->
                        DropdownMenuItem(text = { Text("${if (amount == 1024) "1 GiB" else "$amount MiB"}   ·   ${amount/unit} phần") },
                            onClick = { model.selectSample(amount); sizeMenu = false })
                    }
                }
            }
            OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !model.busy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                modifier = Modifier.fillMaxWidth()) {
                Text(if (file == null) "Chọn tệp trên máy" else "Đổi tệp trên máy")
            }
            if (file != null) {
                Text(file.name, color = Color.White, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("${android.text.format.Formatter.formatFileSize(context, file.bytes)} (${file.bytes} byte) · HTTP tới máy chủ thử, chỉ dùng tệp không nhạy cảm.",
                    color = gold, style = MaterialTheme.typography.bodySmall)
                Box {
                    TextButton(onClick = { unitMenu = true }, enabled = !model.busy) {
                        val mode = if (file.manualMiB == null) "Tự động" else "Thủ công"
                        Text("$mode · ${if (file.unit % 1048576L == 0L) "${file.unit / 1048576L} MiB" else "${file.unit} byte"}/phần   ▾", color = mint)
                    }
                    DropdownMenu(expanded = unitMenu, onDismissRequest = { unitMenu = false }) {
                        DropdownMenuItem(text = { Text("Tự động") }, onClick = {
                            model.selectUnit(null); unitMenu = false
                        })
                        com.example.fluxio.labUnits.forEach { mib ->
                            DropdownMenuItem(text = { Text("$mib MiB") }, onClick = {
                                model.selectUnit(mib); unitMenu = false
                            })
                        }
                    }
                }
                Text("${file.count} phần · Phần cuối ${file.last} byte · SHA-256", color = muted,
                    style = MaterialTheme.typography.bodySmall)
            } else Text("${size/part} phần × $part MiB   ·   SHA-256 từng phần", color = muted, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider(color = muted.copy(alpha = .25f))
            Row(Modifier.fillMaxWidth()) {
                Metric("Nguồn", if (policy.direct) "Trực tiếp" else "Cache", Modifier.weight(1f))
                Metric("Tác vụ", policy.workers.toString(), Modifier.weight(.8f))
                Metric("Tiến độ", if (policy.progressIntervalMs == 0L) "64 KiB" else "100 ms", Modifier.weight(1f))
            }
            Button(onClick = {
                if (policy.cancelHttp && Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else model.startSample()
            }, enabled = !model.busy, modifier = Modifier.fillMaxWidth().onGloballyPositioned {
                if (it.isAttached && it.size.height > 0) model.onLabButtonPlaced(view)
            },
                colors = ButtonDefaults.buttonColors(containerColor = mint, contentColor = navy)) {
                Text(if (model.busy) model.status else if (file != null) "Chạy thử tệp đã chọn" else "Chạy thử $size MiB", fontWeight = FontWeight.Bold)
            }
            if (model.isError) Text(model.status, color = gold, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (model.uploadMode == UploadMode.OPTIMIZED) {
                    Box {
                        OutlinedButton(onClick = { menu = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) {
                            Text("${label(model.preset)} · ${choices[model.preset]}  ▾")
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            choices.forEach { (key, description) ->
                                DropdownMenuItem(text = { Text("${label(key)} · $description") }, onClick = {
                                    menu = false
                                    model.configureExperiment(key)
                                })
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Thử lỗi HTTP 503", fontWeight = FontWeight.SemiBold)
                        Text("Máy chủ từ chối lần xin URL đầu.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = model.simulate503, onCheckedChange = { model.toggleFault() }, enabled = !model.busy)
                }
                HorizontalDivider()
                Readout("Mốc 4 · Room", if (policy.checkpointOnAckOnly) "Khi nhận ACK" else "256 KiB + ACK")
                Readout("Mốc 5 · Thử lại", if (policy.networkAware) "Theo kết nối" else "Chờ 5 giây")
                Readout("Mốc 6 · Vòng đời", if (policy.cancelHttp) "Dịch vụ tiền cảnh" else "ViewModel")
                if (model.uploadMode == UploadMode.OPTIMIZED) {
                    Text("Mốc 7 · Khởi động và mở màn hình", fontWeight = FontWeight.SemiBold)
                    Text("Đo riêng bằng Macrobenchmark với và không dùng Baseline Profile.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun Metric(title: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(title, color = muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Readout(title: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(max = 180.dp))
    }
}

@Composable
internal fun UploadMonitor(progress: StateFlow<UploadProgress>, transfer: ActiveTransferUi,
                           onPause: (() -> Unit)?, stopping: Boolean, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(navy, deep)),
        RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(transfer.modeLabel.uppercase(), color = mint, fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp)
        Text(transfer.fileName, color = Color.White, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        ProgressPanel(progress, transfer.sizeBytes)
        if (onPause != null) RuntimePanel(progress)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onPause != null) PauseControl(progress, stopping, onPause, Modifier.weight(1f))
            OutlinedButton(onClick = onCancel, enabled = !stopping, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                Text(if (stopping) "Đang dừng…" else "Hủy")
            }
        }
    }
}

@Composable
private fun PauseControl(flow: StateFlow<UploadProgress>, stopping: Boolean, onPause: () -> Unit, modifier: Modifier) {
    val state = flow.collectAsStateWithLifecycle()
    val canPause by remember(flow) { derivedStateOf { state.value.canPause } }
    Button(onClick = onPause, enabled = canPause && !stopping, modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = mint, contentColor = navy,
            disabledContentColor = muted, disabledContainerColor = Color.White.copy(alpha = .1f))) {
        Text("Tạm dừng")
    }
}

@Composable
private fun ProgressPanel(flow: StateFlow<UploadProgress>, total: Long) {
    val state = flow.collectAsStateWithLifecycle()
    val percent by remember(flow, total) {
        derivedStateOf { (state.value.sent * 100 / total.coerceAtLeast(1)).coerceIn(0, 100) }
    }
    val phase by remember(flow) { derivedStateOf { state.value.phase } }
    val slots by remember(flow) { derivedStateOf { state.value.partMap } }
    val counts by remember(flow) { derivedStateOf { state.value.confirmedParts to state.value.partCount } }
    val workers by remember(flow) { derivedStateOf { state.value.activeParts.size } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(phase, Modifier.weight(1f), color = muted, style = MaterialTheme.typography.bodyMedium)
        Text("$percent%", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
    LinearProgressIndicator(progress = { (state.value.sent.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(7.dp), color = mint, trackColor = Color.White.copy(alpha = .16f))
    if (slots.isNotEmpty()) {
        Text("Đã xác nhận ${counts.first}/${counts.second} phần   ·   $workers đang chạy",
            style = MaterialTheme.typography.bodySmall, color = Color.White)
        PartMap(slots)
        Text((if (counts.second > 96) "96 phần đầu · " else "") + "Xanh đã xác nhận   /   Vàng đang truyền",
            style = MaterialTheme.typography.labelSmall, color = muted)
    }
}

@Composable
private fun PartMap(map: String) {
    val columns = minOf(12, map.length)
    val rows = (map.length + columns - 1) / columns
    Canvas(Modifier.fillMaxWidth().height((rows * 12).dp).semantics {
        contentDescription = "Phần đang truyền " + map.indices.filter { map[it] == '+' }.joinToString { (it + 1).toString() }
    }) {
        val w = size.width / columns
        val h = size.height / rows
        val gap = 3.dp.toPx()
        map.forEachIndexed { i, status ->
            drawRoundRect(when (status) { '#' -> mint; '+' -> gold; else -> Color(0xFF446079) },
                Offset(w * (i % columns), h * (i / columns)), Size((w-gap).coerceAtLeast(1f), h-gap),
                CornerRadius(2.dp.toPx()))
        }
    }
}

internal data class Rate(val time: Long, val elapsed: Long, val speed: Float, val mean: Float)

// Weight each interval by its actual overlap with the last three seconds.
internal fun List<Rate>.withRate(now: Long, last: Long, speed: Float): List<Rate> {
    val elapsed = (now - last).coerceAtLeast(1L)
    var ms = minOf(elapsed, 3000L)
    var sum = speed.toDouble() * ms
    for (i in indices.reversed()) {
        if (ms == 3000L) break
        val used = minOf(this[i].elapsed, 3000L - ms)
        sum += this[i].speed.toDouble() * used
        ms += used
    }
    return filter { now - it.time <= 15000L } + Rate(now, elapsed, speed, (sum / ms).toFloat())
}
private data class Sample(val rates: List<Rate>, val heap: Long, val cpu: Long, val stats: UploadProgress,
                          val frames: Int = 0, val late: Int = 0, val dropped: Int = 0)

@Composable
private fun RuntimePanel(flow: StateFlow<UploadProgress>) {
    val owner = LocalLifecycleOwner.current
    val window = LocalActivity.current?.window
    var sample by remember(flow) { mutableStateOf(Sample(emptyList(), 0, 0, flow.value)) }
    LaunchedEffect(flow, owner, window) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Main-handler counters are read only on this dispatcher. No Compose update per frame.
            var frames = 0
            var late = 0
            var lost = 0
            val listener = if (Build.VERSION.SDK_INT >= 31 && window != null) {
                Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                    val duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                    val deadline = metrics.getMetric(FrameMetrics.DEADLINE)
                    if (deadline > 0 && duration > 0) {
                        frames++
                        if (duration > deadline) late++
                    }
                    lost += dropped
                }.also { window.addOnFrameMetricsAvailableListener(it, android.os.Handler(android.os.Looper.getMainLooper())) }
            } else null
            try {
            sample = Sample(emptyList(), 0, 0, flow.value)
            var last = SystemClock.elapsedRealtime()
            var previous = flow.value.attempted
            var cpu = Process.getElapsedCpuTime()
            while (true) {
                delay(500)
                val now = SystemClock.elapsedRealtime()
                val current = flow.value
                val speed = (current.attempted - previous).coerceAtLeast(0) * 1000.0 / (now - last).coerceAtLeast(1) / MIB
                val used = Runtime.getRuntime().run { totalMemory() - freeMemory() }
                val ticks = Process.getElapsedCpuTime()
                sample = Sample(sample.rates.withRate(now, last, speed.toFloat()),
                    used, ticks - cpu, current, frames, late, lost)
                previous = current.attempted
                cpu = ticks
                last = now
            }
            } finally {
                if (listener != null) window?.removeOnFrameMetricsAvailableListener(listener)
            }
        }
    }
    val speeds = sample.rates
    Row(Modifier.fillMaxWidth()) {
        Metric("Gửi · MiB/s", speeds.lastOrNull()?.let { decimal(it.speed.toDouble()) } ?: "—", Modifier.weight(1f))
        Metric("Heap", if (speeds.isEmpty()) "—" else mib(sample.heap), Modifier.weight(1f))
        Metric("CPU / mẫu", if (speeds.isEmpty()) "—" else "${sample.cpu} ms", Modifier.weight(1f))
    }
    val top = kotlin.math.ceil(speeds.maxOfOrNull { maxOf(it.speed, it.mean) } ?: 0f).coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().background(Color(0xFF0A2033), RoundedCornerShape(12.dp)).padding(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("▮ Gửi", style = MaterialTheme.typography.labelSmall, color = mint)
            Text("━ TB 3 giây", style = MaterialTheme.typography.labelSmall, color = gold)
            Text("0 – ${top.toInt()} MiB/s", style = MaterialTheme.typography.labelSmall, color = muted)
        }
        Canvas(Modifier.fillMaxWidth().height(52.dp).padding(vertical = 5.dp, horizontal = 3.dp)) {
            for (i in 0..2) {
                val y = size.height * i / 2
                drawLine(muted.copy(alpha = .22f), Offset(0f, y), Offset(size.width, y))
            }
            val end = speeds.lastOrNull()?.time ?: 0L
            val span = 15000f
            for (point in speeds) {
                val right = size.width * (1f - (end - point.time) / span)
                val width = minOf(right, size.width * point.elapsed / span)
                val height = size.height * point.speed / top
                if (height > 0 && width > 0)
                    drawRect(mint.copy(alpha = .8f), Offset(right - width * .87f, size.height - height),
                        Size(width * .74f, height))
            }
            var prev: Offset? = null
            for (point in speeds) {
                val x = size.width * (1f - (end - point.time) / span)
                val pos = Offset(x, size.height * (1f - point.mean / top))
                prev?.let { drawLine(gold, it, pos, 2.dp.toPx(), StrokeCap.Round) }
                prev = pos
            }
            prev?.let { drawCircle(gold, 3.dp.toPx(), it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("−15 giây", style = MaterialTheme.typography.labelSmall, color = muted)
            Text("Hiện tại", style = MaterialTheme.typography.labelSmall, color = muted)
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val frameText = if (sample.frames == 0) "—" else "${sample.late}/${sample.frames}"
            Text("Khung trễ / đã đo   $frameText" + if (sample.dropped > 0) "   ·   Mất ${sample.dropped} mẫu" else "",
                color = if (sample.late == 0) muted else gold, style = MaterialTheme.typography.labelSmall)
        }
    }
    val s = sample.stats
    Text("Đã gửi lượt này ${mib(s.attempted)} · Cache ${mib(s.staged)}\n" +
        "${s.publications} lần phát · ${s.progressWrites} ghi tạm · ${s.retries} thử lại",
        style = MaterialTheme.typography.bodySmall, color = muted)
}

@Composable
internal fun ReportDetails(report: TransferReport) {
    var open by remember { mutableStateOf(false) }
    val s = report.progress
    val m = report.measurement
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
        .padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Readout("Thời gian đo", "${m.durationMs} ms")
        if (m.durationMs > 0 && s.confirmed > s.reusedBytes)
            Readout("Xác nhận mới / giây", decimal((s.confirmed - s.reusedBytes) * 1000.0 / MIB / m.durationMs) + " MiB/s")
        Readout("CPU · Heap đỉnh", "${m.cpuMs} ms · ${mib(m.peakHeapBytes)}")
        Readout("Gửi trong lượt", mib(s.attempted))
        if (report.resumed) Readout("Dùng lại", mib(s.reusedBytes))
        if (report.stopMs != null) Readout("Dừng truyền", formatDuration(report.stopMs))
        if (open) {
            HorizontalDivider()
            Readout("Mốc 1 · Ghi cache", mib(s.staged))
            Readout("Mốc 2 · Đỉnh tác vụ", s.peakWorkers.toString())
            Readout("Mốc 3 · Phát tiến độ", s.publications.toString())
            Readout("Mốc 4 · Ghi tạm", s.progressWrites.toString())
            Readout("Phần xác nhận", "${s.confirmedParts} / ${s.partCount}")
            Readout("Mốc 5 · Thử lại", "${s.retries} lần · hẹn ${s.retryWaitMs} ms")
            Readout("Mốc 6 · Vòng đời", if (report.foreground) "Dịch vụ tiền cảnh" else "ViewModel")
            Text((if (report.lab) "Máy chủ thử" else "Máy chủ ứng dụng") +
                (if (report.fault) " · Kịch bản 503" else "") + " · " + m.runId.take(8),
                style = MaterialTheme.typography.labelSmall)
        }
        TextButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) {
            Text(if (open) "Thu gọn" else "Xem chi tiết Mốc 1 đến Mốc 6")
        }
    }
}
