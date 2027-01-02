package com.paperpig.maimaidata.shared.tts

import com.paperpig.maimaidata.shared.songdetail.TtsPlaybackState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TtsPlaybackTest {

    private class FakeTtsPlayer : SongTitleTtsPlayer {
        var synthesizeHandler: suspend (String) -> String = { "/cache/$it.mp3" }
        var lastAudioSource: String? = null
        var onStarted: (() -> Unit)? = null
        var onCompleted: (() -> Unit)? = null
        var onError: ((Throwable?) -> Unit)? = null
        var stopCount = 0
        var releaseCount = 0
        var synthesizeCount = 0
        var playCount = 0

        override suspend fun synthesize(content: String): String {
            synthesizeCount++
            return synthesizeHandler(content)
        }

        override fun play(
            audioSource: String,
            onStarted: () -> Unit,
            onCompleted: () -> Unit,
            onError: (Throwable?) -> Unit
        ) {
            playCount++
            lastAudioSource = audioSource
            this.onStarted = onStarted
            this.onCompleted = onCompleted
            this.onError = onError
        }

        override fun stop() {
            stopCount++
        }

        override fun release() {
            releaseCount++
        }
    }

    // ================= 规则测试 =================

    @Test
    fun resolveReadingText_handlesBlankAndNonBlank() {
        assertNull(TtsRules.resolveReadingText(""))
        assertNull(TtsRules.resolveReadingText("   \t\n "))
        assertEquals("テスト曲", TtsRules.resolveReadingText("テスト曲"))
        assertEquals("  padded  ", TtsRules.resolveReadingText("  padded  "))
    }

    @Test
    fun buildCacheKeyMaterial_joinsVoiceAndContentWithNewline() {
        assertEquals(
            "ja-JP-NanamiNeural\nテスト",
            TtsRules.buildCacheKeyMaterial("ja-JP-NanamiNeural", "テスト")
        )
    }

    @Test
    fun escapeSsmlContent_escapesEntitiesAndControlChars() {
        val raw = "A\u0000B<C>&\"D\"'E'\u001FF"
        assertEquals("A B&lt;C&gt;&amp;&quot;D&quot;&apos;E&apos; F", TtsRules.escapeSsmlContent(raw))

        assertFailsWith<IllegalArgumentException> {
            TtsRules.escapeSsmlContent("   ")
        }
        assertFailsWith<IllegalArgumentException> {
            TtsRules.escapeSsmlContent("\u0001\u0008\u000B\u001F")
        }
    }

    @Test
    fun buildAudioConfigPayload_and_buildSsml_matchExpectedFormat() {
        val config = TtsRules.buildAudioConfigPayload()
        assertEquals(
            "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":" +
                "{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"true\"}," +
                "\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}\n",
            config
        )

        val ssml = TtsRules.buildSsml("ja-JP", "ja-JP-NanamiNeural", "A&amp;B")
        assertEquals(
            "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='ja-JP'>" +
                "<voice name='ja-JP-NanamiNeural'><prosody pitch='+0Hz' rate='+0%' volume='+0%'>" +
                "A&amp;B</prosody></voice></speak>",
            ssml
        )
    }

    @Test
    fun retryPolicy_and_clockSyncRule() {
        assertTrue(TtsRules.shouldForceClockSync(403))
        assertFalse(TtsRules.shouldForceClockSync(404))
        assertFalse(TtsRules.shouldForceClockSync(500))

        assertEquals(300L, TtsRules.retryDelayMs(0))
        assertEquals(300L, TtsRules.retryDelayMs(1))
        assertEquals(700L, TtsRules.retryDelayMs(2))
        assertEquals(700L, TtsRules.retryDelayMs(99))
    }

    // ================= 状态机测试 =================

    @Test
    fun togglePlay_ignoresBlankReading() = runTest {
        val player = FakeTtsPlayer()
        val coordinator = TtsPlaybackCoordinator(player)

        coordinator.togglePlay(this, "   ") { error ->
            throw AssertionError("Unexpected failure: $error")
        }
        runCurrent()

        assertEquals(TtsPlaybackUiState(TtsPlaybackState.IDLE, null), coordinator.uiState.value)
        assertEquals(0, player.synthesizeCount)
        assertEquals(0, player.playCount)
    }

    @Test
    fun togglePlay_runsFullLifecycleAndPreservesPopupOnComplete() = runTest {
        val player = FakeTtsPlayer()
        val gate = CompletableDeferred<String>()
        player.synthesizeHandler = { gate.await() }
        val coordinator = TtsPlaybackCoordinator(player)

        coordinator.togglePlay(this, "テスト") {}
        assertEquals(TtsPlaybackState.LOADING, coordinator.uiState.value.playbackState)
        assertEquals("テスト", coordinator.uiState.value.readingPopupText)

        gate.complete("/cache/test.mp3")
        runCurrent()
        assertEquals("/cache/test.mp3", player.lastAudioSource)
        assertEquals(TtsPlaybackState.LOADING, coordinator.uiState.value.playbackState)

        player.onStarted?.invoke()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)

        player.onCompleted?.invoke()
        assertEquals(TtsPlaybackState.IDLE, coordinator.uiState.value.playbackState)
        assertEquals("テスト", coordinator.uiState.value.readingPopupText)
    }

    @Test
    fun togglePlay_cancelsLoadingAndStopsPlaying() = runTest {
        val player = FakeTtsPlayer()
        val gate = CompletableDeferred<String>()
        player.synthesizeHandler = { gate.await() }
        val coordinator = TtsPlaybackCoordinator(player)

        // LOADING 期间再次点击 -> 取消并回到 IDLE，且清弹窗
        coordinator.togglePlay(this, "曲A") {}
        runCurrent()
        assertEquals(TtsPlaybackState.LOADING, coordinator.uiState.value.playbackState)

        coordinator.togglePlay(this, "曲A") {}
        assertEquals(TtsPlaybackState.IDLE, coordinator.uiState.value.playbackState)
        assertNull(coordinator.uiState.value.readingPopupText)
        val stopsAfterCancel = player.stopCount
        assertTrue(stopsAfterCancel >= 2)

        // 旧合成请求完成也不应触发播放
        gate.complete("/cache/stale.mp3")
        runCurrent()
        assertEquals(0, player.playCount)

        // PLAYING 期间再次点击 -> 停止
        player.synthesizeHandler = { "/cache/b.mp3" }
        coordinator.togglePlay(this, "曲B") {}
        runCurrent()
        player.onStarted?.invoke()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)

        coordinator.togglePlay(this, "曲B") {}
        assertEquals(TtsPlaybackState.IDLE, coordinator.uiState.value.playbackState)
        assertNull(coordinator.uiState.value.readingPopupText)
    }

    @Test
    fun dismissPopup_doesNotInterruptPlayback() = runTest {
        val player = FakeTtsPlayer()
        val coordinator = TtsPlaybackCoordinator(player)

        coordinator.togglePlay(this, "曲名") {}
        runCurrent()
        player.onStarted?.invoke()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)
        assertEquals("曲名", coordinator.uiState.value.readingPopupText)

        coordinator.dismissPopup()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)
        assertNull(coordinator.uiState.value.readingPopupText)
    }

    @Test
    fun synthesisAndPlaybackFailures_resetStateAndNotify() = runTest {
        val player = FakeTtsPlayer()
        val failures = mutableListOf<Throwable?>()
        val coordinator = TtsPlaybackCoordinator(player)

        // 合成失败
        player.synthesizeHandler = { throw IllegalStateException("network down") }
        coordinator.togglePlay(this, "失败曲") { failures.add(it) }
        runCurrent()
        assertEquals(TtsPlaybackState.IDLE, coordinator.uiState.value.playbackState)
        assertEquals(1, failures.size)
        assertEquals("network down", failures.first()?.message)

        // 播放失败
        player.synthesizeHandler = { "/cache/ok.mp3" }
        coordinator.togglePlay(this, "播放失败曲") { failures.add(it) }
        runCurrent()
        player.onError?.invoke(IllegalStateException("decode failed"))
        assertEquals(TtsPlaybackState.IDLE, coordinator.uiState.value.playbackState)
        assertEquals(2, failures.size)
        assertEquals("decode failed", failures.last()?.message)
    }

    @Test
    fun stalePlayerCallbacks_areIgnoredAfterStopAndRestart() = runTest {
        val player = FakeTtsPlayer()
        val failures = mutableListOf<Throwable?>()
        val coordinator = TtsPlaybackCoordinator(player)

        coordinator.togglePlay(this, "旧曲") { failures.add(it) }
        runCurrent()
        val staleStarted = player.onStarted
        val staleCompleted = player.onCompleted
        val staleError = player.onError

        coordinator.stop()
        coordinator.togglePlay(this, "新曲") { failures.add(it) }
        runCurrent()
        assertEquals(TtsPlaybackState.LOADING, coordinator.uiState.value.playbackState)

        staleStarted?.invoke()
        assertEquals(TtsPlaybackState.LOADING, coordinator.uiState.value.playbackState)

        player.onStarted?.invoke()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)

        staleCompleted?.invoke()
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)

        staleError?.invoke(IllegalStateException("stale error"))
        assertEquals(TtsPlaybackState.PLAYING, coordinator.uiState.value.playbackState)
        assertTrue(failures.isEmpty())
    }

    @Test
    fun release_stopsAndReleasesPlayer() = runTest {
        val player = FakeTtsPlayer()
        val coordinator = TtsPlaybackCoordinator(player)

        coordinator.togglePlay(this, "曲名") {}
        runCurrent()
        coordinator.release()

        assertEquals(TtsPlaybackUiState(TtsPlaybackState.IDLE, null), coordinator.uiState.value)
        assertEquals(1, player.releaseCount)
        assertTrue(player.stopCount >= 2)
    }
}
