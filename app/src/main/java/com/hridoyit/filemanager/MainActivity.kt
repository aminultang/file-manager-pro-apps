package com.hridoyit.filemanager

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.hridoyit.filemanager.data.Prefs
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.data.StorageSummary
import com.hridoyit.filemanager.ui.ComingScreen
import com.hridoyit.filemanager.ui.FileManagerTheme
import com.hridoyit.filemanager.ui.HomeScreen
import com.hridoyit.filemanager.ui.LanguageScreen
import com.hridoyit.filemanager.ui.LineIcon
import com.hridoyit.filemanager.ui.LocalPalette
import com.hridoyit.filemanager.ui.MenuDrawer
import com.hridoyit.filemanager.ui.PageArt
import com.hridoyit.filemanager.ui.PermissionScreen
import com.hridoyit.filemanager.ui.Screen
import com.hridoyit.filemanager.ui.ThemeScreen
import com.hridoyit.filemanager.ui.ToolsScreen
import com.hridoyit.filemanager.ui.isDark
import com.hridoyit.filemanager.ui.paletteOf
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Prefs.localized(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val prefs = Prefs(this)
        val storage = StorageRepo(applicationContext)
        setContent { App(prefs, storage) }
    }

    @Composable
    private fun App(prefs: Prefs, storage: StorageRepo) {
        var theme by remember { mutableStateOf(prefs.theme) }
        var mode by remember { mutableStateOf(prefs.mode) }
        val dark = mode.isDark()

        // The open screens, oldest first. Names, so that they survive a language change.
        var stack by rememberSaveable { mutableStateOf(listOf(Screen.HOME.name)) }
        val current = Screen.valueOf(stack.last())
        var language by remember { mutableStateOf(prefs.language) }
        var skipped by remember { mutableStateOf(prefs.permissionSkipped) }
        var sections by remember { mutableStateOf(prefs.openSections) }

        var hasAccess by remember { mutableStateOf(storage.hasAccess()) }
        var summary by remember { mutableStateOf<StorageSummary?>(null) }
        var refresh by remember { mutableIntStateOf(0) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            hasAccess = storage.hasAccess()
            refresh++
        }
        LaunchedEffect(refresh) { summary = storage.load() }

        val askAccess = rememberAskAccess {
            hasAccess = storage.hasAccess()
            refresh++
        }

        fun back() {
            if (stack.size > 1) stack = stack.dropLast(1)
        }

        fun open(screen: Screen) {
            stack = when (screen) {
                Screen.HOME -> listOf(Screen.HOME.name)
                in Tabs -> listOf(Screen.HOME.name, screen.name)
                else -> stack.filter { it != screen.name } + screen.name
            }
        }

        fun pickLanguage(code: String) {
            prefs.language = code
            language = code
            back()
            recreate()
        }

        val setup = language == null || (!hasAccess && !skipped)
        val lightHeader = language == null || (!setup && current in setOf(Screen.HOME, Screen.LANGUAGE))
        SideEffect {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark && !lightHeader
                isAppearanceLightNavigationBars = !dark
            }
        }

        FileManagerTheme(paletteOf(theme, dark)) {
            Box(Modifier.fillMaxSize()) {
                PageArt(Modifier.matchParentSize())
                when {
                    language == null -> LanguageScreen(null, onBack = null, onPick = ::pickLanguage)
                    setup -> PermissionScreen(
                        onAllow = askAccess,
                        onLater = {
                            prefs.permissionSkipped = true
                            skipped = true
                        },
                    )
                    else -> {
                        BackHandler(enabled = stack.size > 1) { back() }
                        val drawer = rememberDrawerState(DrawerValue.Closed)
                        val scope = rememberCoroutineScope()
                        BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
                        ModalNavigationDrawer(
                            drawerState = drawer,
                            gesturesEnabled = current == Screen.HOME || drawer.isOpen,
                            drawerContent = {
                                MenuDrawer(summary, theme, mode) { screen ->
                                    scope.launch { drawer.close() }
                                    open(screen)
                                }
                            },
                        ) {
                            Column(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                    when (current) {
                                        Screen.HOME -> HomeScreen(
                                            summary = summary,
                                            hasAccess = hasAccess,
                                            onMenu = { scope.launch { drawer.open() } },
                                            onOpen = ::open,
                                            onAskAccess = askAccess,
                                        )
                                        Screen.TOOLS -> ToolsScreen(
                                            openSections = sections,
                                            onToggle = { name ->
                                                sections = if (name in sections) sections - name else sections + name
                                                prefs.openSections = sections
                                            },
                                            onBack = ::back,
                                            onOpen = ::open,
                                        )
                                        Screen.THEME -> ThemeScreen(
                                            theme = theme,
                                            mode = mode,
                                            onTheme = {
                                                theme = it
                                                prefs.theme = it
                                            },
                                            onMode = {
                                                mode = it
                                                prefs.mode = it
                                            },
                                            onBack = ::back,
                                        )
                                        Screen.LANGUAGE -> LanguageScreen(language, onBack = ::back, onPick = ::pickLanguage)
                                        else -> ComingScreen(current, ::back)
                                    }
                                }
                                if (current == Screen.HOME || current in Tabs) TabBar(current, ::open)
                            }
                        }
                    }
                }
            }
        }
    }

    /** Opens the right permission page for this Android version. */
    @Composable
    private fun rememberAskAccess(onDone: () -> Unit): () -> Unit {
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
        return {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val page = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.fromParts("package", packageName, null),
                )
                try {
                    startActivity(page)
                } catch (_: ActivityNotFoundException) {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            } else {
                request.launch(
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                )
            }
        }
    }

    private companion object {
        val Tabs = setOf(Screen.FILES, Screen.CLEANER, Screen.TOOLS)
    }
}

@Composable
private fun TabBar(current: Screen, onOpen: (Screen) -> Unit) {
    val palette = LocalPalette.current
    val tabs = listOf(
        Screen.HOME to R.drawable.ic_home,
        Screen.FILES to R.drawable.ic_folder,
        Screen.CLEANER to R.drawable.ic_clean,
        Screen.TOOLS to R.drawable.ic_tools,
    )
    Column(Modifier.fillMaxWidth().background(palette.nav)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
            tabs.forEach { (screen, icon) ->
                val selected = screen == current
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Tab) { onOpen(screen) }
                        .semantics { this.selected = selected }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .size(56.dp, 30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .then(if (selected) Modifier.background(palette.highlightBrush) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(icon, tint = if (selected) palette.primary else palette.text)
                    }
                    Text(
                        stringResource(screen.title),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
