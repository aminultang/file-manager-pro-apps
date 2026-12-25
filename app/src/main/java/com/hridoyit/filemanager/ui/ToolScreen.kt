package com.hridoyit.filemanager.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.formatSize
import com.hridoyit.filemanager.tools.Archives
import com.hridoyit.filemanager.tools.ImageFormat
import com.hridoyit.filemanager.tools.Images
import com.hridoyit.filemanager.tools.Made
import com.hridoyit.filemanager.tools.NewSize
import com.hridoyit.filemanager.tools.Pdfs
import com.hridoyit.filemanager.tools.Plans
import com.hridoyit.filemanager.tools.ToolException
import com.hridoyit.filemanager.tools.Videos
import java.io.File

/** Choose files, answer a question or two, get the result: most tools work this way. */
@Composable
fun ToolScreen(tool: Tool, given: List<File>, jobs: FileJobs, storage: StorageRepo, onBack: () -> Unit, onFolder: (File) -> Unit) {
    var files by remember { mutableStateOf(given) }
    var picking by remember { mutableStateOf(given.isEmpty() && !tool.direct) }
    var made by remember { mutableStateOf<List<File>>(emptyList()) }
    val title = stringResource(tool.title)

    if (picking) {
        PickScreen(title, tool.kinds, tool.many, storage, onBack = { if (files.isEmpty()) onBack() else picking = false }) {
            files = it
            picking = false
        }
        return
    }
    when (tool) {
        Tool.EDITOR -> return EditorScreen(files.firstOrNull(), jobs, storage, onBack)
        Tool.DUPLICATE -> return DuplicateScreen(jobs, storage, onBack)
        Tool.SIGN -> if (made.isEmpty()) return SignScreen(files.first(), jobs, onBack) { made = it }
        else -> Unit
    }
    ToolPage(title, onBack) {
        if (made.isNotEmpty()) {
            val before = files.sumOf { it.length() }
            val after = made.sumOf { it.length() }
            val note = if (tool == Tool.COMPRESS || tool == Tool.RESIZE) "${formatSize(before)} → ${formatSize(after)}" else null
            MadeFiles(made, note, onFolder) {
                made = emptyList()
                files = emptyList()
                picking = !tool.direct
            }
            return@ToolPage
        }
        if (files.isNotEmpty() && tool != Tool.NID) {
            ChosenFiles(files, { picking = true }) { gone -> files = files - gone }
        }
        ToolOptions(tool, files, jobs, storage) { made = it }
    }
}

@Composable
private fun ColumnScope.ToolOptions(tool: Tool, files: List<File>, jobs: FileJobs, storage: StorageRepo, onMade: (List<File>) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    when (tool) {
        Tool.SCAN -> {
            Note(stringResource(R.string.scan_note))
            val scan = rememberScanner(jobs, 30) { pages ->
                jobs.make(onMade) { control, step -> listOf(Pdfs(app).fromImages(pages, "Scan ${Made.stamp()}.pdf", control, step)) }
            }
            BigButton(stringResource(R.string.scan_start), scan)
        }
        Tool.MERGE -> {
            Note(stringResource(R.string.merge_note))
            RunButton(R.string.do_merge, files.size > 1) {
                jobs.make(onMade) { control, step -> listOf(Pdfs(app).merge(files, "Merged ${Made.stamp()}.pdf", control, step)) }
            }
        }
        Tool.IMAGES_PDF -> RunButton(R.string.do_pdf) {
            val name = if (files.size == 1) files.first().nameWithoutExtension else "Images ${Made.stamp()}"
            jobs.make(onMade) { control, step -> listOf(Pdfs(app).fromImages(files, "$name.pdf", control, step)) }
        }
        Tool.PASSWORD -> {
            var mode by remember { mutableIntStateOf(0) }
            var password by remember { mutableStateOf("") }
            Choices(null, listOf(stringResource(R.string.pw_add), stringResource(R.string.pw_remove)), mode) { mode = it }
            TextBox(password, { password = it }, stringResource(R.string.password), KeyboardType.Password)
            Note(stringResource(if (mode == 0) R.string.pw_note else R.string.pw_remove_note))
            RunButton(if (mode == 0) R.string.pw_add else R.string.pw_remove, password.isNotEmpty(), "run") {
                jobs.make(onMade) { _, _ ->
                    val pdfs = Pdfs(app)
                    listOf(if (mode == 0) pdfs.lock(files.first(), password) else pdfs.unlock(files.first(), password))
                }
            }
        }
        Tool.SPLIT -> {
            var mode by remember { mutableIntStateOf(0) }
            var pages by remember { mutableStateOf("") }
            Choices(null, listOf(stringResource(R.string.split_some), stringResource(R.string.split_all)), mode) { mode = it }
            if (mode == 0) {
                TextBox(pages, { pages = it }, stringResource(R.string.split_hint))
                Note(stringResource(R.string.split_note))
            }
            RunButton(R.string.do_split, mode == 1 || pages.isNotBlank()) {
                jobs.make(onMade) { control, step ->
                    val pdfs = Pdfs(app)
                    val file = files.first()
                    if (mode == 1) pdfs.splitAll(file, control, step) else {
                        val list = Plans.pages(pages, pdfs.pageCount(file)) ?: throw ToolException(R.string.bad_pages)
                        listOf(pdfs.extract(file, list))
                    }
                }
            }
        }
        Tool.COMPRESS -> {
            var strong by remember { mutableIntStateOf(0) }
            Choices(null, listOf(stringResource(R.string.comp_good), stringResource(R.string.comp_small)), strong) { strong = it }
            Note(stringResource(R.string.comp_note))
            RunButton(R.string.do_small) {
                jobs.make(onMade) { control, step -> listOf(Pdfs(app).compress(files.first(), strong == 1, control, step)) }
            }
        }
        Tool.NID -> {
            Note(stringResource(R.string.nid_note))
            var choosing by remember { mutableStateOf(false) }
            val make = { sides: List<File> ->
                jobs.make(onMade) { _, _ -> listOf(Pdfs(app).card(sides, "NID ${Made.stamp()}.pdf")) }
            }
            val scan = rememberScanner(jobs, 2) { make(it) }
            BigButton(stringResource(R.string.nid_scan), scan)
            val palette = LocalPalette.current
            SmallButton(stringResource(R.string.nid_pick), Modifier.fillMaxWidth(), palette.text, palette.line) { choosing = true }
            if (choosing) {
                FullPage({ choosing = false }) {
                    PickScreen(stringResource(R.string.nid_pick), tool.kinds, true, storage, { choosing = false }) {
                        choosing = false
                        make(it.take(2))
                    }
                }
            }
        }
        Tool.OCR -> {
            var text by remember { mutableStateOf<String?>(null) }
            val found = text
            if (found == null) {
                Note(stringResource(R.string.ocr_note))
                RunButton(R.string.do_ocr) {
                    jobs.compute({ text = it }) { _, _ -> Images.read(app, files.first()) }
                }
            } else {
                TextResult(found, stringResource(R.string.ocr_none)) {
                    jobs.make(onMade) { _, _ ->
                        listOf(Made.write(Made.folder(FileKind.DOCUMENT), "${files.first().nameWithoutExtension}.txt") { it.writeText(found) })
                    }
                }
            }
        }
        Tool.RESIZE -> {
            var size by remember { mutableIntStateOf(0) }
            var kb by remember { mutableStateOf("") }
            var width by remember { mutableStateOf("") }
            var height by remember { mutableStateOf("") }
            val own = 4
            Choices(
                stringResource(R.string.new_size),
                listOf("50%", "25%", stringResource(R.string.size_photo), stringResource(R.string.size_sign), stringResource(R.string.size_own), stringResource(R.string.size_same)),
                size,
            ) { size = it }
            if (size == own) {
                TextBox(width, { width = it.digits() }, stringResource(R.string.width_px), KeyboardType.Number)
                TextBox(height, { height = it.digits() }, stringResource(R.string.height_px), KeyboardType.Number)
            }
            TextBox(kb, { kb = it.digits() }, stringResource(R.string.max_kb), KeyboardType.Number)
            Note(stringResource(R.string.resize_note))
            val w = width.toIntOrNull() ?: 0
            val h = height.toIntOrNull() ?: 0
            RunButton(R.string.do_small, size != own || (w in 10..6000 && h in 10..6000)) {
                val wanted = when (size) {
                    0 -> NewSize(50)
                    1 -> NewSize(25)
                    2 -> NewSize(width = 300, height = 300)
                    3 -> NewSize(width = 300, height = 80)
                    own -> NewSize(width = w, height = h)
                    else -> NewSize(100)
                }
                each(jobs, files, onMade) { Images.resize(it, wanted, kb.toIntOrNull()?.takeIf { limit -> limit > 0 }) }
            }
        }
        Tool.CONVERT -> {
            var format by remember { mutableIntStateOf(0) }
            Choices(stringResource(R.string.new_format), ImageFormat.entries.map { it.name }, format) { format = it }
            RunButton(R.string.do_convert) {
                each(jobs, files, onMade) { Images.convert(it, ImageFormat.entries[format]) }
            }
        }
        Tool.QR -> QrOptions(jobs, storage, onMade)
        Tool.ZIP -> {
            var name by remember { mutableStateOf(files.first().nameWithoutExtension) }
            var password by remember { mutableStateOf("") }
            TextBox(name, { name = it }, stringResource(R.string.zip_name))
            TextBox(password, { password = it }, stringResource(R.string.password_optional), KeyboardType.Password)
            RunButton(R.string.do_zip, name.isNotBlank() && name.none { it in "/\\:*?\"<>|" }) {
                jobs.make(onMade) { control, step -> listOf(Archives.zip(files, "${name.trim()}.zip", password, control, step)) }
            }
        }
        Tool.EXTRACT -> {
            var password by remember { mutableStateOf("") }
            Note(stringResource(R.string.extract_note))
            TextBox(password, { password = it }, stringResource(R.string.password_optional), KeyboardType.Password)
            RunButton(R.string.do_extract) {
                jobs.make(onMade) { control, step ->
                    if (!Archives.canOpen(files.first())) throw ToolException(R.string.only_zip_rar)
                    listOf(Archives.extract(files.first(), password, control, step))
                }
            }
        }
        Tool.RENAME -> RenameOptions(files, jobs, onMade)
        Tool.VIDEO_EDIT -> VideoOptions(files.first(), jobs, storage, onMade)
        Tool.VIDEO_JOIN -> {
            Note(stringResource(R.string.join_note))
            RunButton(R.string.do_join, files.size > 1) {
                jobs.make(onMade) { control, step -> listOf(Videos.join(app, files, control, step)) }
            }
        }
        Tool.VIDEO_AUDIO -> {
            Note(stringResource(R.string.audio_note))
            RunButton(R.string.do_audio) {
                jobs.make(onMade) { control, step -> listOf(Videos.audio(app, files.first(), control, step)) }
            }
        }
        else -> Unit
    }
}

private fun String.digits() = filter { it.isDigit() }.map { '0' + it.digitToInt() }.joinToString("").take(5)

private fun each(jobs: FileJobs, files: List<File>, onMade: (List<File>) -> Unit, work: (File) -> File) {
    jobs.make(onMade) { control, step ->
        files.mapIndexed { index, file ->
            control.check()
            work(file).also { step((index + 1f) / files.size) }
        }
    }
}

@Composable
fun RunButton(label: Int, enabled: Boolean = true, key: String = "", onClick: () -> Unit) {
    if (enabled) BigButton(stringResource(label), onClick)
    else SmallButton(stringResource(label), Modifier.fillMaxWidth(), androidx.compose.ui.graphics.Color.White, LocalPalette.current.brand[1], false) {}
}

/** Covers the whole screen, for choosing a file in the middle of a tool. */
@Composable
fun FullPage(onClose: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onClose,
        androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        androidx.compose.foundation.layout.Box {
            PageArt(Modifier.matchParentSize())
            content()
        }
    }
}

/** Google's document scanner: finds the edges, straightens and cleans the page. Works on the phone itself. */
@Composable
private fun rememberScanner(jobs: FileJobs, limit: Int, onPages: (List<File>) -> Unit): () -> Unit {
    val activity = LocalActivity.current
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val pages = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages.orEmpty()
        if (result.resultCode != Activity.RESULT_OK || pages.isEmpty()) return@rememberLauncherForActivityResult
        // The scanner's own copies can vanish, so ours are made at once.
        val copies = runCatching {
            pages.mapIndexed { index, page ->
                File(context.cacheDir, "scan$index.jpg").also { file ->
                    context.contentResolver.openInputStream(page.imageUri)!!.use { input -> file.outputStream().use(input::copyTo) }
                }
            }
        }.getOrNull()
        if (copies == null) toast(context, R.string.failed) else onPages(copies)
    }
    return {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(limit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        if (activity != null) {
            GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
                .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { toast(context, R.string.no_scanner) }
        }
    }
}

fun toast(context: android.content.Context, text: Int) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

@Composable
private fun QrOptions(jobs: FileJobs, storage: StorageRepo, onMade: (List<File>) -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var picture by remember { mutableStateOf<Bitmap?>(null) }
    var found by remember { mutableStateOf<String?>(null) }
    var choosing by remember { mutableStateOf(false) }
    Choices(null, listOf(stringResource(R.string.qr_scan), stringResource(R.string.qr_make)), mode) { mode = it }
    if (mode == 1) {
        TextBox(text, { text = it; picture = null }, stringResource(R.string.qr_hint), lines = 3)
        RunButton(R.string.do_qr, text.isNotBlank()) { jobs.compute({ picture = it }) { _, _ -> Images.qr(text) } }
        picture?.let { bitmap ->
            Image(bitmap.asImageBitmap(), stringResource(R.string.t_qr), Modifier.fillMaxWidth().aspectRatio(1f))
            RunButton(R.string.save_picture) {
                jobs.make(onMade) { _, _ ->
                    listOf(
                        Made.write(Made.folder(FileKind.IMAGE), "QR ${Made.stamp()}.png") { file ->
                            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        },
                    )
                }
            }
        }
        return
    }
    val result = found
    if (result != null) {
        TextResult(result, stringResource(R.string.qr_none), null)
        RunButton(R.string.again) { found = null }
        return
    }
    BigButton(stringResource(R.string.qr_camera), {
        GmsBarcodeScanning.getClient(context).startScan()
            .addOnSuccessListener { found = it.rawValue.orEmpty() }
            .addOnFailureListener { toast(context, R.string.no_scanner) }
    })
    val palette = LocalPalette.current
    SmallButton(stringResource(R.string.qr_picture), Modifier.fillMaxWidth(), palette.text, palette.line) { choosing = true }
    if (choosing) {
        FullPage({ choosing = false }) {
            PickScreen(stringResource(R.string.qr_picture), setOf(FileKind.IMAGE), false, storage, { choosing = false }) { files ->
                choosing = false
                jobs.compute({ found = it }) { _, _ -> Images.readCode(files.first()).orEmpty() }
            }
        }
    }
}

/** Text that a tool read, to copy, share or keep. */
@Composable
private fun TextResult(text: String, none: String, onSave: (() -> Unit)?) {
    val context = LocalContext.current
    val palette = LocalPalette.current
    if (text.isBlank()) {
        Note(none)
        return
    }
    SelectionContainer { Text(text, Modifier.fillMaxWidth().card(18.dp).padding16()) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallButton(stringResource(R.string.copy), Modifier.weight(1f), androidx.compose.ui.graphics.Color.White, palette.brand[1]) {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("text", text))
            toast(context, R.string.text_copied)
        }
        if (text.startsWith("http://") || text.startsWith("https://")) {
            SmallButton(stringResource(R.string.open_link), Modifier.weight(1f), palette.text, palette.line) { openLink(context, text) }
        } else {
            SmallButton(stringResource(R.string.share), Modifier.weight(1f), palette.text, palette.line) { shareText(context, text) }
        }
    }
    if (onSave != null) SmallButton(stringResource(R.string.save_text), Modifier.fillMaxWidth(), palette.text, palette.line, onClick = onSave)
}

@Composable
private fun RenameOptions(files: List<File>, jobs: FileJobs, onMade: (List<File>) -> Unit) {
    var mode by remember { mutableIntStateOf(0) }
    var base by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("1") }
    var find by remember { mutableStateOf("") }
    var put by remember { mutableStateOf("") }
    Choices(null, listOf(stringResource(R.string.ren_number), stringResource(R.string.ren_replace)), mode) { mode = it }
    if (mode == 0) {
        TextBox(base, { base = it }, stringResource(R.string.ren_base))
        TextBox(start, { start = it.digits() }, stringResource(R.string.ren_start), KeyboardType.Number)
    } else {
        TextBox(find, { find = it }, stringResource(R.string.ren_find))
        TextBox(put, { put = it }, stringResource(R.string.ren_put))
    }
    val old = files.map { it.name }
    val new = if (mode == 0) Plans.numbered(old, base.trim(), start.toIntOrNull() ?: 1) else Plans.replaced(old, find, put)
    val bad = (base + put).any { it in "/\\:*?\"<>|" } || new.any { it.isBlank() || it.startsWith(".") && it.length < 6 }
    if (bad) Note(stringResource(R.string.name_bad))
    val ready = !bad && if (mode == 0) base.isNotBlank() else new != old
    if (ready) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().card(18.dp).padding16()) {
            old.zip(new).take(6).forEach { (from, to) -> Text("$from → $to", maxLines = 2) }
        }
    }
    RunButton(R.string.rename, ready) { jobs.renameAll(files, new, onMade) }
}
