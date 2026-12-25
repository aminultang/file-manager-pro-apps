package com.hridoyit.filemanager.data

import java.util.Locale

enum class FileKind { IMAGE, VIDEO, AUDIO, PDF, DOCUMENT, ZIP, APK, OTHER }

private val kindByExtension: Map<String, FileKind> = buildMap {
    fun put(kind: FileKind, vararg extensions: String) = extensions.forEach { put(it, kind) }
    put(FileKind.APK, "apk", "apks", "xapk", "apkm")
    put(FileKind.PDF, "pdf")
    put(FileKind.IMAGE, "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg", "dng")
    put(FileKind.VIDEO, "mp4", "mkv", "3gp", "webm", "avi", "mov", "m4v", "flv", "wmv", "mpg", "mpeg")
    put(FileKind.AUDIO, "mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr", "mid", "midi", "wma")
    put(FileKind.ZIP, "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")
    put(
        FileKind.DOCUMENT,
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "rtf", "csv", "epub", "md",
    )
}

/** Decides the kind of a file from its name, and from its type when the name says nothing. */
fun fileKind(name: String, mime: String? = null): FileKind {
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return kindByExtension[extension] ?: when {
        mime == "application/pdf" -> FileKind.PDF
        mime?.startsWith("image/") == true -> FileKind.IMAGE
        mime?.startsWith("video/") == true -> FileKind.VIDEO
        mime?.startsWith("audio/") == true -> FileKind.AUDIO
        else -> FileKind.OTHER
    }
}

/** 1 KB is 1000 bytes, the way phone makers and Android settings count. */
fun formatSize(bytes: Long): String {
    if (bytes < 1000) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes / 1000.0
    var unit = 0
    while (value >= 999.5 && unit < units.lastIndex) {
        value /= 1000.0
        unit++
    }
    val text = String.format(Locale.US, if (value < 99.95) "%.1f" else "%.0f", value).removeSuffix(".0")
    return "$text ${units[unit]}"
}
