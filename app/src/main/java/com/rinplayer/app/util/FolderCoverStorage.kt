package com.rinplayer.app.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 文件夹自定义封面存储：拷贝选图到 filesDir/folder_covers/ */
object FolderCoverStorage {
    private const val DIRECTORY_NAME = "folder_covers"

    suspend fun importFromUri(context: Context, sourceUri: Uri, folderId: Long): Uri? =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val directory = File(context.filesDir, DIRECTORY_NAME).apply { mkdirs() }
            val targetFile = File(directory, "folder_$folderId.jpg")
            resolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            Uri.fromFile(targetFile)
        }
}