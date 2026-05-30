package com.example.airplayreceiver.airplay.server

import com.example.airplayreceiver.airplay.AirPlayIdentity
import com.example.airplayreceiver.logging.RingLogger
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AirPlay 受信用の TCP listener。
 *
 * スコープ (Phase 5 / 5.6):
 * - port 7000 で listen
 * - 接続来たら HTTP / RTSP 風の最初の数行 (method, path, headers) を logger に記録
 * - GET /info に対しては最小限の XML plist を 200 で返す (Phase 5.6 で追加)
 * - それ以外は `HTTP/1.1 501 Not Implemented` を返して close
 * - 認証 / 暗号化 / 復号には進まない (docs/limitations.md §8 参照)
 *
 * 外部ライブラリ依存: なし (Java/Kotlin 標準 java.net + android.util.Base64 のみ)
 *
 * クラッシュ防止:
 * - ServerSocket の bind 失敗、接続中の IOException、parser エラーすべて try/catch で吸収
 * - スレッドの安全終了: AtomicBoolean (running) で受付ループを抜ける
 */
class AirPlayServerController(
    private val identity: AirPlayIdentity,
    private val displaySupplier: () -> InfoPlistBuilder.Display,
    private val logger: RingLogger,
    private val onStatusChanged: (Status) -> Unit,
) {

    enum class Status {
        IDLE,
        LISTENING,
        CONNECTION_RECEIVED,
        ERROR,
    }

    @Volatile
    var status: Status = Status.IDLE
        private set

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val acceptExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "airplay-accept").apply { isDaemon = true }
    }
    private val workerExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "airplay-conn").apply { isDaemon = true }
    }

    fun start(port: Int) {
        if (running.get()) {
            logger.w("server: start() called while running; ignored")
            return
        }
        try {
            val socket = ServerSocket(port)
            serverSocket = socket
            running.set(true)
            updateStatus(Status.LISTENING)
            logger.i("server: LISTENING on port $port")
            acceptExecutor.submit { acceptLoop(socket) }
        } catch (t: Throwable) {
            logger.e("server: failed to bind port $port: ${t.javaClass.simpleName}: ${t.message}")
            updateStatus(Status.ERROR)
        }
    }

    fun stop() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: Throwable) {
            // ignore
        }
        serverSocket = null
        updateStatus(Status.IDLE)
        logger.i("server: stopped")
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running.get()) {
            val client: Socket = try {
                socket.accept()
            } catch (e: SocketException) {
                // stop() で close した場合の通常終了
                if (!running.get()) break
                logger.w("server: accept SocketException: ${e.message}")
                continue
            } catch (t: Throwable) {
                logger.e("server: accept threw: ${t.javaClass.simpleName}: ${t.message}")
                continue
            }
            workerExecutor.submit { handleClient(client) }
        }
    }

    private fun handleClient(client: Socket) {
        val remote = "${client.inetAddress?.hostAddress ?: "?"}:${client.port}"
        try {
            updateStatus(Status.CONNECTION_RECEIVED)
            logger.i("server: CONNECTION from $remote")
            client.soTimeout = 5_000

            val reader = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.US_ASCII))
            val output = client.getOutputStream()

            // 最初の request line と header をログに出す (最大 32 行 / 4 KB まで)
            val lines = mutableListOf<String>()
            var totalBytes = 0
            var lineCount = 0
            while (lineCount < 32) {
                val line = try {
                    reader.readLine()
                } catch (e: IOException) {
                    null
                } ?: break
                lines += line
                lineCount += 1
                totalBytes += line.length + 2
                if (line.isEmpty()) break
                if (totalBytes > 4096) break
            }

            val requestLine = lines.firstOrNull().orEmpty()
            if (lines.isEmpty()) {
                logger.w("server: $remote sent no readable lines")
            } else {
                logger.i("server: $remote request:")
                lines.forEachIndexed { i, l -> logger.i("server:   [$i] $l") }
                val probeMarker = detectAirPlayProbe(requestLine)
                if (probeMarker != null) {
                    logger.i("server: >>>>>> AIRPLAY PROBE DETECTED: $probeMarker <<<<<<")
                }
            }

            if (isInfoGet(requestLine)) {
                respondInfoPlist(output, remote)
            } else {
                // Phase 5.6 のスコープ外。pair-setup / fp-setup / RTSP は引き続き 501。
                respond501(output)
            }
            output.flush()
        } catch (t: Throwable) {
            logger.w("server: handler error for $remote: ${t.javaClass.simpleName}: ${t.message}")
        } finally {
            try { client.close() } catch (_: Throwable) {}
            updateStatus(Status.LISTENING)
        }
    }

    /** GET /info または GET /info?... を受理する。RTSP の OPTIONS 等は対象外。 */
    private fun isInfoGet(requestLine: String): Boolean {
        val r = requestLine.trim()
        if (!r.startsWith("GET ")) return false
        // "GET /info HTTP/1.1" / "GET /info?key=value HTTP/1.1"
        val rest = r.removePrefix("GET ").trimStart()
        return rest.startsWith("/info") &&
            (rest.length == 5 || rest[5] == ' ' || rest[5] == '?')
    }

    private fun respondInfoPlist(output: java.io.OutputStream, remote: String) {
        val display = try {
            displaySupplier()
        } catch (t: Throwable) {
            logger.w("server: displaySupplier threw: ${t.message}; fallback 1080p60")
            InfoPlistBuilder.Display(1920, 1080, 60)
        }
        val body: ByteArray = try {
            InfoPlistBuilder.build(identity, display)
        } catch (t: Throwable) {
            logger.e("server: InfoPlistBuilder threw: ${t.javaClass.simpleName}: ${t.message}")
            respond501(output)
            return
        }
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Server: AirPlayLikeReceiver/").append(identity.srcvers).append("\r\n")
            append("Content-Type: ").append(InfoPlistBuilder.CONTENT_TYPE).append("\r\n")
            append("Content-Length: ").append(body.size).append("\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        output.write(body)
        logger.i("server: $remote -> 200 plist (${body.size} bytes)")
    }

    private fun respond501(output: java.io.OutputStream) {
        val header = buildString {
            append("HTTP/1.1 501 Not Implemented\r\n")
            append("Server: AirPlayLikeReceiver/").append(identity.srcvers).append("\r\n")
            append("Content-Length: 0\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
    }

    private fun updateStatus(s: Status) {
        status = s
        onStatusChanged(s)
    }

    /**
     * AirPlay 系の代表的なエンドポイントを検出 (request line の単純マッチ)。
     * 返り値は logcat 上のマーカーで、識別目的のみ。応答内容は変えない (501)。
     */
    private fun detectAirPlayProbe(requestLine: String): String? {
        val r = requestLine.trim()
        return when {
            r.startsWith("GET /info") -> "GET /info"
            r.startsWith("GET /server-info") -> "GET /server-info"
            r.startsWith("POST /pair-setup") -> "POST /pair-setup"
            r.startsWith("POST /pair-verify") -> "POST /pair-verify"
            r.startsWith("POST /pair-pin-start") -> "POST /pair-pin-start"
            r.startsWith("POST /fp-setup") -> "POST /fp-setup (FairPlay)"
            r.startsWith("OPTIONS ") -> "OPTIONS (RTSP)"
            r.startsWith("ANNOUNCE ") -> "ANNOUNCE (RTSP)"
            r.startsWith("SETUP ") -> "SETUP (RTSP)"
            r.startsWith("RECORD ") -> "RECORD (RTSP)"
            r.startsWith("PLAY ") -> "PLAY (RTSP)"
            r.startsWith("TEARDOWN ") -> "TEARDOWN (RTSP)"
            r.startsWith("SET_PARAMETER ") -> "SET_PARAMETER (RTSP)"
            r.startsWith("GET_PARAMETER ") -> "GET_PARAMETER (RTSP)"
            else -> null
        }
    }
}
