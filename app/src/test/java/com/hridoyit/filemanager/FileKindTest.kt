package com.hridoyit.filemanager

import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.fileKind
import com.hridoyit.filemanager.data.formatSize
import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {
    @Test
    fun sizesReadLikeThePhoneBox() {
        assertEquals("0 B", formatSize(0))
        assertEquals("999 B", formatSize(999))
        assertEquals("1 KB", formatSize(1000))
        assertEquals("1.4 GB", formatSize(1_400_000_000))
        assertEquals("128 GB", formatSize(128_000_000_000))
        assertEquals("1 GB", formatSize(999_900_000))
        assertEquals("100 MB", formatSize(99_990_000))
    }

    @Test
    fun kindComesFromNameAndType() {
        assertEquals(FileKind.PDF, fileKind("জমির দলিল.PDF", null))
        assertEquals(FileKind.APK, fileKind("app.apk", "application/vnd.android.package-archive"))
        assertEquals(FileKind.IMAGE, fileKind("a.jpg", "image/jpeg"))
        assertEquals(FileKind.ZIP, fileKind("backup.rar", null))
        assertEquals(FileKind.OTHER, fileKind("README", null))
    }
}
