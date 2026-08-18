package com.rinplayer.app.util

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import java.io.File

data class AudioMetadata(
    val title: String?,
    val artist: String?,
    val durationMs: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val hasEmbeddedCover: Boolean
)

/**
 * 使用 MediaMetadataRetriever 提取嵌入式封面与 ID3 标签。
 * 所有操作必须在 Dispatchers.IO 中执行；封面结果按文件路径用 LruCache 缓存。
 */
object MediaMetadataHelper {

    private const val COVER_CACHE_SIZE = 32
    private const val MAX_COVER_SIZE = 512

    /** 采样解码，限制最大边长，防止超大封面 OOM。 */
    private fun decodeSampled(data: ByteArray, maxSize: Int): android.graphics.Bitmap? {
        return try {
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxSize || bounds.outHeight / (sample * 2) >= maxSize) {
                sample *= 2
            }
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            android.graphics.BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    private val coverCache = object : LruCache<String, android.graphics.Bitmap>(COVER_CACHE_SIZE) {
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: android.graphics.Bitmap, newValue: android.graphics.Bitmap?) {
            oldValue.recycle()
        }
    }

    fun cachedCoverFor(filePath: String?): android.graphics.Bitmap? {
        if (filePath.isNullOrBlank()) return null
        return coverCache.get(filePath)
    }

    fun extractCover(filePath: String): android.graphics.Bitmap? {
        cachedCoverFor(filePath)?.let { return it }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val data = retriever.embeddedPicture ?: return null
            val bitmap = decodeSampled(data, MAX_COVER_SIZE) ?: return null
            coverCache.put(filePath, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /** 从 content URI 读取封面（无需路径）。结果按 URI 缓存，解码尺寸受限以防 OOM。 */
    fun extractCoverFromUri(context: Context, uri: Uri): android.graphics.Bitmap? {
        val key = uri.toString()
        coverCache.get(key)?.let { return it }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val data = retriever.embeddedPicture ?: return null
            val bitmap = decodeSampled(data, MAX_COVER_SIZE)
                ?: return null
            coverCache.put(key, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * 读取音频元数据。filePath 与 contentUri 至少提供一个。
     * 必须在 IO 线程调用。
     */
    fun readMetadata(context: Context, filePath: String?, contentUri: Uri?): AudioMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            when {
                contentUri != null -> retriever.setDataSource(context, contentUri)
                filePath != null -> retriever.setDataSource(filePath)
                else -> return null
            }
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val bitrateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            val sampleRateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
            AudioMetadata(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                durationMs = durationStr?.toLongOrNull() ?: 0L,
                bitrateKbps = (bitrateStr?.toLongOrNull() ?: 0L).let { (it / 1000).toInt() },
                sampleRateHz = sampleRateStr?.toIntOrNull() ?: 0,
                hasEmbeddedCover = retriever.embeddedPicture != null
            )
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    fun queryDisplayNameSize(contentResolver: ContentResolver, uri: Uri): Pair<String?, Long> {
        var name: String? = null
        var size: Long = -1L
        contentResolver.query(uri, null, null, null, null)?.use { cursor: Cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    fun saveEmbeddedCoverToFile(context: Context, uri: Uri, targetFile: File): Boolean {
        val bitmap = extractCoverFromUri(context, uri) ?: return false
        return try {
            val stream = File(targetFile.absolutePath + ".tmp")
            java.io.FileOutputStream(stream).use { out ->
                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            }
            stream.renameTo(targetFile)
            true
        } catch (_: Exception) {
            false
        } finally {
            bitmap.recycle()
        }
    }
}

object CoverCacheKeys {
    fun forPath(path: String): String = path
}