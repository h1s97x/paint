package com.zenkit.paint.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zenkit.paint.domain.DraftCodec
import com.zenkit.paint.domain.PaintSnapshot
import java.io.File
import java.io.FileOutputStream

/**
 * 恢复出的草稿：会话快照（当前文档 + 撤销 / 重做历史）+ 按底图 id 索引的位图。
 * 某个底图文件缺失或损坏时对应 id 不在 backgrounds 中，恢复层会去掉该引用并保留笔画。
 */
data class SavedDraft(
    val snapshot: PaintSnapshot,
    val backgrounds: Map<Long, Bitmap>,
)

/**
 * 当前画作的草稿本地存储：会话文本与底图 PNG 都写在应用私有 filesDir 下。
 * 每次写入先落临时文件并 sync，再替换目标文件，避免进程中途被杀留下半截文件。
 * v1 草稿（单张旧式底图文件）仍可读取；v2 按底图 id 分别存储，供撤销 / 重做历史引用。
 */
class DraftStore(context: Context) {
    private val dir: File = context.applicationContext.filesDir
    private val strokesFile = File(dir, STROKES_FILE)
    private val legacyBackgroundFile = File(dir, LEGACY_BACKGROUND_FILE)

    /** 读取上次保存的草稿；没有画稿、文件过大或草稿文件损坏时返回 null。 */
    fun load(): SavedDraft? {
        val raw = runCatching {
            if (strokesFile.isFile && strokesFile.length() <= MAX_DRAFT_BYTES) {
                strokesFile.readText(Charsets.UTF_8)
            } else {
                null
            }
        }.getOrNull()
        val snapshot = DraftCodec.decodeSnapshot(raw) ?: return null
        if (snapshot.current.isEmpty && snapshot.undo.isEmpty() && snapshot.redo.isEmpty()) return null
        val referenced = referencedBackgroundIds(snapshot)
        if (referenced.isEmpty()) return SavedDraft(snapshot = snapshot, backgrounds = emptyMap())
        val legacyFormat = raw!!.trimStart().startsWith(DraftCodec.HEADER)
        val backgrounds = buildMap {
            referenced.forEach { id ->
                val file = if (legacyFormat) legacyBackgroundFile else backgroundFile(id)
                if (file.isFile) {
                    runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.let { put(id, it) }
                }
            }
        }
        return SavedDraft(snapshot = snapshot, backgrounds = backgrounds)
    }

    fun saveSnapshot(snapshot: PaintSnapshot) {
        writeAtomically(strokesFile) { out ->
            out.write(DraftCodec.encodeSnapshot(snapshot).toByteArray(Charsets.UTF_8))
        }
    }

    fun saveBackground(id: Long, bitmap: Bitmap) {
        require(id > 0L) { "底图 id 必须为正数" }
        writeAtomically(backgroundFile(id)) { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw IllegalStateException("底图压缩失败")
            }
        }
    }

    /** 删除不再被任何快照引用的底图文件（含旧式单底图文件与残留临时文件），只保留 [keep] 中的 id。 */
    fun pruneBackgrounds(keep: Set<Long>) {
        deleteQuietly(legacyBackgroundFile)
        val files = runCatching { dir.listFiles() }.getOrNull() ?: return
        files.forEach { file ->
            if (isTempFile(file.name)) {
                deleteQuietly(file)
                return@forEach
            }
            val id = backgroundIdOf(file.name) ?: return@forEach
            if (id !in keep) deleteQuietly(file)
        }
    }

    /** 清空草稿：删掉会话文本、全部底图文件与残留临时文件（画布被清空后调用）。 */
    fun clear() {
        deleteQuietly(strokesFile)
        deleteQuietly(legacyBackgroundFile)
        val files = runCatching { dir.listFiles() }.getOrNull() ?: return
        files.forEach { file ->
            if (isTempFile(file.name) || backgroundIdOf(file.name) != null) deleteQuietly(file)
        }
    }

    private fun isTempFile(fileName: String): Boolean =
        fileName == "$STROKES_FILE.tmp" ||
            fileName == "$LEGACY_BACKGROUND_FILE.tmp" ||
            (fileName.startsWith(BACKGROUND_PREFIX) && fileName.endsWith("$BACKGROUND_SUFFIX.tmp"))

    private fun referencedBackgroundIds(snapshot: PaintSnapshot): Set<Long> = buildSet {
        snapshot.current.backgroundId?.let(::add)
        snapshot.undo.forEach { doc -> doc.backgroundId?.let(::add) }
        snapshot.redo.forEach { doc -> doc.backgroundId?.let(::add) }
    }

    private fun backgroundFile(id: Long): File = File(dir, "$BACKGROUND_PREFIX$id$BACKGROUND_SUFFIX")

    private fun backgroundIdOf(fileName: String): Long? {
        if (!fileName.startsWith(BACKGROUND_PREFIX) || !fileName.endsWith(BACKGROUND_SUFFIX)) return null
        return fileName.removePrefix(BACKGROUND_PREFIX).removeSuffix(BACKGROUND_SUFFIX).toLongOrNull()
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
        const val LEGACY_BACKGROUND_FILE = "draft_background.png"
        const val BACKGROUND_PREFIX = "draft_background_"
        const val BACKGROUND_SUFFIX = ".png"
        const val MAX_DRAFT_BYTES = 8L * 1024 * 1024
    }
}
