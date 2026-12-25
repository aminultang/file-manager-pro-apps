package com.hridoyit.filemanager.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/** The app's own hidden folder at the top of each storage; it holds the recycle bin. */
const val PRIVATE_FOLDER = ".FileManagerPro"

data class FileItem(
    val file: File,
    val isFolder: Boolean,
    val size: Long,
    val modified: Long,
    val kind: FileKind,
    /** How many things a folder holds, or -1 when unknown. */
    val children: Int = -1,
) {
    val path: String get() = file.path
    val name: String get() = file.name
}

enum class SortBy { NAME, DATE, SIZE, KIND }

data class Sort(val by: SortBy = SortBy.NAME, val descending: Boolean = false)

enum class NameProblem { EMPTY, BAD_CHARACTER, TOO_LONG, EXISTS }

class CancelledException : IOException("cancelled")
class InsideItselfException : IOException("cannot put a folder inside itself")
class FailedException(val name: String) : IOException("could not finish: $name")

/** Lets a long job report how far it is and stop when asked. */
class Control(val onBytes: (Long) -> Unit = {}, val isCancelled: () -> Boolean = { false }) {
    fun check() {
        if (isCancelled()) throw CancelledException()
    }
}

/** File work without anything from Android, so that it can be tested on a computer. Nothing here overwrites a file. */
object FileOps {

    fun item(file: File): FileItem {
        val folder = file.isDirectory
        return FileItem(
            file = file,
            isFolder = folder,
            size = if (folder) 0 else file.length(),
            modified = file.lastModified(),
            kind = if (folder) FileKind.OTHER else fileKind(file.name),
            children = if (folder) file.list()?.count { !it.startsWith(".") } ?: -1 else -1,
        )
    }

    /** Null when Android does not let us look inside. */
    fun list(folder: File, showHidden: Boolean, sort: Sort): List<FileItem>? =
        folder.listFiles()
            ?.filter { it.name != PRIVATE_FOLDER && (showHidden || !it.name.startsWith(".")) }
            ?.map(::item)
            ?.let { sorted(it, sort) }

    /** Folders come first whatever the order is. */
    fun sorted(items: List<FileItem>, sort: Sort): List<FileItem> {
        val byName = compareBy(NaturalOrder) { item: FileItem -> item.name }
        val main: Comparator<FileItem> = when (sort.by) {
            SortBy.NAME -> byName
            SortBy.DATE -> compareBy { it.modified }
            SortBy.SIZE -> compareBy { it.size }
            SortBy.KIND -> compareBy { it.kind }
        }
        val order = if (sort.descending) main.reversed() else main
        return items.sortedWith(compareByDescending<FileItem> { it.isFolder }.then(order).then(byName))
    }

    fun totalSize(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() } else file.length()

    /** True when [file] is [folder] or lies somewhere below it. Android's shared storage ignores upper and lower case. */
    fun isInside(file: File, folder: File): Boolean {
        val inner = file.absoluteFile.normalize().path.lowercase(Locale.ROOT)
        val outer = folder.absoluteFile.normalize().path.lowercase(Locale.ROOT)
        return inner == outer || inner.startsWith(outer.trimEnd('/') + "/")
    }

    /** "a.txt" becomes "a (1).txt" when the name is taken. */
    fun freeName(folder: File, name: String, isFolder: Boolean): File {
        val first = File(folder, name)
        if (!first.exists()) return first
        val dot = if (isFolder) -1 else name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        return generateSequence(1) { it + 1 }
            .map { File(folder, "$base ($it)$extension") }
            .first { !it.exists() }
    }

    fun nameProblem(folder: File, name: String, current: String? = null): NameProblem? = when {
        name.isBlank() || name == "." || name == ".." -> NameProblem.EMPTY
        name.any { it in "/\\:*?\"<>|" || it.code < 32 } -> NameProblem.BAD_CHARACTER
        name.toByteArray().size > 255 -> NameProblem.TOO_LONG
        !name.equals(current, ignoreCase = true) && File(folder, name).exists() -> NameProblem.EXISTS
        else -> null
    }

    fun createFolder(parent: File, name: String): File {
        val folder = File(parent, name)
        if (!folder.mkdir()) throw FailedException(name)
        return folder
    }

    fun rename(file: File, name: String): File {
        val target = File(file.parentFile, name)
        if (name == file.name) return file
        if (name.equals(file.name, ignoreCase = true)) {
            // Only the case changes: go through another name, because both names mean the same file here.
            val between = File(file.parentFile, ".fmp-${System.nanoTime()}")
            if (!file.renameTo(between)) throw FailedException(file.name)
            if (!between.renameTo(target)) {
                between.renameTo(file)
                throw FailedException(file.name)
            }
            return target
        }
        if (target.exists() || !file.renameTo(target)) throw FailedException(file.name)
        return target
    }

    fun copy(source: File, folder: File, control: Control = Control()): File {
        if (source.isDirectory && isInside(folder, source)) throw InsideItselfException()
        val target = freeName(folder, source.name, source.isDirectory)
        if (!source.isDirectory) {
            copyFile(source, target, control)
            return target
        }
        try {
            copyFolder(source, target, control)
        } catch (error: IOException) {
            // The folder is new and holds only what we just put there.
            target.deleteRecursively()
            throw error
        }
        return target
    }

    fun move(source: File, folder: File, control: Control = Control()): File {
        if (source.isDirectory && isInside(folder, source)) throw InsideItselfException()
        if (source.parentFile?.absoluteFile?.normalize() == folder.absoluteFile.normalize()) return source
        control.check()
        val size = totalSize(source)
        val target = freeName(folder, source.name, source.isDirectory)
        if (source.renameTo(target)) {
            control.onBytes(size)
            return target
        }
        // Another storage: copy everything first, and remove the original only after that worked.
        val copied = copy(source, folder, control)
        if (!source.deleteRecursively()) throw FailedException(source.name)
        return copied
    }

    private fun copyFolder(source: File, target: File, control: Control) {
        control.check()
        val inside = source.listFiles() ?: throw FailedException(source.name)
        if (!target.mkdir()) throw FailedException(source.name)
        inside.forEach { child ->
            val next = File(target, child.name)
            if (child.isDirectory) copyFolder(child, next, control) else copyFile(child, next, control)
        }
        target.setLastModified(source.lastModified())
    }

    /** Writes under a temporary name, so that a half-copied file never looks finished. */
    private fun copyFile(source: File, target: File, control: Control) {
        val part = File(target.parentFile, ".fmp-${System.nanoTime()}.part")
        try {
            source.inputStream().use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        control.check()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        control.onBytes(count.toLong())
                    }
                    output.fd.sync()
                }
            }
            if (part.length() != source.length()) throw FailedException(source.name)
            part.setLastModified(source.lastModified())
            if (target.exists() || !part.renameTo(target)) throw FailedException(source.name)
        } finally {
            part.delete()
        }
    }

    /** Looks through folders by name and hands over the finds in small groups. */
    fun search(roots: List<File>, text: String, kinds: Set<FileKind>, limit: Int, control: Control, onFound: (List<FileItem>) -> Unit) {
        val words = text.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return
        var found = 0
        val group = ArrayList<FileItem>()
        for (root in roots) {
            val appData = File(root, "Android")
            root.walkTopDown()
                .onEnter { it == root || (!it.name.startsWith(".") && it != appData) }
                .forEach { file ->
                    control.check()
                    if (file == root || file.name.startsWith(".")) return@forEach
                    val name = file.name.lowercase()
                    if (words.any { it !in name }) return@forEach
                    if (kinds.isNotEmpty() && (file.isDirectory || fileKind(file.name) !in kinds)) return@forEach
                    group += item(file)
                    found++
                    if (group.size >= 25 || found >= limit) {
                        onFound(group.toList())
                        group.clear()
                    }
                    if (found >= limit) return
                }
        }
        if (group.isNotEmpty()) onFound(group.toList())
    }
}

/** Sorts "file 2" before "file 10", without caring about upper and lower case. */
object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            if (a[i].isDigit() && b[j].isDigit()) {
                val x = a.substring(i).takeWhile { it.isDigit() }
                val y = b.substring(j).takeWhile { it.isDigit() }
                val left = x.trimStart { it.digitToIntOrNull() == 0 }
                val right = y.trimStart { it.digitToIntOrNull() == 0 }
                val result = if (left.length != right.length) left.length.compareTo(right.length) else left.compareTo(right)
                if (result != 0) return result
                i += x.length
                j += y.length
            } else {
                val result = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
                if (result != 0) return result
                i++
                j++
            }
        }
        val rest = (a.length - i).compareTo(b.length - j)
        return if (rest != 0) rest else a.compareTo(b)
    }
}
