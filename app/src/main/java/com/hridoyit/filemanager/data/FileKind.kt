package com.hridoyit.filemanager.data

import java.util.Locale

enum class FileKind { IMAGE, VIDEO, AUDIO, PDF, DOCUMENT, ZIP, APK, OTHER }

private val documentExtensions = setOf(
    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "rtf", "csv", "epub", "md",
)
private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")

/** Decides the kind of a file from its type and name. */
fun fileKind(name: String, mime: String?): FileKind {
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when {
        extension == "apk" || extension == "apks" || extension == "xapk" -> FileKind.APK
        extension == "pdf" || mime == "application/pdf" -> FileKind.PDF
        mime?.startsWith("image/") == true -> FileKind.IMAGE
        mime?.startsWith("video/") == true -> FileKind.VIDEO
        mime?.startsWith("audio/") == true -> FileKind.AUDIO
        extension in archiveExtensions -> FileKind.ZIP
        extension in documentExtensions -> FileKind.DOCUMENT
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
