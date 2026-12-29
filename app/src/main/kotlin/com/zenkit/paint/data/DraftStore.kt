package com.zenkit.paint.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zenkit.paint.domain.DraftCodec
import com.zenkit.paint.domain.DrawingDocument
import java.io.File
import java.io.FileOutputStream

/** 恢复出的草稿：笔画文档 + 可选底图。底图文件缺失或损坏时 background 为 null，只恢复笔画。 */
data class SavedDraft(
    val document: DrawingDocument,
    val background: Bitmap?,
)

/**
 * 当前画作的草稿本地存储：笔画文本与底图 PNG 都写在应用私有 filesDir 下。
 * 每次写入先落临时文件并 sync，再替换目标文件，避免进程中途被杀留下半截文件。
 */
class DraftStore(context: Context) {
    private val dir: File = context.applicationContext.filesDir
    private val strokesFile = File(dir, STROKES_FILE)
    private val backgroundFile = File(dir, BACKGROUND_FILE)

    /** 读取上次保存的草稿；没有画稿或笔画文件损坏时返回 null。 */
    fun load(): SavedDraft? {
        val raw = runCatching {
            if (strokesFile.isFile) strokesFile.readText(Charsets.UTF_8) else null
        }.getOrNull()
        val document = DraftCodec.decode(raw) ?: return null
        if (document.isEmpty) return null
        val background = if (document.backgroundId != null && backgroundFile.isFile) {
            runCatching { BitmapFactory.decodeFile(backgroundFile.absolutePath) }.getOrNull()
        } else {
            null
        }
        return SavedDraft(document = document, background = background)
    }

    fun saveDocument(document: DrawingDocument) {
        writeAtomically(strokesFile) { out ->
            out.write(DraftCodec.encode(document).toByteArray(Charsets.UTF_8))
        }
    }

    fun saveBackground(bitmap: Bitmap) {
        writeAtomically(backgroundFile) { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IllegalStateException("底图压缩失败")
            }
        }
    }

    fun clearBackground() {
        deleteQuietly(backgroundFile)
    }

    /** 清空草稿：删掉笔画与底图文件（画布被清空后调用）。 */
    fun clear() {
        deleteQuietly(strokesFile)
        deleteQuietly(backgroundFile)
    }

    private fun writeAtomically(target: File, write: (FileOutputStream) -> Unit) {
        val tmp = File(dir, "${target.name}.tmp")
        try {
            FileOutputStream(tmp).use { out ->
                write(out)
                out.flush()
                out.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                // 个别文件系统不支持覆盖式重命名：退化为复制覆盖后再删除临时文件
                tmp.copyTo(target, overwrite = true)
                deleteQuietly(tmp)
            }
        } catch (error: Exception) {
            deleteQuietly(tmp)
            throw error
        }
    }

    private fun deleteQuietly(file: File) {
        runCatching { if (file.exists()) file.delete() }
    }

    private companion object {
        const val STROKES_FILE = "draft_strokes.txt"
        const val BACKGROUND_FILE = "draft_background.png"
    }
}
