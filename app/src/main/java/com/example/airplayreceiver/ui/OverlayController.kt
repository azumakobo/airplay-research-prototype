package com.example.airplayreceiver.ui

import android.view.View

/**
 * UI オーバーレイ (右側情報パネル) の表示状態を保持するコントローラ。
 *
 * Phase 3 の要件:
 * - リモコンキー (KEYCODE_MENU 等) で ON / OFF を切替できる。
 * - OFF 時は PlayerView を画面いっぱいに広げる。
 *   実装上は right_container を GONE にすることで、ConstraintLayout が
 *   PlayerView の constraintEnd を parent に追従させる挙動 (sibling が GONE の
 *   時のチェーン解決) に任せる。
 * - 再生は止めない (visibility 切替のみで Player には触れない)。
 *
 * 状態遷移の副作用 (ログ出力など) は呼び出し元で行う。
 */
class OverlayController(
    private val rightContainer: View,
) {
    var isVisible: Boolean = rightContainer.visibility == View.VISIBLE
        private set

    fun toggle(): Boolean {
        setVisible(!isVisible)
        return isVisible
    }

    fun setVisible(visible: Boolean) {
        if (isVisible == visible) return
        isVisible = visible
        rightContainer.visibility = if (visible) View.VISIBLE else View.GONE
    }
}
