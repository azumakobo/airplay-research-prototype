package com.example.airplayreceiver.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.PlayerView
import com.example.airplayreceiver.logging.RingLogger

/**
 * ExoPlayer を保持し、再生状態の取得・コールバックを集約する。
 *
 * 設計:
 * - lifecycle は MainActivity 側で onStart/onStop に合わせて attach/release する
 * - 状態が変わるたびに `onStats` を呼ぶ。UI スレッドからの呼び出し前提 (Player のコールバックは
 *   ExoPlayer の Looper、デフォルトはアプリ main thread)
 * - 10 分連続再生テスト (P2-T5) のため repeat mode を ALL に設定
 * - 1080p のスコープのみ。4K/低遅延チューニングは Phase 4 以降
 */
@OptIn(UnstableApi::class)
class PlayerHolder(
    private val context: Context,
    private val logger: RingLogger,
    private val onStats: (PlaybackStats) -> Unit,
    /**
     * Phase 4: 致命的な再生エラー時のフック。
     * MainActivity 側で fallback URL への切替などを実装する。
     * 渡されるのは `ErrorCodeName: message` 形式の文字列。
     */
    private val onError: (String) -> Unit = {},
) {
    private var player: ExoPlayer? = null
    private var stats: PlaybackStats = PlaybackStats()

    fun create(): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val newPlayer = ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            addListener(playerListener)
            addAnalyticsListener(analyticsListener)
        }
        player = newPlayer
        return newPlayer
    }

    fun attachTo(view: PlayerView) {
        view.player = create()
    }

    fun play(uri: String) {
        val p = create()
        logger.i("playback start: $uri")
        p.setMediaItem(MediaItem.fromUri(uri))
        p.prepare()
        p.playWhenReady = true
    }

    fun stop() {
        logger.i("playback stop")
        player?.stop()
    }

    fun release() {
        player?.let {
            logger.i("player released")
            it.removeListener(playerListener)
            it.release()
        }
        player = null
    }

    private fun update(transform: PlaybackStats.() -> PlaybackStats) {
        stats = stats.transform()
        onStats(stats)
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val label = when (playbackState) {
                Player.STATE_IDLE -> "Idle"
                Player.STATE_BUFFERING -> "Buffering"
                Player.STATE_READY -> "Ready"
                Player.STATE_ENDED -> "Ended"
                else -> "Unknown($playbackState)"
            }
            logger.d("playbackState=$label")
            update { copy(state = label) }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                logger.d("isPlaying=true")
                update { copy(state = "Playing") }
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val res = "${videoSize.width}x${videoSize.height}"
            logger.i("videoSize=$res")
            update { copy(inputResolution = res) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val msg = "${error.errorCodeName}: ${error.message}"
            logger.e("playerError: $msg")
            update { copy(state = "Error", lastError = msg) }
            onError(msg)
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long,
        ) {
            val cumulative = stats.droppedFrames + droppedFrames
            // dropped が小さい間はログをスパムしないよう、サンプリングして出す
            if (droppedFrames > 0) logger.w("droppedFrames +$droppedFrames (total=$cumulative)")
            update { copy(droppedFrames = cumulative) }
        }

        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            logger.i("videoDecoder=$decoderName")
            update { copy(decoder = decoderName) }
        }

        override fun onVideoFrameProcessingOffset(
            eventTime: AnalyticsListener.EventTime,
            totalProcessingOffsetUs: Long,
            frameCount: Int,
        ) {
            // フレーム処理オフセットの平均から実効 fps を概算
            if (frameCount > 0) {
                val avgOffsetUs = totalProcessingOffsetUs.toDouble() / frameCount
                // 直接 fps は得られないため、ここでは値を保持せず、Format から取れるときのみ更新
            }
        }
    }

    /**
     * 現在の buffer health を Player から問い合わせる (UI から定期 pull する用途)。
     */
    fun pollBufferHealth(): Long? {
        val p = player ?: return null
        val pos = p.currentPosition
        val buffered = p.bufferedPosition
        return if (buffered > pos) buffered - pos else 0L
    }

    /**
     * 現在のフォーマットから fps を取得 (取れなければ null)。
     */
    fun pollFrameRate(): Float? {
        val format = player?.videoFormat ?: return null
        val rate = format.frameRate
        return if (rate > 0) rate else null
    }

    fun pushPolledStats() {
        update {
            copy(
                bufferHealthMs = pollBufferHealth(),
                frameRate = pollFrameRate() ?: frameRate,
            )
        }
    }
}
