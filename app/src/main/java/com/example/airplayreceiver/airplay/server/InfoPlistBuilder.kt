package com.example.airplayreceiver.airplay.server

import android.util.Base64
import com.example.airplayreceiver.airplay.AirPlayIdentity

/**
 * Phase 5.6: GET /info に返す最小限の XML plist 応答を組み立てる。
 *
 * 目的:
 *  - Mac の AirPlay 候補列挙判定で 501 ではなく plist を返し、
 *    画面ミラーリング一覧に出るかを実験する (反証可能な観測)。
 *
 * 範囲外 (docs/limitations.md §8 を踏襲):
 *  - 認証応答 / 暗号化 / 復号は含めない
 *  - 鍵交換に使える秘密値は出さない (pk はダミー乱数)
 *  - FairPlay / fp-setup の challenge レスポンスは生成しない
 *  - Apple 公式互換を主張しない
 *
 * 出力は XML plist (UTF-8)。bplist00 化が必要になった場合は別 PR で扱う。
 */
object InfoPlistBuilder {

    /** displays 配列に入れる解像度情報。実機の DisplayMetrics を MainActivity から渡す想定。 */
    data class Display(
        val widthPixels: Int,
        val heightPixels: Int,
        val refreshRateHz: Int,
    )

    /**
     * UTF-8 で plist 本文を組み立てて返す。
     * 戻り値のサイズはそのまま Content-Length に使える。
     */
    fun build(identity: AirPlayIdentity, display: Display): ByteArray {
        val pkBytes = hexToBytes(identity.publicKeyHex)
        val pkBase64 = Base64.encodeToString(pkBytes, Base64.NO_WRAP)

        val xml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
            append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" ")
            append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n")
            append("<plist version=\"1.0\">\n")
            append("<dict>\n")
            keyString("deviceid", identity.deviceId)
            keyInteger("features", identity.features64)
            // flags と statusFlags は同義だが、両並記で公開 OSS の挙動を広く受け止める
            keyInteger("flags", identity.statusFlags.toLong())
            keyInteger("statusFlags", identity.statusFlags.toLong())
            keyString("model", identity.model)
            keyString("name", identity.friendlyName)
            keyString("pi", identity.piUuid)
            append("  <key>pk</key>\n")
            append("  <data>").append(pkBase64).append("</data>\n")
            keyString("protovers", identity.protovers)
            keyString("srcvers", identity.srcvers)
            keyInteger("vv", identity.vv.toLong())
            // audioFormats は空配列。本機はオーディオ復号を実装しない
            append("  <key>audioFormats</key>\n")
            append("  <array/>\n")
            append("  <key>displays</key>\n")
            append("  <array>\n")
            append("    <dict>\n")
            append("      <key>width</key><integer>").append(display.widthPixels).append("</integer>\n")
            append("      <key>height</key><integer>").append(display.heightPixels).append("</integer>\n")
            append("      <key>refreshRate</key><integer>").append(display.refreshRateHz).append("</integer>\n")
            append("    </dict>\n")
            append("  </array>\n")
            append("</dict>\n")
            append("</plist>\n")
        }
        return xml.toByteArray(Charsets.UTF_8)
    }

    /**
     * AirPlay の正規 Content-Type。Apple 系クライアントは binary plist を期待する
     * 報告があるが、本 PR は XML 本文で application/x-apple-binary-plist を名乗る。
     * macOS の CFPropertyList は形式自動判定が効くという報告に賭けた第一段試行。
     * NG なら別 PR で application/xml への変更 → bplist 化と段階的に進める。
     */
    const val CONTENT_TYPE = "application/x-apple-binary-plist"

    private fun StringBuilder.keyString(k: String, v: String) {
        append("  <key>").append(escape(k)).append("</key>\n")
        append("  <string>").append(escape(v)).append("</string>\n")
    }

    private fun StringBuilder.keyInteger(k: String, v: Long) {
        append("  <key>").append(escape(k)).append("</key>\n")
        append("  <integer>").append(v).append("</integer>\n")
    }

    private fun escape(s: String): String = buildString {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            else -> append(c)
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "hex length must be even" }
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            require(hi >= 0 && lo >= 0) { "invalid hex char in pk" }
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
