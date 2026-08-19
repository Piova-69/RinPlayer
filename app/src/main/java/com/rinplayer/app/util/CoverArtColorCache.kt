package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import android.util.LruCache
import androidx.palette.graphics.Palette

/**
 * 封面主色提取：从音频嵌入封面位图取主色，用作主题种子色/播放页背景强调色。
 * 结果按 URI 缓存；在 IO 线程执行。
 *
 * 注意：位图来自 MediaMetadataHelper 的共享 LruCache（UI 组件仍持有引用），
 * 因此这里**不能 recycle**，避免 "Canvas: trying to use a recycled bitmap" 崩溃。
 */
object CoverArtColorCache {

    private const val CACHE_SIZE = 16

    private val colorCache = LruCache<String, Int>(CACHE_SIZE)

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
            // 音频文件内容 URI 本身不是图片，必须先用 MediaMetadataRetriever 提取嵌入式封面
            val bmp = MediaMetadataHelper.extractCoverFromUri(context, uri) ?: return null

            // Palette 取色：Vibrant → Muted → Dominant 降级（与示例项目提取逻辑一致）
            val palette = Palette.from(bmp).generate()
            palette.vibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: palette.darkMutedSwatch?.rgb
        } catch (_: Exception) {
            null
        }
    }
}