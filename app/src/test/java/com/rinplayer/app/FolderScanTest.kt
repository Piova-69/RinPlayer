package com.rinplayer.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document as Doc
import androidx.room.Room
import com.rinplayer.app.data.db.RinDatabase
import com.rinplayer.app.data.db.entity.AudioFileEntity
import com.rinplayer.app.data.db.entity.FolderEntity
import com.rinplayer.app.data.repository.FolderRepository
import com.rinplayer.app.domain.model.PlaylistSong
import com.rinplayer.app.subtitle.SubtitleResolver
import com.rinplayer.app.ui.initialScanLocation
import com.rinplayer.app.util.SafScanner
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileNotFoundException

/** 使用不含路径和扩展名的文档 ID，模拟需要通过 DISPLAY_NAME 识别文件的提供方。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FolderScanTest {
    private val context = RuntimeEnvironment.getApplication()
    private val authority = "test.documents"
    private val tree = DocumentsContract.buildTreeDocumentUri(authority, "root")
    private val folder = FolderEntity(77L, tree.toString(), "Music")
    private val db = Room.inMemoryDatabaseBuilder(context, RinDatabase::class.java).build()
    private val repo = FolderRepository(context, db)
    private val provider = object : ContentProvider() {
        val names = linkedMapOf("doc1" to "one.wav", "doc2" to "two.wav", "sub1" to "one.vtt")
        var modified = 1000L
        var size = 1024L
        var fail: String? = null
        var loading = false
        var deny = false
        var onQuery: (() -> Unit)? = null
        var queries = 0
        val opened = mutableListOf<String>()

        override fun onCreate() = true

        override fun query(
            uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?
        ): MatrixCursor {
            queries++
            onQuery?.invoke()
            if (deny) throw SecurityException("synthetic permission loss")
            val columns = projection?.toList() ?: listOf(
                Doc.COLUMN_DISPLAY_NAME, Doc.COLUMN_SIZE, Doc.COLUMN_DOCUMENT_ID,
                Doc.COLUMN_MIME_TYPE, Doc.COLUMN_LAST_MODIFIED
            )
            val cursor = MatrixCursor(columns.toTypedArray())
            if (loading) cursor.extras = Bundle().apply { putBoolean(DocumentsContract.EXTRA_LOADING, true) }
            val ids = if (uri.lastPathSegment == "children") names.keys else setOf(DocumentsContract.getDocumentId(uri))
            for (id in ids) {
                val name = names[id] ?: continue
                cursor.addRow(columns.map { column ->
                    when (column) {
                        Doc.COLUMN_DOCUMENT_ID -> id
                        Doc.COLUMN_MIME_TYPE -> if (id == "sub1") "text/vtt" else "audio/wav"
                        Doc.COLUMN_DISPLAY_NAME -> name
                        Doc.COLUMN_SIZE -> if (id == "doc1") 1024L else size
                        Doc.COLUMN_LAST_MODIFIED -> if (id == "doc1") 1000L else modified
                        else -> null
                    }
                })
            }
            return cursor
        }

        override fun getType(uri: Uri): String? = null
        override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
        override fun insert(uri: Uri, v: ContentValues?): Uri? = null

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val id = DocumentsContract.getDocumentId(uri)
            opened.add(id)
            if (id == fail) throw FileNotFoundException("temporary I/O failure")
            val file = File(requireNotNull(context).cacheDir, "scan-sample-$id")
            if (!file.exists()) file.writeBytes(ByteArray(1024))
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    @Before
    fun register() {
        provider.attachInfo(context, ProviderInfo().apply { authority = this@FolderScanTest.authority })
        ShadowContentResolver.registerProviderInternal(authority, provider)
        runBlocking { db.folderDao().insert(folder) }
    }

    @After
    fun close() = db.close()

    @Test
    fun oneQueryPerDirectoryPreservesDisplayNamesAndUsesCaptionIndex() = runBlocking {
        val result = SafScanner.scan(context, tree)
        assertEquals(listOf("one.wav", "two.wav"), result.audio.map { it.path })
        assertEquals(listOf("one.vtt"), result.subtitles.map { it.path })
        assertEquals(1, provider.queries)
        assertTrue(provider.opened.isEmpty())
        val resolver = SubtitleResolver(context, repo)
        val patterns = listOf("{name}.vtt")
        val fresh = resolver.findMatching(folder, "", "one.wav", patterns)
        assertEquals("sub1", DocumentsContract.getDocumentId(fresh.single().uri))
        assertEquals("one.vtt", fresh.single().name)

        repo.scanFolder(folder)
        val count = provider.queries
        val indexed = requireNotNull(repo.getFolder(folder.id))
        assertTrue(indexed.hasSubtitleIndex)
        assertEquals(fresh, resolver.findMatching(indexed, "", "one.wav", patterns))
        assertTrue(resolver.findMatching(indexed, "", "two.wav", patterns).isEmpty())
        assertEquals(count, provider.queries)
    }

    @Test
    fun rescanSkipsUnchangedFilesAndRetriesTemporaryFailures() = runBlocking {
        assertEquals(2, repo.scanFolder(folder).count)
        val before = repo.getFolderAudio(folder.id)
        assertEquals(listOf("one.wav", "two.wav"), before.map { it.fileName })
        assertEquals(listOf(1000L, 1000L), before.map { it.mtime })
        assertTrue(before.all { it.fileHash.isEmpty() })
        assertTrue(provider.opened.containsAll(listOf("doc1", "doc2")))
        provider.opened.clear()
        val queries = provider.queries
        val progress = mutableListOf<Pair<Int, Int>>()
        val unchanged = repo.scanFolder(folder) { seen, total -> progress.add(seen to total) }
        assertEquals(2, unchanged.count)
        assertEquals(2, unchanged.discovered)
        assertEquals(0, unchanged.updated)
        assertEquals(listOf(0 to 2, 2 to 2), progress)
        assertTrue(provider.opened.isEmpty())
        assertEquals(queries + 1, provider.queries)

        provider.modified = 2000L
        provider.fail = "doc2"
        val failed = repo.scanFolder(folder)
        assertEquals(1, failed.failedFiles)
        assertEquals(2, failed.count)
        assertEquals(before, repo.getFolderAudio(folder.id))
        assertEquals(setOf("doc2"), provider.opened.toSet())

        provider.fail = null
        assertEquals(0, repo.scanFolder(folder).failedFiles)
        assertEquals(2000L, repo.getFolderAudio(folder.id).last().mtime)
        provider.size = 2048
        repo.scanFolder(folder)
        assertEquals(2048L, repo.getFolderAudio(folder.id).last().sizeBytes)
        provider.modified = 0
        repo.scanFolder(folder)
        provider.opened.clear()
        repo.scanFolder(folder)
        assertEquals(setOf("doc2"), provider.opened.toSet())
    }

    @Test
    fun permissionLossAndLoadingCannotEraseAudioOrCaptionsButConfirmedDeletionCan() = runBlocking {
        repo.scanFolder(folder)
        provider.deny = true
        assertEquals(1, repo.scanFolder(folder).incompleteDirectories)
        assertEquals(2, repo.getFolderAudio(folder.id).size)
        provider.deny = false
        provider.names.remove("doc2")
        provider.names.remove("sub1")
        provider.loading = true
        assertEquals(1, repo.scanFolder(folder).incompleteDirectories)
        assertEquals(2, repo.getFolderAudio(folder.id).size)
        assertEquals(1, db.audioFileDao().getAllSubtitles(folder.id).size)
        provider.loading = false
        val confirmed = repo.scanFolder(folder)
        assertEquals(1, confirmed.count)
        assertEquals(1, confirmed.removed)
        assertEquals("one.wav", repo.getFolderAudio(folder.id).single().fileName)
        assertTrue(db.audioFileDao().getAllSubtitles(folder.id).isEmpty())
    }

    @Test
    fun cancelledScanCannotDeleteRows() = runBlocking {
        repo.scanFolder(folder)
        provider.names.clear()
        lateinit var scan: Job
        provider.onQuery = { scan.cancel() }
        scan = launch(start = CoroutineStart.LAZY) { repo.scanFolder(folder) }
        scan.start()
        scan.join()
        assertTrue(scan.isCancelled)
        assertEquals(2, repo.getFolderAudio(folder.id).size)
        assertEquals(1, db.audioFileDao().getAllSubtitles(folder.id).size)
    }

    @Test
    fun replacementDocumentRetainsPriorEntryUntilReadable() = runBlocking {
        repo.scanFolder(folder)
        provider.names.remove("doc2")
        provider.names["doc3"] = "two.wav"
        provider.fail = "doc3"
        assertEquals(2, repo.scanFolder(folder).count)
        assertTrue(repo.getFolderAudio(folder.id).last().uri.endsWith("doc2"))
        provider.fail = null
        assertEquals(2, repo.scanFolder(folder).count)
        assertTrue(repo.getFolderAudio(folder.id).last().uri.endsWith("doc3"))
    }

    @Test
    fun batchResolutionPreservesOrderDuplicatesAndFolderIdentity() = runBlocking {
        val rows = (1..1003).map {
            AudioFileEntity("u$it", 77, "$it.wav", "$it.wav", "", "Song $it", "Artist", 4567,
                123, "wav", 320, 44100, 1000)
        }
        db.audioFileDao().insertAll(rows)
        val reversed = rows.reversed().map { PlaylistSong(it.uri, 77, it.relativePath, it.fileName, "") }
        val alias = PlaylistSong("old", 77, "1.wav", "1.wav", "")
        val missing = alias.copy(folderId = 88)
        val resolved = repo.resolveAudio(reversed + listOf(alias, missing, reversed.first()))
        assertEquals(reversed.map { it.uri }, resolved.take(reversed.size).map { it.uri })
        assertEquals(listOf("u1", "old", "u1003"), resolved.takeLast(3).map { it.uri })
        assertEquals("Artist", resolved.first().artist)
        assertEquals(4567L, resolved.first().durationMs)
        assertTrue(repo.resolveAudio(emptyList()).isEmpty())
    }

    @Test
    fun pickerUsesStoredTreeAsDocumentAndIgnoresMalformedValues() {
        val start = requireNotNull(initialScanLocation(tree.toString()))
        assertEquals("root", DocumentsContract.getDocumentId(start))
        assertEquals(authority, start.authority)
        assertNull(initialScanLocation(""))
        assertNull(initialScanLocation("content://test.invalid/no-tree"))
    }
}
