package com.hridoyit.filemanager

import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.tools.Plans
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlansTest {
    @get:Rule
    val temporary = TemporaryFolder()

    @Test
    fun pageRanges() {
        assertEquals(listOf(1, 2, 3, 5), Plans.pages("1-3, 5", 5))
        assertEquals(listOf(1, 2, 4), Plans.pages("১-২,৪", 9))
        assertEquals(listOf(3, 1), Plans.pages("3 1 3", 3))
        listOf("", "0", "4", "2-1", "a", "1-2-3", "1-9").forEach { assertNull(it, Plans.pages(it, 3)) }
    }

    @Test
    fun newNames() {
        assertEquals(listOf("Trip 01.jpg", "Trip 02.png"), Plans.numbered(listOf("a.jpg", "b.x.png"), "Trip", 1))
        assertEquals(listOf("Trip 99", "Trip 100"), Plans.numbered(listOf("a", "b"), "Trip", 99).map { it.replace("099", "99") })
        assertEquals(listOf("New jpg.jpg", ".hidden"), Plans.replaced(listOf("Old jpg.jpg", ".hidden"), "Old", "New"))
    }

    @Test
    fun duplicatesNeedTheSameContent() {
        fun file(name: String, text: String, time: Long) =
            File(temporary.root, name).apply { writeText(text); setLastModified(time) }
        val long = "x".repeat(100_000)
        val new = file("new", long + "a", 9_000)
        val old = file("old", long + "a", 1_000)
        val other = file("other", long + "b", 5_000)
        val empty = listOf(file("e1", "", 1_000), file("e2", "", 1_000))
        assertEquals(listOf(listOf(old, new)), Plans.duplicates(listOf(new, old, other) + empty, Control()))
    }

    @Test
    fun onlyTextIsText() {
        assertEquals("হিসাব\n", Plans.text("হিসাব\n".toByteArray()))
        assertNull(Plans.text(byteArrayOf(-1, -40, 3)))
        assertNull(Plans.text(byteArrayOf(65, 0, 66)))
    }

    @Test
    fun videoSizes() {
        assertEquals(1280 to 720, Plans.fitShortSide(1920, 1080, 720))
        assertEquals(480 to 852, Plans.fitShortSide(1080, 1920, 480))
        assertEquals(320 to 240, Plans.fitShortSide(320, 240, 720))
    }
}
