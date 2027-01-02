package com.paperpig.maimaidata.shared.tts

import com.paperpig.maimaidata.shared.songdetail.TtsPlaybackState

/**
 * 曲名 TTS 朗读界面状态。
 */
data class TtsPlaybackUiState(
    val playbackState: TtsPlaybackState = TtsPlaybackState.IDLE,
    val readingPopupText: String? = null
)

/**
 * 平台 TTS 合成与播放能力接口。
 */
interface SongTitleTtsPlayer {
    suspend fun synthesize(content: String): String

    fun play(
        audioSource: String,
        onStarted: () -> Unit,
        onCompleted: () -> Unit,
        onError: (Throwable?) -> Unit
    )

    fun stop()

    fun release()
}
