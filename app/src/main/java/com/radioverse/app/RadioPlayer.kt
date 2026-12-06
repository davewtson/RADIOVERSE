package com.radioverse.app

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class RadioPlayer(context: Context) {
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    var onError: ((String) -> Unit)? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                onError?.invoke("This station couldn't be played. Try another stream.")
            }
        })
    }

    fun play(station: RadioStation) {
        try {
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(station.streamUrl))
            player.prepare()
            player.playWhenReady = true
        } catch (_: Exception) {
            onError?.invoke("This station has an unsupported or invalid stream.")
        }
    }

    fun toggle() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun release() {
        player.release()
    }
}
