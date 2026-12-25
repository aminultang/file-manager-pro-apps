package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.DeletedItem
import com.hridoyit.filemanager.data.FileItem
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.FileOps
import com.hridoyit.filemanager.data.RecycleBin
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.StorageSummary
import com.hridoyit.filemanager.data.formatSize
import com.hridoyit.filemanager.tools.Junk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

const val BIG_FILE = 50_000_000L

private class Finds(val bin: List<DeletedItem>, val junk: List<File>, val junkSize: Long, val big: List<FileItem>, val apks: List<FileItem>)

@Composable
fun CleanerScreen(summary: StorageSummary?, jobs: FileJobs, storage: StorageRepo, refresh: Int, onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    var finds by remember { mutableStateOf<Finds?>(null) }
    var question by remember { mutableStateOf(0) }
    val openTool = LocalOpenTool.current
    LaunchedEffect(jobs.changes, refresh) {
        finds = withContext(Dispatchers.IO) {
            val roots = storage.roots()
            val files = storage.find(emptySet(), false)
            val junk = Junk.find(roots)
            Finds(
                bin = roots.flatMap { RecycleBin(it).list() },
                junk = junk,
                junkSize = junk.sumOf(FileOps::totalSize),
                big = files.filter { it.size >= BIG_FILE },
                apks = files.filter { it.kind == FileKind.APK },
            )
        }
    }
    val found = finds
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        TopBar(stringResource(R.string.cleaner), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            UsageCard(summary)
            val wait = "…"
            Card(R.drawable.ic_clean, R.string.c_junk, found?.let { amount(it.junk.size, it.junkSize) } ?: wait) {
                if (found?.junk?.isNotEmpty() == true) question = 1
            }
            Card(R.drawable.ic_trash, R.string.c_bin, found?.let { amount(it.bin.size, it.bin.sumOf { item -> item.size }) } ?: wait) {
                if (found?.bin?.isNotEmpty() == true) question = 2
            }
            Card(R.drawable.ic_copy, R.string.c_dup, stringResource(R.string.c_dup_sub)) { openTool(Tool.DUPLICATE, emptyList()) }
            Card(R.drawable.ic_server, R.string.c_big, found?.let { amount(it.big.size, it.big.sumOf { item -> item.size }) } ?: wait) {
                onOpen(Screen.BIG_FILES)
            }
            Card(R.drawable.ic_app, R.string.c_apk, found?.let { amount(it.apks.size, it.apks.sumOf { item -> item.size }) } ?: wait) {
                onOpen(Screen.APK_FILES)
            }
            Card(R.drawable.ic_grid, R.string.c_apps, summary?.let { stringResource(R.string.items, it.apps.count.toString()) } ?: wait) {
                onOpen(Screen.APPS)
            }
            Note(stringResource(R.string.c_note))
        }
    }
    if (question != 0 && found != null) {
        val count = if (question == 1) found.junk.size else found.bin.size
        ConfirmDialog(
            stringResource(R.string.forever_title, count.toString()),
            stringResource(if (question == 1) R.string.c_junk_body else R.string.forever_body),
            stringResource(R.string.delete_forever),
            { question = 0 },
        ) { if (question == 1) jobs.removeJunk(found.junk) else jobs.deleteForever(found.bin) }
    }
}

@Composable
private fun amount(count: Int, size: Long): String =
    if (count == 0) stringResource(R.string.c_none) else stringResource(R.string.bin_summary, count.toString(), formatSize(size))

@Composable
private fun UsageCard(summary: StorageSummary?) {
    val main = summary?.main ?: return
    Column(Modifier.fillMaxWidth().card(20.dp).padding16(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.main_storage), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.free_of, formatSize(main.free), formatSize(main.total)), fontWeight = FontWeight.SemiBold)
        val parts = usageParts(summary)
        UsageBar(parts, main.total)
        parts.forEach { part ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Dot(part.color)
                Text(stringResource(part.label), Modifier.weight(1f))
                Text(formatSize(part.bytes), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Card(@DrawableRes icon: Int, title: Int, detail: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().card(18.dp).clickable(role = Role.Button, onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LineIcon(icon, 28.dp, LocalPalette.current.primary)
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), fontWeight = FontWeight.Bold)
            Text(detail, fontSize = 14.sp, lineHeight = 19.sp, color = LocalPalette.current.muted)
        }
        LineIcon(R.drawable.ic_move)
    }
}
