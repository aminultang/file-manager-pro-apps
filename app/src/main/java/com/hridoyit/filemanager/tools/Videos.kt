@file:androidx.annotation.OptIn(UnstableApi::class)

package com.hridoyit.filemanager.tools

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.hridoyit.filemanager.R
import com.hridoyit.filemanager.data.CancelledException
import com.hridoyit.filemanager.data.Control
import com.hridoyit.filemanager.data.FileKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

data class VideoInfo(val width: Int, val height: Int, val duration: Long, val hasAudio: Boolean)

data class VideoEdit(
    val from: Long,
    val to: Long,
    /** Clockwise. */
    val turn: Int = 0,
    val mute: Boolean = false,
    val sound: File? = null,
    /** Height of the picture's short side, or 0 to keep it. */
    val shortSide: Int = 0,
)

object Videos {

    fun info(file: File): VideoInfo = try {
        val reader = MediaMetadataRetriever()
        try {
            reader.setDataSource(file.path)
            fun number(key: Int) = reader.extractMetadata(key)?.toLongOrNull() ?: 0
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).toInt()
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).toInt()
            val turned = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0L
            VideoInfo(
                width = if (turned) height else width,
                height = if (turned) width else height,
                duration = number(MediaMetadataRetriever.METADATA_KEY_DURATION),
                hasAudio = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes",
            )
        } finally {
            reader.release()
        }
    } catch (error: Exception) {
        throw ToolException(R.string.bad_video)
    }

    suspend fun edit(context: Context, file: File, edit: VideoEdit, control: Control, step: (Float) -> Unit): File {
        val info = info(file)
        val item = MediaItem.Builder().setUri(Uri.fromFile(file))
        if (edit.from > 0 || edit.to < info.duration) {
            item.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(edit.from)
                    .setEndPositionMs(edit.to)
                    .build(),
            )
        }
        val effects = ArrayList<Effect>()
        if (edit.turn != 0) {
            effects += ScaleAndRotateTransformation.Builder().setRotationDegrees(-edit.turn.toFloat()).build()
        }
        if (edit.shortSide > 0) {
            val turned = edit.turn % 180 != 0
            val (width, height) = Plans.fitShortSide(
                if (turned) info.height else info.width,
                if (turned) info.width else info.height,
                edit.shortSide,
            )
            effects += Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
        }
        val video = EditedMediaItem.Builder(item.build())
            .setRemoveAudio(edit.mute || edit.sound != null)
            .setEffects(Effects(emptyList(), effects))
            .build()
        val sequences = arrayListOf(EditedMediaItemSequence.Builder(video).build())
        if (edit.sound != null) {
            val sound = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(edit.sound))).setRemoveVideo(true).build()
            // Repeats a short song, and stops with the video.
            sequences += EditedMediaItemSequence.Builder(sound).setIsLooping(true).build()
        }
        val bitrate = when (edit.shortSide) {
            0 -> 0
            in 1..480 -> 1_000_000
            else -> 2_200_000
        }
        return export(context, Composition.Builder(sequences), "${file.nameWithoutExtension} edited.mp4", bitrate, control, step)
    }

    /** One after the other, all in the shape of the first one. */
    suspend fun join(context: Context, files: List<File>, control: Control, step: (Float) -> Unit): File {
        val first = info(files.first())
        val (width, height) = Plans.fitShortSide(first.width, first.height, 1080)
        val shape = Presentation.createForWidthAndHeight(width, height, Presentation.LAYOUT_SCALE_TO_FIT)
        val items = files.map {
            EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(it))).setEffects(Effects(emptyList(), listOf(shape))).build()
        }
        val sequence = EditedMediaItemSequence.Builder(items)
        if (files.any { info(it).hasAudio }) sequence.experimentalSetForceAudioTrack(true)
        return export(context, Composition.Builder(sequence.build()), "Joined ${Made.stamp()}.mp4", 0, control, step)
    }

    suspend fun audio(context: Context, file: File, control: Control, step: (Float) -> Unit): File {
        if (!info(file).hasAudio) throw ToolException(R.string.no_sound)
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(file))).setRemoveVideo(true).build()
        val composition = Composition.Builder(EditedMediaItemSequence.Builder(item).build())
        return export(context, composition, "${file.nameWithoutExtension}.m4a", 0, control, step, FileKind.AUDIO)
    }

    private suspend fun export(
        context: Context,
        composition: Composition.Builder,
        name: String,
        bitrate: Int,
        control: Control,
        step: (Float) -> Unit,
        kind: FileKind = FileKind.VIDEO,
    ): File = Made.write(Made.folder(kind), name) { target ->
        // The transformer wants to be started and asked on one thread with a looper.
        withContext(Dispatchers.Main) {
            val done = CompletableDeferred<ExportException?>()
            val transformer = Transformer.Builder(context)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .apply { if (kind == FileKind.VIDEO) setVideoMimeType(MimeTypes.VIDEO_H264) }
                .apply {
                    if (bitrate > 0) {
                        setEncoderFactory(
                            DefaultEncoderFactory.Builder(context)
                                .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build())
                                .build(),
                        )
                    }
                }
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) {
                        done.complete(null)
                    }

                    override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                        done.complete(exception)
                    }
                })
                .build()
            transformer.start(
                composition.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL).build(),
                target.path,
            )
            val progress = ProgressHolder()
            while (!done.isCompleted) {
                if (control.isCancelled()) {
                    transformer.cancel()
                    throw CancelledException()
                }
                if (transformer.getProgress(progress) == Transformer.PROGRESS_STATE_AVAILABLE) step(progress.progress / 100f)
                delay(200)
            }
            done.await()?.let {
                android.util.Log.w("Videos", "export failed", it)
                throw ToolException(R.string.video_failed)
            }
        }
    }
}
