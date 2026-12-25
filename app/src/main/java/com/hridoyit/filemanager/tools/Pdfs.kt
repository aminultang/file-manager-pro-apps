package com.hridoyit.filemanager.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix as Turn
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileKind
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.util.Matrix
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** Where a signature goes: the middle of it and its width, as shares of the page as one sees it. */
data class SignPlace(val page: Int, val x: Float, val y: Float, val width: Float)

class Pdfs(private val context: Context) {
    init {
        PDFBoxResourceLoader.init(context)
    }

    private val memory: MemoryUsageSetting
        get() = MemoryUsageSetting.setupMixed(24L * 1024 * 1024).setTempDir(context.cacheDir)

    private fun open(file: File, password: String = ""): PDDocument = try {
        PDDocument.load(file, password, memory)
    } catch (_: InvalidPasswordException) {
        throw ToolException(if (password.isEmpty()) R.string.pdf_locked else R.string.wrong_password)
    } catch (error: java.io.IOException) {
        throw ToolException(R.string.bad_pdf)
    }

    private fun save(document: PDDocument, name: String): File =
        Made.write(Made.folder(FileKind.PDF), name) { document.save(it) }

    fun pageCount(file: File): Int = open(file).use { it.numberOfPages }

    /** One picture on every page. Pages are A4, lying down for wide pictures. */
    fun fromImages(images: List<File>, name: String, control: Control, step: (Float) -> Unit): File =
        PDDocument(memory).use { document ->
            images.forEachIndexed { index, file ->
                control.check()
                val bitmap = Images.onWhite(Images.decode(file, 2400))
                val a4 = PDRectangle.A4
                val size = if (bitmap.width > bitmap.height) PDRectangle(a4.height, a4.width) else a4
                val page = PDPage(size)
                document.addPage(page)
                val margin = 18f
                place(document, page, bitmap, margin, margin, size.width - 2 * margin, size.height - 2 * margin)
                step((index + 1f) / images.size)
            }
            save(document, name)
        }

    /** Both sides of a card in real size (85.6 x 54 mm) on one A4 page. */
    fun card(sides: List<File>, name: String): File = PDDocument(memory).use { document ->
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)
        val width = 85.6f * POINTS_PER_MM
        val height = 54f * POINTS_PER_MM
        val left = (page.mediaBox.width - width) / 2
        sides.take(2).forEachIndexed { index, file ->
            var bitmap = Images.onWhite(Images.decode(file, 1800))
            if (bitmap.height > bitmap.width) {
                bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Turn().apply { postRotate(-90f) }, true)
            }
            val bottom = page.mediaBox.height - 90f - height - index * (height + 40f)
            place(document, page, bitmap, left, bottom, width, height)
        }
        save(document, name)
    }

    private fun place(document: PDDocument, page: PDPage, bitmap: Bitmap, x: Float, y: Float, width: Float, height: Float) {
        val scale = minOf(width / bitmap.width, height / bitmap.height)
        val w = bitmap.width * scale
        val h = bitmap.height * scale
        val image = JPEGFactory.createFromImage(document, bitmap, 0.85f)
        PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
            it.drawImage(image, x + (width - w) / 2, y + (height - h) / 2, w, h)
        }
    }

    fun merge(files: List<File>, name: String, control: Control, step: (Float) -> Unit): File {
        // Opened once first, so that a locked or broken file is named by its reason.
        files.forEachIndexed { index, file ->
            control.check()
            open(file).close()
            step((index + 1f) / files.size * 0.4f)
        }
        return Made.write(Made.folder(FileKind.PDF), name) { target ->
            PDFMergerUtility().apply {
                files.forEach { addSource(it) }
                destinationFileName = target.path
                mergeDocuments(memory)
            }
        }
    }

    /** The chosen pages as one new PDF. */
    fun extract(file: File, pages: List<Int>): File = open(file).use { source ->
        PDDocument(memory).use { target ->
            pages.forEach { target.importPage(source.getPage(it - 1)).resources = source.getPage(it - 1).resources }
            save(target, "${file.nameWithoutExtension} pages.pdf")
        }
    }

    /** Every page as a PDF of its own. */
    fun splitAll(file: File, control: Control, step: (Float) -> Unit): List<File> = open(file).use { source ->
        val count = source.numberOfPages
        val digits = count.toString().length
        val made = ArrayList<File>()
        try {
            for (index in 0 until count) {
                control.check()
                PDDocument(memory).use { target ->
                    val page = source.getPage(index)
                    target.importPage(page).resources = page.resources
                    made += save(target, "${file.nameWithoutExtension} ${(index + 1).toString().padStart(digits, '0')}.pdf")
                }
                step((index + 1f) / count)
            }
        } catch (error: Exception) {
            made.forEach { it.delete() }
            throw error
        }
        made
    }

    fun lock(file: File, password: String): File = open(file).use { document ->
        val policy = StandardProtectionPolicy(password, password, AccessPermission())
        policy.encryptionKeyLength = 256
        document.protect(policy)
        save(document, "${file.nameWithoutExtension} locked.pdf")
    }

    fun unlock(file: File, password: String): File = open(file, password).use { document ->
        document.isAllSecurityToBeRemoved = true
        save(document, "${file.nameWithoutExtension} unlocked.pdf")
    }

    /** Makes the pictures inside smaller; text stays text. */
    fun compress(file: File, strong: Boolean, control: Control, step: (Float) -> Unit): File = open(file).use { document ->
        val done = HashSet<COSStream>()
        val count = document.numberOfPages
        document.pages.forEachIndexed { index, page ->
            control.check()
            page.resources?.let { shrink(document, it, strong, done, 0) }
            step((index + 1f) / count)
        }
        val target = save(document, "${file.nameWithoutExtension} small.pdf")
        if (target.length() >= file.length()) {
            target.delete()
            throw ToolException(R.string.already_small)
        }
        target
    }

    private fun shrink(document: PDDocument, resources: PDResources, strong: Boolean, done: MutableSet<COSStream>, depth: Int) {
        for (name: COSName in resources.xObjectNames.toList()) {
            val thing = runCatching { resources.getXObject(name) }.getOrNull() ?: continue
            if (thing is PDFormXObject && depth < 4) thing.resources?.let { shrink(document, it, strong, done, depth + 1) }
            if (thing !is PDImageXObject || !done.add(thing.cosObject)) continue
            // Masks and see-through pictures would lose their transparency as JPG.
            if (thing.isStencil || thing.softMask != null || thing.mask != null || thing.bitsPerComponent == 1) continue
            runCatching {
                val bitmap = thing.image ?: return@runCatching
                val side = if (strong) 1100 else 1700
                val scale = side.toFloat() / max(bitmap.width, bitmap.height)
                val small = if (scale < 1f) {
                    Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true)
                } else bitmap
                val image = JPEGFactory.createFromImage(document, Images.onWhite(small), if (strong) 0.5f else 0.7f)
                if (image.cosObject.length < thing.cosObject.length) {
                    done += image.cosObject
                    resources.put(name, image)
                }
            }
        }
    }

    fun sign(file: File, signature: Bitmap, place: SignPlace): File = open(file).use { document ->
        val page = document.getPage(place.page)
        val box = page.cropBox
        val turned = page.rotation % 180 != 0
        val seenWidth = if (turned) box.height else box.width
        val seenHeight = if (turned) box.width else box.height
        val w = seenWidth * place.width
        val h = w * signature.height / signature.width
        // From the page as one sees it to the page as it is stored.
        val matrix = when ((page.rotation % 360 + 360) % 360) {
            90 -> Matrix(0f, 1f, -1f, 0f, box.width, 0f)
            180 -> Matrix(-1f, 0f, 0f, -1f, box.width, box.height)
            270 -> Matrix(0f, -1f, 1f, 0f, 0f, box.height)
            else -> Matrix(1f, 0f, 0f, 1f, 0f, 0f)
        }
        val image = LosslessFactory.createFromImage(document, signature)
        PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use {
            it.transform(Matrix(1f, 0f, 0f, 1f, box.lowerLeftX, box.lowerLeftY))
            it.transform(matrix)
            it.drawImage(image, seenWidth * place.x - w / 2, seenHeight * (1 - place.y) - h / 2, w, h)
        }
        save(document, "${file.nameWithoutExtension} signed.pdf")
    }

    companion object {
        private const val POINTS_PER_MM = 72f / 25.4f

        /** A picture of one page. */
        fun preview(file: File, page: Int, width: Int): Bitmap = try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { source ->
                PdfRenderer(source).use { renderer ->
                    renderer.openPage(page).use { sheet ->
                        val bitmap = Bitmap.createBitmap(width, width * sheet.height / sheet.width, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        sheet.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: SecurityException) {
            throw ToolException(R.string.pdf_locked)
        }
    }
}
