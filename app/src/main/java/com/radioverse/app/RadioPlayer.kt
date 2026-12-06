package com.radioverse.app
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
class RadioPlayer(context:Context){ private val player=ExoPlayer.Builder(context).build(); fun play(station:RadioStation){player.setMediaItem(MediaItem.fromUri(station.streamUrl));player.prepare();player.play()}; fun toggle(){if(player.isPlaying)player.pause() else player.play()}; fun release(){player.release()} }
