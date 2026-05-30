package com.example.airplayreceiver

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.airplayreceiver.airplay.AirPlayIdentity
import com.example.airplayreceiver.airplay.discovery.AirPlayDiscoveryController
import com.example.airplayreceiver.airplay.server.AirPlayServerController
import com.example.airplayreceiver.airplay.server.InfoPlistBuilder
import com.example.airplayreceiver.codec.CodecProbe
import com.example.airplayreceiver.codec.CodecProbe.toLogLines
import com.example.airplayreceiver.databinding.ActivityMainBinding
import com.example.airplayreceiver.logging.RingLogger
import com.example.airplayreceiver.net.NetworkInfoProvider
import com.example.airplayreceiver.player.PlaybackStats
import com.example.airplayreceiver.player.PlayerHolder
import com.example.airplayreceiver.ui.AppState
import com.example.airplayreceiver.ui.OverlayController

/**
 * Phase 4 のメイン画面。
 *
 * Phase 3 までの機能 (再生 / 状態表示 / overlay / focus / log 圧縮) を維持。
 * Phase 4 で追加:
 * - 起動時に CodecProbe を実行し、UI と logcat に結果を表示
 * - 4K テスト動画 URL を定数化、起動時に 4K → fallback (1080p) の順で再生試行
 * - PlayerError 発生時に fallback URL に自動切替 (1 度のみ)
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var overlay: OverlayController
    private val logger = RingLogger()
    private lateinit var playerHolder: PlayerHolder
    private lateinit var discoveryController: AirPlayDiscoveryController
    private lateinit var serverController: AirPlayServerController
    private lateinit var airplayIdentity: AirPlayIdentity
    private var state: AppState = AppState.IDLE
    private val handler = Handler(Looper.getMainLooper())
    private val pollIntervalMs = 1000L

    private var currentVideoUrl: String = TEST_VIDEO_4K30_URL
    private var fallbackAttempted: Boolean = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            playerHolder.pushPolledStats()
            handler.postDelayed(this, pollIntervalMs)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        overlay = OverlayController(binding.rightContainer)
        playerHolder = PlayerHolder(
            context = this,
            logger = logger,
            onStats = ::renderPlaybackStats,
            onError = ::handlePlayerError,
        )
        airplayIdentity = AirPlayIdentity.create()
        logger.i("airplay identity: name=${airplayIdentity.friendlyName} srcvers=${airplayIdentity.srcvers} features=${airplayIdentity.featuresTxt}")
        discoveryController = AirPlayDiscoveryController(
            context = this,
            identity = airplayIdentity,
            logger = logger,
            onStatusChanged = ::renderDiscoveryStatus,
        )
        serverController = AirPlayServerController(
            identity = airplayIdentity,
            displaySupplier = ::currentDisplay,
            logger = logger,
            onStatusChanged = ::renderServerStatus,
        )

        wireLogView()
        renderState()
        renderStaticInfo()
        renderNetwork()
        runCodecProbe()

        logger.i("MainActivity started (Phase 5)")
        logger.i("keys: MENU=overlay, LEFT/RIGHT=detail<->log focus")
    }

    override fun onStart() {
        super.onStart()
        playerHolder.attachTo(binding.playerView)
        fallbackAttempted = false
        currentVideoUrl = TEST_VIDEO_4K30_URL
        playerHolder.play(currentVideoUrl)
        setState(AppState.PLAYING)
        handler.post(pollRunnable)

        // Phase 5: mDNS 広告 + TCP listener を起動
        serverController.start(AirPlayDiscoveryController.DEFAULT_AIRPLAY_PORT)
        discoveryController.start(AirPlayDiscoveryController.DEFAULT_AIRPLAY_PORT)
    }

    override fun onStop() {
        handler.removeCallbacks(pollRunnable)
        // Phase 5: discovery と server を安全に停止
        try { discoveryController.stop() } catch (t: Throwable) { logger.w("discovery.stop threw: ${t.message}") }
        try { serverController.stop() } catch (t: Throwable) { logger.w("server.stop threw: ${t.message}") }
        playerHolder.release()
        super.onStop()
    }

    /**
     * リモコンキーの処理 (Phase 3 後追補と同一)。
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MENU -> {
                val visible = overlay.toggle()
                logger.i("overlay: ${if (visible) "ON" else "OFF"}")
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (binding.detailScroll.isFocused) {
                    binding.logPanel.requestFocus()
                    logger.d("focus -> log_panel")
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (binding.logPanel.isFocused) {
                    binding.detailScroll.requestFocus()
                    logger.d("focus -> detail_scroll")
                    true
                } else {
                    super.onKeyDown(keyCode, event)
                }
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun wireLogView() {
        logger.addListener { snapshot ->
            runOnUiThread {
                binding.logText.text = snapshot
                binding.logScroll.post {
                    binding.logScroll.fullScroll(android.view.View.FOCUS_DOWN)
                }
            }
        }
    }

    private fun renderState() {
        binding.valueState.setText(state.labelRes)
        binding.valueState.setTextColor(ContextCompat.getColor(this, state.colorRes))
    }

    private fun renderStaticInfo() {
        val dm: DisplayMetrics = resources.displayMetrics
        val fontScale = resources.configuration.fontScale

        binding.valueResolution.text = "${dm.widthPixels} × ${dm.heightPixels} px"
        binding.valueDensity.text = buildString {
            append(dm.densityDpi)
            append(" dpi (density=")
            append(formatFloat(dm.density))
            append(", fontScale=")
            append(formatFloat(fontScale))
            append(")")
        }
        binding.valueDevice.text =
            "${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})"

        logger.d("resolution=${dm.widthPixels}x${dm.heightPixels} densityDpi=${dm.densityDpi} fontScale=$fontScale")
        logger.d("device=${Build.MANUFACTURER} ${Build.MODEL} api=${Build.VERSION.SDK_INT}")
    }

    private fun renderNetwork() {
        val snap = NetworkInfoProvider.current(this)
        binding.valueIp.text = snap.display()
        logger.d("network=${snap.display()}")
    }

    /**
     * 起動時に 1 回だけ CodecProbe を実行し、結果を UI と log に反映する。
     * 例外は CodecProbe 側で吸収済みだが、念のため try/catch で囲む。
     */
    private fun runCodecProbe() {
        val summary = try {
            CodecProbe.probe()
        } catch (t: Throwable) {
            logger.e("CodecProbe top-level error: ${t.message}")
            null
        }
        if (summary == null) {
            // フォールバック: 全 Unknown
            binding.valueAvc4k30.text = getString(R.string.value_unknown)
            binding.valueHevc4k30.text = getString(R.string.value_unknown)
            binding.valueAvc4k60.text = getString(R.string.value_unknown)
            binding.valueHevc4k60.text = getString(R.string.value_unknown)
            binding.valueLowLatency.text = getString(R.string.value_unknown)
            binding.valueSelectedDecoder.text = getString(R.string.value_none)
            return
        }
        binding.valueAvc4k30.text = triLabel(summary.avc4k30)
        binding.valueHevc4k30.text = triLabel(summary.hevc4k30)
        binding.valueAvc4k60.text = triLabel(summary.avc4k60)
        binding.valueHevc4k60.text = triLabel(summary.hevc4k60)
        binding.valueLowLatency.text = triLabel(summary.lowLatency)
        binding.valueSelectedDecoder.text = buildString {
            append("AVC=").append(summary.selectedAvc ?: "—")
            append(" / HEVC=").append(summary.selectedHevc ?: "—")
        }
        // ログには詳細を出す
        summary.toLogLines().forEach { logger.i(it) }
    }

    private fun triLabel(tri: CodecProbe.Tri): String = when (tri) {
        CodecProbe.Tri.SUPPORTED -> getString(R.string.value_supported)
        CodecProbe.Tri.NOT_SUPPORTED -> getString(R.string.value_not_supported)
        CodecProbe.Tri.UNKNOWN -> getString(R.string.value_unknown)
    }

    private fun renderDiscoveryStatus(status: AirPlayDiscoveryController.Status) {
        runOnUiThread {
            val labelRes = when (status) {
                AirPlayDiscoveryController.Status.IDLE -> R.string.discovery_idle
                AirPlayDiscoveryController.Status.REGISTERING -> R.string.discovery_registering
                AirPlayDiscoveryController.Status.ADVERTISING -> R.string.discovery_advertising
                AirPlayDiscoveryController.Status.UNREGISTERING -> R.string.discovery_unregistering
                AirPlayDiscoveryController.Status.ERROR -> R.string.discovery_error
            }
            binding.valueDiscoveryStatus.setText(labelRes)
            // ADVERTISING になったタイミングで service name を logger / UI から取得
            // (NsdManager の listener が serviceName を返した時点で onServiceRegistered ログに出ている。
            //  UI には簡便のため固定 prefix のみを出す。)
            if (status == AirPlayDiscoveryController.Status.ADVERTISING) {
                binding.valueAdvertisedName.text = "AirPlayLikeReceiver-* on tcp/${AirPlayDiscoveryController.DEFAULT_AIRPLAY_PORT}"
            }
        }
    }

    private fun renderServerStatus(status: AirPlayServerController.Status) {
        runOnUiThread {
            val labelRes = when (status) {
                AirPlayServerController.Status.IDLE -> R.string.server_idle
                AirPlayServerController.Status.LISTENING -> R.string.server_listening
                AirPlayServerController.Status.CONNECTION_RECEIVED -> R.string.server_connection
                AirPlayServerController.Status.ERROR -> R.string.server_error
            }
            binding.valueServerStatus.setText(labelRes)
        }
    }

    private fun renderPlaybackStats(stats: PlaybackStats) {
        runOnUiThread {
            val mapped = when (stats.state) {
                "Idle" -> AppState.IDLE
                "Buffering" -> AppState.WAITING
                "Ready", "Playing" -> AppState.PLAYING
                "Ended" -> AppState.IDLE
                "Error" -> AppState.ERROR
                else -> AppState.PLAYING
            }
            if (mapped != state) setState(mapped)

            binding.valuePlayResolution.text = stats.resolutionOrDash()
            binding.valueDecoder.text = stats.decoderOrDash()
            binding.valueFramerate.text = stats.frameRateOrDash()
            binding.valueDropped.text = stats.droppedDisplay()
            binding.valueBuffer.text = stats.bufferDisplay()
        }
    }

    /**
     * Player の致命的エラー時、1 度だけ fallback URL に切替える。
     *
     * - 4K → 1080p fallback で「URL 不通」「コーデック非対応」を吸収
     * - 2 度目以降のエラーは fallback しない (無限ループ防止)
     */
    private fun handlePlayerError(error: String) {
        logger.w("handlePlayerError: $error")
        if (fallbackAttempted) {
            logger.e("fallback already attempted; remain in error state")
            return
        }
        if (currentVideoUrl == FALLBACK_VIDEO_URL) {
            logger.e("error on fallback URL; nothing else to try")
            return
        }
        fallbackAttempted = true
        currentVideoUrl = FALLBACK_VIDEO_URL
        logger.i("fallback -> $currentVideoUrl")
        runOnUiThread {
            playerHolder.play(currentVideoUrl)
        }
    }

    /**
     * GET /info 応答の displays フィールドに入れる値。
     * AirPlayServerController から非 UI スレッドで呼ばれる前提。
     */
    private fun currentDisplay(): InfoPlistBuilder.Display {
        val dm: DisplayMetrics = resources.displayMetrics
        val refreshHz = try {
            val r = windowManager.defaultDisplay.refreshRate
            if (r.isFinite() && r > 0) r.toInt() else 60
        } catch (t: Throwable) {
            60
        }
        return InfoPlistBuilder.Display(
            widthPixels = dm.widthPixels,
            heightPixels = dm.heightPixels,
            refreshRateHz = refreshHz,
        )
    }

    private fun formatFloat(v: Float): String = String.format("%.2f", v)

    private fun setState(next: AppState) {
        if (state == next) return
        logger.i("appState: ${state.name} -> ${next.name}")
        state = next
        renderState()
    }

    companion object {
        /**
         * Phase 4 のテスト動画 URL 定数。
         *
         * 切替時の選定基準:
         * - DRM なし / 信頼できる提供元 / 再生試行に耐える sizes (~数十 MB の最初のチャンクで判定可能)
         * - URL は 2026-05 時点で curl HEAD で 200 を返したもののみ
         */

        /** 1080p H.264. Phase 2/3 から継続使用 (Sintel trailer, 14.6 MB, Cloudflare 経由)。 */
        const val TEST_VIDEO_1080P_URL =
            "https://download.blender.org/durian/trailer/sintel_trailer-1080p.mp4"

        /**
         * 4K H.264。Blender Foundation の Tears of Steel 4K オリジナル (12 分本編, 6.7 GB, MOV)。
         *
         * URL 選定の経緯 (2026-05 時点):
         * - `ToS-4k-1920.mov` (704 MB) はファイル名が紛らわしいが実体は 1920x800 (cinematic 1080p)
         * - `tearsofsteel_4k.mov` (6.7 GB) が真の 4K オリジナル
         * - その他の Cloud Storage / test-videos.co.uk 系の 4K サンプルは 2026-05 時点で軒並み 404/403
         *
         * ExoPlayer は HTTP Range Request でストリーミング再生するため、再生開始までの DL は
         * 最初の数十 MB 程度。長尺だが Phase 4 では「再生開始可否」と「videoSize」の確認が目的。
         * エラー時は onPlayerError → fallback URL (1080p) に自動切替する (handlePlayerError 参照)。
         */
        const val TEST_VIDEO_4K30_URL =
            "https://download.blender.org/demo/movies/ToS/tearsofsteel_4k.mov"

        /**
         * 4K 試行で失敗した時の fallback。1080p と同一。
         */
        const val FALLBACK_VIDEO_URL = TEST_VIDEO_1080P_URL
    }
}
