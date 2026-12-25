package com.hridoyit.filemanager.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.Clipboard
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.Prefs
import com.hridoyit.filemanager.data.Sort
import com.hridoyit.filemanager.data.SortBy
import com.hridoyit.filemanager.data.Thumbs
import com.hridoyit.filemanager.data.formatSize

/** The gradient bar on top of every list of files. */
@Composable
fun FileHeader(title: String, onBack: () -> Unit, below: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit) {
    Box {
        HeaderArt(Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(Modifier.statusBarsPadding().padding(bottom = 4.dp)) {
                TopBar(title, onBack, actions)
                below()
            }
        }
    }
}

enum class ListStyle { ROWS, GRID, PHOTOS }

/** A list of files with everything one can do to them: open, select, copy, move, share, rename, delete. */
@Composable
fun Browser(
    jobs: FileJobs,
    prefs: Prefs,
    /** Null while loading. */
    items: List<FileItem>?,
    emptyText: String,
    style: ListStyle,
    /** Rows say in which folder a file is instead of its date. */
    showPlace: Boolean = false,
    highlight: String = "",
    selectionKey: Any? = null,
    header: @Composable () -> Unit,
    onOpen: (FileItem) -> Unit,
    onPick: () -> Unit,
    floating: @Composable BoxScope.() -> Unit = {},
) {
    var marked by remember(selectionKey) { mutableStateOf(emptySet<String>()) }
    val chosen = remember(items, marked) { items.orEmpty().filter { it.path in marked } }
    var renaming by remember { mutableStateOf<FileItem?>(null) }
    var deleting by remember { mutableStateOf<List<FileItem>?>(null) }
    var details by remember { mutableStateOf<List<FileItem>?>(null) }
    val context = LocalContext.current
    val openTool = LocalOpenTool.current

    BackHandler(enabled = chosen.isNotEmpty()) { marked = emptySet() }
    val toggle = { item: FileItem -> marked = if (item.path in marked) marked - item.path else marked + item.path }
    val press = { item: FileItem -> if (chosen.isEmpty()) onOpen(item) else toggle(item) }

    Column(Modifier.fillMaxSize()) {
        if (chosen.isEmpty()) {
            header()
        } else {
            SelectionHeader(chosen.size, onClose = { marked = emptySet() }) {
                marked = if (chosen.size == items.orEmpty().size) emptySet() else items.orEmpty().map { it.path }.toSet()
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                items == null -> Unit
                items.isEmpty() -> EmptyNote(emptyText)
                style == ListStyle.ROWS -> LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp)) {
                    items(items, key = { it.path }) { item ->
                        FileRow(item, item.path in marked, chosen.isNotEmpty(), showPlace, highlight, { press(item) }, { toggle(item) })
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(if (style == ListStyle.PHOTOS) 112.dp else 100.dp),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(items, key = { it.path }) { item ->
                        FileCell(item, item.path in marked, style == ListStyle.PHOTOS, { press(item) }, { toggle(item) })
                    }
                }
            }
            if (chosen.isEmpty()) {
                floating()
            } else {
                val stars = prefs.favourites
                val starred = chosen.all { it.path in stars }
                SelectionBar(
                    canShare = chosen.none { it.isFolder },
                    canRename = chosen.size == 1,
                    starred = starred,
                    onCopy = {
                        jobs.clipboard = Clipboard(chosen.map { it.file }, isMove = false)
                        marked = emptySet()
                        onPick()
                    },
                    onMove = {
                        jobs.clipboard = Clipboard(chosen.map { it.file }, isMove = true)
                        marked = emptySet()
                        onPick()
                    },
                    onShare = { shareFiles(context, chosen.map { it.file }) },
                    onDelete = { deleting = chosen },
                    onRename = { renaming = chosen.first() },
                    onStar = {
                        val paths = chosen.map { it.path }.toSet()
                        prefs.favourites = if (starred) stars - paths else stars + paths
                        jobs.noteChange()
                        marked = emptySet()
                    },
                    onDetails = { details = chosen },
                    tools = buildList {
                        val extensions = chosen.map { it.file.extension.lowercase() }
                        if (chosen.size == 1 && extensions.first() in setOf("zip", "rar")) add(Tool.EXTRACT)
                        if (chosen.size == 1 && extensions.first() in TextFiles) add(Tool.EDITOR)
                        add(Tool.ZIP)
                        if (chosen.size > 1) add(Tool.RENAME)
                    },
                    onTool = { tool ->
                        val files = chosen.map { it.file }
                        marked = emptySet()
                        openTool(tool, files)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    renaming?.let { item ->
        NameDialog(
            title = stringResource(R.string.rename),
            folder = item.file.parentFile ?: item.file,
            current = item.name,
            isFolder = item.isFolder,
            ok = stringResource(R.string.rename),
            onClose = { renaming = null },
        ) { name ->
            marked = emptySet()
            jobs.rename(item.file, name)
        }
    }
    deleting?.let { files ->
        ConfirmDialog(
            title = stringResource(R.string.delete_title, files.size.toString()),
            body = stringResource(R.string.delete_body),
            ok = stringResource(R.string.delete),
            onClose = { deleting = null },
        ) {
            marked = emptySet()
            jobs.recycle(files.map { it.file })
        }
    }
    details?.let { files -> DetailsDialog(files) { details = null } }
}

@Composable
private fun SelectionHeader(count: Int, onClose: () -> Unit, onAll: () -> Unit) {
    Box {
        HeaderArt(Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconAction(R.drawable.ic_x, stringResource(R.string.cancel), onClose)
                Text(
                    stringResource(R.string.selected, count.toString()),
                    Modifier.weight(1f).padding(start = 2.dp).semantics { heading() },
                    fontSize = 21.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onAll)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.select_all), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    canShare: Boolean,
    canRename: Boolean,
    starred: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onStar: () -> Unit,
    onDetails: () -> Unit,
    tools: List<Tool>,
    onTool: (Tool) -> Unit,
    modifier: Modifier,
) {
    FloatingBar(modifier) {
        BarAction(R.drawable.ic_copy, stringResource(R.string.copy), onClick = onCopy)
        BarAction(R.drawable.ic_move, stringResource(R.string.move), onClick = onMove)
        BarAction(R.drawable.ic_share, stringResource(R.string.share), canShare, onShare)
        BarAction(R.drawable.ic_trash, stringResource(R.string.delete), onClick = onDelete)
        Box(Modifier.weight(1f)) {
            var open by remember { mutableStateOf(false) }
            Row { BarAction(R.drawable.ic_more, stringResource(R.string.more)) { open = true } }
            Menu(open, { open = false }) {
                if (canRename) MenuItem(R.drawable.ic_edit, stringResource(R.string.rename)) { open = false; onRename() }
                tools.forEach { tool -> MenuItem(tool.icon, stringResource(tool.title)) { open = false; onTool(tool) } }
                MenuItem(R.drawable.ic_star, stringResource(if (starred) R.string.unstar else R.string.star)) { open = false; onStar() }
                MenuItem(R.drawable.ic_info, stringResource(R.string.details)) { open = false; onDetails() }
            }
        }
    }
}

@Composable
fun FloatingBar(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(20.dp)
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(
            modifier
                .padding(12.dp)
                .fillMaxWidth()
                .shadow(10.dp, shape, clip = false)
                .background(if (palette.isDark) palette.brand[1] else palette.text, shape)
                .clip(shape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun RowScope.BarAction(@DrawableRes icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val tint = if (enabled) Color.White else Color.White.copy(alpha = 0.4f)
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LineIcon(icon, tint = tint)
        Text(label, fontSize = 13.sp, lineHeight = 18.sp, color = tint, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun Menu(open: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    val palette = LocalPalette.current
    DropdownMenu(open, onClose, shape = RoundedCornerShape(16.dp), containerColor = palette.card) {
        CompositionLocalProvider(LocalContentColor provides palette.text) { content() }
    }
}

@Composable
fun MenuItem(@DrawableRes icon: Int?, text: String, onClick: () -> Unit) {
    val ink = LocalPalette.current.text
    DropdownMenuItem(
        text = { Text(text, color = ink, fontFamily = Anek, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
        leadingIcon = { Box(Modifier.size(22.dp)) { if (icon != null) LineIcon(icon, tint = ink) } },
        onClick = onClick,
    )
}

/** The sort button with its menu. */
@Composable
fun SortAction(sort: Sort, onSort: (Sort) -> Unit, showHidden: Boolean? = null, onHidden: (Boolean) -> Unit = {}) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconAction(R.drawable.ic_sort, stringResource(R.string.sort)) { open = true }
        Menu(open, { open = false }) {
            listOf(
                SortBy.NAME to R.string.sort_name,
                SortBy.DATE to R.string.sort_date,
                SortBy.SIZE to R.string.sort_size,
                SortBy.KIND to R.string.sort_kind,
            ).forEach { (by, label) ->
                MenuItem(R.drawable.ic_check.takeIf { sort.by == by }, stringResource(label)) {
                    open = false
                    // Newest and biggest first is what people look for.
                    if (sort.by != by) onSort(Sort(by, by == SortBy.DATE || by == SortBy.SIZE))
                }
            }
            MenuItem(R.drawable.ic_sort, stringResource(R.string.descending)) {
                open = false
                onSort(sort.copy(descending = !sort.descending))
            }
            if (showHidden != null) {
                MenuItem(R.drawable.ic_check.takeIf { showHidden }, stringResource(R.string.show_hidden)) {
                    open = false
                    onHidden(!showHidden)
                }
            }
        }
    }
}

@Composable
fun EmptyNote(text: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Picture(R.drawable.il_doc, Modifier.size(110.dp, 86.dp))
        Text(
            text,
            Modifier.padding(top = 16.dp),
            fontSize = 17.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.SemiBold,
            color = LocalPalette.current.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Chips(labels: List<Pair<String, Boolean>>, onClick: (Int) -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, (label, on) ->
            val shape = RoundedCornerShape(13.dp)
            Box(
                Modifier
                    .then(if (on) Modifier.glossy(palette.brandBrush, shape, 0.15f) else Modifier.card(13.dp))
                    .clickable(role = Role.Tab) { onClick(index) }
                    .semantics { selected = on }
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Color.White else palette.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    item: FileItem,
    marked: Boolean,
    selecting: Boolean,
    showPlace: Boolean,
    highlight: String,
    onClick: () -> Unit,
    onHold: () -> Unit,
) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (marked) Modifier.background(palette.highlightBrush) else Modifier)
            .combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onClick)
            .semantics { selected = marked }
            .heightIn(min = 64.dp)
            .padding(horizontal = 18.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FilePicture(item, Modifier.size(48.dp, 44.dp))
        Column(Modifier.weight(1f)) {
            Text(
                marking(item.name, highlight, palette.highlight.first()),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
            )
            val size = when {
                !item.isFolder -> formatSize(item.size)
                item.children >= 0 -> stringResource(R.string.items, item.children.toString())
                else -> null
            }
            val second = if (showPlace) item.file.parentFile?.name else formatDate(context, item.modified)
            Text(
                listOfNotNull(size, second).joinToString(", "),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selecting) Tick(marked)
    }
}

@Composable
private fun Tick(on: Boolean) {
    val palette = LocalPalette.current
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(if (on) palette.primary else palette.line),
        contentAlignment = Alignment.Center,
    ) { if (on) LineIcon(R.drawable.ic_check, 16.dp, palette.card) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileCell(item: FileItem, marked: Boolean, photo: Boolean, onClick: () -> Unit, onHold: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (marked) Modifier.background(palette.highlightBrush) else Modifier)
            .combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onClick)
            .semantics {
                selected = marked
                if (photo) contentDescription = item.name
            }
            .padding(if (marked || !photo) 6.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(if (photo) 1f else 1.2f), contentAlignment = Alignment.Center) {
            FilePicture(item, if (photo) Modifier.fillMaxSize() else Modifier.size(84.dp, 70.dp))
            if (photo && item.kind == FileKind.VIDEO) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) { LineIcon(R.drawable.ic_video, 20.dp, Color.White) }
            }
            if (marked) Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { Tick(true) }
        }
        if (!photo) {
            Text(
                item.name,
                Modifier.padding(top = 4.dp),
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The picture itself for photos, videos and APKs; otherwise the icon of its kind. */
@Composable
private fun FilePicture(item: FileItem, modifier: Modifier) {
    val context = LocalContext.current
    var bitmap by remember(item) { mutableStateOf(Thumbs.cached(item)) }
    LaunchedEffect(item) { if (bitmap == null) bitmap = Thumbs.load(context, item) }
    val picture = bitmap
    if (picture == null) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Picture(if (item.isFolder) R.drawable.il_folder_mark else filePicture(item.kind), Modifier.fillMaxSize(0.9f))
        }
    } else {
        Image(
            picture.asImageBitmap(),
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(10.dp)),
            contentScale = if (item.kind == FileKind.APK) ContentScale.Fit else ContentScale.Crop,
        )
    }
}

private fun marking(name: String, words: String, color: Color): AnnotatedString = buildAnnotatedString {
    append(name)
    words.split(' ').filter { it.isNotEmpty() }.forEach { word ->
        val start = name.indexOf(word, ignoreCase = true)
        if (start >= 0) addStyle(SpanStyle(background = color), start, start + word.length)
    }
}
