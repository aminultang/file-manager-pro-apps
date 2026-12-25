package com.hridoyit.filemanager.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.formatSize
import com.hridoyit.filemanager.tools.AppItem
import com.hridoyit.filemanager.tools.Apps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AppsScreen(jobs: FileJobs, refresh: Int, onBack: () -> Unit, onFolder: (File) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var picked by remember { mutableStateOf<AppItem?>(null) }
    var made by remember { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(refresh) { apps = Apps.list(context) }
    if (made.isNotEmpty()) {
        androidx.activity.compose.BackHandler { made = emptyList() }
        ToolPage(stringResource(R.string.t_backup), { made = emptyList() }) { MadeFiles(made, null, onFolder) { made = emptyList() } }
        return
    }
    val palette = LocalPalette.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TopBar(stringResource(R.string.cat_apps), onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            if (apps != null && !Apps.canSeeSizes(context)) item {
                Column(
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().card(18.dp).padding16(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(stringResource(R.string.usage_note), lineHeight = 22.sp)
                    SmallButton(stringResource(R.string.perm_allow), Modifier.fillMaxWidth(), Color.White, palette.brand[1]) {
                        runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    }
                }
            }
            items(apps.orEmpty(), key = { it.packageName }) { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { picked = app }
                        .heightIn(min = 64.dp)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppIcon(app)
                    Column(Modifier.weight(1f)) {
                        Text(app.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(app.version, fontSize = 14.sp, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(formatSize(app.size), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    picked?.let { app ->
        AppDialog(app.label, { picked = null }) {
            Detail(stringResource(R.string.d_size), formatSize(app.size))
            Detail(stringResource(R.string.version), app.version)
            SmallButton(stringResource(R.string.t_backup), Modifier.fillMaxWidth(), Color.White, palette.brand[1]) {
                picked = null
                jobs.make({ made = it }) { control, step -> listOf(Apps.backup(app, control, step)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton(stringResource(R.string.open), Modifier.weight(1f), palette.text, palette.line) {
                    picked = null
                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { runCatching { context.startActivity(it) } }
                }
                SmallButton(stringResource(R.string.app_info), Modifier.weight(1f), palette.text, palette.line) {
                    picked = null
                    appPage(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
                }
            }
            if (!app.isSystem) {
                SmallButton(stringResource(R.string.t_uninstall), Modifier.fillMaxWidth(), palette.danger, palette.dangerSoft) {
                    picked = null
                    appPage(context, Intent.ACTION_DELETE, app)
                }
            }
        }
    }
}

private fun appPage(context: android.content.Context, action: String, app: AppItem) {
    runCatching { context.startActivity(Intent(action, Uri.fromParts("package", app.packageName, null))) }
}

@Composable
private fun AppIcon(app: AppItem) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching { app.info.loadIcon(context.packageManager).toBitmap(120, 120).asImageBitmap() }.getOrNull()
        }
    }
    Box(Modifier.size(46.dp)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
}
