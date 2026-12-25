package com.hridoyit.filemanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.formatSize
import java.io.File

@Composable
fun ToolPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar(title, onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

/** A question of a tool with its choices below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(title: String?, labels: List<String>, picked: Int, onPick: (Int) -> Unit) {
    val palette = LocalPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) Text(title, fontWeight = FontWeight.Bold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { index, label ->
                val on = index == picked
                Box(
                    Modifier
                        .then(if (on) Modifier.glossy(palette.brandBrush, RoundedCornerShape(13.dp), 0.15f) else Modifier.card(13.dp))
                        .clickable(role = Role.RadioButton) { onPick(index) }
                        .semantics { selected = on }
                        .heightIn(min = 46.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = if (on) Color.White else palette.text, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
fun TextBox(value: String, onChange: (String) -> Unit, hint: String, keyboard: KeyboardType = KeyboardType.Text, lines: Int = 1) {
    val palette = LocalPalette.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
        singleLine = lines == 1,
        minLines = lines,
        textStyle = LocalTextStyle.current.copy(color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(palette.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        decorationBox = { field ->
            Box(
                Modifier
                    .background(palette.card, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.primary.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                if (value.isEmpty()) Text(hint, color = palette.muted)
                field()
            }
        },
    )
}

@Composable
fun Note(text: String) {
    Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = LocalPalette.current.muted)
}

/** The chosen files in their order, with a button to choose others. */
@Composable
fun ChosenFiles(files: List<File>, onChange: () -> Unit, onRemove: ((File) -> Unit)? = null) {
    val muted = LocalPalette.current.muted
    Column(Modifier.fillMaxWidth().card(18.dp).padding(vertical = 6.dp)) {
        files.take(SHOWN).forEachIndexed { index, file ->
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (files.size > 1) Text("${index + 1}", Modifier.size(24.dp), fontWeight = FontWeight.Bold, color = muted)
                Text(file.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(formatSize(file.length()).takeIf { file.isFile }.orEmpty(), Modifier.padding(end = 8.dp), fontSize = 14.sp, color = muted)
                if (files.size > 1 && onRemove != null) {
                    IconAction(R.drawable.ic_x, stringResource(R.string.remove)) { onRemove(file) }
                }
            }
        }
        if (files.size > SHOWN) Text("+${files.size - SHOWN}", Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = muted)
        Box(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onChange).heightIn(min = 46.dp).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(stringResource(R.string.choose_other), color = LocalPalette.current.primary, fontWeight = FontWeight.Bold) }
    }
}

private const val SHOWN = 12

/** What a tool made. */
@Composable
fun MadeFiles(files: List<File>, note: String? = null, onFolder: (File) -> Unit, onAgain: () -> Unit) {
    val context = LocalContext.current
    val open = rememberOpener()
    Text(stringResource(R.string.done), fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
    if (note != null) Note(note)
    Column(Modifier.fillMaxWidth().card(18.dp).padding(vertical = 6.dp)) {
        files.take(SHOWN).forEach { file ->
            val item = remember(file) { FileOps.item(file) }
            FileRow(item, marked = false, selecting = false, showPlace = false, highlight = "", {
                if (item.isFolder) onFolder(file) else open(item, listOf(item))
            }, {})
        }
        if (files.size > SHOWN) Text("+${files.size - SHOWN}", Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
    }
    val palette = LocalPalette.current
    if (files.all { it.isFile }) BigButton(stringResource(R.string.share), { shareFiles(context, files) })
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallButton(stringResource(R.string.open_folder), Modifier.weight(1f), palette.text, palette.line) {
            onFolder(files.first().let { if (it.isDirectory) it else it.parentFile!! })
        }
        SmallButton(stringResource(R.string.again), Modifier.weight(1f), palette.text, palette.line, onClick = onAgain)
    }
}

/** Chooses files of some kinds from the whole phone. With [many] they keep the order in which they were tapped. */
@Composable
fun PickScreen(title: String, kinds: Set<FileKind>, many: Boolean, storage: StorageRepo, onBack: () -> Unit, onDone: (List<File>) -> Unit) {
    var all by remember { mutableStateOf<List<FileItem>?>(null) }
    var picked by remember { mutableStateOf<List<File>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(kinds) { all = storage.find(kinds, false) }
    BackHandler { onBack() }
    val shown = remember(all, text) { all?.filter { it.name.contains(text.trim(), ignoreCase = true) } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        TopBar(title, onBack)
        Box(Modifier.padding(horizontal = 16.dp)) { TextBox(text, { text = it }, stringResource(R.string.search)) }
        Box(Modifier.weight(1f)) {
            if (shown != null && shown.isEmpty()) EmptyNote(stringResource(R.string.search_none))
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                items(shown.orEmpty(), key = { it.path }) { item ->
                    val click = {
                        if (!many) onDone(listOf(item.file))
                        else picked = if (item.file in picked) picked - item.file else picked + item.file
                    }
                    FileRow(item, item.file in picked, many, showPlace = true, highlight = text, click, click)
                }
            }
        }
        if (many) {
            Box(Modifier.padding(16.dp)) {
                SmallButton(
                    stringResource(R.string.next_count, picked.size.toString()),
                    Modifier.fillMaxWidth(),
                    Color.White,
                    LocalPalette.current.brand[1],
                    picked.isNotEmpty(),
                ) { onDone(picked) }
            }
        }
    }
}
