@file:androidx.annotation.OptIn(UnstableApi::class)

package com.hridoyit.filemanager.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.FileJobs
import com.hridoyit.filemanager.data.FileKind
import com.hridoyit.filemanager.data.StorageRepo
import com.hridoyit.filemanager.tools.VideoEdit
import com.hridoyit.filemanager.tools.VideoInfo
import com.hridoyit.filemanager.tools.Videos
import java.io.File
import java.util.Locale

/** Cut, turn, sound and size of one video, all in one go. */
@Composable
fun VideoOptions(file: File, jobs: FileJobs, storage: StorageRepo, onMade: (List<File>) -> Unit) {
    val context = LocalContext.current
    var info by remember(file) { mutableStateOf<VideoInfo?>(null) }
    var range by remember(file) { mutableStateOf(0f..1f) }
    var turn by remember { mutableIntStateOf(0) }
    var sound by remember { mutableIntStateOf(0) }
    var song by remember { mutableStateOf<File?>(null) }
    var size by remember { mutableIntStateOf(0) }
    var choosing by remember { mutableStateOf(false) }
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(file) { jobs.compute({ found: VideoInfo -> info = found }) { _, _ -> Videos.info(file) } }

    AndroidView(
        { PlayerView(it).apply { this.player = player; setShowNextButton(false); setShowPreviousButton(false) } },
        Modifier.fillMaxWidth().height(230.dp).background(Color.Black),
        update = { it.player = player },
    )
    val length = info?.duration ?: return
    val from = (range.start * length).toLong()
    val to = (range.endInclusive * length).toLong()
    Text(stringResource(R.string.v_cut), fontWeight = FontWeight.Bold)
    RangeSlider(range, {
        val moved = if (it.start != range.start) it.start else it.endInclusive
        range = it
        player.pause()
        player.seekTo((moved * length).toLong())
    })
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(clock(from))
        Text(clock(to))
    }
    Choices(stringResource(R.string.v_turn), listOf("0°", "90°", "180°", "270°"), turn) { turn = it }
    Choices(
        stringResource(R.string.v_sound),
        listOf(stringResource(R.string.v_keep), stringResource(R.string.v_mute), stringResource(R.string.v_replace)),
        sound,
    ) {
        sound = it
        if (it == 2) choosing = true
    }
    if (sound == 2) song?.let { Note(it.name) }
    Choices(stringResource(R.string.v_size), listOf(stringResource(R.string.size_same), "720p", "480p"), size) { size = it }
    val changed = range != 0f..1f || turn != 0 || sound == 1 || song != null || size != 0
    RunButton(R.string.save, changed && to - from >= 500 && (sound != 2 || song != null)) {
        player.pause()
        val edit = VideoEdit(from, to, turn * 90, sound == 1, song.takeIf { sound == 2 }, listOf(0, 720, 480)[size])
        val app = context.applicationContext
        jobs.make(onMade) { control, step -> listOf(Videos.edit(app, file, edit, control, step)) }
    }
    if (choosing) {
        val cancel = {
            choosing = false
            if (song == null) sound = 0
        }
        FullPage(cancel) {
            PickScreen(stringResource(R.string.v_replace), setOf(FileKind.AUDIO), false, storage, cancel) {
                song = it.first()
                choosing = false
            }
        }
    }
}

fun clock(milliseconds: Long): String {
    val seconds = milliseconds / 1000
    val tenth = milliseconds % 1000 / 100
    return if (seconds >= 3600) "%d:%02d:%02d".format(Locale.US, seconds / 3600, seconds / 60 % 60, seconds % 60)
    else "%d:%02d.%d".format(Locale.US, seconds / 60, seconds % 60, tenth)
}
