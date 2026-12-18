package com.example.fluxio

import android.net.Uri

internal data class LabFile(val uri: Uri, val name: String, val bytes: Long, val manualMiB: Int? = null) {
    val unit = labPartBytes(bytes, manualMiB)
    val count = (bytes - 1) / unit + 1
    val last = bytes - (count - 1) * unit
}

internal const val LAB_MIB = 1048576L
internal val labUnits = listOf(1, 4, 5, 8, 10, 16, 32)

internal fun labPartBytes(bytes: Long, manualMiB: Int?): Long {
    require(bytes in 1..5120 * LAB_MIB) { "Chọn tệp có dung lượng xác định, lớn hơn 0 và tối đa 5 GiB." }
    if (manualMiB == null) return ((bytes + 3) / 4).coerceIn(5 * LAB_MIB, 32 * LAB_MIB)
    require(manualMiB in labUnits)
    return manualMiB * LAB_MIB
}
