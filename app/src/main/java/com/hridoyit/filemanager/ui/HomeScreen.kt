package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.Amount
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.RecentFile
import com.hridoyit.filemanager.data.StorageSummary
import com.hridoyit.filemanager.data.Volume
import com.hridoyit.filemanager.data.formatSize
import java.io.File

private val FolderInk = Color(0xFF2E1D00)

@Composable
fun HomeScreen(
    summary: StorageSummary?,
    hasAccess: Boolean,
    onMenu: () -> Unit,
    onOpen: (Screen) -> Unit,
    onFolder: (File) -> Unit,
    onAskAccess: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        HomeSky(Modifier.fillMaxWidth().height(270.dp))
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 16.dp)) {
            Header(onMenu) { onOpen(Screen.SEARCH) }
            Storages(summary, onFolder)
            Banner(summary, hasAccess, onAskAccess) { onOpen(Screen.CLEANER) }
            Categories(summary, onOpen)
            Places(onOpen)
            if (hasAccess) Recent(summary) { onOpen(Screen.NEW_FILES) }
        }
    }
}

@Composable
private fun Header(onMenu: () -> Unit, onSearch: () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconAction(R.drawable.ic_menu, stringResource(R.string.menu), onMenu)
            Text(
                stringResource(R.string.app_name),
                Modifier.weight(1f).semantics { heading() },
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconAction(R.drawable.ic_search, stringResource(R.string.search), onSearch)
        }
    }
}

/** The phone's own storage and the SD card side by side, each with its own look. */
@Composable
private fun Storages(summary: StorageSummary?, onFolder: (File) -> Unit) {
    val main = summary?.main
    val card = summary?.sdCard
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StorageCard(R.string.main_storage, main, true, FolderInk, Modifier.weight(1f)) { main?.let { onFolder(it.path) } }
        StorageCard(R.string.sd_card, card, summary != null, Color.White, Modifier.weight(1f)) { card?.let { onFolder(it.path) } }
    }
}

@Composable
private fun StorageCard(title: Int, volume: Volume?, known: Boolean, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    val isMain = title == R.string.main_storage
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = volume != null, role = Role.Button, onClick = onClick),
    ) {
        if (isMain) SmallFolder(Modifier.matchParentSize()) else MemoryCard(Modifier.matchParentSize())
        CompositionLocalProvider(LocalContentColor provides ink) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 32.dp, bottom = 14.dp)) {
                Text(stringResource(title), fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (volume == null) {
                    Text(if (known && !isMain) stringResource(R.string.sd_none) else "…", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                } else {
                    Text(formatSize(volume.free), fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    Text(stringResource(R.string.free), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                    Box(
                        Modifier.padding(vertical = 7.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(ink.copy(alpha = 0.22f)),
                    ) {
                        Box(Modifier.fillMaxWidth(volume.usedFraction.coerceIn(0f, 1f)).fillMaxHeight().background(ink))
                    }
                    Text(
                        "${formatSize(volume.used)} / ${formatSize(volume.total)}",
                        fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

class UsagePart(val label: Int, val bytes: Long, val color: Color)

fun usageParts(summary: StorageSummary?): List<UsagePart> {
    if (summary == null) return emptyList()
    val media = summary.media
    val known = buildList {
        add(UsagePart(R.string.cat_apps, summary.apps.bytes, Color(0xFF3657E6)))
        if (media != null) {
            add(UsagePart(R.string.cat_images, media.images.bytes, Color(0xFF8A2BE2)))
            add(UsagePart(R.string.cat_videos, media.videos.bytes, Color(0xFFD42F45)))
            add(UsagePart(R.string.cat_audio, media.audio.bytes, Color(0xFF08807A)))
        }
    }
    val other = (summary.main.used - known.sumOf { it.bytes }).coerceAtLeast(0)
    return known + UsagePart(R.string.cat_other, other, Color(0xFF4A3208))
}

@Composable
fun UsageBar(parts: List<UsagePart>, total: Long) {
    Row(
        Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(LocalPalette.current.line),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val sum = parts.sumOf { it.bytes }
        if (total > 0 && sum > 0) {
            // Files on an SD card can push the sum past the size of the main storage.
            val whole = maxOf(total, sum)
            parts.filter { it.bytes * 200 > whole }.forEach { part ->
                Box(Modifier.weight(part.bytes.toFloat() / whole).fillMaxHeight().background(part.color))
            }
            val free = (whole - sum).toFloat() / whole
            if (free > 0f) Spacer(Modifier.weight(free))
        }
    }
}

@Composable
fun Dot(color: Color) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(color))
}

@Composable
private fun Banner(summary: StorageSummary?, hasAccess: Boolean, onAskAccess: () -> Unit, onClean: () -> Unit) {
    val palette = LocalPalette.current
    val full = (summary?.main?.usedFraction ?: 0f) > 0.9f
    val text = when {
        !hasAccess -> R.string.perm_banner
        full -> R.string.storage_low
        else -> R.string.storage_ok
    }
    val action = if (hasAccess) onClean else onAskAccess
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .fillMaxWidth()
            .glossy(palette.accentBrush, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = action)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(text), Modifier.weight(1f), color = palette.onAccent, fontWeight = FontWeight.SemiBold)
        Box(
            Modifier.clip(RoundedCornerShape(11.dp)).background(palette.onAccent).heightIn(min = 40.dp).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(if (hasAccess) R.string.clean else R.string.perm_allow),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun Categories(summary: StorageSummary?, onOpen: (Screen) -> Unit) {
    val media = summary?.media
    val week = stringResource(R.string.week)
    val rows = listOf(
        listOf(
            Triple(Screen.IMAGES, R.drawable.il_image, sizeOf(media?.images)),
            Triple(Screen.VIDEOS, R.drawable.il_video, sizeOf(media?.videos)),
            Triple(Screen.AUDIO, R.drawable.il_audio, sizeOf(media?.audio)),
            Triple(Screen.DOCUMENTS, R.drawable.il_doc, sizeOf(media?.documents)),
        ),
        listOf(
            Triple(Screen.APPS, R.drawable.il_app, sizeOf(summary?.apps)),
            Triple(Screen.DOWNLOADS, R.drawable.il_downloads, sizeOf(media?.downloads)),
            Triple(Screen.NEW_FILES, R.drawable.il_clock, if (media == null) "" else week),
            Triple(Screen.VAULT, R.drawable.il_lock, ""),
        ),
    )
    Column(
        Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (screen, picture, size) ->
                    Category(screen, picture, size, Modifier.weight(1f)) { onOpen(screen) }
                }
            }
        }
    }
}

private fun sizeOf(amount: Amount?): String = amount?.let { formatSize(it.bytes) }.orEmpty()

@Composable
private fun Category(
    screen: Screen,
    @DrawableRes picture: Int,
    size: String,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Picture(picture, Modifier.size(60.dp, 48.dp))
        // Large phone text must not cut the name.
        BasicText(
            stringResource(screen.title),
            Modifier.padding(top = 5.dp, start = 2.dp, end = 2.dp),
            style = LocalTextStyle.current.copy(
                color = LocalContentColor.current,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, 15.sp, 0.5.sp),
        )
        Text(size, fontSize = 13.sp, lineHeight = 17.sp, color = LocalPalette.current.muted, maxLines = 1)
    }
}

@Composable
private fun Places(onOpen: (Screen) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Place(R.drawable.ic_star, stringResource(R.string.favourite), Modifier.weight(1f)) { onOpen(Screen.FAVOURITE) }
        Place(R.drawable.ic_trash, stringResource(R.string.recycle_bin), Modifier.weight(1f)) { onOpen(Screen.RECYCLE_BIN) }
    }
}

@Composable
private fun Place(@DrawableRes icon: Int, title: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.card().clickable(role = Role.Button, onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LineIcon(icon, tint = LocalPalette.current.primary)
        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Recent(summary: StorageSummary?, onAll: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.padding(top = 14.dp)) {
        Text(
            stringResource(R.string.recent),
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() },
            fontWeight = FontWeight.Bold,
        )
        val files = summary?.media?.recent.orEmpty()
        if (summary != null && files.isEmpty()) {
            Text(
                stringResource(R.string.no_recent),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                color = LocalPalette.current.muted,
            )
        }
        files.take(5).forEach { file -> RecentRow(file) { openRecent(context, file) } }
    }
}

@Composable
private fun RecentRow(file: RecentFile, onClick: () -> Unit) {
    val muted = LocalPalette.current.muted
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Picture(filePicture(file.kind), Modifier.size(48.dp, 38.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            file.name,
            Modifier.weight(1f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )
        val context = LocalContext.current
        Text(
            formatDate(context, file.modified),
            Modifier.padding(start = 10.dp),
            fontSize = 13.sp,
            color = muted,
        )
    }
}

@DrawableRes
fun filePicture(kind: FileKind): Int = when (kind) {
    FileKind.IMAGE -> R.drawable.file_image
    FileKind.VIDEO -> R.drawable.file_video
    FileKind.AUDIO -> R.drawable.file_audio
    FileKind.PDF -> R.drawable.file_pdf
    FileKind.ZIP -> R.drawable.file_zip
    FileKind.APK -> R.drawable.file_apk
    FileKind.DOCUMENT, FileKind.OTHER -> R.drawable.file_other
}
