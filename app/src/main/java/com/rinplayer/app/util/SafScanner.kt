package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * SAF 授权目录递归遍历。只收集音频文件，跳过隐藏目录。
 * 依赖持久化授权（takePersistableUriPermission），由调用方负责。
 */
object SafScanner {

    /** 递归收集目录内所有音频文件的 content uri。在 IO 线程执行。 */
    suspend fun scanAudioFiles(context: Context, rootUri: Uri, onProgress: (Long, Long) -> Unit = { _, _ -> }): List<Uri> =
        withContext(Dispatchers.IO) {
            val rootDoc = DocumentFile.fromTreeUri(context, rootUri) ?: return@withContext emptyList()
            val result = mutableListOf<Uri>()
            var scanned = 0L
            collectRecursive(rootDoc, result, 0, rootUri) { scanned = it; onProgress(scanned, result.size.toLong()) }
            result
        }

    private fun collectRecursive(
        dir: DocumentFile,
        out: MutableList<Uri>,
        depth: Int,
        rootUri: Uri,
        onScanned: (Long) -> Unit
    ) {
        if (depth > 32) return
        if (dir.isDirectory) {
            if (dir.name?.startsWith(".") == true) return
        }
        dir.listFiles().forEach { child ->
            if (child.isDirectory) {
                collectRecursive(child, out, depth + 1, rootUri, onScanned)
            } else if (child.isFile && AudioFormats.isAudioExtension(child.name.orEmpty())) {
                child.uri?.let { out.add(it) }
            }
        }
        onScanned(0)
    }

    /** 将 content uri 转成相对 rootUri 的路径。 */
    fun relativePath(context: Context, rootUri: Uri, targetUri: Uri): String {
        val rootDocId = DocumentsContract.getTreeDocumentId(rootUri)
        val targetDocId = DocumentsContract.getDocumentId(targetUri)
        val rootPath = decodeDocId(rootDocId)
        val targetPath = decodeDocId(targetDocId)
        if (targetPath.startsWith(rootPath)) {
            val rel = targetPath.removePrefix(rootPath).removePrefix("/")
            return if (rel.isBlank()) targetUri.lastPathSegment.orEmpty() else rel
        }
        return targetUri.lastPathSegment.orEmpty()
    }

    private fun decodeDocId(docId: String): String {
        // primary:DCIM/Camera -> DCIM/Camera
        if (docId.startsWith("primary:")) return docId.removePrefix("primary:")
        if (docId.startsWith("raw:")) return docId.removePrefix("raw:")
        return docId
    }

    /**
     * 从授权根目录逐级定位子目录。
     * [relativeDirPath] 为空表示根目录；任一级不存在或不是目录时返回 null。
     */
    fun resolveDirectory(
        context: Context,
        rootTreeUri: Uri,
        relativeDirPath: String
    ): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, rootTreeUri) ?: return null
        val segments = relativeDirPath
            .replace('\\', '/')
            .split('/')
            .filter { it.isNotBlank() && it != "." && it != ".." }
        var current: DocumentFile = root
        for (segment in segments) {
            if (!current.isDirectory) return null
            current = current.findFile(segment) ?: return null
        }
        return current.takeIf { it.isDirectory }
    }

    fun resolveUriForRelativePath(context: Context, folderUri: Uri, relativePath: String): Uri? {
        val rootDoc = DocumentFile.fromTreeUri(context, folderUri) ?: return null
        var current = rootDoc
        val segments = relativePath.split('/').filter { it.isNotBlank() }
        for ((idx, seg) in segments.withIndex()) {
            val isLast = idx == segments.lastIndex
            current = if (isLast) {
                current.findFile(seg) ?: return null
            } else {
                current.findFile(seg) ?: return null
            }
        }
        return current.uri
    }

    /** 已授权目录树是否需要重建（含音频文件）。 */
    fun hasAudioFiles(context: Context, folderUri: Uri): Boolean {
        val rootDoc = DocumentFile.fromTreeUri(context, folderUri) ?: return false
        return containsAudioRecursive(rootDoc, 0)
    }

    private fun containsAudioRecursive(dir: DocumentFile, depth: Int): Boolean {
        if (depth > 32) return false
        dir.listFiles().forEach { child ->
            if (child.isDirectory) {
                if (containsAudioRecursive(child, depth + 1)) return true
            } else if (child.isFile && AudioFormats.isAudioExtension(child.name.orEmpty())) {
                return true
            }
        }
        return false
    }
}