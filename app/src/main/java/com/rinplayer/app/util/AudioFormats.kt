package com.rinplayer.app.util

object AudioFormats {
    val AUDIO_EXTENSIONS = setOf(
        "mp3", "wav", "flac", "aac", "ogg", "m4a",
        "m4b", "opus", "wma", "aiff", "ape", "amr", "mid", "midi"
    )

    private val AUDIO_MIME_TYPES = setOf(
        "audio/mpeg",
        "audio/x-wav",
        "audio/wav",
        "audio/flac",
        "audio/aac",
        "audio/ogg",
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/opus",
        "audio/x-ms-wma",
        "audio/x-aiff",
        "audio/x-ape",
        "audio/amr",
        "audio/midi"
    )

    fun isAudioExtension(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in AUDIO_EXTENSIONS
    }

    fun isAudioMimeType(mime: String?): Boolean {
        if (mime.isNullOrBlank()) return false
        val normalized = mime.lowercase()
        if (normalized in AUDIO_MIME_TYPES) return true
        return normalized.startsWith("audio/")
    }

    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase()
}