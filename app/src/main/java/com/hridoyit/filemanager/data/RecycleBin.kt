package com.hridoyit.filemanager.data

import java.io.File
import java.util.Properties
import java.util.UUID

data class DeletedItem(val box: File, val item: File, val original: File, val deletedAt: Long, val size: Long) {
    val isFolder: Boolean get() = item.isDirectory
    val kind: FileKind get() = fileKind(item.name)
}

/**
 * The recycle bin of one storage. Every deleted thing gets a box of its own:
 * `.FileManagerPro/Trash/<id>/info` says where it came from, `<id>/item/<name>` is the thing itself.
 */
class RecycleBin(private val root: File) {
    private val folder = File(root, "$PRIVATE_FOLDER/Trash")

    fun put(file: File, now: Long = System.currentTimeMillis()) {
        val box = File(folder, UUID.randomUUID().toString())
        val place = File(box, "item")
        if (!place.mkdirs()) throw FailedException(file.name)
        // Keeps deleted photos out of the gallery.
        File(folder, ".nomedia").createNewFile()
        try {
            val info = Properties()
            info.setProperty("path", file.absolutePath)
            info.setProperty("time", now.toString())
            File(box, "info").outputStream().use { info.store(it, null) }
            if (!file.renameTo(File(place, file.name))) throw FailedException(file.name)
        } catch (error: Exception) {
            File(box, "info").delete()
            place.delete()
            box.delete()
            throw error
        }
    }

    /** Newest first. */
    fun list(): List<DeletedItem> = folder.listFiles().orEmpty()
        .filter { it.isDirectory }
        .mapNotNull { box ->
            val item = File(box, "item").listFiles()?.firstOrNull() ?: return@mapNotNull null
            val info = Properties()
            runCatching { File(box, "info").inputStream().use { info.load(it) } }
            DeletedItem(
                box = box,
                item = item,
                original = info.getProperty("path")?.let(::File) ?: File(root, item.name),
                deletedAt = info.getProperty("time")?.toLongOrNull() ?: box.lastModified(),
                size = FileOps.totalSize(item),
            )
        }
        .sortedByDescending { it.deletedAt }

    /** Puts it back where it was; if the name is taken there, it gets a new one. */
    fun restore(deleted: DeletedItem): File {
        val parent = deleted.original.parentFile ?: root
        parent.mkdirs()
        val target = FileOps.freeName(parent, deleted.item.name, deleted.isFolder)
        if (!deleted.item.renameTo(target)) throw FailedException(deleted.item.name)
        deleted.box.deleteRecursively()
        return target
    }

    fun deleteForever(deleted: DeletedItem) {
        if (!deleted.box.deleteRecursively()) throw FailedException(deleted.item.name)
    }

    fun removeOld(now: Long = System.currentTimeMillis()) {
        list().filter { daysLeft(it, now) <= 0 }.forEach { it.box.deleteRecursively() }
    }

    companion object {
        const val KEEP_DAYS = 30
        private const val DAY = 24 * 60 * 60 * 1000L

        fun daysLeft(deleted: DeletedItem, now: Long = System.currentTimeMillis()): Int =
            (KEEP_DAYS - ((now - deleted.deletedAt) / DAY).coerceAtLeast(0)).toInt()
    }
}
