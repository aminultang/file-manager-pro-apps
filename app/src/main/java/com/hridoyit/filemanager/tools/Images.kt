package com.hridoyit.filemanager.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.os.Build
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.googlecode.tesseract.android.TessBaseAPI
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileKind
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

enum class ImageFormat(val extension: String) { JPG("jpg"), PNG("png"), WEBP("webp") }

/** An exact size in pixels, or a share of the original size when [width] is 0. */
data class NewSize(val percent: Int = 100, val width: Int = 0, val height: Int = 0)

object Images {

    /** Upright, and no larger than [maxSide]. */
    fun decode(file: File, maxSide: Int): Bitmap = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) decodeNew(file, maxSide) else decodeOld(file, maxSide)
    } catch (error: Exception) {
        throw ToolException(R.string.bad_image)
    }

    private fun decodeNew(file: File, maxSide: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val longest = max(info.size.width, info.size.height)
            if (longest > maxSide) {
                val scale = maxSide.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        }

    private fun decodeOld(file: File, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val raw = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })!!
        val turn = when (ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = (maxSide.toFloat() / max(raw.width, raw.height)).coerceAtMost(1f)
        if (turn == 0f && scale == 1f) return raw
        val change = Matrix().apply { postScale(scale, scale); postRotate(turn) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, change, true)
    }

    /** JPG has no transparency; empty parts become white, not black. */
    fun onWhite(bitmap: Bitmap): Bitmap {
        if (!bitmap.hasAlpha()) return bitmap
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(result).apply { drawColor(Color.WHITE); drawBitmap(bitmap, 0f, 0f, null) }
        // Otherwise a PDF gets a useless transparency layer as well.
        result.setHasAlpha(false)
        return result
    }

    /** Saves a smaller copy. With [maxKb] the quality goes down until the file fits. */
    fun resize(file: File, size: NewSize, maxKb: Int?): File {
        val source = onWhite(decode(file, 6000))
        var bitmap = if (size.width > 0) {
            fill(source, size.width, size.height)
        } else {
            scale(source, size.percent / 100f)
        }
        var bytes = jpeg(bitmap, 88)
        if (maxKb != null) {
            val limit = maxKb * 1024
            var quality = 88
            while (bytes.size > limit && quality > 30) {
                quality -= 8
                bytes = jpeg(bitmap, quality)
            }
            // An exact size was asked for: then only the quality may change.
            while (bytes.size > limit && size.width == 0 && max(bitmap.width, bitmap.height) > 80) {
                bitmap = scale(bitmap, 0.8f)
                bytes = jpeg(bitmap, 60)
            }
            if (bytes.size > limit) throw ToolException(R.string.kb_too_small)
        }
        return Made.write(Made.folder(FileKind.IMAGE), "${file.nameWithoutExtension} small.jpg") { it.writeBytes(bytes) }
    }

    private fun jpeg(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

    private fun scale(bitmap: Bitmap, by: Float): Bitmap {
        if (by >= 1f) return bitmap
        // Halving step by step keeps thin lines and letters readable.
        var current = bitmap
        val width = (bitmap.width * by).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * by).roundToInt().coerceAtLeast(1)
        while (current.width / 2 > width) {
            current = Bitmap.createScaledBitmap(current, current.width / 2, (current.height / 2).coerceAtLeast(1), true)
        }
        return Bitmap.createScaledBitmap(current, width, height, true)
    }

    /** Fills the wanted size and cuts what sticks out on both sides. */
    private fun fill(bitmap: Bitmap, width: Int, height: Int): Bitmap {
        val shape = width.toFloat() / height
        val cutWidth = minOf(bitmap.width, (bitmap.height * shape).roundToInt()).coerceAtLeast(1)
        val cutHeight = minOf(bitmap.height, (bitmap.width / shape).roundToInt()).coerceAtLeast(1)
        val left = (bitmap.width - cutWidth) / 2
        val top = (bitmap.height - cutHeight) / 2
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val cut = scale(
            Bitmap.createBitmap(bitmap, left, top, cutWidth, cutHeight),
            (width.toFloat() / cutWidth).coerceAtMost(1f),
        )
        Canvas(result).drawBitmap(
            cut, Rect(0, 0, cut.width, cut.height), Rect(0, 0, width, height),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        return result
    }

    @Suppress("DEPRECATION")
    fun convert(file: File, format: ImageFormat): File {
        val bitmap = decode(file, 6000)
        return Made.write(Made.folder(FileKind.IMAGE), "${file.nameWithoutExtension}.${format.extension}") { target ->
            target.outputStream().use {
                when (format) {
                    ImageFormat.JPG -> onWhite(bitmap).compress(Bitmap.CompressFormat.JPEG, 92, it)
                    ImageFormat.PNG -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    ImageFormat.WEBP -> bitmap.compress(Bitmap.CompressFormat.WEBP, 90, it)
                }
            }
        }
    }

    /** Reads Bangla and English on the phone itself; nothing is sent anywhere. */
    fun read(context: Context, file: File): String {
        val folder = File(context.filesDir, "tessdata").apply { mkdirs() }
        listOf("ben", "eng").forEach { language ->
            val target = File(folder, "$language.traineddata")
            if (!target.exists()) {
                val part = File(folder, "$language.part")
                context.assets.open("tessdata/$language.traineddata").use { input -> part.outputStream().use(input::copyTo) }
                part.renameTo(target)
            }
        }
        val reader = TessBaseAPI()
        try {
            if (!reader.init(context.filesDir.path, "ben+eng")) throw ToolException(R.string.failed)
            reader.setImage(onWhite(decode(file, 2600)).copy(Bitmap.Config.ARGB_8888, false))
            return reader.utF8Text.orEmpty().trim()
        } finally {
            reader.recycle()
        }
    }

    fun qr(text: String): Bitmap {
        val side = 1000
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 2)
        val dots = try {
            QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, side, side, hints)
        } catch (error: Exception) {
            throw ToolException(R.string.qr_too_long)
        }
        val pixels = IntArray(side * side) { if (dots[it % side, it / side]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
    }

    /** The text in a QR code or barcode in a picture, or null when there is none. */
    fun readCode(file: File): String? {
        for (side in listOf(1600, 800)) {
            val bitmap = onWhite(decode(file, side)).copy(Bitmap.Config.ARGB_8888, false)
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            val result = runCatching {
                MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.TRY_HARDER to true))
            }.getOrNull()
            if (result != null) return result.text
        }
        return null
    }
}
