package com.example.fluxio.ui.model

import com.example.fluxio.UploadMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppTab(val label: String, val shortTag: String) {
    FILES("Tệp của tôi", "Files"),
    TRANSFERS("Tiến trình", "Transfers"),
    ACCOUNT("Tài khoản", "Account")
}

enum class TransferDirectionUi(val label: String) {
    UPLOAD("Tải lên"),
    DOWNLOAD("Tải xuống")
}

enum class TransferStatusUi(val label: String) {
    RUNNING("Đang xử lý"),
    COMPLETED("Hoàn tất"),
    PAUSED("Tạm dừng"),
    FAILED("Thất bại"),
    CANCELLED("Đã hủy")
}

data class StoredFileItem(
    val fileId: String,
    val fileName: String,
    val sizeBytes: Long,
    val uploadMode: UploadMode,
    val uploadedAtMillis: Long
)

data class TransferHistoryItem(
    val id: String,
    val fileName: String,
    val fileId: String?,
    val sizeBytes: Long,
    val direction: TransferDirectionUi,
    val modeLabel: String,
    val status: TransferStatusUi,
    val message: String,
    val timestampMillis: Long,
    val durationMillis: Long,
    val report: TransferReport? = null
)

data class ActiveTransferUi(
    val fileName: String,
    val direction: TransferDirectionUi,
    val modeLabel: String,
    val sizeBytes: Long,
    val message: String,
    val startedAtMillis: Long
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (index == 0) {
        "$bytes B"
    } else {
        String.format(Locale.US, "%.2f %s", value, units[index])
    }
}

fun formatDuration(durationMillis: Long): String {
    if (durationMillis < 1000L) return "${durationMillis}ms"
    val seconds = durationMillis / 1000.0
    return if (seconds < 60.0) {
        String.format(Locale.US, "%.1fs", seconds)
    } else {
        val mins = (durationMillis / 1000L) / 60L
        val remSecs = (durationMillis / 1000L) % 60L
        "${mins}m ${remSecs}s"
    }
}

fun formatTimestamp(epochMillis: Long): String {
    val formatter = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}
