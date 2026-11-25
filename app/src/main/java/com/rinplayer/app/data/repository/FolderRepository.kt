package com.rinplayer.app.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.FolderEntity
import com.rinplayer.app.data.db.dao.FolderCountRow
import com.rinplayer.app.domain.model.AudioFile
import com.rinplayer.app.domain.model.Folder
import com.rinplayer.app.util.AudioFormats
import com.rinplayer.app.util.HashUtil
import com.rinplayer.app.util.MediaMetadataHelper
import com.rinplayer.app.util.SafScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class FolderRepository(private val context: Context) {

    private val db = RinDatabase.get(context)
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

    suspend fun getFolders(): List<FolderEntity> = folderDao.getAll()

    suspend fun getFolderByRootUri(rootUri: String): FolderEntity? = folderDao.getByRootUri(rootUri)

    suspend fun setCustomName(folderId: Long, name: String) = metaStore.setCustomName(folderId, name)

    suspend fun setCoverUri(folderId: Long, uri: String) = metaStore.setCoverUri(folderId, uri)

    fun getFolderIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                    or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                    or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }

    /** 授权一个文件夹：持久化权限 + 入库。 */
    suspend fun grantFolder(uri: Uri): FolderEntity? = withContext(Dispatchers.IO) {
        if (uri == Uri.EMPTY) return@withContext null
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val existing = folderDao.getByRootUri(uri.toString())
        if (existing != null) return@withContext existing
        val displayName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Folder"
        val folder = FolderEntity(rootUri = uri.toString(), displayName = displayName)
        val id = folderDao.insert(folder)
        folder.copy(id = id)
    }

    suspend fun removeFolder(folder: FolderEntity) = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(folder.rootUri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        audioFileDao.deleteByFolder(folder.id)
        folderDao.deleteById(folder.id)
        runCatching { subtitleSelectionStore.removeByFolder(folder.id) }
    }

    /** 递归扫描一个文件夹下的音频文件，并写入数据库。返回扫描到的文件数量。 */
    suspend fun scanFolder(folder: FolderEntity): Int = withContext(Dispatchers.IO) {
        val rootUri = Uri.parse(folder.rootUri)
        val uris = SafScanner.scanAudioFiles(context, rootUri)
        var firstCoverUri: String? = null
        val entities = uris.mapNotNull { uri ->
            val relativePath = SafScanner.relativePath(context, rootUri, uri)
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: relativePath.substringAfterLast('/')
            val (entity, hasCover) = buildAudioEntity(folder, uri, relativePath, fileName)
            if (entity != null && hasCover && firstCoverUri == null) {
                firstCoverUri = uri.toString()
            }
            entity
        }
        audioFileDao.deleteByFolder(folder.id)
        audioFileDao.insertAll(entities)
        metaStore.setDefaultCoverUri(folder.id, firstCoverUri)
        entities.size
    }

    private fun buildAudioEntity(
        folder: FolderEntity,
        uri: Uri,
        relativePath: String,
        fileName: String
    ): Pair<AudioFileEntity?, Boolean> {
        val (displayName, size) = MediaMetadataHelper.queryDisplayNameSize(context.contentResolver, uri)
        val meta = MediaMetadataHelper.readMetadata(context, null, uri)
        val fileHash = computeHash(uri) ?: return null to false
        val title = meta?.title ?: displayName?.substringBeforeLast('.') ?: fileName.substringBeforeLast('.')
        val artist = meta?.artist ?: ""
        return AudioFileEntity(
            uri = uri.toString(),
            folderId = folder.id,
            relativePath = relativePath,
            fileName = displayName ?: fileName,
            fileHash = fileHash,
            title = title,
            artist = artist,
            durationMs = meta?.durationMs ?: 0L,
            sizeBytes = size.coerceAtLeast(0L),
            format = AudioFormats.extensionOf(fileName),
            bitrateKbps = meta?.bitrateKbps ?: 0,
            sampleRateHz = meta?.sampleRateHz ?: 0,
            mtime = System.currentTimeMillis()
        ) to (meta?.hasEmbeddedCover == true)
    }

    private fun computeHash(uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { HashUtil.sha256Hex(it) }
    }.getOrNull()

    suspend fun observeFolderAudio(folderId: Long): Flow<List<AudioFile>> =
        audioFileDao.observeByFolder(folderId).map { list -> list.map { AudioFile.fromEntity(it) } }
    suspend fun getFolderAudio(folderId: Long): List<AudioFile> =
        audioFileDao.getByFolder(folderId).map { AudioFile.fromEntity(it) }

    suspend fun getAudioFileByUri(uri: String): AudioFile? =
        audioFileDao.getByUri(uri)?.let { AudioFile.fromEntity(it) }

    /** URI 失效时通过相对路径重新定位。 */
    suspend fun relocateByRelativePath(folderId: Long, relativePath: String): AudioFile? {
        audioFileDao.getByRelativePath(folderId, relativePath)?.let { return AudioFile.fromEntity(it) }
        return null
    }
}