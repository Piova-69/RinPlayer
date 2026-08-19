package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 自定义背景存储（照搬示例 BackgroundImageStorage） */
object BackgroundImageStorage {
    private const val DIRECTORY_NAME = "custom_background"
    private const val FILE_NAME_PREFIX = "background"
    private const val TEMP_FILE_NAME = "$FILE_NAME_PREFIX.tmp"

    suspend fun importFromUri(context: Context, sourceUri: Uri, previousUriString: String? = null): Uri? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val extension = queryExtension(context, sourceUri)
            val directory = File(context.filesDir, DIRECTORY_NAME).apply { mkdirs() }
            val targetFile = File(directory, buildManagedFileName(extension))
            val tempFile = File(directory, TEMP_FILE_NAME)
            resolver.openInputStream(sourceUri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            directory.listFiles()
                ?.filter { it.name.startsWith(FILE_NAME_PREFIX) && it != targetFile }
                ?.forEach(File::delete)
            deleteManagedBackground(context, previousUriString, keepPath = targetFile.absolutePath)
            Uri.fromFile(targetFile)
        }

    suspend fun deleteManagedBackground(context: Context, uriString: String?, keepPath: String? = null) =
        withContext(Dispatchers.IO) {
            val file = resolveManagedFile(context, uriString) ?: return@withContext
            if (keepPath != null && file.absolutePath == keepPath) return@withContext
            if (file.exists()) file.delete()
        }

    private fun resolveManagedFile(context: Context, uriString: String?): File? {
        if (uriString.isNullOrBlank()) return null
        val uri = Uri.parse(uriString)
        if (uri.scheme != "file") return null
        val file = File(uri.path ?: return null)
        val managedDir = File(context.filesDir, DIRECTORY_NAME).canonicalFile
        return file.takeIf { it.canonicalFile.parentFile == managedDir }
    }

    private fun queryExtension(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val name = cursor.getString(nameIdx) ?: ""
                        val ext = name.substringAfterLast('.', "")
                        if (ext.isNotBlank() && ext.length <= 5) return ext.lowercase()
                    }
                }
            }
        }
        val mimeExt = runCatching {
            when (context.contentResolver.getType(uri)) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> null
            }
        }.getOrNull()
        return mimeExt ?: "jpg"
    }

    private fun buildManagedFileName(extension: String): String =
        "${FILE_NAME_PREFIX}_${System.currentTimeMillis()}.$extension"
}