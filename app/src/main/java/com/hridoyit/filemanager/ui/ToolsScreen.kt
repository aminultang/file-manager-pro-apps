package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R

private class Tool(@StringRes val name: Int, @DrawableRes val icon: Int)

private val Red = listOf(Color(0xFFE8636F), Color(0xFFD63A49), Color(0xFFA32A5B))
private val Violet = listOf(Color(0xFF9A80EA), Color(0xFF6A48DB), Color(0xFF4F30B4))
private val Slate = listOf(Color(0xFF8497AF), Color(0xFF56708F), Color(0xFF45558A))
private val Green = listOf(Color(0xFF63AB7D), Color(0xFF2E8550), Color(0xFF285F5A))

private enum class Section(
    @StringRes val title: Int,
    @StringRes val summary: Int,
    val colors: List<Color>,
    val screen: Screen,
    val tools: List<Tool>,
) {
    PDF(
        R.string.sec_pdf, R.string.sec_pdf_sub, Red, Screen.TOOL_STEP_4,
        listOf(
            Tool(R.string.t_scan, R.drawable.ic_scan),
            Tool(R.string.t_merge, R.drawable.ic_merge),
            Tool(R.string.t_img_pdf, R.drawable.ic_image),
            Tool(R.string.t_password, R.drawable.ic_lock),
            Tool(R.string.t_split, R.drawable.ic_split),
            Tool(R.string.t_compress, R.drawable.ic_comp),
            Tool(R.string.t_sign, R.drawable.ic_sign),
            Tool(R.string.t_nid, R.drawable.ic_nid),
        ),
    ),
    IMAGE(
        R.string.sec_image, R.string.sec_image_sub, Violet, Screen.TOOL_STEP_4,
        listOf(
            Tool(R.string.t_ocr, R.drawable.ic_ocr),
            Tool(R.string.t_resize, R.drawable.ic_down),
            Tool(R.string.t_convert, R.drawable.ic_conv),
            Tool(R.string.t_qr, R.drawable.ic_qr),
        ),
    ),
    ZIP(
        R.string.sec_zip, R.string.sec_zip_sub, Slate, Screen.TOOL_STEP_4,
        listOf(
            Tool(R.string.t_zip, R.drawable.ic_zip),
            Tool(R.string.t_rename, R.drawable.ic_edit),
            Tool(R.string.t_editor, R.drawable.ic_doc),
            Tool(R.string.t_duplicate, R.drawable.ic_copy),
        ),
    ),
    MEDIA(
        R.string.sec_media, R.string.sec_media_sub, Red, Screen.TOOL_STEP_5,
        listOf(
            Tool(R.string.t_vedit, R.drawable.ic_cut),
            Tool(R.string.t_vmp3, R.drawable.ic_ext),
            Tool(R.string.t_vplayer, R.drawable.ic_video),
            Tool(R.string.t_mp3, R.drawable.ic_audio),
        ),
    ),
    APPS(
        R.string.sec_apps, R.string.sec_apps_sub, Green, Screen.TOOL_STEP_3,
        listOf(
            Tool(R.string.t_backup, R.drawable.ic_up),
            Tool(R.string.t_uninstall, R.drawable.ic_trash),
            Tool(R.string.t_install, R.drawable.ic_app),
            Tool(R.string.t_appsize, R.drawable.ic_server),
        ),
    ),
}

@Composable
fun ToolsScreen(openSections: Set<String>, onToggle: (String) -> Unit, onBack: () -> Unit, onOpen: (Screen) -> Unit) {
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        TopBar(stringResource(R.string.tools), onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShareCard { onOpen(Screen.PHONE_SHARE) }
            Section.entries.forEach { section ->
                SectionCard(section, section.name in openSections, { onToggle(section.name) }) { onOpen(section.screen) }
            }
        }
    }
}

@Composable
private fun ShareCard(onClick: () -> Unit) {
    val palette = LocalPalette.current
    Row(
        Modifier
            .padding(bottom = 4.dp)
            .fillMaxWidth()
            .glossy(palette.accentBrush, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LineIcon(R.drawable.ic_scan, 40.dp, palette.onAccent)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.phone_share),
                color = palette.onAccent,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.phone_share_sub),
                color = palette.onAccent,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        LineIcon(R.drawable.ic_move, 24.dp, palette.onAccent)
    }
}

@Composable
private fun SectionCard(section: Section, open: Boolean, onToggle: () -> Unit, onTool: () -> Unit) {
    val muted = LocalPalette.current.muted
    Column(Modifier.fillMaxWidth().card(20.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(section.title), fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.tool_count, section.tools.size.toString()),
                        Modifier.padding(start = 6.dp),
                        fontSize = 14.sp,
                        color = muted,
                    )
                }
                if (!open) Text(stringResource(section.summary), fontSize = 13.sp, lineHeight = 17.sp, color = muted)
            }
            LineIcon(if (open) R.drawable.ic_up2 else R.drawable.ic_down2)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 2.dp, end = 2.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                section.tools.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { tool -> ToolTile(tool, section.colors, Modifier.weight(1f), onTool) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTile(tool: Tool, colors: List<Color>, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(46.dp).glossy(diagonal(colors), RoundedCornerShape(13.dp), 0.16f),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(tool.icon, 25.dp, Color.White)
        }
        Text(
            stringResource(tool.name),
            Modifier.padding(top = 5.dp),
            fontSize = 14.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}
