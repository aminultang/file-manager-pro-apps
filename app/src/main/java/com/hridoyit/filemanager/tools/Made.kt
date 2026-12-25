package com.hridoyit.filemanager.tools

import android.os.Environment
import androidx.annotation.StringRes
import com.hridoyit.filemanager.data.FailedException
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A tool could not do its work, with a reason the user can understand. */
class ToolException(@StringRes val reason: Int) : IOException("tool")

/** Where the tools put what they make. */
object Made {
    const val FOLDER = "File Manager Pro"

    fun folder(kind: FileKind): File {
        val place = when (kind) {
            FileKind.IMAGE -> Environment.DIRECTORY_PICTURES
            FileKind.VIDEO -> Environment.DIRECTORY_MOVIES
            FileKind.AUDIO -> Environment.DIRECTORY_MUSIC
            FileKind.APK -> Environment.DIRECTORY_DOWNLOADS
            else -> Environment.DIRECTORY_DOCUMENTS
        }
        return File(Environment.getExternalStoragePublicDirectory(place), FOLDER).apply { mkdirs() }
    }

    /** Writes under a temporary name first: a stopped job leaves nothing behind, and nothing is overwritten. */
    inline fun write(folder: File, name: String, block: (File) -> Unit): File {
        val part = File(folder, ".fmp-${System.nanoTime()}.part")
        try {
            block(part)
            val target = FileOps.freeName(folder, name, false)
            if (!part.renameTo(target)) throw FailedException(name)
            return target
        } finally {
            part.delete()
        }
    }

    fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH.mm.ss", Locale.US).format(Date())
}
