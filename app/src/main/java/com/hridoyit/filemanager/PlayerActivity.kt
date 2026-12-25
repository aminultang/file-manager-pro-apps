@file:androidx.annotation.OptIn(UnstableApi::class)

package com.hridoyit.filemanager

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.hridoyit.filemanager.data.Prefs

/** Plays videos upright; the screen turns only when the user presses the full screen button. Also shows the music player. */
class PlayerActivity : ComponentActivity() {
    private lateinit var view: PlayerView
    private lateinit var title: TextView
    private var video: ExoPlayer? = null
    private var music: ListenableFuture<MediaController>? = null

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) = showTitle(item)

        override fun onPlayerError(error: PlaybackException) {
            Toast.makeText(this@PlayerActivity, R.string.cannot_play, Toast.LENGTH_LONG).show()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Prefs.localized(newBase))
    }

    override fun onCreate(state: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(state)
        requestedOrientation = state?.getInt(TURNED) ?: ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        view = PlayerView(this)
        title = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 17f
            typeface = ResourcesCompat.getFont(context, R.font.anek_bangla_semibold)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.MIDDLE
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(view)
            addView(title, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val gap = (16 * resources.displayMetrics.density).toInt()
            title.setPadding(gap + bars.left, gap + bars.top, gap + bars.right, gap)
            view.setPadding(bars.left, 0, bars.right, bars.bottom)
            insets
        }
        setContentView(frame)
        showBars(resources.configuration)
        if (intent.getBooleanExtra(AUDIO, false)) startMusic(state == null) else startVideo(state)
    }

    private fun items(): List<MediaItem> {
        val names = intent.getStringArrayListExtra(NAMES).orEmpty()
        return intent.getStringArrayListExtra(URIS).orEmpty().mapIndexed { index, uri ->
            MediaItem.Builder()
                .setUri(uri)
                .setMediaId(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(names.getOrNull(index)).build())
                .build()
        }
    }

    private fun startVideo(state: Bundle?) {
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        video = player
        view.keepScreenOn = true
        view.setFullscreenButtonClickListener { full ->
            requestedOrientation =
                if (full) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { title.visibility = it })
        player.addListener(listener)
        player.setMediaItems(items(), state?.getInt(INDEX) ?: intent.getIntExtra(START, 0), state?.getLong(POSITION) ?: 0)
        player.prepare()
        player.play()
        view.player = player
        showTitle(player.currentMediaItem)
    }

    private fun startMusic(fresh: Boolean) {
        view.controllerShowTimeoutMs = 0
        view.controllerHideOnTouch = false
        view.defaultArtwork = ResourcesCompat.getDrawable(resources, R.drawable.il_audio, theme)
        view.artworkDisplayMode = PlayerView.ARTWORK_DISPLAY_MODE_FIT
        val token = SessionToken(this, ComponentName(this, MusicService::class.java))
        music = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({
                val player = runCatching { future.get() }.getOrNull() ?: return@addListener
                player.addListener(listener)
                if (fresh) {
                    player.setMediaItems(items(), intent.getIntExtra(START, 0), 0)
                    player.prepare()
                    player.play()
                }
                view.player = player
                view.showController()
                showTitle(player.currentMediaItem)
            }, mainExecutor)
        }
    }

    private fun showTitle(item: MediaItem?) {
        title.text = item?.mediaMetadata?.title
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        showBars(newConfig)
    }

    private fun showBars(config: Configuration) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) bars.hide(WindowInsetsCompat.Type.systemBars())
        else bars.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt(TURNED, requestedOrientation)
        video?.let {
            out.putInt(INDEX, it.currentMediaItemIndex)
            out.putLong(POSITION, it.currentPosition)
        }
    }

    override fun onStop() {
        super.onStop()
        video?.pause()
    }

    override fun onDestroy() {
        view.player = null
        video?.release()
        music?.let(MediaController::releaseFuture)
        super.onDestroy()
    }

    companion object {
        private const val AUDIO = "audio"
        private const val URIS = "uris"
        private const val NAMES = "names"
        private const val START = "start"
        private const val TURNED = "turned"
        private const val INDEX = "index"
        private const val POSITION = "position"

        /** [files] are addresses with their names; playing starts at [start] and goes on with the next ones. */
        fun open(context: Context, files: List<Pair<Uri, String>>, start: Int, audio: Boolean) {
            // A very long list does not fit into one message to the new screen.
            val from = (start - 100).coerceAtLeast(0)
            val part = files.drop(from).take(400)
            context.startActivity(
                Intent(context, PlayerActivity::class.java)
                    .putExtra(AUDIO, audio)
                    .putStringArrayListExtra(URIS, ArrayList(part.map { it.first.toString() }))
                    .putStringArrayListExtra(NAMES, ArrayList(part.map { it.second }))
                    .putExtra(START, start - from),
            )
        }
    }
}

/** Keeps music playing with the screen off, with buttons in the notifications. */
class MusicService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    items: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> {
                    // Only this app may name files to play.
                    if (controller.packageName != packageName) return Futures.immediateFailedFuture(SecurityException())
                    return Futures.immediateFuture(items.map { it.buildUpon().setUri(it.mediaId).build() }.toMutableList())
                }
            })
            .build()
    }

    override fun onGetSession(controller: MediaSession.ControllerInfo): MediaSession? =
        session.takeIf { controller.isTrusted || controller.packageName == packageName }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
