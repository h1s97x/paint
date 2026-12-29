package com.zenkit.paint.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 导出与分享的文件命名、相册目录与 MIME 约定。 */
object ExportNaming {

    const val RELATIVE_DIR = "Pictures/画图"
    const val LEGACY_DIR_NAME = "画图"
    const val PREFIX = "画图"
    const val EXTENSION = "png"
    const val MIME = "image/png"
    const val SHARE_DIR = "share"

    private val stampFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    fun fileName(
        timestampMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        format: ExportFormat = ExportFormat.PNG,
    ): String {
        val stamp = stampFormatter.format(Instant.ofEpochMilli(timestampMs).atZone(zone))
        return "${PREFIX}_$stamp.${format.extension}"
    }

    /** 在目标目录重名时依次追加 _1、_2 …（供旧系统按文件落盘时使用）。 */
    fun uniqueName(base: String, exists: (String) -> Boolean): String {
        if (!exists(base)) return base
        val stem = base.substringBeforeLast('.', base)
        val ext = base.substringAfterLast('.', "")
        var index = 1
        while (true) {
            val candidate = if (ext.isEmpty()) "${stem}_$index" else "${stem}_$index.$ext"
            if (!exists(candidate)) return candidate
            index++
        }
    }
}
