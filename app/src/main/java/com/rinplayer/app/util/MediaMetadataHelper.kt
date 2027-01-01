package com.rinplayer.app.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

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
 * 所有操作必须在 Dispatchers.IO 中执行，缓存由 CoverArtColorCache 统一管理。
 */
object MediaMetadataHelper {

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

    internal fun extractCoverFromUri(context: Context, uri: Uri): android.graphics.Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val data = retriever.embeddedPicture ?: return null
            decodeSampled(data, MAX_COVER_SIZE)
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    fun readMetadata(context: Context, uri: Uri): AudioMetadata? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val bitrateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            val sampleRateStr = if (android.os.Build.VERSION.SDK_INT >= 31) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
            } else null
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
}
