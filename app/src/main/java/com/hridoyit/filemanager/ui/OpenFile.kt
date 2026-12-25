package com.hridoyit.filemanager.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.icu.text.SimpleDateFormat
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.RecentFile
import java.io.File
import java.util.Date
import java.util.Locale

private fun uriOf(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", file)

fun mimeOf(file: File): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.ROOT)) ?: "*/*"

fun openFile(context: Context, file: File) = start(context, R.string.no_app) {
    Intent(Intent.ACTION_VIEW)
        .setDataAndType(uriOf(context, file), mimeOf(file))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

fun openFile(context: Context, file: RecentFile) = start(context, R.string.no_app) {
    Intent(Intent.ACTION_VIEW)
        .setDataAndType(file.uri, file.mime ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

fun shareFiles(context: Context, files: List<File>) = start(context, R.string.failed) {
    val uris = files.map { uriOf(context, it) }
    val types = files.map(::mimeOf).distinct()
    val type = types.singleOrNull()
        ?: types.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" }
        ?: "*/*"
    val send = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    Intent.createChooser(send.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
}

private fun start(context: Context, problem: Int, intent: () -> Intent) {
    try {
        context.startActivity(intent())
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, problem, Toast.LENGTH_SHORT).show()
    } catch (_: RuntimeException) {
        // The other app refuses the file, or far too many files were shared at once.
        Toast.makeText(context, R.string.failed, Toast.LENGTH_SHORT).show()
    }
}

/** Month names in the chosen language, digits always 0-9 like everywhere else in the app. */
fun formatDate(context: Context, time: Long, full: Boolean = false): String {
    val language = context.resources.configuration.locales[0].language
    val pattern = if (full) "d MMM yyyy, h:mm a" else "d MMM yyyy"
    return SimpleDateFormat(pattern, Locale.forLanguageTag("$language-u-nu-latn")).format(Date(time))
}
