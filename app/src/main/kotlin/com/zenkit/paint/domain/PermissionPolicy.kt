package com.zenkit.paint.domain

/**
 * 权限策略：选底图走系统照片选择器（无需媒体读取权限）；
 * 只有 Android 9 及以下把 PNG 写入公共 Pictures/画图 目录时才需要 WRITE_EXTERNAL_STORAGE。
 */
object PermissionPolicy {

    const val WRITE_EXTERNAL_STORAGE = "android.permission.WRITE_EXTERNAL_STORAGE"
    const val LEGACY_STORAGE_MAX_SDK = 28

    fun needsLegacyWritePermission(sdkInt: Int): Boolean = sdkInt <= LEGACY_STORAGE_MAX_SDK

    fun requested(sdkInt: Int): List<String> =
        if (needsLegacyWritePermission(sdkInt)) listOf(WRITE_EXTERNAL_STORAGE) else emptyList()

    fun canSaveToGallery(sdkInt: Int, granted: Set<String>): Boolean =
        !needsLegacyWritePermission(sdkInt) || WRITE_EXTERNAL_STORAGE in granted
}
