package com.hridoyit.filemanager.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hridoyit.filemanager.R

@Composable
fun LineIcon(@DrawableRes id: Int, size: Dp = 22.dp, tint: Color = LocalContentColor.current, label: String? = null) {
    Icon(painterResource(id), contentDescription = label, modifier = Modifier.size(size), tint = tint)
}

@Composable
fun Picture(@DrawableRes id: Int, modifier: Modifier = Modifier) {
    Image(painterResource(id), contentDescription = null, modifier = modifier)
}

@Composable
fun IconAction(@DrawableRes id: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(id, 24.dp, label = label)
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconAction(R.drawable.ic_back, stringResource(R.string.back), onBack)
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            fontSize = 23.sp,
            lineHeight = 29.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        actions()
    }
}

/** A white (or dark) card with a soft shadow. */
@Composable
fun Modifier.card(radius: Dp = 16.dp): Modifier {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(radius)
    // The fill draws its own round corners; clip alone sometimes loses them when a screen is swapped.
    return shadow(if (palette.isDark) 0.dp else 5.dp, shape, false, palette.primary, palette.primary)
        .background(palette.card, shape)
        .clip(shape)
}

/** A gradient with a light sheen along the top, so that it looks glossy. */
fun Modifier.glossy(brush: Brush, shape: Shape, sheen: Float = 0.3f): Modifier = this
    .background(brush, shape)
    .background(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = sheen),
            0.55f to Color.White.copy(alpha = 0f),
        ),
        shape,
    )
    .clip(shape)

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = palette.brand[1], spotColor = palette.brand[1])
            .glossy(palette.brandBrush, shape, 0.18f)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

fun Modifier.padding16(): Modifier = padding(16.dp)
