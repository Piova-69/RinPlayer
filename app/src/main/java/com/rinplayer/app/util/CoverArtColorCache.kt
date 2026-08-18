package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.palette.graphics.Palette
import java.util.concurrent.Executors

/**
 * 封面主色提取：从封面位图取主色，用作主题种子色/播放页背景强调色。
 * 结果按 URI 缓存；在 IO 线程执行。
 */
object CoverArtColorCache {

    private const val CACHE_SIZE = 16
    private const val SWATCH_SIZE_PX = 96

    private val colorCache = LruCache<String, Int>(CACHE_SIZE)
    private val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "cover-color").apply { isDaemon = true }
    }

    /** 同步取色（应在 IO 线程调用）。返回 ARGB 颜色，无封面/失败返回 null。 */
    fun seedColor(context: Context, uri: String): Int? {
        colorCache.get(uri)?.let { return it }
        val color = extractFromUri(context, Uri.parse(uri)) ?: return null
        colorCache.put(uri, color)
        return color
    }

    fun seedColorHex(context: Context, uri: String): String? {
        val c = seedColor(context, uri) ?: return null
        return "%06X".format(c and 0xFFFFFF)
    }

    private fun extractFromUri(context: Context, uri: Uri): Int? {
        return try {
            // 解码为小尺寸缩略图
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= SWATCH_SIZE_PX ||
                bounds.outHeight / (sample * 2) >= SWATCH_SIZE_PX
            ) {
                sample *= 2
            }
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                android.graphics.BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            // Palette 取色：Vibrant → Muted → Dominant 降级
            val palette = Palette.from(bmp).generate()
            val color = palette.vibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: palette.darkMutedSwatch?.rgb
            bmp.recycle()
            color
        } catch (_: Exception) {
            null
        }
    }
}