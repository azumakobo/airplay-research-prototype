package com.example.airplayreceiver.logging

import android.util.Log
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * 画面表示用のリングバッファ logger。
 * architecture.md §4「ログ表示エリア」の実装。
 *
 * 同期は単純な synchronized で十分 (Phase 1 では UI スレッドからのみ書き込まれる想定)。
 * 後フェーズで他スレッドからも書く必要が出たら StateFlow に置き換える。
 */
class RingLogger(
    private val capacity: Int = 200,
    private val tag: String = "AirplayReceiver",
) {
    private val buffer = ArrayDeque<String>(capacity)
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val listeners = mutableListOf<(String) -> Unit>()

    @Synchronized
    fun log(line: String, level: Level = Level.INFO) {
        val ts = timeFormat.format(Date())
        val formatted = "[$ts] ${level.tag} $line"
        if (buffer.size >= capacity) buffer.removeFirst()
        buffer.addLast(formatted)

        when (level) {
            Level.DEBUG -> Log.d(tag, line)
            Level.INFO -> Log.i(tag, line)
            Level.WARN -> Log.w(tag, line)
            Level.ERROR -> Log.e(tag, line)
        }

        val snapshot = snapshot()
        listeners.forEach { it(snapshot) }
    }

    fun d(line: String) = log(line, Level.DEBUG)
    fun i(line: String) = log(line, Level.INFO)
    fun w(line: String) = log(line, Level.WARN)
    fun e(line: String) = log(line, Level.ERROR)

    @Synchronized
    fun snapshot(): String = buffer.joinToString("\n")

    @Synchronized
    fun addListener(listener: (String) -> Unit) {
        listeners += listener
        listener(snapshot())
    }

    enum class Level(val tag: String) {
        DEBUG("D"),
        INFO ("I"),
        WARN ("W"),
        ERROR("E"),
    }
}
