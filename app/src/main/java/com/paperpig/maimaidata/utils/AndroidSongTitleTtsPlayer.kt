package com.paperpig.maimaidata.utils

import android.media.MediaPlayer
import android.util.Log
import com.paperpig.maimaidata.shared.tts.SongTitleTtsPlayer

/**
 * Android 端曲名 TTS 合成与播放实现，底层复用 [TtsManager] 与 [MediaPlayer]。
 */
class AndroidSongTitleTtsPlayer : SongTitleTtsPlayer {
    private val mediaPlayer = MediaPlayer()

    override suspend fun synthesize(content: String): String {
        return TtsManager.transTTS(content)
    }

    override fun play(
        audioSource: String,
        onStarted: () -> Unit,
        onCompleted: () -> Unit,
        onError: (Throwable?) -> Unit
    ) {
        clearListeners()
        mediaPlayer.reset()
        mediaPlayer.setOnPreparedListener { player ->
            player.start()
            onStarted()
        }
        mediaPlayer.setOnCompletionListener {
            onCompleted()
        }
        mediaPlayer.setOnErrorListener { player, what, extra ->
            Log.e("TTS", "Audio playback failed: $what, $extra")
            clearListeners()
            player.reset()
            onError(IllegalStateException("Audio playback failed: $what, $extra"))
            true
        }
        mediaPlayer.setDataSource(audioSource)
        mediaPlayer.prepareAsync()
    }

    override fun stop() {
        clearListeners()
        mediaPlayer.reset()
    }

    override fun release() {
        clearListeners()
        mediaPlayer.release()
    }

    private fun clearListeners() {
        mediaPlayer.setOnPreparedListener(null)
        mediaPlayer.setOnCompletionListener(null)
        mediaPlayer.setOnErrorListener(null)
    }
}
