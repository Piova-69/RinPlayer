package com.rinplayer.app

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rinplayer.app.data.db.RinDatabase
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RinDatabaseMigrationTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun createV1(name: String) {
        val path = "com.rinplayer.app.data.db.RinDatabase/1.json"
        val json = checkNotNull(javaClass.classLoader?.getResourceAsStream(path)) { path }
            .bufferedReader().use { it.readText() }
        val schema = JSONObject(json).getJSONObject("database")
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            val tables = schema.getJSONArray("entities")
            for (index in 0 until tables.length()) {
                val table = tables.getJSONObject(index)
                val tableName = table.getString("tableName")
                fun execute(def: JSONObject) {
                    db.execSQL(def.getString("createSql").replace("\${TABLE_NAME}", tableName))
                }
                execute(table)
                table.optJSONArray("indices")?.let { indices ->
                    for (i in 0 until indices.length()) execute(indices.getJSONObject(i))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (index in 0 until setup.length()) db.execSQL(setup.getString(index))
            db.execSQL("INSERT INTO folders VALUES(1,'tree','音乐',1)")
            db.execSQL("INSERT INTO audio_files VALUES('u',1,'disc/a.wav','a.wav','hash','曲目','作者'," +
                "60000,1234,'wav',320,44100,123456,123456)")
            db.execSQL("INSERT INTO playlists VALUES(3,'收藏歌单',42)")
            db.execSQL("INSERT INTO playlist_songs VALUES(4,3,0,'u',1,'disc/a.wav','a.wav','hash')")
            db.execSQL("INSERT INTO favorites VALUES('u',1,'disc/a.wav','a.wav','hash',88)")
            db.execSQL("INSERT INTO recents VALUES('u',1,'disc/a.wav','a.wav','hash',99)")
            db.execSQL("INSERT INTO playback_positions VALUES('u',23456,99)")
            db.version = schema.getInt("version")
        }
    }

    private fun withDatabase(name: String, check: (RinDatabase) -> Unit) {
        val db = Room.databaseBuilder(context, RinDatabase::class.java, name)
            .addMigrations(RinDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            check(db)
        } finally {
            db.close()
        }
    }

    private fun SupportSQLiteDatabase.scalar(sql: String): String = query(sql).use {
        assertTrue(sql, it.moveToFirst())
        it.getString(0)
    }

    private fun checkIndexPlans(db: SupportSQLiteDatabase) {
        fun plan(sql: String): String = db.query("EXPLAIN QUERY PLAN $sql").use { cursor ->
            buildString {
                while (cursor.moveToNext()) appendLine(cursor.getString(3))
            }
        }
        val sorted = plan("SELECT * FROM audio_files WHERE folderId=1 ORDER BY fileName COLLATE NOCASE")
        assertTrue(sorted, sorted.contains("index_audio_files_folderId_fileName"))
        assertFalse(sorted, sorted.contains("TEMP B-TREE"))
        val byPath = plan("SELECT * FROM audio_files WHERE folderId=1 AND relativePath='disc/a.wav' LIMIT 1")
        assertTrue(byPath, byPath.contains("index_audio_files_folderId_relativePath"))
        val grouped = plan("SELECT folderId,COUNT(*) FROM audio_files GROUP BY folderId")
        assertTrue(grouped, grouped.contains("COVERING INDEX"))
        assertFalse(grouped, grouped.contains("TEMP B-TREE"))
    }

    @Test
    fun migrateRealV1SchemaPreservesLibraryAndHistory() {
        val name = "upgrade-v1.db"
        createV1(name)
        withDatabase(name) { room ->
            val db = room.openHelper.writableDatabase
            assertEquals(2, db.version)
            assertEquals("音乐", db.scalar("SELECT displayName FROM folders WHERE id=1"))
            assertEquals("曲目|作者|hash|60000|0|0", db.scalar(
                "SELECT title||'|'||artist||'|'||fileHash||'|'||durationMs||'|'||mtime||'|'||hasEmbeddedCover " +
                    "FROM audio_files WHERE uri='u' AND folderId=1"))
            assertEquals("收藏歌单", db.scalar("SELECT name FROM playlists JOIN playlist_songs " +
                "ON playlists.id=playlist_songs.playlistId WHERE uri='u' AND position=0"))
            assertEquals("88", db.scalar("SELECT addedAt FROM favorites WHERE uri='u'"))
            assertEquals("99", db.scalar("SELECT playedAt FROM recents WHERE uri='u'"))
            assertEquals("23456", db.scalar("SELECT positionMs FROM playback_positions WHERE uri='u'"))
            assertEquals("0", db.scalar("SELECT COUNT(*) FROM subtitle_files"))
            assertEquals("ok", db.scalar("PRAGMA integrity_check"))
            assertEquals(0, db.query("PRAGMA foreign_key_check").use { it.count })
            checkIndexPlans(db)
        }
        withDatabase(name) { room ->
            assertEquals("23456", room.openHelper.readableDatabase.scalar("SELECT positionMs FROM playback_positions"))
        }
    }

    @Test
    fun freshInstallUsesSameIndexPlans() {
        withDatabase("new-v2.db") { checkIndexPlans(it.openHelper.writableDatabase) }
    }
}
