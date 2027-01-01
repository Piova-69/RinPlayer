package com.rinplayer.app.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rinplayer.app.AppContainer
import com.rinplayer.app.R
import com.rinplayer.app.util.DiagLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal val LocalFolderScan = staticCompositionLocalOf<FolderScanViewModel> { error("Missing folder scanner") }

/** 系统选择器要求文档 URI。旧设置中若有失效或不完整的 tree URI，使用系统默认位置。 */
internal fun initialScanLocation(tree: String): Uri? {
    if (tree.isBlank()) return null
    return runCatching {
        val uri = Uri.parse(tree)
        require(uri.scheme == "content" && !uri.authority.isNullOrBlank())
        DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
    }.getOrNull()
}

internal data class ScanProgress(val folderId: Long? = null, val processed: Int = 0, val total: Int = 0)
internal data class ScanNotice(val text: String, val retryFolderId: Long? = null)

/** 随 Activity 存活，切换主页/设置、旋转屏幕不会使正在进行的扫描中断。 */
internal class FolderScanViewModel : ViewModel() {
    private val current = MutableStateFlow<ScanProgress?>(null)
    val progress = current.asStateFlow()
    private val messages = Channel<ScanNotice>(Channel.BUFFERED)
    val results = messages.receiveAsFlow()

    fun scan(uri: Uri, makeDefault: Boolean = false) = startScan(uri, null, makeDefault)

    fun refresh(folderId: Long) = startScan(null, folderId, false)

    private fun startScan(uri: Uri?, folderId: Long?, makeDefault: Boolean) {
        if (!current.compareAndSet(null, ScanProgress(folderId))) return
        viewModelScope.launch {
            val context = AppContainer.context
            try {
                val repo = AppContainer.folderRepository
                val folder = if (uri != null) repo.grantFolder(uri)
                    else repo.getFolder(requireNotNull(folderId)) ?: return@launch
                current.value = ScanProgress(folder.id)
                if (makeDefault) {
                    AppContainer.settingsRepository.setDefaultScanUri(folder.rootUri, folder.displayName)
                }
                val result = repo.scanFolder(folder) { processed, total ->
                    current.value = ScanProgress(folder.id, processed, total)
                }
                AppContainer.subtitleManager.onFolderScanned(folder.id)
                val partial = result.failedFiles > 0 || result.incompleteDirectories > 0
                val message = when {
                    partial -> context.getString(
                        R.string.home_scan_partial, result.count, result.failedFiles, result.incompleteDirectories
                    )
                    result.count == 0 -> context.getString(R.string.home_scan_empty)
                    else -> context.getString(R.string.home_scan_done, result.count)
                }
                messages.send(ScanNotice(message, folder.id.takeIf { partial }))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DiagLog.e("Scan", "Folder scan failed", e)
                messages.send(ScanNotice(context.getString(R.string.home_scan_failed), folderId))
            } finally {
                current.value = null
            }
        }
    }
}
