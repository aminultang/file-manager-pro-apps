package com.hridoyit.filemanager.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R

/** Shown on the first start and from the menu. Its words stay in both languages on purpose. */
@Composable
fun LanguageScreen(current: String?, onBack: (() -> Unit)?, onPick: (String) -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))) {
            HeaderArt(Modifier.matchParentSize())
            Picture(R.drawable.il_folder, Modifier.align(Alignment.Center).padding(top = 24.dp).size(220.dp, 172.dp))
            Row(
                Modifier.align(Alignment.Center).padding(top = 60.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                listOf("অ", "A").forEach {
                    Text(it, color = Color(0xFF2E1D00), fontSize = 54.sp, lineHeight = 66.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (onBack != null) {
                Box(Modifier.statusBarsPadding().padding(8.dp)) {
                    CompositionLocalProvider(
                        LocalContentColor provides Color.White,
                    ) { IconAction(R.drawable.ic_back, stringResource(R.string.back), onBack) }
                }
            }
        }
        Text(
            "ভাষা বেছে নিন",
            Modifier.padding(top = 28.dp).semantics { heading() },
            fontSize = 30.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text("Choose Your Language", fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
        Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LanguageCard("অ", "বাংলা", "পুরো অ্যাপ বাংলায় দেখুন", current != "en") { onPick("bn") }
            LanguageCard("A", "English", "Use the app in English", current == "en") { onPick("en") }
        }
        Text(
            "মেনু থেকে যেকোনো সময় বদলানো যাবে\nChange it any time from the menu",
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 24.dp),
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = palette.muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LanguageCard(letter: String, name: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .card(22.dp)
            .border(3.dp, if (selected) palette.primary else Color.Transparent, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 96.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(58.dp).glossy(if (selected) palette.brandBrush else palette.accentBrush, RoundedCornerShape(18.dp), 0.2f),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                letter,
                color = if (selected) Color.White else palette.onAccent,
                fontSize = 27.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
            Text(detail, fontSize = 15.sp, color = palette.muted)
        }
        LineIcon(R.drawable.ic_move, 26.dp, palette.primary)
    }
}

@Composable
fun PermissionScreen(onAllow: () -> Unit, onLater: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Picture(R.drawable.il_folder_mark, Modifier.padding(top = 24.dp).size(184.dp, 144.dp))
            Text(
                stringResource(R.string.perm_title),
                Modifier.padding(top = 28.dp).semantics { heading() },
                fontSize = 27.sp,
                lineHeight = 35.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.perm_body),
                Modifier.padding(top = 10.dp),
                lineHeight = 24.sp,
                textAlign = TextAlign.Center,
                color = palette.muted,
            )
            Text(
                stringResource(R.string.perm_hint),
                Modifier.padding(vertical = 20.dp).fillMaxWidth().card().padding(16.dp),
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        BigButton(stringResource(R.string.perm_allow), onAllow)
        Box(
            Modifier
                .padding(vertical = 10.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onLater)
                .heightIn(min = 48.dp)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.perm_later), fontWeight = FontWeight.SemiBold, color = palette.muted)
        }
    }
}

@Composable
fun ThemeScreen(theme: AppTheme, mode: ThemeMode, onTheme: (AppTheme) -> Unit, onMode: (ThemeMode) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopBar(stringResource(R.string.theme), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            ThemePreview(Modifier.align(Alignment.CenterHorizontally))
            Heading(stringResource(R.string.choose_colour))
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                AppTheme.entries.forEach { Swatch(it, it == theme, Modifier.weight(1f)) { onTheme(it) } }
            }
            Heading(stringResource(R.string.mode))
            Row(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth().card(19.dp).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ThemeMode.entries.forEach { ModeButton(it, it == mode, Modifier.weight(1f)) { onMode(it) } }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** A small home screen in the chosen colours; it changes at once because the whole app does. */
@Composable
private fun ThemePreview(modifier: Modifier) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .padding(top = 6.dp)
            .width(252.dp)
            .height(296.dp)
            .clip(shape)
            .background(palette.pageBrush)
            .border(6.dp, if (palette.isDark) palette.line else palette.onAccent, shape)
            .padding(6.dp),
    ) {
        HeaderArt(Modifier.fillMaxWidth().height(110.dp))
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(stringResource(R.string.app_name), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Box(Modifier.padding(top = 2.dp).fillMaxWidth().height(116.dp)) {
                SmallFolder(Modifier.matchParentSize())
                Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(9.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF4A3208)))
                }
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(30.dp).glossy(palette.accentBrush, RoundedCornerShape(10.dp)))
            Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(R.drawable.il_image, R.drawable.il_video, R.drawable.il_doc, R.drawable.il_downloads).forEach {
                    Picture(it, Modifier.size(42.dp, 33.dp))
                }
            }
            Spacer(Modifier.height(10.dp).fillMaxWidth())
            Box(Modifier.fillMaxWidth().height(28.dp).card(10.dp))
        }
    }
}

@Composable
private fun Swatch(theme: AppTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(58.dp)
                .border(3.dp, if (selected) palette.primary else Color.Transparent, RoundedCornerShape(20.dp))
                .padding(7.dp)
                .glossy(diagonal(paletteOf(theme, false).brand), RoundedCornerShape(13.dp), 0.4f),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) LineIcon(R.drawable.ic_check, 24.dp, Color.White)
        }
        Text(
            stringResource(theme.label),
            Modifier.padding(top = 5.dp),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeButton(mode: ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .clip(shape)
            .then(if (selected) Modifier.background(palette.brandBrush) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(mode.label),
            color = if (selected) Color.White else palette.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** An honest placeholder for the parts that later steps will bring. */
@Composable
fun ComingScreen(screen: Screen, onBack: () -> Unit) {
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TopBar(stringResource(screen.title), onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Picture(screen.picture, Modifier.size(140.dp, 110.dp))
            Text(
                stringResource(R.string.coming_title),
                Modifier.padding(top = 22.dp),
                fontSize = 22.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.coming_step, screen.step.toString()),
                Modifier.padding(top = 6.dp),
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
