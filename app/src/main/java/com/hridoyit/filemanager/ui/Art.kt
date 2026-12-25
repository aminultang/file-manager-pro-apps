package com.hridoyit.filemanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/** Soft circles and waves behind every page. */
@Composable
fun PageArt(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        drawRect(palette.pageBrush)
        val strength = if (palette.isDark) 0.75f else 1f
        val (a, b, c) = palette.art
        drawCircle(c.copy(alpha = 0.09f * strength), 150.dp.toPx(), Offset(size.width - 18.dp.toPx(), 150.dp.toPx()))
        drawCircle(c.copy(alpha = 0.08f * strength), 96.dp.toPx(), Offset(size.width - 18.dp.toPx(), 150.dp.toPx()))
        drawCircle(a.copy(alpha = 0.09f * strength), 130.dp.toPx(), Offset(6.dp.toPx(), size.height * 0.53f))
        wave(size.height - 128.dp.toPx(), 40.dp.toPx(), a.copy(alpha = 0.10f * strength))
        wave(size.height - 86.dp.toPx(), 36.dp.toPx(), b.copy(alpha = 0.11f * strength))
        wave(size.height - 44.dp.toPx(), 28.dp.toPx(), c.copy(alpha = 0.12f * strength))
    }
}

private fun DrawScope.wave(top: Float, rise: Float, color: Color) {
    val w = size.width
    val path = Path().apply {
        moveTo(0f, top)
        cubicTo(w * 0.18f, top - rise, w * 0.36f, top + rise * 0.65f, w * 0.58f, top - rise * 0.3f)
        cubicTo(w * 0.8f, top - rise * 1.25f, w * 0.9f, top - rise, w, top - rise * 0.8f)
        lineTo(w, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, color)
}

/** The sky with clouds behind the home header. */
@Composable
fun HomeSky(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sky = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.92f)
            cubicTo(w * 0.85f, h * 1.02f, w * 0.67f, h * 0.84f, w * 0.49f, h * 0.92f)
            cubicTo(w * 0.31f, h, w * 0.15f, h * 1.02f, 0f, h * 0.95f)
            close()
        }
        drawPath(sky, Brush.linearGradient(palette.brand, Offset.Zero, Offset(w, h)))
        headerLight(Offset(w - 72.dp.toPx(), 90.dp.toPx()), 92.dp.toPx())
        cloud(Offset(w * 0.02f, h * 0.36f), 74.dp.toPx())
        cloud(Offset(w * 0.64f, h * 0.25f), 50.dp.toPx())
        stars()
    }
}

/** Light, waves and stars laid over a gradient header or card. */
@Composable
fun HeaderArt(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        drawRect(Brush.linearGradient(palette.brand, Offset.Zero, Offset(size.width, size.height)))
        headerLight(Offset(size.width - 38.dp.toPx(), 42.dp.toPx()), 86.dp.toPx())
        wave(size.height * 0.72f, size.height * 0.16f, Color.White.copy(alpha = 0.08f))
        stars()
    }
}

private fun DrawScope.headerLight(center: Offset, radius: Float) {
    drawCircle(Color.White.copy(alpha = 0.10f), radius, center)
    drawCircle(Color.White.copy(alpha = 0.11f), radius * 0.62f, center)
}

private fun DrawScope.cloud(at: Offset, width: Float) {
    val color = Color.White.copy(alpha = 0.22f)
    val path = Path().apply {
        moveTo(at.x + width * 0.15f, at.y)
        cubicTo(at.x - width * 0.08f, at.y, at.x - width * 0.02f, at.y - width * 0.27f, at.x + width * 0.17f, at.y - width * 0.24f)
        cubicTo(at.x + width * 0.24f, at.y - width * 0.52f, at.x + width * 0.62f, at.y - width * 0.5f, at.x + width * 0.68f, at.y - width * 0.27f)
        cubicTo(at.x + width * 0.95f, at.y - width * 0.35f, at.x + width * 1.08f, at.y, at.x + width * 0.85f, at.y)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.stars() {
    val color = Color.White.copy(alpha = 0.65f)
    listOf(0.49f to 0.26f, 0.95f to 0.32f, 0.38f to 0.34f, 0.6f to 0.2f, 0.06f to 0.3f).forEach { (x, y) ->
        drawCircle(color, 1.8.dp.toPx(), Offset(size.width * x, size.height * y))
    }
}

/** The big yellow folder that holds the storage figures. */
@Composable
fun FolderCard(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Canvas(modifier) {
        val r = 18.dp.toPx()
        val w = size.width
        val h = size.height
        val tabTop = 16.dp.toPx()
        val bodyTop = 36.dp.toPx()
        val frontTop = 60.dp.toPx()
        val tab = 110.dp.toPx()
        val back = Path().apply {
            moveTo(0f, tabTop + r)
            quadraticTo(0f, tabTop, r, tabTop)
            lineTo(tab, tabTop)
            cubicTo(tab + 12.dp.toPx(), tabTop, tab + 18.dp.toPx(), bodyTop, tab + 32.dp.toPx(), bodyTop)
            lineTo(w - r, bodyTop)
            quadraticTo(w, bodyTop, w, bodyTop + r)
            lineTo(w, h - r)
            lineTo(0f, h - r)
            close()
        }
        drawPath(back, Brush.verticalGradient(listOf(Color(0xFFF0A30A), Color(0xFFD98900))))
        paper(Offset(w - 208.dp.toPx(), 6.dp.toPx()), -3f, palette.accent[1].copy(alpha = 0.55f), palette.brand[1])
        paper(Offset(w - 162.dp.toPx(), 14.dp.toPx()), 4f, Color.White, Color(0xFF9DB4D8))
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFFFFE795),
                0.4f to Color(0xFFFFCB36),
                1f to Color(0xFFF9AE0B),
                startY = frontTop,
                endY = h,
            ),
            topLeft = Offset(0f, frontTop),
            size = Size(w, h - frontTop),
            cornerRadius = CornerRadius(r, r),
        )
        drawLine(Color(0xFFFFF6D0), Offset(r, frontTop + 1.dp.toPx()), Offset(w - r, frontTop + 1.dp.toPx()), 2.dp.toPx())
    }
}

private fun DrawScope.paper(at: Offset, degrees: Float, fill: Color, ink: Color) {
    val paperSize = Size(136.dp.toPx(), 90.dp.toPx())
    rotate(degrees, pivot = Offset(at.x + paperSize.width / 2, at.y + paperSize.height / 2)) {
        drawRoundRect(Color.White, at, paperSize, CornerRadius(8.dp.toPx()))
        drawRoundRect(fill, at, paperSize, CornerRadius(8.dp.toPx()))
        val x = at.x + 16.dp.toPx()
        listOf(17f to 52f, 29f to 88f).forEach { (y, length) ->
            drawRoundRect(
                ink.copy(alpha = 0.55f),
                Offset(x, at.y + y.dp.toPx()),
                Size(length.dp.toPx(), 5.dp.toPx()),
                CornerRadius(3.dp.toPx()),
            )
        }
    }
}
