package com.hridoyit.filemanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.formatSize
import com.hridoyit.filemanager.tools.Made
import com.hridoyit.filemanager.tools.Plans
import com.hridoyit.filemanager.tools.ToolException
import java.io.File

private const val LARGEST_TEXT = 1_000_000L
val TextFiles = setOf("txt", "md", "csv", "log", "json", "xml", "html", "htm", "css", "js", "php", "py", "java", "kt", "ini", "conf", "sql", "srt", "vcf")

@Composable
fun EditorScreen(given: File?, jobs: FileJobs, storage: StorageRepo, onBack: () -> Unit) {
    var file by remember { mutableStateOf(given) }
    // Null: nothing open yet.
    var saved by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var choosing by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }

    fun load(source: File) = jobs.compute({ content: String ->
        file = source
        saved = content
        text = content
    }) { _, _ ->
        if (source.length() > LARGEST_TEXT) throw ToolException(R.string.text_too_large)
        Plans.text(source.readBytes()) ?: throw ToolException(R.string.not_text)
    }
    LaunchedEffect(Unit) { given?.let(::load) }

    val changed = saved != null && text != saved
    BackHandler(enabled = changed) { leaving = true }
    if (choosing) {
        PickScreen(stringResource(R.string.t_editor), setOf(FileKind.DOCUMENT, FileKind.OTHER), false, storage, { choosing = false }) {
            choosing = false
            load(it.first())
        }
        return
    }
    if (saved == null) {
        ToolPage(stringResource(R.string.t_editor), onBack) {
            BigButton(stringResource(R.string.text_new), { naming = true })
            val palette = LocalPalette.current
            SmallButton(stringResource(R.string.text_open), Modifier.fillMaxWidth(), palette.text, palette.line) { choosing = true }
        }
    } else {
        val palette = LocalPalette.current
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            TopBar(file?.name.orEmpty(), { if (changed) leaving = true else onBack() }) {
                if (changed) IconAction(R.drawable.ic_check, stringResource(R.string.save)) {
                    val target = file ?: return@IconAction
                    val content = text
                    jobs.compute({ _: Unit -> saved = content }) { _, _ ->
                        // The old text stays until the new one is completely written.
                        val part = File(target.parentFile, ".fmp-${System.nanoTime()}.part")
                        try {
                            part.writeText(content)
                            if (!part.renameTo(target)) throw ToolException(R.string.failed)
                        } finally {
                            part.delete()
                        }
                    }
                }
            }
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .background(palette.card, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                textStyle = LocalTextStyle.current.copy(color = palette.text, fontSize = 16.sp, lineHeight = 24.sp),
                cursorBrush = SolidColor(palette.primary),
            )
        }
    }
    if (naming) {
        val folder = remember { Made.folder(FileKind.DOCUMENT) }
        NameDialog(stringResource(R.string.text_new), folder, "note.txt", false, stringResource(R.string.create), { naming = false }) { name ->
            jobs.compute({ made: File -> load(made) }) { _, _ -> File(folder, name).apply { writeText("") } }
        }
    }
    if (leaving) {
        ConfirmDialog(
            stringResource(R.string.text_leave), stringResource(R.string.text_leave_body), stringResource(R.string.text_leave_ok),
            { leaving = false }, onBack,
        )
    }
}

@Composable
fun DuplicateScreen(jobs: FileJobs, storage: StorageRepo, onBack: () -> Unit) {
    var groups by remember { mutableStateOf<List<List<File>>?>(null) }
    var marked by remember { mutableStateOf(emptySet<File>()) }
    var asking by remember { mutableStateOf(false) }
    val list = groups
    if (list == null) {
        ToolPage(stringResource(R.string.t_duplicate), onBack) {
            Note(stringResource(R.string.dup_note))
            BigButton(stringResource(R.string.dup_start), {
                jobs.compute({ found: List<List<File>> ->
                    groups = found
                    // The oldest one stays; the copies are ready to go.
                    marked = found.flatMap { it.drop(1) }.toSet()
                }) { control, step ->
                    Plans.duplicates(storage.find(emptySet(), false).map { it.file }, control, step)
                }
            })
        }
        return
    }
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopBar(stringResource(R.string.t_duplicate), onBack)
        Box(Modifier.weight(1f)) {
            if (list.isEmpty()) EmptyNote(stringResource(R.string.dup_none))
            LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list, key = { it.first().path }) { group ->
                    Column(Modifier.fillMaxWidth().card(18.dp).padding(vertical = 8.dp)) {
                        group.forEach { file ->
                            val item = remember(file) { FileOps.item(file) }
                            val click = { marked = if (file in marked) marked - file else marked + file }
                            FileRow(item, file in marked, true, showPlace = true, highlight = "", click, click)
                        }
                        if (group.all { it in marked }) {
                            Text(stringResource(R.string.dup_all), Modifier.padding(horizontal = 18.dp, vertical = 4.dp), color = palette.danger, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (list.isNotEmpty()) {
            Box(Modifier.padding(16.dp)) {
                SmallButton(
                    stringResource(R.string.dup_delete, marked.size.toString(), formatSize(marked.sumOf { it.length() })),
                    Modifier.fillMaxWidth(), palette.danger, palette.dangerSoft, marked.isNotEmpty(),
                ) { asking = true }
            }
        }
    }
    if (asking) {
        ConfirmDialog(
            stringResource(R.string.delete_title, marked.size.toString()), stringResource(R.string.delete_body), stringResource(R.string.delete),
            { asking = false },
        ) {
            jobs.recycle(marked.toList()) {
                groups = list.map { group -> group.filter { it.exists() } }.filter { it.size > 1 }
                marked = emptySet()
            }
        }
    }
}
