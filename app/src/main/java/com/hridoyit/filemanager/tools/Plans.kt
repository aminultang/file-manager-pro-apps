package com.hridoyit.filemanager.tools

import com.hridoyit.filemanager.data.Control
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

/** Small decisions of the tools without anything from Android, so that they can be tested on a computer. */
object Plans {

    /** Reads "1-3, 5" as pages 1, 2, 3 and 5. Null when it is not understood or a page does not exist. */
    fun pages(text: String, count: Int): List<Int>? {
        val latin = text.map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")
        val parts = latin.split(',', ' ', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val pages = ArrayList<Int>()
        for (part in parts) {
            val ends = part.split('-', '–').map { it.toIntOrNull() ?: return null }
            if (ends.size > 2 || ends.any { it !in 1..count }) return null
            if (ends.first() > ends.last()) return null
            pages += ends.first()..ends.last()
        }
        return pages.distinct()
    }

    /** "Trip" makes "Trip 01.jpg", "Trip 02.jpg", with as many digits as the last number needs. */
    fun numbered(names: List<String>, base: String, start: Int): List<String> {
        val digits = (start + names.size - 1).toString().length.coerceAtLeast(2)
        return names.mapIndexed { index, name ->
            "$base ${(start + index).toString().padStart(digits, '0')}${extension(name)}"
        }
    }

    /** Changes text in the names but never in the extension. */
    fun replaced(names: List<String>, find: String, put: String): List<String> = names.map { name ->
        val end = extension(name)
        if (find.isEmpty()) name else name.removeSuffix(end).replace(find, put).trim() + end
    }

    private fun extension(name: String): String =
        name.lastIndexOf('.').takeIf { it > 0 }?.let { name.substring(it) }.orEmpty()

    /** Groups of files with exactly the same content, the oldest file of each group first. */
    fun duplicates(files: List<File>, control: Control, step: (Float) -> Unit = {}): List<List<File>> {
        val sameSize = files.distinctBy { it.path }.groupBy { it.length() }.filter { it.key > 0 && it.value.size > 1 }.values
        val total = sameSize.sumOf { group -> group.sumOf { it.length() } }.coerceAtLeast(1)
        var done = 0L
        val found = ArrayList<List<File>>()
        for (group in sameSize) {
            group
                .groupBy { hash(it, FIRST, control) }
                .filter { it.key != null && it.value.size > 1 }
                .values
                .forEach { alike ->
                    val same = if (alike.first().length() <= FIRST) listOf(alike) else {
                        alike.groupBy { hash(it, Long.MAX_VALUE, control) }.filter { it.key != null }.values
                    }
                    found += same.filter { it.size > 1 }.map { files -> files.sortedBy { it.lastModified() } }
                }
            done += group.sumOf { it.length() }
            step(done.toFloat() / total)
        }
        return found.sortedByDescending { it.first().length() * (it.size - 1) }
    }

    private const val FIRST = 64 * 1024L

    private fun hash(file: File, limit: Long, control: Control): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            var left = limit
            while (left > 0) {
                if (control.isCancelled()) return@use
                val count = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (count < 0) break
                digest.update(buffer, 0, count)
                left -= count
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull().also { control.check() }

    /** The text of a file, or null when it is not UTF-8 text. Then editing it would destroy it. */
    fun text(bytes: ByteArray): String? = try {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString().takeIf { '\u0000' !in it }
    } catch (_: CharacterCodingException) {
        null
    }

    /** Fits a box into another one and keeps its shape; never makes it bigger. Even numbers, as videos need. */
    fun fitShortSide(width: Int, height: Int, side: Int): Pair<Int, Int> {
        val scale = minOf(1.0, side.toDouble() / minOf(width, height))
        fun even(value: Int) = ((value * scale / 2).toInt() * 2).coerceAtLeast(2)
        return even(width) to even(height)
    }
}
