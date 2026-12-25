package com.hridoyit.filemanager.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.Prefs
import com.hridoyit.filemanager.data.Sort
import com.hridoyit.filemanager.data.SortBy
import com.hridoyit.filemanager.data.StorageRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

private const val SEARCH_LIMIT = 500

/** Walks through the folders. [folders] are the visited ones, the open one last. */
@Composable
fun FilesScreen(
    jobs: FileJobs,
    prefs: Prefs,
    roots: List<File>,
    folders: List<String>,
    refresh: Int,
    onFolders: (List<String>) -> Unit,
    onLeave: () -> Unit,
    onSearch: () -> Unit,
) {
    val folder = File(folders.last())
    val root = roots.firstOrNull { FileOps.isInside(folder, it) } ?: folder
    var sort by remember { mutableStateOf(prefs.sort) }
    var hidden by remember { mutableStateOf(prefs.showHidden) }
    var grid by remember { mutableStateOf(prefs.grid) }
    var filter by remember(folder) { mutableStateOf<FileKind?>(null) }
    var naming by remember { mutableStateOf(false) }
    // What was read, together with the folder it belongs to; a null list means Android refused.
    var content by remember { mutableStateOf<Pair<File, List<FileItem>?>?>(null) }
    LaunchedEffect(folder, sort, hidden, jobs.changes, refresh) {
        content = folder to withContext(Dispatchers.IO) { FileOps.list(folder, hidden, sort) }
    }
    val current = content?.takeIf { it.first == folder }
    val items = if (current == null) null else current.second.orEmpty().filter { filter == null || (!it.isFolder && it.kind == filter) }
    val openItem = rememberOpener()
    val mainName = stringResource(R.string.main_storage)
    val cardName = stringResource(R.string.sd_card)
    val rootName = if (root == roots.first()) mainName else cardName

    fun up() {
        // Folders that were deleted or renamed in the meantime are skipped.
        val left = folders.dropLast(1).dropLastWhile { !File(it).isDirectory }
        if (left.isEmpty()) onLeave() else onFolders(left)
    }
    BackHandler { up() }

    val places = rememberSaveableStateHolder()
    places.SaveableStateProvider(folder.path) {
        Browser(
            jobs = jobs,
            prefs = prefs,
            items = items,
            emptyText = stringResource(
                when {
                    current != null && current.second == null -> R.string.no_access_folder
                    filter != null -> R.string.empty_kind
                    else -> R.string.empty_folder
                },
            ),
            style = if (grid) ListStyle.GRID else ListStyle.ROWS,
            selectionKey = folder,
            header = {
                FileHeader(
                    title = if (folder == root) rootName else folder.name,
                    onBack = ::up,
                    below = { Crumbs(root, folder, rootName) { onFolders(folders + it.path) } },
                ) {
                    IconAction(R.drawable.ic_search, stringResource(R.string.search), onSearch)
                    SortAction(
                        sort,
                        { sort = it; prefs.sort = it },
                        hidden,
                        { hidden = it; prefs.showHidden = it },
                    )
                    GridAction(grid) { grid = it; prefs.grid = it }
                }
                if (folder == root && roots.size > 1) {
                    Chips(roots.map { (if (it == roots.first()) mainName else cardName) to (it == root) }) {
                        onFolders(listOf(roots[it].path))
                    }
                } else if (current?.second.orEmpty().any { !it.isFolder } || filter != null) {
                    val kinds = listOf(null, FileKind.PDF, FileKind.IMAGE, FileKind.ZIP, FileKind.APK)
                    Chips(kinds.map { stringResource(kindLabel(it)) to (it == filter) }) { filter = kinds[it] }
                }
            },
            onOpen = { if (it.isFolder) onFolders(folders + it.path) else openItem(it, items.orEmpty()) },
            onPick = {},
        ) {
            Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
                val label = stringResource(R.string.new_folder)
                Box(
                    Modifier
                        .padding(end = 16.dp, bottom = if (jobs.clipboard == null) 16.dp else 0.dp)
                        .glossy(LocalPalette.current.brandBrush, RoundedCornerShape(20.dp), 0.2f)
                        .clickable(role = Role.Button) { naming = true }
                        .semantics { contentDescription = label }
                        .size(58.dp),
                    contentAlignment = Alignment.Center,
                ) { LineIcon(R.drawable.ic_plus, 28.dp, Color.White) }
                jobs.clipboard?.let { board ->
                    FloatingBar(Modifier) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button) { jobs.paste(folder) }
                                .heightIn(min = 52.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.paste_here, board.files.size.toString()),
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        IconAction(R.drawable.ic_x, stringResource(R.string.cancel)) { jobs.clipboard = null }
                    }
                }
            }
        }
    }
    if (naming) {
        NameDialog(
            title = stringResource(R.string.new_folder),
            folder = folder,
            current = null,
            isFolder = true,
            ok = stringResource(R.string.create),
            onClose = { naming = false },
        ) { jobs.createFolder(folder, it) }
    }
}

@Composable
private fun GridAction(grid: Boolean, onChange: (Boolean) -> Unit) {
    IconAction(
        if (grid) R.drawable.ic_list else R.drawable.ic_grid,
        stringResource(if (grid) R.string.view_list else R.string.view_grid),
    ) { onChange(!grid) }
}

private fun kindLabel(kind: FileKind?): Int = when (kind) {
    FileKind.PDF -> R.string.pdf
    FileKind.IMAGE -> R.string.cat_images
    FileKind.VIDEO -> R.string.cat_videos
    FileKind.AUDIO -> R.string.cat_audio
    FileKind.ZIP -> R.string.zip
    FileKind.APK -> R.string.apk
    else -> R.string.all
}

@Composable
private fun Crumbs(root: File, folder: File, rootName: String, onOpen: (File) -> Unit) {
    val steps = generateSequence(folder) { it.parentFile }.takeWhile { FileOps.isInside(it, root) }.toList().reversed()
    val scroll = rememberScrollState()
    LaunchedEffect(folder, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        steps.forEachIndexed { index, step ->
            val last = index == steps.lastIndex
            if (index > 0) Text("/", color = Color.White, fontSize = 15.sp)
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(!last, role = Role.Button) { onOpen(step) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (index == 0) rootName else step.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = if (last) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

/** All photos, videos, songs or documents, new files, or favourites. */
@Composable
fun CollectionScreen(
    screen: Screen,
    jobs: FileJobs,
    prefs: Prefs,
    storage: StorageRepo,
    refresh: Int,
    onBack: () -> Unit,
    onFolder: (File) -> Unit,
    onPick: () -> Unit,
) {
    val photos = screen == Screen.IMAGES || screen == Screen.VIDEOS
    val favourites = screen == Screen.FAVOURITE
    var grid by remember { mutableStateOf(if (photos) prefs.photoGrid else prefs.grid) }
    var sort by remember { mutableStateOf(
            when (screen) {
                Screen.FAVOURITE -> Sort()
                Screen.BIG_FILES -> Sort(SortBy.SIZE, descending = true)
                else -> Sort(SortBy.DATE, descending = true)
            },
        ) }
    var found by remember { mutableStateOf<List<FileItem>?>(null) }
    LaunchedEffect(jobs.changes, refresh) {
        found = when (screen) {
            Screen.IMAGES -> storage.find(setOf(FileKind.IMAGE), false)
            Screen.VIDEOS -> storage.find(setOf(FileKind.VIDEO), false)
            Screen.AUDIO -> storage.find(setOf(FileKind.AUDIO), false)
            Screen.DOCUMENTS -> storage.find(setOf(FileKind.PDF, FileKind.DOCUMENT), false)
            Screen.FAVOURITE -> withContext(Dispatchers.IO) {
                prefs.favourites.map(::File).filter { it.exists() }.map(FileOps::item)
            }
            Screen.APK_FILES -> storage.find(setOf(FileKind.APK), false)
            Screen.BIG_FILES -> storage.find(emptySet(), false).filter { it.size >= BIG_FILE }
            else -> storage.find(emptySet(), true)
        }
    }
    val items = remember(found, sort) { found?.let { FileOps.sorted(it, sort) } }
    val openItem = rememberOpener()
    Browser(
        jobs = jobs,
        prefs = prefs,
        items = items,
        emptyText = stringResource(if (favourites) R.string.favourite_empty else R.string.empty_kind),
        style = if (!grid) ListStyle.ROWS else if (photos) ListStyle.PHOTOS else ListStyle.GRID,
        header = {
            FileHeader(
                title = stringResource(screen.title),
                onBack = onBack,
                below = {
                    Text(
                        items?.let { stringResource(R.string.items, it.size.toString()) }.orEmpty(),
                        Modifier.padding(start = 20.dp, bottom = 10.dp),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    )
                },
            ) {
                SortAction(sort, { sort = it })
                GridAction(grid) {
                    grid = it
                    if (photos) prefs.photoGrid = it else prefs.grid = it
                }
            }
        },
        onOpen = { if (it.isFolder) onFolder(it.file) else openItem(it, items.orEmpty()) },
        onPick = onPick,
    )
}

@Composable
fun SearchScreen(
    jobs: FileJobs,
    prefs: Prefs,
    storage: StorageRepo,
    onBack: () -> Unit,
    onFolder: (File) -> Unit,
    onPick: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    // The cursor position lives only as long as the screen.
    var field by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    var kind by rememberSaveable { mutableStateOf<FileKind?>(null) }
    var results by remember { mutableStateOf<List<FileItem>?>(null) }
    var past by remember { mutableStateOf(prefs.searches) }
    val query = text.trim()
    LaunchedEffect(query, kind, jobs.changes) {
        if (query.isEmpty()) {
            results = null
            return@LaunchedEffect
        }
        delay(300)
        // Each search fills a list of its own, so a slow old one cannot mix in.
        val found = mutableStateListOf<FileItem>()
        withContext(Dispatchers.IO) {
            val control = Control(isCancelled = { !isActive })
            // A stopped search ends with an error of ours that nobody needs to hear about.
            runCatching {
                FileOps.search(storage.roots(), query, setOfNotNull(kind), SEARCH_LIMIT, control) {
                    found.addAll(it)
                    if (isActive) results = found.toList()
                }
            }
        }
        results = found.toList()
    }

    val openItem = rememberOpener()
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { if (text.isEmpty()) focus.requestFocus() }

    fun keepSearch() {
        past = (listOf(query) + past.filter { it != query }).take(8)
        prefs.searches = past
    }

    val kinds = listOf(null, FileKind.PDF, FileKind.IMAGE, FileKind.VIDEO, FileKind.AUDIO, FileKind.ZIP, FileKind.APK)
    val limitNote = stringResource(R.string.too_many, SEARCH_LIMIT.toString())
    Browser(
        jobs = jobs,
        prefs = prefs,
        items = if (query.isEmpty()) emptyList() else results,
        emptyText = stringResource(if (query.isEmpty()) R.string.search_start else R.string.search_none),
        style = ListStyle.ROWS,
        showPlace = true,
        highlight = query,
        selectionKey = query,
        header = {
            Column(Modifier.statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconAction(R.drawable.ic_back, stringResource(R.string.back), onBack)
                    InputBox(
                        field,
                        { field = it; text = it.text },
                        stringResource(R.string.search_hint),
                        Modifier.weight(1f).focusRequester(focus),
                    ) { focusManager.clearFocus() }
                    if (text.isNotEmpty()) {
                        IconAction(R.drawable.ic_x, stringResource(R.string.clear)) {
                            field = TextFieldValue()
                            text = ""
                            focus.requestFocus()
                        }
                    }
                }
                Chips(kinds.map { stringResource(kindLabel(it)) to (it == kind) }) { kind = kinds[it] }
                if (query.isEmpty() && past.isNotEmpty()) {
                    Text(
                        stringResource(R.string.past_searches),
                        Modifier.padding(start = 18.dp, top = 6.dp),
                        fontWeight = FontWeight.Bold,
                    )
                    Chips(past.map { it to false }) {
                        text = past[it]
                        field = TextFieldValue(text, TextRange(text.length))
                        focusManager.clearFocus()
                    }
                }
                if (query.isNotEmpty() && results.orEmpty().size >= SEARCH_LIMIT) {
                    Text(limitNote, Modifier.padding(horizontal = 18.dp), fontSize = 14.sp, color = LocalPalette.current.muted)
                }
            }
        },
        onOpen = {
            keepSearch()
            focusManager.clearFocus()
            if (it.isFolder) onFolder(it.file) else openItem(it, results.orEmpty())
        },
        onPick = onPick,
    )
}
