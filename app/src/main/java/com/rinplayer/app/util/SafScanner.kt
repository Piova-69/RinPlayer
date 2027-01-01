package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** SAF 的文档 ID 是不透明标识。路径和文件名由逐层枚举时得到的显示名构成。 */
object SafScanner {
    data class Entry(
        val uri: Uri,
        val directory: String,
        val name: String,
        val isDirectory: Boolean,
        val size: Long,
        val modified: Long
    ) {
        val path: String get() = if (directory.isEmpty()) name else "$directory/$name"
    }

    data class Scan(
        val audio: List<Entry>,
        val subtitles: List<Entry>,
        val incompleteDirectories: Int
    )

    private data class Listing(val entries: List<Entry>, val complete: Boolean)
    private val projection = arrayOf(
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED
    )

    private fun root(uri: Uri): Uri =
        DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))

    /** 一次查询获得一个目录的所有子项。无响应、加载中或缺失必要列都不能证明旧文件已删除。 */
    private suspend fun children(context: Context, parent: Uri, path: String): Listing {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(
            parent, DocumentsContract.getDocumentId(parent)
        )
        val entries = mutableListOf<Entry>()
        val coroutine = currentCoroutineContext()
        var complete = true
        try {
            val cursor = context.contentResolver.query(uri, projection, null, null, null)
                ?: return Listing(emptyList(), false)
            cursor.use {
                val id = it.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
                val name = it.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
                val type = it.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
                val size = it.getColumnIndex(Document.COLUMN_SIZE)
                val modified = it.getColumnIndex(Document.COLUMN_LAST_MODIFIED)
                while (it.moveToNext()) {
                    coroutine.ensureActive()
                    val documentId = it.getString(id)
                    val displayName = it.getString(name)
                    val mime = it.getString(type)
                    if (documentId.isNullOrEmpty() || displayName.isNullOrEmpty() || mime.isNullOrEmpty()) {
                        complete = false
                        continue
                    }
                    entries.add(Entry(
                        uri = DocumentsContract.buildDocumentUriUsingTree(parent, documentId),
                        directory = path,
                        name = displayName,
                        isDirectory = mime == Document.MIME_TYPE_DIR,
                        size = if (size < 0 || it.isNull(size)) -1L else it.getLong(size),
                        modified = if (modified < 0 || it.isNull(modified)) 0L else it.getLong(modified)
                    ))
                }
                if (it.extras.getBoolean(DocumentsContract.EXTRA_LOADING) ||
                    it.extras.containsKey(DocumentsContract.EXTRA_ERROR)) complete = false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DiagLog.w("Scan", "Directory unavailable: ${e.javaClass.simpleName}")
            complete = false
        }
        return Listing(entries, complete)
    }

    suspend fun scan(context: Context, rootUri: Uri): Scan = withContext(Dispatchers.IO) {
        val audio = mutableListOf<Entry>()
        val subtitles = mutableListOf<Entry>()
        val visited = mutableSetOf<Uri>()
        var incomplete = 0
        val pending = ArrayDeque<Pair<Uri, String>>()
        pending.add(root(rootUri) to "")
        while (pending.isNotEmpty()) {
            val (parent, path) = pending.removeFirst()
            ensureActive()
            if (!visited.add(parent)) {
                incomplete++
                continue
            }
            val listing = children(context, parent, path)
            if (!listing.complete) incomplete++
            for (entry in listing.entries) {
                if (entry.isDirectory) {
                    if (!entry.name.startsWith('.')) pending.addLast(entry.uri to entry.path)
                } else if (AudioFormats.isAudioExtension(entry.name)) {
                    audio.add(entry)
                } else if (indexesSubtitle(entry.name)) {
                    subtitles.add(entry)
                }
            }
        }
        Scan(audio, subtitles, incomplete)
    }

    // 旧库尚未重扫、文件夹内容有变化或使用自定义后缀时的按需查找。
    suspend fun filesIn(context: Context, rootUri: Uri, directory: String): List<Entry> =
        withContext(Dispatchers.IO) {
            var parent = root(rootUri)
            for (segment in directory.replace('\\', '/').split('/').filter { it.isNotEmpty() }) {
                parent = children(context, parent, "").entries
                    .firstOrNull { it.isDirectory && it.name == segment }?.uri
                    ?: return@withContext emptyList()
            }
            children(context, parent, directory).entries.filterNot { it.isDirectory }
        }

    fun indexesSubtitle(name: String) = name.substringAfterLast('.').lowercase() in subtitleExtensions

    private val subtitleExtensions = setOf("lrc", "vtt", "txt")
}
