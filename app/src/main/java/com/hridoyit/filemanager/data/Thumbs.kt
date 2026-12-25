package com.hridoyit.filemanager.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

/** Small pictures of photos, videos and APK icons. They stay in memory only. */
object Thumbs {
    private const val SIDE = 320
    private val limit = Semaphore(4)
    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun cached(item: FileItem): Bitmap? = memory.get(key(item))

    suspend fun load(context: Context, item: FileItem): Bitmap? {
        if (item.isFolder || item.kind !in setOf(FileKind.IMAGE, FileKind.VIDEO, FileKind.APK)) return null
        cached(item)?.let { return it }
        return limit.withPermit {
            withContext(Dispatchers.IO) {
                // Broken or unknown files simply keep their icon.
                val picture = runCatching { make(context, item) }.getOrNull()
                if (picture != null) memory.put(key(item), picture)
                picture
            }
        }
    }

    private fun key(item: FileItem) = "${item.path}|${item.modified}|${item.size}"

    @Suppress("DEPRECATION")
    private fun make(context: Context, item: FileItem): Bitmap? {
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        return when (item.kind) {
            FileKind.IMAGE ->
                if (modern) ThumbnailUtils.createImageThumbnail(item.file, Size(SIDE, SIDE), null) else decode(item.file)
            FileKind.VIDEO ->
                if (modern) {
                    ThumbnailUtils.createVideoThumbnail(item.file, Size(SIDE, SIDE), null)
                } else {
                    ThumbnailUtils.createVideoThumbnail(item.path, MediaStore.Images.Thumbnails.MINI_KIND)
                }
            FileKind.APK -> {
                val packages = context.packageManager
                packages.getPackageArchiveInfo(item.path, 0)?.applicationInfo?.let { app ->
                    app.sourceDir = item.path
                    app.publicSourceDir = item.path
                    app.loadIcon(packages).toBitmap(144, 144)
                }
            }
            else -> null
        }
    }

    private fun decode(file: File): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= SIDE) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}
