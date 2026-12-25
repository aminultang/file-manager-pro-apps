package com.hridoyit.filemanager.data

import android.Manifest
import android.app.usage.StorageStatsManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class Volume(val path: File, val total: Long, val free: Long) {
    val used: Long get() = (total - free).coerceAtLeast(0)
    val usedFraction: Float get() = if (total > 0) (used.toDouble() / total).toFloat() else 0f
}

data class Amount(val bytes: Long = 0, val count: Int = 0) {
    operator fun plus(size: Long) = Amount(bytes + size, count + 1)
}

data class RecentFile(val uri: Uri, val name: String, val mime: String?, val modified: Long, val kind: FileKind)

data class StorageSummary(
    val main: Volume,
    val sdCard: Volume?,
    val apps: Amount,
    /** Null until the user allows access to files. */
    val media: MediaSummary?,
)

data class MediaSummary(
    val images: Amount,
    val videos: Amount,
    val audio: Amount,
    val documents: Amount,
    val downloads: Amount,
    val fresh: Amount,
    val recent: List<RecentFile>,
)

class StorageRepo(private val context: Context) {

    fun hasAccess(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    /** The top folders of the main storage and, when there is one, the SD card. */
    fun roots(): List<File> = listOfNotNull(Environment.getExternalStorageDirectory(), sdCard()?.path)

    /** All files of some kinds, or the ones changed in the last seven days; newest first. */
    suspend fun find(kinds: Set<FileKind>, freshOnly: Boolean): List<FileItem> = withContext(Dispatchers.IO) {
        val found = ArrayList<FileItem>()
        val weekAgo = weekAgo()
        eachMedia { _, file, mime, size, modified ->
            val kind = fileKind(file.name, mime)
            val wanted = (kinds.isEmpty() || kind in kinds) && (!freshOnly || modified >= weekAgo)
            if (wanted && file.exists()) found += FileItem(file, false, size, modified * 1000, kind)
        }
        found
    }

    private fun weekAgo() = System.currentTimeMillis() / 1000 - 7 * 24 * 60 * 60

    suspend fun load(): StorageSummary = withContext(Dispatchers.IO) {
        StorageSummary(
            main = mainVolume(),
            sdCard = sdCard(),
            apps = apps(),
            media = if (hasAccess()) media() else null,
        )
    }

    private fun mainVolume(): Volume {
        val path = Environment.getExternalStorageDirectory()
        // Counts the system too, so the total is the size printed on the phone's box.
        return runCatching {
            val stats = context.getSystemService(StorageStatsManager::class.java)
            val id = StorageManager.UUID_DEFAULT
            Volume(path, stats.getTotalBytes(id), stats.getFreeBytes(id))
        }.getOrElse { volumeAt(path) }
    }

    private fun sdCard(): Volume? = context.getExternalFilesDirs(null)
        .filterNotNull()
        .filter { runCatching { Environment.isExternalStorageRemovable(it) }.getOrDefault(false) }
        .firstOrNull { Environment.getExternalStorageState(it) == Environment.MEDIA_MOUNTED }
        ?.let { File(it.path.substringBefore("/Android/")) }
        ?.let { runCatching { volumeAt(it) }.getOrNull() }

    private fun volumeAt(path: File): Volume {
        val stat = StatFs(path.path)
        return Volume(path, stat.totalBytes, stat.availableBytes)
    }

    private fun apps(): Amount {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .fold(Amount()) { sum, app ->
                val files = listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()
                sum + files.filterNotNull().sumOf { File(it).length() }
            }
    }

    private fun media(): MediaSummary {
        var images = Amount()
        var videos = Amount()
        var audio = Amount()
        var documents = Amount()
        var downloads = Amount()
        var fresh = Amount()
        val recent = ArrayList<RecentFile>()
        val weekAgo = weekAgo()
        val downloadFolder =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path + "/"

        eachMedia { uri, file, mime, size, modified ->
            val kind = fileKind(file.name, mime)
            when (kind) {
                FileKind.IMAGE -> images += size
                FileKind.VIDEO -> videos += size
                FileKind.AUDIO -> audio += size
                FileKind.PDF, FileKind.DOCUMENT -> documents += size
                else -> Unit
            }
            if (file.path.startsWith(downloadFolder)) downloads += size
            if (modified >= weekAgo) fresh += size
            if (recent.size < RECENT_LIMIT && kind != FileKind.OTHER) {
                recent += RecentFile(uri, file.name, mime, modified * 1000, kind)
            }
        }
        return MediaSummary(images, videos, audio, documents, downloads, fresh, recent)
    }

    /** Goes through Android's list of files, newest first. Times are in seconds. */
    @Suppress("DEPRECATION") // DATA is still the only way to know the folder on every Android version.
    private inline fun eachMedia(use: (Uri, File, String?, Long, Long) -> Unit) {
        val table = MediaStore.Files.getContentUri("external")
        val columns = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
        )
        val order = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
        context.contentResolver.query(table, columns, null, null, order)?.use { rows ->
            while (rows.moveToNext()) {
                val file = File(rows.getString(1) ?: continue)
                val size = rows.getLong(3)
                // Folders have no size; names starting with a dot are hidden on purpose.
                if (size <= 0 || "/." in file.path) continue
                use(ContentUris.withAppendedId(table, rows.getLong(0)), file, rows.getString(2), size, rows.getLong(4))
            }
        }
    }

    private companion object {
        const val RECENT_LIMIT = 10
    }
}
