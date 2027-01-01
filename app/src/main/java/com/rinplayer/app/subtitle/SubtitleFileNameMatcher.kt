package com.rinplayer.app.subtitle

/**
 * 字幕文件名匹配规则引擎。
 * 占位符 {name} = 音频文件名（不含扩展名）。
 * 规则按顺序匹配，支持匹配优先级与启用/停用。
 */
class SubtitleFileNameMatcher(
    private val patterns: List<String>
) {
    companion object {
        const val PLACEHOLDER = "{name}"
    }

    fun isEnabled(): Boolean = patterns.isNotEmpty()

    /** 对给定音频文件名返回所有候选中首个命中的字幕文件名（带扩展名）。 */
    fun matchForAudio(audioFileName: String): String? {
        val base = audioFileName.substringBeforeLast('.')
        for (pattern in patterns) {
            val candidate = pattern.replace(PLACEHOLDER, base)
            if (candidate != pattern && candidate.isNotBlank()) {
                return candidate
            }
        }
        return null
    }

    /** 返回给定音频名对应的所有候选字幕文件名（按规则顺序）。 */
    fun candidatesForAudio(audioFileName: String): List<String> {
        val base = audioFileName.substringBeforeLast('.')
        return patterns.map { it.replace(PLACEHOLDER, base) }.filter { it.isNotBlank() }
    }

    internal fun lookupCandidates(audioFileName: String): List<String> {
        val candidates = candidatesForAudio(audioFileName)
        // 同名规则优先，再尝试录音软件常见的完整文件名，如 track.wav.vtt。
        val withExtension = patterns.filter { it in listOf("{name}.lrc", "{name}.vtt", "{name}.txt") }
            .map { it.replace(PLACEHOLDER, audioFileName) }
        return (candidates + withExtension).distinct()
    }

    fun isValidPattern(pattern: String): Boolean = pattern.contains(PLACEHOLDER)
}
