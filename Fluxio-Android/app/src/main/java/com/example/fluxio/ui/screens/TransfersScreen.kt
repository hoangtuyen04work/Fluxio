package com.example.fluxio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fluxio.TransferViewModel
import com.example.fluxio.transfer.upload.UploadProgress
import kotlinx.coroutines.flow.StateFlow
import com.example.fluxio.ui.model.TransferDirectionUi
import com.example.fluxio.ui.model.ActiveTransferUi
import com.example.fluxio.ui.model.TransferHistoryItem
import com.example.fluxio.ui.model.TransferStatusUi
import com.example.fluxio.ui.model.formatBytes
import com.example.fluxio.ui.model.formatDuration
import com.example.fluxio.ui.model.formatTimestamp

@Composable
fun TransfersScreen(
    model: TransferViewModel,
    onCopyFileId: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val horizontalPadding = if (isWide) 28.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 16.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val active = model.activeTransfer
                if (active != null) {
                    ActiveTransferCard(
                        progress = model.uploadProgress,
                        transfer = active,
                        onPause = model::pauseUpload,
                        stopping = model.stopping,
                        onCancel = model::cancelCurrentTransfer
                    )
                } else if (model.recoverable != null) {
                    PendingUploadCard(model)
                } else {
                    IdleTransferCard()
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Lịch sử truyền tải (${model.transferHistory.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    ExportButton(model)
                    if (model.transferHistory.isNotEmpty()) {
                        TextButton(onClick = model::clearHistory) {
                            Text("Xóa lịch sử")
                        }
                    }
                }
            }

            if (model.transferHistory.isEmpty()) {
                item {
                    OutlinedCard(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Chưa có lịch sử truyền tải",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Các lượt upload và download sẽ hiển thị tại đây kèm thời gian thực hiện.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(model.transferHistory, key = { it.id }) { item ->
                    HistoryItemCard(
                        item = item,
                        onCopyFileId = onCopyFileId
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActiveTransferCard(
    progress: StateFlow<UploadProgress>,
    transfer: ActiveTransferUi,
    onPause: (() -> Unit)? = null,
    stopping: Boolean = false,
    onCancel: () -> Unit
) {
    if (transfer.direction == TransferDirectionUi.UPLOAD) {
        UploadMonitor(progress, transfer, onPause, stopping, onCancel)
        return
    }
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${transfer.direction.label} · ${transfer.modeLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = transfer.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Hủy")
                }
            }

            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = transfer.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (transfer.sizeBytes > 0) {
                    Text(
                        text = formatBytes(transfer.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
internal fun PendingUploadCard(model: TransferViewModel) {
    val pending = model.recoverable ?: return
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pending.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (pending.completing)
                "Tệp đã gửi đủ. Thử xác nhận lại hoặc đăng nhập lại nếu phiên đã hết hạn."
            else "Phiên chưa hoàn tất. Nếu tệp không còn truy cập được, hãy bỏ phiên và chọn lại tệp.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = model::retryPendingUpload, enabled = !model.busy) {
                    Text(if (pending.completing) "Xác nhận lại" else "Tiếp tục")
                }
                if (!pending.completing) {
                    TextButton(onClick = model::abandonPendingUpload, enabled = !model.busy) { Text("Bỏ phiên") }
                }
            }
        }
    }
}

@Composable
private fun IdleTransferCard() {
    OutlinedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Không có tác vụ đang chạy",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Chọn tải lên hoặc tải xuống ở tab Tệp của tôi để theo dõi tiến trình tại đây.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun HistoryItemCard(
    item: TransferHistoryItem,
    onCopyFileId: (String) -> Unit
) {
    val badgeColor = when (item.status) {
        TransferStatusUi.COMPLETED -> MaterialTheme.colorScheme.secondaryContainer
        TransferStatusUi.FAILED -> MaterialTheme.colorScheme.errorContainer
        TransferStatusUi.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
        TransferStatusUi.PAUSED, TransferStatusUi.RUNNING -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeTextColor = when (item.status) {
        TransferStatusUi.COMPLETED -> MaterialTheme.colorScheme.onSecondaryContainer
        TransferStatusUi.FAILED -> MaterialTheme.colorScheme.onErrorContainer
        TransferStatusUi.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
        TransferStatusUi.PAUSED, TransferStatusUi.RUNNING -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    ElevatedCard(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.direction.label} · ${item.modeLabel} · ${formatTimestamp(item.timestampMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor,
                    contentColor = badgeTextColor
                ) {
                    Text(
                        text = item.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        if (item.sizeBytes > 0) append("${formatBytes(item.sizeBytes)} · ")
                        append("Thời gian: ${formatDuration(item.durationMillis)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.fileId?.let { id ->
                    TextButton(onClick = { onCopyFileId(id) }) {
                        Text("Copy ID")
                    }
                }
            }

            item.report?.let { ReportDetails(it) }
            if (item.message.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Text(
                    text = item.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == TransferStatusUi.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
