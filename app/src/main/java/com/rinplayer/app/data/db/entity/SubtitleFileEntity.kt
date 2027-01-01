package com.rinplayer.app.data.db.entity

import androidx.room.Entity

/** 文件名来自文档提供方，文档 ID 不一定包含路径。 */
@Entity(tableName = "subtitle_files", primaryKeys = ["folderId", "directory", "fileName"])
data class SubtitleFileEntity(
    val folderId: Long,
    val directory: String,
    val fileName: String,
    val uri: String
)
