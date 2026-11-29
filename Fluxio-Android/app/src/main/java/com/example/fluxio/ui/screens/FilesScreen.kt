package com.example.fluxio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.example.fluxio.UploadMode
import com.example.fluxio.ui.model.StoredFileItem
import com.example.fluxio.ui.model.formatBytes
import com.example.fluxio.ui.model.formatTimestamp

private const val QUOTA_BYTES = 20L * 1024L * 1024L * 1024L

@Composable
fun FilesScreen(
    model: TransferViewModel,
    onPickFileToUpload: () -> Unit,
    onDownloadFile: (StoredFileItem) -> Unit,
    onCopyFileId: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredFiles = model.filteredStoredFiles()
    val totalUsedBytes = model.storedFiles.sumOf { it.sizeBytes }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoColumns = maxWidth >= 680.dp
        val horizontalPadding = if (isTwoColumns) 28.dp else 16.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1100.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = 16.dp,
                bottom = 92.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                StorageSummaryCard(
                    fileCount = model.storedFiles.size,
                    usedBytes = totalUsedBytes,
                    onUploadClick = onPickFileToUpload,
                    busy = model.busy
                )
            }

            item {
                UploadModeSelectorCard(
                    selectedMode = model.uploadMode,
                    busy = model.busy,
                    onSelectMode = { model.uploadMode = it }
                )
            }

            item {
                SearchAndFilterBar(
                    query = model.searchQuery,
                    onQueryChange = { model.searchQuery = it },
                    selectedFilter = model.fileModeFilter,
                    onFilterChange = { model.fileModeFilter = it }
                )
            }

            if (filteredFiles.isEmpty()) {
                item {
                    EmptyFilesCard(
                        hasAnyFiles = model.storedFiles.isNotEmpty(),
                        onUploadClick = onPickFileToUpload,
                        busy = model.busy
                    )
                }
            } else if (isTwoColumns) {
                val rows = filteredFiles.chunked(2)
                items(rows, key = { row -> row.joinToString("-") { it.fileId } }) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StoredFileCard(
                            item = row[0],
                            busy = model.busy,
                            onDownload = { onDownloadFile(row[0]) },
                            onCopyId = { onCopyFileId(row[0].fileId) },
                            onRemove = { model.removeStoredFile(row[0].fileId) },
                            modifier = Modifier.weight(1f)
                        )
                        if (row.size > 1) {
                            StoredFileCard(
                                item = row[1],
                                busy = model.busy,
                                onDownload = { onDownloadFile(row[1]) },
                                onCopyId = { onCopyFileId(row[1].fileId) },
                                onRemove = { model.removeStoredFile(row[1].fileId) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredFiles, key = { it.fileId }) { item ->
                    StoredFileCard(
                        item = item,
                        busy = model.busy,
                        onDownload = { onDownloadFile(item) },
                        onCopyId = { onCopyFileId(item.fileId) },
                        onRemove = { model.removeStoredFile(item.fileId) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageSummaryCard(
    fileCount: Int,
    usedBytes: Long,
    onUploadClick: () -> Unit,
    busy: Boolean
) {
    val ratio = (usedBytes.toFloat() / QUOTA_BYTES.toFloat()).coerceIn(0f, 1f)

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Không gian lưu trữ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$fileCount tệp đã lưu · ${formatBytes(usedBytes)} / 20.00 GB",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onUploadClick,
                    enabled = !busy,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Tải file lên")
                }
            }

            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun UploadModeSelectorCard(
    selectedMode: UploadMode,
    busy: Boolean,
    onSelectMode: (UploadMode) -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Chế độ tải lên",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            UploadModeOptionRow(
                mode = UploadMode.NORMAL,
                subtitle = "1 luồng PUT trực tiếp (B1), không chia chunk.",
                selected = selectedMode == UploadMode.NORMAL,
                enabled = !busy,
                onClick = { onSelectMode(UploadMode.NORMAL) }
            )
            UploadModeOptionRow(
                mode = UploadMode.OPTIMIZED,
                subtitle = "Chia nhiều part, streaming giới hạn RAM, hỗ trợ resume.",
                selected = selectedMode == UploadMode.OPTIMIZED,
                enabled = !busy,
                onClick = { onSelectMode(UploadMode.OPTIMIZED) }
            )
        }
    }
}

@Composable
private fun UploadModeOptionRow(
    mode: UploadMode,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
    }

    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RadioButton(selected = selected, onClick = null, enabled = enabled)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SearchAndFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedFilter: UploadMode?,
    onFilterChange: (UploadMode?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Tìm kiếm file theo tên hoặc File ID") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { onFilterChange(null) },
                label = { Text("Tất cả") }
            )
            FilterChip(
                selected = selectedFilter == UploadMode.OPTIMIZED,
                onClick = {
                    onFilterChange(if (selectedFilter == UploadMode.OPTIMIZED) null else UploadMode.OPTIMIZED)
                },
                label = { Text("Multipart") }
            )
            FilterChip(
                selected = selectedFilter == UploadMode.NORMAL,
                onClick = {
                    onFilterChange(if (selectedFilter == UploadMode.NORMAL) null else UploadMode.NORMAL)
                },
                label = { Text("Single PUT") }
            )
        }
    }
}

@Composable
private fun StoredFileCard(
    item: StoredFileItem,
    busy: Boolean,
    onDownload: () -> Unit,
    onCopyId: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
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
                        text = "${formatBytes(item.sizeBytes)} · ${formatTimestamp(item.uploadedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.uploadMode == UploadMode.OPTIMIZED) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (item.uploadMode == UploadMode.OPTIMIZED) "Multipart" else "Single PUT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "ID: ${item.fileId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDownload,
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Tải về")
                }
                OutlinedButton(
                    onClick = onCopyId,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Copy ID")
                }
                TextButton(
                    onClick = onRemove,
                    enabled = !busy
                ) {
                    Text("Xóa")
                }
            }
        }
    }
}

@Composable
private fun EmptyFilesCard(
    hasAnyFiles: Boolean,
    onUploadClick: () -> Unit,
    busy: Boolean
) {
    OutlinedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (hasAnyFiles) "Không tìm thấy tệp phù hợp" else "Chưa có tệp nào được tải lên",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (hasAnyFiles) {
                    "Thử thay đổi từ khóa tìm kiếm hoặc bộ lọc chế độ upload."
                } else {
                    "Chọn một tệp từ thiết bị để tải lên và lưu trữ trên Fluxio."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!hasAnyFiles) {
                Button(onClick = onUploadClick, enabled = !busy) {
                    Text("Chọn file đầu tiên")
                }
            }
        }
    }
}
