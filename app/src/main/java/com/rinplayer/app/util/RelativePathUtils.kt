package com.rinplayer.app.util

/**
 * SAF 相对路径工具。相对路径由 [SafScanner] 生成，形如 `Album/disc1/track.mp3`，
 * 根目录文件则只有文件名。
 */
object RelativePathUtils {

    /** `Album/disc1/track.mp3` -> `Album/disc1`；根目录文件 `track.mp3` -> `""`。 */
    fun parentDirOf(relativePath: String): String {
        val normalized = relativePath.replace('\\', '/')
        val index = normalized.lastIndexOf('/')
        return if (index <= 0) "" else normalized.substring(0, index)
    }
}
