package com.hridoyit.filemanager.tools

import com.github.junrar.Archive
import com.github.junrar.exception.UnsupportedRarV5Exception
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.CancelledException
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileOps
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object Archives {

    fun canOpen(file: File): Boolean = file.extension.lowercase() in setOf("zip", "rar")

    /** Puts files and whole folders into one ZIP next to the first of them. */
    fun zip(files: List<File>, name: String, password: String, control: Control, step: (Float) -> Unit): File {
        val total = files.sumOf(FileOps::totalSize).coerceAtLeast(1)
        var done = 0L
        return Made.write(files.first().parentFile!!, name) { target ->
            val key = password.takeIf { it.isNotEmpty() }?.toCharArray()
            ZipOutputStream(target.outputStream().buffered(), key).use { zip ->
                files.forEach { top ->
                    top.walkTopDown().forEach { file ->
                        control.check()
                        val path = file.relativeTo(top.parentFile!!).path
                        zip.putNextEntry(
                            ZipParameters().apply {
                                fileNameInZip = if (file.isDirectory) "$path/" else path
                                lastModifiedFileTime = file.lastModified()
                                if (key != null && file.isFile) {
                                    isEncryptFiles = true
                                    encryptionMethod = EncryptionMethod.AES
                                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                                }
                            },
                        )
                        if (file.isFile) {
                            file.inputStream().use { input ->
                                copy(input, zip, control) {
                                    done += it
                                    step(done.toFloat() / total)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    /** Unpacks into a new folder with the archive's name. A stopped or failed job leaves nothing behind. */
    fun extract(archive: File, password: String, control: Control, step: (Float) -> Unit): File {
        val folder = FileOps.freeName(archive.parentFile!!, archive.nameWithoutExtension, true)
        if (!folder.mkdir()) throw ToolException(R.string.failed)
        try {
            if (archive.extension.equals("rar", true)) unrar(archive, folder, password, control, step)
            else unzip(archive, folder, password, control, step)
            return folder
        } catch (error: Exception) {
            folder.deleteRecursively()
            throw error
        }
    }

    private fun unzip(archive: File, folder: File, password: String, control: Control, step: (Float) -> Unit) {
        try {
            ZipFile(archive, password.takeIf { it.isNotEmpty() }?.toCharArray()).use { zip ->
                if (zip.isEncrypted && password.isEmpty()) throw ToolException(R.string.need_password)
                val headers = zip.fileHeaders
                val total = headers.sumOf { it.uncompressedSize }.coerceAtLeast(1)
                var done = 0L
                headers.forEach { header ->
                    control.check()
                    val target = inside(folder, header.fileName)
                    if (header.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        zip.getInputStream(header).use { input ->
                            target.outputStream().use { output ->
                                copy(input, output, control) {
                                    done += it
                                    step(done.toFloat() / total)
                                }
                            }
                        }
                    }
                }
            }
        } catch (error: ZipException) {
            throw ToolException(if (error.type == ZipException.Type.WRONG_PASSWORD) R.string.wrong_password else R.string.bad_archive)
        }
    }

    private fun unrar(archive: File, folder: File, password: String, control: Control, step: (Float) -> Unit) {
        try {
            Archive(archive, password.ifEmpty { null }).use { rar ->
                if (rar.isPasswordProtected && password.isEmpty()) throw ToolException(R.string.need_password)
                val headers = rar.fileHeaders
                val total = headers.sumOf { it.fullUnpackSize }.coerceAtLeast(1)
                var done = 0L
                headers.forEach { header ->
                    control.check()
                    val target = inside(folder, header.fileName.replace('\\', '/'))
                    if (header.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { rar.extractFile(header, it) }
                        done += header.fullUnpackSize
                        step(done.toFloat() / total)
                    }
                }
            }
        } catch (_: UnsupportedRarV5Exception) {
            throw ToolException(R.string.rar5)
        } catch (error: ToolException) {
            throw error
        } catch (error: CancelledException) {
            throw error
        } catch (error: Exception) {
            throw ToolException(if (password.isEmpty()) R.string.bad_archive else R.string.wrong_password)
        }
    }

    /** A bad archive could name "../../something"; that must not leave the new folder. */
    private fun inside(folder: File, name: String): File {
        val target = File(folder, name).normalize()
        if (!FileOps.isInside(target, folder)) throw ToolException(R.string.bad_archive)
        return target
    }

    private inline fun copy(input: InputStream, output: OutputStream, control: Control, onCount: (Int) -> Unit) {
        val buffer = ByteArray(128 * 1024)
        while (true) {
            control.check()
            val count = input.read(buffer)
            if (count < 0) return
            output.write(buffer, 0, count)
            onCount(count)
        }
    }
}
