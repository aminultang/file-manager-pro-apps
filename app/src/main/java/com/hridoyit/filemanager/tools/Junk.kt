package com.hridoyit.filemanager.tools

import com.hridoyit.filemanager.data.PRIVATE_FOLDER
import java.io.File

/** Leftovers nobody misses: unfinished downloads, temporary files, old thumbnails and empty folders. */
object Junk {
    private val leftovers = setOf("tmp", "temp", "part", "crdownload")
    private const val DAY = 24 * 60 * 60 * 1000L

    fun find(roots: List<File>, now: Long = System.currentTimeMillis()): List<File> {
        val found = ArrayList<File>()
        roots.forEach { root ->
            // The first folders (Download, Music...) belong to Android and stay, even when empty.
            root.listFiles().orEmpty().filter { it.name != "Android" && it.name != PRIVATE_FOLDER }.forEach { look(it, now, false, found) }
        }
        return found
    }

    /** True when nothing but junk is inside. */
    private fun look(file: File, now: Long, mayGo: Boolean, found: MutableList<File>): Boolean {
        if (file.isDirectory) {
            val inside = file.listFiles() ?: return false
            val start = found.size
            val empty = inside.map { look(it, now, true, found) }.all { it }
            if (!empty || !mayGo || now - file.lastModified() < DAY || file.name.startsWith(".")) return false
            while (found.size > start) found.removeAt(found.lastIndex)
            found += file
            return true
        }
        val old = now - file.lastModified() > DAY
        val junk = old && (file.extension.lowercase() in leftovers || file.parentFile?.name == ".thumbnails" && file.name != ".nomedia")
        if (junk) found += file
        return junk
    }
}
