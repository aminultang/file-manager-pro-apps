package com.hridoyit.filemanager.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.DeletedItem
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.RecycleBin
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SOON = 5

@Composable
fun BinScreen(jobs: FileJobs, storage: StorageRepo, refresh: Int, onBack: () -> Unit) {
    val palette = LocalPalette.current
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<DeletedItem>?>(null) }
    var picked by remember { mutableStateOf<DeletedItem?>(null) }
    var forever by remember { mutableStateOf<List<DeletedItem>?>(null) }
    LaunchedEffect(jobs.changes, refresh) {
        items = withContext(Dispatchers.IO) {
            storage.roots().flatMap { RecycleBin(it).list() }.sortedByDescending { it.deletedAt }
        }
    }
    val all = items.orEmpty()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopBar(stringResource(R.string.recycle_bin), onBack)
        if (items != null && all.isEmpty()) {
            Box(Modifier.weight(1f)) { EmptyNote(stringResource(R.string.bin_empty)) }
            return@Column
        }
        if (all.isEmpty()) return@Column
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().card(20.dp).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LineIcon(R.drawable.ic_trash, 34.dp)
            Column {
                Text(
                    stringResource(R.string.bin_summary, all.size.toString(), formatSize(all.sumOf { it.size })),
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(stringResource(R.string.bin_note), fontSize = 14.sp, color = palette.muted)
            }
        }
        val (soon, later) = all.partition { RecycleBin.daysLeft(it) <= SOON }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp)) {
            if (soon.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.bin_soon)) }
                items(soon.reversed(), key = { it.box.path }) { DeletedRow(it, true) { picked = it } }
                if (later.isNotEmpty()) item { SectionTitle(stringResource(R.string.bin_later)) }
            }
            items(later, key = { it.box.path }) { DeletedRow(it, false) { picked = it } }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallButton(stringResource(R.string.restore_all), Modifier.weight(1.4f), Color.White, palette.brand[1]) { jobs.restore(all) }
            SmallButton(stringResource(R.string.delete_all), Modifier.weight(1f), palette.danger, palette.dangerSoft) { forever = all }
        }
    }

    picked?.let { item ->
        AppDialog(item.item.name, { picked = null }) {
            Detail(stringResource(R.string.d_place), item.original.parent.orEmpty())
            Detail(stringResource(R.string.bin_when), formatDate(context, item.deletedAt, full = true))
            Detail(stringResource(R.string.d_size), formatSize(item.size))
            SmallButton(stringResource(R.string.restore), Modifier.fillMaxWidth(), Color.White, palette.brand[1]) {
                picked = null
                jobs.restore(listOf(item))
            }
            SmallButton(stringResource(R.string.delete_forever), Modifier.fillMaxWidth(), palette.danger, palette.dangerSoft) {
                picked = null
                forever = listOf(item)
            }
        }
    }
    forever?.let { list ->
        ConfirmDialog(
            title = stringResource(R.string.forever_title, list.size.toString()),
            body = stringResource(R.string.forever_body),
            ok = stringResource(R.string.delete_forever),
            onClose = { forever = null },
        ) { jobs.deleteForever(list) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() }, fontWeight = FontWeight.Bold)
}

@Composable
private fun DeletedRow(item: DeletedItem, soon: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 20.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Picture(if (item.isFolder) R.drawable.il_folder_mark else filePicture(item.kind), Modifier.size(48.dp, 38.dp))
        Column(Modifier.weight(1f)) {
            Text(item.item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(formatSize(item.size), fontSize = 14.sp, lineHeight = 18.sp, color = palette.muted)
        }
        Text(
            stringResource(R.string.days_left, RecycleBin.daysLeft(item).toString()),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (soon) palette.danger else palette.muted,
        )
    }
}
