package com.hridoyit.filemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.NameProblem
import com.hridoyit.filemanager.data.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

val Palette.danger: Color get() = if (isDark) Color(0xFFFF9BAA) else Color(0xFFA3122F)
val Palette.dangerSoft: Color get() = if (isDark) Color(0xFF4A1D2A) else Color(0xFFFCDDE3)

@Composable
fun AppDialog(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().card(24.dp).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
            content()
        }
    }
}

@Composable
fun DialogButtons(ok: String, isDanger: Boolean = false, enabled: Boolean = true, onCancel: () -> Unit, onOk: () -> Unit) {
    val palette = LocalPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmallButton(stringResource(R.string.cancel), Modifier.weight(1f), palette.text, palette.line, onClick = onCancel)
        SmallButton(
            ok,
            Modifier.weight(1f),
            if (isDanger) palette.danger else Color.White,
            if (isDanger) palette.dangerSoft else palette.brand[1],
            enabled,
            onOk,
        )
    }
}

@Composable
fun SmallButton(text: String, modifier: Modifier, ink: Color, fill: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val strength = if (enabled) 1f else 0.45f
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(fill.copy(alpha = fill.alpha * strength))
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = ink.copy(alpha = strength), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, ok: String, onClose: () -> Unit, onOk: () -> Unit) {
    AppDialog(title, onClose) {
        Text(body, lineHeight = 23.sp, color = LocalPalette.current.muted)
        DialogButtons(ok, isDanger = true, onCancel = onClose) {
            onClose()
            onOk()
        }
    }
}

/** Asks for a file or folder name and says what is wrong with it. */
@Composable
fun NameDialog(title: String, folder: File, current: String?, isFolder: Boolean, ok: String, onClose: () -> Unit, onOk: (String) -> Unit) {
    val palette = LocalPalette.current
    var value by remember {
        val name = current.orEmpty()
        // Only the part before the extension is selected, so that typing keeps ".pdf".
        val end = if (isFolder) name.length else name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        mutableStateOf(TextFieldValue(name, TextRange(0, end)))
    }
    val name = value.text.trim()
    val problem = remember(name) { FileOps.nameProblem(folder, name, current) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val accept = {
        if (problem == null) {
            onClose()
            onOk(name)
        }
    }
    AppDialog(title, onClose) {
        InputBox(value, { value = it }, stringResource(R.string.folder_name), Modifier.focusRequester(focus), accept)
        val message = when (problem) {
            NameProblem.BAD_CHARACTER -> R.string.name_bad
            NameProblem.TOO_LONG -> R.string.name_long
            NameProblem.EXISTS -> R.string.name_exists
            NameProblem.EMPTY, null -> null
        }
        if (message != null) Text(stringResource(message), fontSize = 14.sp, color = palette.danger)
        DialogButtons(ok, enabled = problem == null, onCancel = onClose, onOk = accept)
    }
}

@Composable
fun InputBox(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    onDone: () -> Unit,
) {
    val palette = LocalPalette.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = hint },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(palette.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        decorationBox = { field ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(2.dp, palette.primary, RoundedCornerShape(14.dp))
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) Text(hint, color = palette.muted, maxLines = 1)
                field()
            }
        },
    )
}

@Composable
fun DetailsDialog(items: List<FileItem>, onClose: () -> Unit) {
    val context = LocalContext.current
    val single = items.singleOrNull()
    val size by produceState<Long?>(null, items) {
        value = withContext(Dispatchers.IO) { items.sumOf { FileOps.totalSize(it.file) } }
    }
    AppDialog(single?.name ?: stringResource(R.string.items, items.size.toString()), onClose) {
        if (single != null) {
            val kind = if (single.isFolder) stringResource(R.string.folder) else single.file.extension.uppercase(Locale.ROOT)
            if (kind.isNotEmpty()) Detail(stringResource(R.string.d_kind), kind)
            Detail(stringResource(R.string.d_date), formatDate(context, single.modified, full = true))
        }
        Detail(stringResource(R.string.d_size), size?.let(::formatSize) ?: "…")
        items.first().file.parent?.let { Detail(stringResource(R.string.d_place), it) }
        SmallButton(
            stringResource(R.string.ok),
            Modifier.fillMaxWidth(),
            Color.White,
            LocalPalette.current.brand[1],
            onClick = onClose,
        )
    }
}

@Composable
fun Detail(title: String, value: String) {
    Column {
        Text(title, fontSize = 14.sp, lineHeight = 18.sp, color = LocalPalette.current.muted)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

/** Shows a running job. Short jobs finish before it appears. */
@Composable
fun ProgressDialog(jobs: FileJobs) {
    val progress = jobs.progress ?: return
    var late by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400)
        late = true
    }
    if (!late) return
    val palette = LocalPalette.current
    Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Column(Modifier.fillMaxWidth().card(24.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(progress.title), fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
            if (progress.total > 0) {
                Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(palette.line)) {
                    Box(Modifier.fillMaxWidth(progress.fraction).fillMaxHeight().background(palette.brandBrush))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (!progress.isShare) Text("${formatSize(progress.done)} / ${formatSize(progress.total)}", fontWeight = FontWeight.SemiBold)
                    Text("${(progress.fraction * 100).toInt()}%", fontWeight = FontWeight.SemiBold)
                }
            }
            Text(stringResource(R.string.keep_open), fontSize = 15.sp, color = palette.muted)
            SmallButton(stringResource(R.string.cancel), Modifier.fillMaxWidth(), palette.text, palette.line, onClick = jobs::cancel)
        }
    }
}
