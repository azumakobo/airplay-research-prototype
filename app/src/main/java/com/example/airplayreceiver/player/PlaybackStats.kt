package com.example.airplayreceiver.player

/**
 * 再生中に画面に表示する数値のスナップショット。
 *
 * test_plan.md §P2-T4 が要求する項目:
 * - 入力解像度
 * - デコード方式
 * - フレームレート
 * - dropped frames
 * - buffer health
 * - playback state
 * - error log
 *
 * すべて Phase 2 のスコープ。Phase 4 以降で遅延・LowLatency 対応情報を追加する。
 */
data class PlaybackStats(
    val state: String = "Idle",
    val inputResolution: String? = null,   // 例: "1920x1080"
    val decoder: String? = null,           // 例: "video/avc (h/w)" — Media3 から取得できた時のみ
    val frameRate: Float? = null,          // VideoSize.pixelWidthHeightRatio とは別、表示 fps
    val droppedFrames: Int = 0,
    val bufferHealthMs: Long? = null,
    val lastError: String? = null,
) {
    fun resolutionOrDash(): String = inputResolution ?: "—"
    fun decoderOrDash(): String = decoder ?: "—"
    fun frameRateOrDash(): String = frameRate?.let { String.format("%.2f fps", it) } ?: "—"
    fun droppedDisplay(): String = droppedFrames.toString()
    fun bufferDisplay(): String = bufferHealthMs?.let { "${it} ms" } ?: "—"
    fun errorOrDash(): String = lastError ?: "—"
}
