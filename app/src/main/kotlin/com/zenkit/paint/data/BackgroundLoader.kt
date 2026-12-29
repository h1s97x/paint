package com.zenkit.paint.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import com.zenkit.paint.domain.CanvasSpec
import com.zenkit.paint.domain.ExifOrientation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 从相册选中的图片解码为底图：按目标画布尺寸等比缩小采样，避免大图占用内存。
 * Android 9+ 走 ImageDecoder（自动处理 EXIF 方向）；Android 8.x 走 BitmapFactory 采样，
 * 并读取 EXIF 方向后用 [ExifOrientation] 几何换算构造矩阵把底图旋正。
 */
class BackgroundLoader(
    context: Context,
    private val maxWidth: Int = CanvasSpec.WIDTH,
    private val maxHeight: Int = CanvasSpec.HEIGHT,
) {
    private val resolver = context.applicationContext.contentResolver

    suspend fun load(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { decode(uri) }.getOrNull()
    }

    private fun decode(uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(uri)
        } else {
            decodeWithBitmapFactory(uri)
        }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(uri: Uri): Bitmap? {
        val source = ImageDecoder.createSource(resolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val width = info.size.width
            val height = info.size.height
            if (width > 0 && height > 0) {
                val scale = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height, 1f)
                if (scale < 1f) {
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }
    }

    private fun decodeWithBitmapFactory(uri: Uri): Bitmap? {
        val orientation = readLegacyOrientation(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null
        var sample = 1
        while (width / (sample * 2) >= maxWidth || height / (sample * 2) >= maxHeight) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        return applyLegacyOrientation(decoded, orientation)
    }

    /** Android 8.x 平台 ExifInterface 支持直接读 InputStream；读取失败或没有 EXIF 时按正向处理。 */
    private fun readLegacyOrientation(uri: Uri): ExifOrientation = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            val tag = ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
            ExifOrientation.fromExifTag(tag)
        } ?: ExifOrientation.NORMAL
    }.getOrDefault(ExifOrientation.NORMAL)

    /** 用源图三个角点映射到正向坐标，经 setPolyToPoly 构造仿射矩阵把位图旋正；失败时退回原图。 */
    private fun applyLegacyOrientation(bitmap: Bitmap, orientation: ExifOrientation): Bitmap {
        if (orientation == ExifOrientation.NORMAL) return bitmap
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        if (w <= 0f || h <= 0f) return bitmap
        val src = floatArrayOf(0f, 0f, w, 0f, 0f, h)
        val p0 = orientation.transform(0f, 0f, w, h)
        val p1 = orientation.transform(w, 0f, w, h)
        val p2 = orientation.transform(0f, h, w, h)
        val dst = floatArrayOf(p0.x, p0.y, p1.x, p1.y, p2.x, p2.y)
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(src, 0, dst, 0, 3)) return bitmap
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }
}
