package com.rinplayer.app.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.palette.graphics.Palette

data class CoverArt(val bitmap: Bitmap?, val seed: Int? = null)

/** 图片和主色共用一个按字节限额的缓存。不同页面同时请求同一个 URI 时只解码一次。 */
object CoverArtColorCache {
    private class Entry(val bitmap: Bitmap?) {
        val seed: Int? by lazy {
            bitmap?.let {
                val palette = Palette.from(it).generate()
                (palette.vibrantSwatch ?: palette.mutedSwatch ?: palette.dominantSwatch
                    ?: palette.darkVibrantSwatch ?: palette.darkMutedSwatch)?.rgb
            }
        }
    }

    private val locks = Array(16) { Any() }
    private val cache = object : LruCache<String, Entry>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Entry) =
            (value.bitmap?.allocationByteCount ?: 0).coerceAtLeast(64 * 1024)
    }

    private fun lock(uri: String) = locks[uri.hashCode() and (locks.size - 1)]

    /** 调用方使用 IO 线程。UI 可能仍然持有被淘汰的 Bitmap，不能主动 recycle。 */
    fun load(context: Context, uri: String, color: Boolean = false): CoverArt {
        val entry = synchronized(lock(uri)) {
            cache.get(uri) ?: Entry(MediaMetadataHelper.extractCoverFromUri(context, Uri.parse(uri)))
                .also { cache.put(uri, it) }
        }
        return CoverArt(entry.bitmap, if (color) runCatching { entry.seed }.getOrNull() else null)
    }

    fun invalidate(uri: String) {
        synchronized(lock(uri)) { cache.remove(uri) }
    }
}
