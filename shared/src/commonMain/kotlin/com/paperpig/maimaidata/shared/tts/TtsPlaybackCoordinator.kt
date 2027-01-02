package com.paperpig.maimaidata.shared.tts

import com.paperpig.maimaidata.shared.songdetail.TtsPlaybackState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 曲名 TTS 朗读状态机协调器：防止并发请求或延迟回调覆盖最新状态。
 */
class TtsPlaybackCoordinator(
    private val player: SongTitleTtsPlayer
) {
    private val _uiState = MutableStateFlow(TtsPlaybackUiState())
    val uiState: StateFlow<TtsPlaybackUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var sessionId: Long = 0L

    fun togglePlay(
        scope: CoroutineScope,
        content: String,
        onPlaybackFailed: (Throwable?) -> Unit
    ) {
        if (_uiState.value.playbackState != TtsPlaybackState.IDLE) {
            stop()
            return
        }
        val resolved = TtsRules.resolveReadingText(content) ?: return

        activeJob?.cancel()
        player.stop()
        val currentSession = ++sessionId
        _uiState.value = TtsPlaybackUiState(
            playbackState = TtsPlaybackState.LOADING,
            readingPopupText = resolved
        )

        activeJob = scope.launch {
            try {
                val audioSource = player.synthesize(resolved)
                if (currentSession != sessionId) return@launch
                player.play(
                    audioSource = audioSource,
                    onStarted = {
                        if (currentSession == sessionId) {
                            _uiState.update { it.copy(playbackState = TtsPlaybackState.PLAYING) }
                        }
                    },
                    onCompleted = {
                        if (currentSession == sessionId) {
                            _uiState.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                        }
                    },
                    onError = { error ->
                        if (currentSession == sessionId) {
                            _uiState.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                            onPlaybackFailed(error)
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentSession == sessionId) {
                    player.stop()
                    _uiState.update { it.copy(playbackState = TtsPlaybackState.IDLE) }
                    onPlaybackFailed(e)
                }
            }
        }
    }

    fun stop() {
        sessionId++
        activeJob?.cancel()
        activeJob = null
        player.stop()
        _uiState.value = TtsPlaybackUiState(
            playbackState = TtsPlaybackState.IDLE,
            readingPopupText = null
        )
    }

    fun dismissPopup() {
        _uiState.update { it.copy(readingPopupText = null) }
    }

    fun release() {
        stop()
        player.release()
    }
}
