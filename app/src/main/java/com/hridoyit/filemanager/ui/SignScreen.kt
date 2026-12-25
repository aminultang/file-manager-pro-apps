package com.hridoyit.filemanager.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.tools.Pdfs
import com.hridoyit.filemanager.tools.SignPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val Ink = Color(0xFF10226B)

@Composable
fun SignScreen(file: File, jobs: FileJobs, onBack: () -> Unit, onMade: (List<File>) -> Unit) {
    val context = LocalContext.current.applicationContext
    // Points are shares of the pad's width, so that they survive another size.
    var lines by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var signature by remember { mutableStateOf<Bitmap?>(null) }
    val done = signature
    if (done == null) {
        ToolPage(stringResource(R.string.t_sign), onBack) {
            Note(stringResource(R.string.sign_draw))
            SignPad(lines) { lines = it }
            val palette = LocalPalette.current
            SmallButton(stringResource(R.string.clear), Modifier.fillMaxWidth(), palette.text, palette.line, lines.isNotEmpty()) { lines = emptyList() }
            RunButton(R.string.next, lines.isNotEmpty()) { signature = draw(lines) }
        }
        return
    }
    var count by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var spot by remember { mutableStateOf(Offset(0.72f, 0.85f)) }
    var size by remember { mutableFloatStateOf(0.28f) }
    LaunchedEffect(Unit) {
        jobs.compute({ number: Int -> count = number; page = number - 1 }) { _, _ -> Pdfs(context).pageCount(file) }
    }
    LaunchedEffect(page, count) {
        if (count > 0) preview = withContext(Dispatchers.IO) { runCatching { Pdfs.preview(file, page, 1000) }.getOrNull() }
    }
    ToolPage(stringResource(R.string.t_sign), { signature = null }) {
        Note(stringResource(R.string.sign_place))
        preview?.let { sheet ->
            val label = stringResource(R.string.page_of, (page + 1).toString(), count.toString())
            val image = remember(done) { done.asImageBitmap() }
            Image(
                sheet.asImageBitmap(),
                label,
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(sheet.width.toFloat() / sheet.height)
                    .pointerInput(Unit) {
                        detectTapGestures { spot = Offset(it.x / this.size.width, it.y / this.size.height) }
                    }
                    .drawWithContent {
                        drawContent()
                        val w = this.size.width * size
                        val h = w * done.height / done.width
                        drawImage(
                            image,
                            dstOffset = IntOffset((this.size.width * spot.x - w / 2).roundToInt(), (this.size.height * spot.y - h / 2).roundToInt()),
                            dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                        )
                    },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconAction(R.drawable.ic_back, stringResource(R.string.page_before)) { page = (page - 1).coerceAtLeast(0) }
                Text(label, fontWeight = FontWeight.Bold)
                IconAction(R.drawable.ic_move, stringResource(R.string.page_after)) { page = (page + 1).coerceAtMost(count - 1) }
            }
            Text(stringResource(R.string.sign_size), fontWeight = FontWeight.Bold)
            Slider(size, { size = it }, valueRange = 0.1f..0.7f)
            RunButton(R.string.do_sign) {
                val place = SignPlace(page, spot.x, spot.y, size)
                jobs.make(onMade) { _, _ -> listOf(Pdfs(context).sign(file, done, place)) }
            }
        }
    }
}

@Composable
private fun SignPad(lines: List<List<Offset>>, onLines: (List<List<Offset>>) -> Unit) {
    val current = remember { mutableStateOf(lines) }
    current.value = lines
    val label = stringResource(R.string.sign_draw)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(2f)
            .background(Color.White, RoundedCornerShape(18.dp))
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val before = current.value
                    var line = listOf(down.position / size.width.toFloat())
                    onLines(before + listOf(line))
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        line = line + change.position / size.width.toFloat()
                        onLines(before + listOf(line))
                    }
                }
            },
    ) {
        Canvas(Modifier.matchParentSize()) {
            lines.forEach { line ->
                val path = Path()
                line.forEachIndexed { index, point ->
                    val at = point * size.width
                    if (index == 0) { path.moveTo(at.x, at.y); path.lineTo(at.x + 0.1f, at.y) } else path.lineTo(at.x, at.y)
                }
                drawPath(path, Ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** The signature alone, cut to its edges, on nothing. */
private fun draw(lines: List<List<Offset>>): Bitmap {
    val points = lines.flatten()
    val side = 1200f
    val pad = 14f
    val left = points.minOf { it.x } * side - pad
    val top = points.minOf { it.y } * side - pad
    val width = (points.maxOf { it.x } * side + pad - left).roundToInt().coerceAtLeast(40)
    val height = (points.maxOf { it.y } * side + pad - top).roundToInt().coerceAtLeast(20)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(16, 34, 107)
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    lines.forEach { line ->
        val path = android.graphics.Path()
        line.forEachIndexed { index, point ->
            val x = point.x * side - left
            val y = point.y * side - top
            if (index == 0) { path.moveTo(x, y); path.lineTo(x + 0.1f, y) } else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }
    return bitmap
}
