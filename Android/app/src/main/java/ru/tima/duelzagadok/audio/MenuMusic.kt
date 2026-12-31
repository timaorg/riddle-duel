package ru.tima.duelzagadok.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import ru.tima.duelzagadok.R

/** Музыка меню: raw/piano.mp3, громкость 0.16, зацикливание (как в веб-версии). */
class MenuMusic(private val context: Context) {
    private var player: MediaPlayer? = null
    private var wantsPlay = false
    private var volume = 0.16f

    fun play() {
        wantsPlay = true
        if (player == null) {
            player = MediaPlayer.create(context, R.raw.piano)?.apply {
                isLooping = true
                setVolume(volume, volume)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
            }
        }
        val p = player ?: return
        if (!p.isPlaying) {
            runCatching { p.start() }
        }
    }

    fun pause() {
        wantsPlay = false
        val p = player ?: return
        if (p.isPlaying) runCatching { p.pause() }
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        player?.setVolume(volume, volume)
    }

    fun release() {
        player?.release()
        player = null
    }
}
