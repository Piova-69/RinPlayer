package com.rinplayer.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.rinplayer.app.data.repository.SubtitleSelection
import com.rinplayer.app.data.repository.SubtitleSelectionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 用内存版 DataStore 测试绑定读写逻辑，避免 Robolectric 下真实文件在 Windows
 * 上无法原子重命名的问题。Robolectric 仅用于提供真实的 org.json 实现。
 */
@RunWith(RobolectricTestRunner::class)
class SubtitleSelectionStoreTest {

    private class InMemoryPreferencesDataStore(
        initial: Preferences = emptyPreferences()
    ) : DataStore<Preferences> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<Preferences> = state.asStateFlow()

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences
        ): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private fun newStore() = SubtitleSelectionStore(InMemoryPreferencesDataStore())

    private fun selection(
        audioUri: String,
        folderId: Long = 1L,
        relativePath: String = "Album/track.mp3",
        subtitleUri: String = "content://test/subtitle/track.lrc",
        updatedAt: Long = System.currentTimeMillis()
    ) = SubtitleSelection(
        audioUri = audioUri,
        folderId = folderId,
        relativePath = relativePath,
        audioFileName = "track.mp3",
        subtitleUri = subtitleUri,
        subtitleFileName = "track.lrc",
        updatedAt = updatedAt
    )

    @Test
    fun `save find and remove round trip`() = runBlocking {
        val dataStore = InMemoryPreferencesDataStore()
        val store = SubtitleSelectionStore(dataStore)
        val item = selection("content://test/audio/round-trip")

        store.save(item)
        assertEquals(item, store.find(item.audioUri, item.folderId, item.relativePath))

        // 新实例读同一个 DataStore，模拟进程重启
        val reopened = SubtitleSelectionStore(dataStore)
        assertEquals(item, reopened.find(item.audioUri, item.folderId, item.relativePath))

        reopened.remove(item.audioUri)
        assertNull(store.find(item.audioUri, item.folderId, item.relativePath))
    }

    @Test
    fun `falls back to folder id and relative path when audio uri changed`() = runBlocking {
        val store = newStore()
        val item = selection(
            audioUri = "content://test/audio/fallback-old",
            folderId = 42L,
            relativePath = "Album/disc1/track.mp3"
        )

        store.save(item)
        val found = store.find(
            audioUri = "content://test/audio/fallback-new",
            folderId = 42L,
            relativePath = "Album/disc1/track.mp3"
        )
        assertEquals(item, found)
    }

    @Test
    fun `saving a second time replaces the previous binding`() = runBlocking {
        val store = newStore()
        val audioUri = "content://test/audio/replace"

        store.save(selection(audioUri, subtitleUri = "content://test/subtitle/a.lrc"))
        val updated = selection(audioUri, subtitleUri = "content://test/subtitle/b.vtt")
        store.save(updated)

        assertEquals(updated, store.find(audioUri, 1L, "Album/track.mp3"))
    }

    @Test
    fun `remove by folder only clears that folder`() = runBlocking {
        val store = newStore()
        val keep = selection("content://test/audio/keep", folderId = 1L)
        val drop = selection(
            "content://test/audio/drop",
            folderId = 2L,
            subtitleUri = "content://test/subtitle/drop.lrc"
        )

        store.save(keep)
        store.save(drop)

        store.removeByFolder(2L)
        assertEquals(keep, store.find(keep.audioUri, keep.folderId, keep.relativePath))
        assertNull(store.find(drop.audioUri, drop.folderId, drop.relativePath))
    }
}
