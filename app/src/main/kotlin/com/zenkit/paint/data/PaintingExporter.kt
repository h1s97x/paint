package com.zenkit.paint.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.zenkit.paint.domain.ExportNaming
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** 导出结果：写入系统相册后的内容 Uri 与实际落盘文件名。 */
data class SavedPainting(
    val uri: Uri,
    val displayName: String,
)

/**
 * 画作落盘：导出到系统相册（Pictures/画图）与写入缓存供分享。
 * Android 10+ 走 MediaStore RELATIVE_PATH + IS_PENDING；Android 9 及以下写到公共 Pictures/画图 并登记 DATA 列。
 */
class PaintingExporter(
    context: Context,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) {
    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    fun saveToGallery(
        pngBytes: ByteArray,
        displayName: String,
        createdAtMs: Long,
        mimeType: String = ExportNaming.MIME,
    ): SavedPainting =
        if (sdkInt >= Build.VERSION_CODES.Q) {
            saveScoped(pngBytes, displayName, createdAtMs, mimeType)
        } else {
            saveLegacy(pngBytes, displayName, createdAtMs, mimeType)
        }

    /** 写入应用缓存 share/ 目录并通过 FileProvider 生成可临时授权的 content:// Uri。 */
    fun writeShareFile(pngBytes: ByteArray, displayName: String): Uri {
        val dir = File(appContext.cacheDir, ExportNaming.SHARE_DIR)
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建分享缓存目录")
        pruneOldShareFiles(dir)
        val actualName = ExportNaming.uniqueName(displayName) { candidate -> File(dir, candidate).exists() }
        val file = File(dir, actualName)
        try {
            FileOutputStream(file).use { it.write(pngBytes) }
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
        return FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    private fun pruneOldShareFiles(dir: File) {
        val expireBefore = System.currentTimeMillis() - SHARE_FILE_TTL_MS
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < expireBefore) runCatching { file.delete() }
        }
    }

    private fun saveScoped(
        pngBytes: ByteArray,
        displayName: String,
        createdAtMs: Long,
        mimeType: String,
    ): SavedPainting {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, ExportNaming.RELATIVE_DIR)
            put(MediaStore.MediaColumns.DATE_TAKEN, createdAtMs)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values) ?: throw IOException("无法写入系统相册")
        try {
            resolver.openOutputStream(uri)?.use { it.write(pngBytes) } ?: throw IOException("无法打开相册输出流")
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
        return SavedPainting(uri = uri, displayName = displayName)
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(
        pngBytes: ByteArray,
        displayName: String,
        createdAtMs: Long,
        mimeType: String,
    ): SavedPainting {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            ExportNaming.LEGACY_DIR_NAME,
        )
        if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建画图目录")
        val actualName = ExportNaming.uniqueName(displayName) { candidate -> File(dir, candidate).exists() }
        val file = File(dir, actualName)
        try {
            FileOutputStream(file).use { it.write(pngBytes) }
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, actualName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.DATA, file.absolutePath)
            put(MediaStore.MediaColumns.DATE_TAKEN, createdAtMs)
        }
        val uri = try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (error: Exception) {
            runCatching { file.delete() }
            throw error
        }
        if (uri == null) {
            runCatching { file.delete() }
            throw IOException("无法写入系统相册")
        }
        return SavedPainting(uri = uri, displayName = actualName)
    }

    private companion object {
        const val SHARE_FILE_TTL_MS = 24 * 60 * 60 * 1000L
    }
}
