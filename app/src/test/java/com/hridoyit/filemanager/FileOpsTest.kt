package com.hridoyit.filemanager

import com.hridoyit.filemanager.data.CancelledException
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.InsideItselfException
import com.hridoyit.filemanager.data.NameProblem
import com.hridoyit.filemanager.data.NaturalOrder
import com.hridoyit.filemanager.data.RecycleBin
import com.hridoyit.filemanager.data.Sort
import com.hridoyit.filemanager.data.SortBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOpsTest {
    @get:Rule
    val temporary = TemporaryFolder()
    private lateinit var root: File

    @Before
    fun setUp() {
        root = temporary.root
    }

    private fun file(path: String, text: String = path): File =
        File(root, path).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun names(folder: File) = folder.list()!!.sorted()

    @Test
    fun copyNeverOverwrites() {
        val source = file("a/দলিল.pdf", "new")
        file("b/দলিল.pdf", "old")
        val b = File(root, "b")
        FileOps.copy(source, b)
        FileOps.copy(source, b)
        assertEquals(listOf("দলিল (1).pdf", "দলিল (2).pdf", "দলিল.pdf"), names(b))
        assertEquals("old", File(b, "দলিল.pdf").readText())
        assertEquals("new", File(b, "দলিল (1).pdf").readText())
        assertTrue(source.exists())
    }

    @Test
    fun copyInTheSameFolderMakesASecondOne() {
        val source = file("a/x.txt")
        FileOps.copy(source, source.parentFile!!)
        assertEquals(listOf("x (1).txt", "x.txt"), names(File(root, "a")))
    }

    @Test
    fun folderCopyKeepsEverythingAndReportsBytes() {
        file("a/one/1.txt", "12345")
        file("a/one/two/.hidden", "123")
        File(root, "a/one/empty").mkdir()
        val target = File(root, "b").apply { mkdir() }
        var bytes = 0L
        FileOps.copy(File(root, "a/one"), target, Control(onBytes = { bytes += it }))
        assertEquals("12345", File(target, "one/1.txt").readText())
        assertEquals("123", File(target, "one/two/.hidden").readText())
        assertTrue(File(target, "one/empty").isDirectory)
        assertEquals(8L, bytes)
    }

    @Test
    fun cancelledCopyLeavesNothingBehind() {
        file("a/one/1.txt")
        file("a/one/2.txt")
        val target = File(root, "b").apply { mkdir() }
        var left = 3
        assertThrows(CancelledException::class.java) {
            FileOps.copy(File(root, "a/one"), target, Control(isCancelled = { left-- <= 0 }))
        }
        assertTrue(names(target).isEmpty())
        assertEquals(listOf("1.txt", "2.txt"), names(File(root, "a/one")))
    }

    @Test
    fun folderCannotGoInsideItself() {
        file("a/one/1.txt")
        File(root, "a/one/deep").mkdir()
        val one = File(root, "a/one")
        assertThrows(InsideItselfException::class.java) { FileOps.move(one, File(one, "deep")) }
        assertThrows(InsideItselfException::class.java) { FileOps.copy(one, one) }
        assertTrue(File(one, "1.txt").exists())
        // A name that only starts the same is fine.
        val other = File(root, "a/one-more").apply { mkdir() }
        FileOps.move(one, other)
        assertTrue(File(other, "one/1.txt").exists())
    }

    @Test
    fun moveKeepsBothWhenTheNameIsTaken() {
        val source = file("a/x.txt", "new")
        file("b/x.txt", "old")
        FileOps.move(source, File(root, "b"))
        assertFalse(source.exists())
        assertEquals("old", File(root, "b/x.txt").readText())
        assertEquals("new", File(root, "b/x (1).txt").readText())
    }

    @Test
    fun moveToTheSameFolderChangesNothing() {
        val source = file("a/x.txt")
        assertEquals(source, FileOps.move(source, File(root, "a")))
        assertEquals(listOf("x.txt"), names(File(root, "a")))
    }

    @Test
    fun namesAreChecked() {
        file("a/x.txt")
        val a = File(root, "a")
        assertNull(FileOps.nameProblem(a, "হিসাব ২০২৬"))
        assertEquals(NameProblem.EMPTY, FileOps.nameProblem(a, "  "))
        assertEquals(NameProblem.EMPTY, FileOps.nameProblem(a, ".."))
        assertEquals(NameProblem.BAD_CHARACTER, FileOps.nameProblem(a, "a/b"))
        assertEquals(NameProblem.TOO_LONG, FileOps.nameProblem(a, "ক".repeat(100)))
        assertEquals(NameProblem.EXISTS, FileOps.nameProblem(a, "x.txt"))
        assertNull(FileOps.nameProblem(a, "X.txt", current = "x.txt"))
    }

    @Test
    fun renameChangesOnlyTheCase() {
        val source = file("a/x.txt", "text")
        FileOps.rename(source, "X.txt")
        assertEquals(listOf("X.txt"), names(File(root, "a")))
        assertEquals("text", File(root, "a/X.txt").readText())
    }

    @Test
    fun foldersComeFirstAndNumbersCount() {
        file("a/file 10.txt")
        file("a/file 2.txt")
        file("a/z/1")
        file("a/.hidden")
        val list = FileOps.list(File(root, "a"), showHidden = false, Sort())!!
        assertEquals(listOf("z", "file 2.txt", "file 10.txt"), list.map(FileItem::name))
        val down = FileOps.list(File(root, "a"), showHidden = false, Sort(SortBy.NAME, true))!!
        assertEquals(listOf("z", "file 10.txt", "file 2.txt"), down.map(FileItem::name))
        assertTrue(NaturalOrder.compare("a০২", "a১০") < 0)
        assertEquals(0, NaturalOrder.compare("same", "same"))
    }

    @Test
    fun recycleBinGivesThingsBack() {
        val bin = RecycleBin(root)
        val source = file("a/দলিল.pdf", "text")
        file("a/folder/1.txt")
        bin.put(source, now = 1_000)
        bin.put(File(root, "a/folder"), now = 2_000)
        assertTrue(names(File(root, "a")).isEmpty())
        assertEquals(listOf("folder", "দলিল.pdf"), bin.list().map { it.item.name })
        assertEquals(source.absoluteFile, bin.list().last().original)

        // The old folder is gone and comes back with the file.
        File(root, "a").delete()
        bin.list().forEach { bin.restore(it) }
        assertEquals("text", source.readText())
        assertTrue(File(root, "a/folder/1.txt").exists())
        assertTrue(bin.list().isEmpty())
    }

    @Test
    fun restoreDoesNotOverwrite() {
        val bin = RecycleBin(root)
        val source = file("a/x.txt", "old")
        bin.put(source)
        file("a/x.txt", "new")
        bin.restore(bin.list().single())
        assertEquals("new", File(root, "a/x.txt").readText())
        assertEquals("old", File(root, "a/x (1).txt").readText())
    }

    @Test
    fun onlyOldThingsLeaveTheBin() {
        val day = 24 * 60 * 60 * 1000L
        val now = 100 * day
        val bin = RecycleBin(root)
        bin.put(file("old.txt"), now - 30 * day)
        bin.put(file("fresh.txt"), now - 29 * day)
        bin.put(file("future.txt"), now + 5 * day)
        assertEquals(1, RecycleBin.daysLeft(bin.list().single { it.item.name == "fresh.txt" }, now))
        bin.removeOld(now)
        assertEquals(setOf("fresh.txt", "future.txt"), bin.list().map { it.item.name }.toSet())
    }

    @Test
    fun searchSkipsHiddenAndAppFolders() {
        file("Docs/বিদ্যুৎ বিল.pdf")
        file("Docs/Gas Bill.pdf")
        file("Docs/bill.jpg")
        file("Android/data/bill.pdf")
        file(".secret/bill.pdf")
        val found = ArrayList<FileItem>()
        FileOps.search(listOf(root), "BILL", emptySet(), 100, Control()) { found += it }
        assertEquals(setOf("Gas Bill.pdf", "bill.jpg"), found.map { it.name }.toSet())
        found.clear()
        FileOps.search(listOf(root), "bill gas", setOf(FileKind.PDF), 100, Control()) { found += it }
        assertEquals(listOf("Gas Bill.pdf"), found.map { it.name })
        found.clear()
        FileOps.search(listOf(root), "বিল", emptySet(), 100, Control()) { found += it }
        assertEquals(1, found.size)
    }
}
