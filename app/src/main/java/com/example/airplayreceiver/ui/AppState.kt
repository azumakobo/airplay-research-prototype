package com.example.airplayreceiver.ui

import androidx.annotation.ColorRes
import com.example.airplayreceiver.R

/**
 * Phase 1 の状態表現。
 * architecture.md §4 で定義した状態セット (Idle / Waiting / Connected / Playing / Error)。
 */
enum class AppState(
    val labelRes: Int,
    @ColorRes val colorRes: Int,
) {
    IDLE     (R.string.state_idle,      R.color.accent_idle),
    WAITING  (R.string.state_waiting,   R.color.accent_waiting),
    CONNECTED(R.string.state_connected, R.color.accent_connected),
    PLAYING  (R.string.state_playing,   R.color.accent_playing),
    ERROR    (R.string.state_error,     R.color.accent_error),
}
