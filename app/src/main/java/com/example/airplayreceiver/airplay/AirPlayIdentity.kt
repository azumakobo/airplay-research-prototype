package com.example.airplayreceiver.airplay

import java.net.NetworkInterface
import kotlin.random.Random

/**
 * AirPlay receiver の身元情報を起動毎に 1 ヶ所で生成し、
 * mDNS TXT と GET /info の plist 応答で同じ値を返すための集約点。
 *
 * Phase 5.6 で導入。
 *
 * - 認証 (Curve25519 / SRP-6a / MFi) は実装しない
 * - 暗号化 / 復号は実装しない
 * - 値は識別子・形式値のみ。鍵交換に使える秘密値は含まない
 * - 詳細は docs/limitations.md §8
 */
data class AirPlayIdentity(
    val deviceId: String,
    val model: String,
    val srcvers: String,
    val featuresLo: Int,
    val featuresHi: Int,
    val statusFlags: Int,
    val vv: Int,
    val piUuid: String,
    val publicKeyHex: String,
    val friendlyName: String,
    val protovers: String,
) {

    /** mDNS / TXT に出す "lo,hi" 表現。既存実装と互換 (`0x4A7FFFF7,0xE`)。 */
    val featuresTxt: String
        get() = String.format("0x%X,0x%X", featuresLo, featuresHi)

    /** plist の <integer> 表現用。lo + hi << 32 の 64bit 値。 */
    val features64: Long
        get() = (featuresLo.toLong() and 0xFFFFFFFFL) or
            ((featuresHi.toLong() and 0xFFFFFFFFL) shl 32)

    /** RAOP service の慣例名: `<deviceid no colons>@<friendly>`。 */
    val raopServiceName: String
        get() = deviceId.replace(":", "") + "@" + friendlyName

    companion object {
        const val SRCVERS = "0.5.0-phase5.6"
        const val MODEL = "AirPlayLikeReceiver1,1"
        const val FRIENDLY_PREFIX = "AirPlayLikeReceiver-"
        const val PROTOVERS = "1.1"

        // Phase 5 と同じダミー値 (RFC 5737/IANA reserved を意識した非実在 MAC)
        private const val FAKE_DEVICE_ID = "00:00:5E:00:53:00"
        private const val FAKE_PI = "00000000-0000-0000-0000-000000000000"

        /** features bitmask の慣例値 (公開 OSS 文献での Apple TV 4 系の値、限定的引用)。 */
        private const val FEATURES_LO = 0x4A7FFFF7.toInt()
        private const val FEATURES_HI = 0x0E
        /** bit 0x40 = receiver, bit 0x04 = device。 */
        private const val STATUS_FLAGS = 0x44
        /** AirPlay 2 として識別される vv 値。 */
        private const val VV = 2

        fun create(): AirPlayIdentity {
            val pk = ByteArray(32).also { Random.nextBytes(it) }
                .joinToString("") { "%02x".format(it.toInt() and 0xFF) }
            return AirPlayIdentity(
                deviceId = FAKE_DEVICE_ID,
                model = MODEL,
                srcvers = SRCVERS,
                featuresLo = FEATURES_LO,
                featuresHi = FEATURES_HI,
                statusFlags = STATUS_FLAGS,
                vv = VV,
                piUuid = FAKE_PI,
                publicKeyHex = pk,
                friendlyName = FRIENDLY_PREFIX + persistentSuffix(),
                protovers = PROTOVERS,
            )
        }

        private fun persistentSuffix(): String = try {
            NetworkInterface.getNetworkInterfaces().toList().firstOrNull { ni ->
                !ni.isLoopback && ni.hardwareAddress != null
            }?.hardwareAddress?.takeLast(2)
                ?.joinToString("") { "%02X".format(it) }
                ?: "0000"
        } catch (t: Throwable) {
            "0000"
        }
    }
}
