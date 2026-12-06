package com.radioverse.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import java.util.concurrent.Executor

class RadioPlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build()
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = mediaSession

    override fun onDestroy() {
        mediaSession.release()
        player.release()
        super.onDestroy()
    }
}

class RadioPlayer(context: Context) {
    private var controller: MediaController? = null
    private var pendingStation: RadioStation? = null
    var onError: ((String) -> Unit)? = null

    init {
        val appContext = context.applicationContext
        appContext.startForegroundService(Intent(appContext, RadioPlaybackService::class.java))
        val token = SessionToken(appContext, ComponentName(appContext, RadioPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        onError?.invoke("This station couldn't be played. Try another stream.")
                    }
                })
                pendingStation?.let { play(it) }
                pendingStation = null
            } catch (_: Exception) {
                onError?.invoke("Radio playback couldn't start. Please reopen RADIOVERSE.")
            }
        }, Executor { it.run() })
    }

    fun play(station: RadioStation) {
        val active = controller
        if (active == null) {
            pendingStation = station
            return
        }
        try {
            active.setMediaItem(MediaItem.fromUri(station.streamUrl))
            active.prepare()
            active.playWhenReady = true
        } catch (_: Exception) {
            onError?.invoke("This station has an unsupported or invalid stream.")
        }
    }

    fun toggle() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
    }
}