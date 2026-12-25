package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.StorageSummary
import com.hridoyit.filemanager.data.Volume
import java.io.File
import kotlin.math.roundToInt

@Composable
fun MenuDrawer(summary: StorageSummary?, theme: AppTheme, mode: ThemeMode, onFolder: (File) -> Unit, onOpen: (Screen) -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier
            .width(318.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            .background(palette.card),
    ) {
        Box {
            HeaderArt(Modifier.matchParentSize())
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Picture(R.drawable.il_folder_mark, Modifier.size(58.dp, 46.dp))
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        stringResource(R.string.app_name),
                        color = Color.White,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Text(
                        stringResource(R.string.tagline),
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(vertical = 8.dp)) {
            VolumeRow(R.drawable.ic_phone, stringResource(R.string.main_storage), summary?.main) {
                summary?.let { onFolder(it.main.path) }
            }
            summary?.sdCard?.let { card ->
                VolumeRow(R.drawable.ic_server, stringResource(R.string.sd_card), card) { onFolder(card.path) }
            }
            MenuRow(R.drawable.ic_star, stringResource(R.string.favourite)) { onOpen(Screen.FAVOURITE) }
            MenuRow(R.drawable.ic_clock, stringResource(R.string.recent)) { onOpen(Screen.NEW_FILES) }
            MenuRow(R.drawable.ic_trash, stringResource(R.string.recycle_bin)) { onOpen(Screen.RECYCLE_BIN) }
            Line()
            MenuRow(R.drawable.ic_cloud, stringResource(R.string.cloud)) { onOpen(Screen.CLOUD) }
            MenuRow(R.drawable.ic_pc, stringResource(R.string.transfer_pc)) { onOpen(Screen.TRANSFER) }
            MenuRow(R.drawable.ic_lock, stringResource(R.string.cat_vault)) { onOpen(Screen.VAULT) }
            Line()
            MenuRow(R.drawable.ic_globe, stringResource(R.string.language), stringResource(R.string.language_name)) {
                onOpen(Screen.LANGUAGE)
            }
            MenuRow(
                R.drawable.ic_theme,
                stringResource(R.string.theme),
                "${stringResource(theme.label)}, ${stringResource(mode.label)}",
            ) { onOpen(Screen.THEME) }
        }
    }
}

@Composable
private fun Line() {
    Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(LocalPalette.current.line))
}

@Composable
private fun MenuRow(@DrawableRes icon: Int, title: String, detail: String = "", onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(icon)
        Text(title, Modifier.weight(1f).padding(start = 16.dp), fontWeight = FontWeight.SemiBold)
        Text(detail, fontSize = 14.sp, color = LocalPalette.current.muted)
    }
}

@Composable
private fun VolumeRow(@DrawableRes icon: Int, title: String, volume: Volume?, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val fraction = volume?.usedFraction ?: 0f
    val color = if (fraction > 0.9f) Color(0xFFD63A49) else palette.brand[1]
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LineIcon(icon)
            Text(title, Modifier.weight(1f).padding(start = 16.dp), fontWeight = FontWeight.SemiBold)
            if (volume != null) Text("${(fraction * 100).roundToInt()}%", fontSize = 14.sp, color = palette.muted)
        }
        Box(
            Modifier
                .padding(start = 38.dp, top = 7.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(palette.line),
        ) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(color))
        }
    }
}
