package com.rinplayer.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.FolderEntity
import androidx.room.withTransaction
import com.rinplayer.app.data.db.entity.SubtitleFileEntity
import com.rinplayer.app.util.DiagLog
import com.rinplayer.app.util.CoverArtColorCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.domain.model.AudioReference
import com.rinplayer.app.domain.model.Folder
import com.rinplayer.app.util.AudioFormats
import com.rinplayer.app.util.MediaMetadataHelper
import com.rinplayer.app.util.SafScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class ScanResult(
    val count: Int,
    val failedFiles: Int,
    val incompleteDirectories: Int,
    val discovered: Int,
    val updated: Int,
    val removed: Int
)

class FolderRepository(
    private val context: Context,
    private val db: RinDatabase = RinDatabase.get(context)
) {

    // 扫描与移除串行化，避免已移除的目录被稍后结束的扫描重新写入。
    private val libraryLock = Mutex()

    private val folderDao = db.folderDao()
    private val audioFileDao = db.audioFileDao()
    private val metaStore = FolderMetaStore(context)
    private val subtitleSelectionStore = SubtitleSelectionStore(context)

    fun observeFolders(): Flow<List<Folder>> =
        combine(
            folderDao.observeAll(),
            audioFileDao.observeAllCounts(),
            metaStore.observeMeta()
        ) { folders, counts, meta ->
            val countMap = counts.associate { it.folderId to it.count }
            folders.map { folder ->
                Folder(
                    id = folder.id,
                    rootUri = folder.rootUri,
                    displayName = folder.displayName,
                    grantedAt = folder.grantedAt,
                    audioCount = countMap[folder.id] ?: 0,
                    customName = meta.customNames[folder.id],
                    coverUri = meta.coverUris[folder.id] ?: meta.defaultCoverUris[folder.id]
                )
            }
        }

    /** 观察单个文件夹（含自定义名/封面） */
    fun observeFolder(folderId: Long): Flow<Folder?> =
        observeFolders().map { list -> list.firstOrNull { it.id == folderId } }

    suspend fun getFolder(folderId: Long) = folderDao.getById(folderId)

    suspend fun getFolderByRootUri(rootUri: String): FolderEntity? = folderDao.getByRootUri(rootUri)

    suspend fun setCustomName(folderId: Long, name: String) = metaStore.setCustomName(folderId, name)

    suspend fun setCoverUri(folderId: Long, uri: String) = metaStore.setCoverUri(folderId, uri)

    suspend fun grantFolder(uri: Uri): FolderEntity = withContext(Dispatchers.IO) {
        require(uri != Uri.EMPTY)
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        libraryLock.withLock {
            folderDao.getByRootUri(uri.toString())?.let { return@withLock it }
            val displayName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Folder"
            val folder = FolderEntity(rootUri = uri.toString(), displayName = displayName)
            folder.copy(id = folderDao.insert(folder))
        }
    }

    suspend fun removeFolder(folder: FolderEntity) = withContext(Dispatchers.IO) {
        libraryLock.withLock {
            db.withTransaction {
                audioFileDao.clearSubtitles(folder.id)
                audioFileDao.deleteByFolder(folder.id)
                folderDao.deleteById(folder.id)
            }
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(folder.rootUri), Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            subtitleSelectionStore.removeByFolder(folder.id)
            SettingsRepository(context).clearDefaultScanUriIf(folder.rootUri)
        }
    }

    /** 目录枚举和元数据读取都在事务外完成。只有完整枚举才能证明旧条目不存在。 */
    suspend fun scanFolder(
        folder: FolderEntity,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): ScanResult = withContext(Dispatchers.IO) {
        libraryLock.withLock {
            check(folderDao.getById(folder.id)?.rootUri == folder.rootUri)
            val scan = SafScanner.scan(context, Uri.parse(folder.rootUri))
            val previous = audioFileDao.getByFolder(folder.id).associateBy { it.uri }
            val seen = HashSet<String>()
            val changed = mutableListOf<AudioFileEntity>()
            val failedPaths = mutableSetOf<String>()
            var firstCover: String? = null
            val total = scan.audio.size
            onProgress(0, total)
            for ((index, file) in scan.audio.withIndex()) {
                if (index > 0 && index % 25 == 0) onProgress(index, total)
                ensureActive()
                val uri = file.uri.toString()
                if (!seen.add(uri)) continue
                val old = previous[uri]
                val current = if (old != null && old.isUnchanged(file)) {
                    old
                } else {
                    val updated = readAudio(folder.id, file, old)
                    if (updated == null) {
                        failedPaths.add(file.path)
                        old
                    } else {
                        changed.add(updated)
                        updated
                    }
                }
                if (firstCover == null && current?.hasEmbeddedCover == true) firstCover = uri
            }
            onProgress(total, total)
            val complete = scan.incompleteDirectories == 0
            // 同一路径更换 URI 后暂不可读，也保留旧记录供下次重试。
            val missing = if (complete) previous.values.filter {
                it.uri !in seen && it.relativePath !in failedPaths
            }.map { it.uri } else emptyList()

            val captions = scan.subtitles.mapTo(mutableSetOf()) {
                SubtitleFileEntity(folder.id, it.directory, it.name, it.uri.toString())
            }
            val oldCaptions = audioFileDao.getAllSubtitles(folder.id).toSet()
            val newCaptions = (captions - oldCaptions).toList()
            val removedCaptions = if (complete) (oldCaptions - captions).toList() else emptyList()
            ensureActive()
            val count = db.withTransaction {
                missing.chunked(500).forEach { audioFileDao.removeMissing(folder.id, it) }
                if (changed.isNotEmpty()) audioFileDao.insertAll(changed)
                if (removedCaptions.isNotEmpty()) audioFileDao.deleteSubtitles(removedCaptions)
                if (newCaptions.isNotEmpty()) audioFileDao.insertSubtitles(newCaptions)
                folderDao.markSubtitleIndex(folder.id, complete)
                audioFileDao.countByFolder(folder.id)
            }
            changed.forEach { CoverArtColorCache.invalidate(it.uri) }
            missing.forEach { CoverArtColorCache.invalidate(it) }
            if (complete || firstCover != null) metaStore.setDefaultCoverUri(folder.id, firstCover)
            ScanResult(count, failedPaths.size, scan.incompleteDirectories, seen.size, changed.size, missing.size)
        }
    }

    private fun AudioFileEntity.isUnchanged(file: SafScanner.Entry) =
        file.modified > 0 && file.size > 0 && mtime == file.modified && sizeBytes == file.size &&
            relativePath == file.path && fileName == file.name

    private fun readAudio(folderId: Long, file: SafScanner.Entry, old: AudioFileEntity?): AudioFileEntity? {
        val meta = MediaMetadataHelper.readMetadata(context, file.uri)
        // 无标签的文件仍可播放。若读取器没有给出可用时长，只验证流可读，不再通读整个音频。
        if (meta == null || meta.durationMs <= 0) {
            // 已有完整标签时，短暂的解码失败不应覆盖旧信息或把本次扫描记为成功。
            if (old != null && (old.durationMs > 0 || old.artist.isNotBlank() || old.hasEmbeddedCover)) {
                return null
            }
            val readable = try {
                context.contentResolver.openInputStream(file.uri)?.use { it.read() >= 0 } == true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DiagLog.w("Scan", "Cannot open audio: ${e.javaClass.simpleName}")
                false
            }
            if (!readable) return null
        }
        return AudioFileEntity(
            uri = file.uri.toString(),
            folderId = folderId,
            relativePath = file.path,
            fileName = file.name,
            // 空值表示未计算。现有收藏和重定位按 URI / 相对路径匹配，不依赖内容摘要。
            fileHash = "",
            title = meta?.title?.takeIf { it.isNotBlank() } ?: file.name.substringBeforeLast('.'),
            artist = meta?.artist.orEmpty(),
            durationMs = meta?.durationMs ?: 0L,
            sizeBytes = file.size.coerceAtLeast(0L),
            format = AudioFormats.extensionOf(file.name),
            bitrateKbps = meta?.bitrateKbps ?: 0,
            sampleRateHz = meta?.sampleRateHz ?: 0,
            mtime = file.modified.coerceAtLeast(0L),
            hasEmbeddedCover = meta?.hasEmbeddedCover == true
        )
    }

    suspend fun indexedSubtitles(folderId: Long, directory: String, names: List<String>) =
        names.chunked(500).flatMap { audioFileDao.getSubtitles(folderId, directory, it) }

    fun observeFolderAudio(folderId: Long): Flow<List<AudioFile>> =
        audioFileDao.observeByFolder(folderId).map { list -> list.map { AudioFile.fromEntity(it) } }

    suspend fun getFolderAudio(folderId: Long): List<AudioFile> =
        audioFileDao.getByFolder(folderId).map { AudioFile.fromEntity(it) }

    /** 分批读取，保留收藏、最近播放或歌单本身的顺序。未命中 URI 时再按文件夹批量回查。 */
    suspend fun resolveAudio(entries: List<AudioReference>): List<AudioFile> = withContext(Dispatchers.IO) {
        val byUri = entries.map { it.uri }.distinct().chunked(500)
            .flatMap { audioFileDao.getByUris(it) }.associateBy { it.uri }
        val byPath = entries.filterNot { byUri.containsKey(it.uri) }.groupBy { it.folderId }
            .flatMap { (folderId, files) ->
                files.map { it.relativePath }.distinct().chunked(500)
                    .flatMap { audioFileDao.getByPaths(folderId, it) }
            }.associateBy { it.folderId to it.relativePath }
        entries.map { ref ->
            val found = byUri[ref.uri] ?: byPath[ref.folderId to ref.relativePath]
            found?.let { AudioFile.fromEntity(it) } ?: AudioFile(
                uri = ref.uri, folderId = ref.folderId, relativePath = ref.relativePath,
                fileName = ref.fileName, fileHash = ref.fileHash, title = ref.fileName.substringBeforeLast('.'),
                artist = "", durationMs = 0, sizeBytes = 0, format = AudioFormats.extensionOf(ref.fileName),
                bitrateKbps = 0, sampleRateHz = 0, mtime = 0
            )
        }
    }
}
