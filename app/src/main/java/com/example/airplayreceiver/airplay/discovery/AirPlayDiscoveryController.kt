package com.example.airplayreceiver.airplay.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.example.airplayreceiver.airplay.AirPlayIdentity
import com.example.airplayreceiver.logging.RingLogger

/**
 * Android 標準 NsdManager を使った mDNS / Bonjour 広告。
 *
 * スコープ (Phase 5 / 5.6):
 * - `_airplay._tcp` を port 7000 で広告 (video / screen mirroring)
 * - `_raop._tcp` を port 7000 で並行広告 (Remote Audio Output Protocol、AirPlay 1 系)
 *   - AirPlay receiver は両方の service を広告するのが慣例
 *   - 並行登録することで Mac 側が "AirPlay-capable" と認識する確率を上げる
 * - TXT records は公開仕様 / 慣例の最小限
 * - エラー時もクラッシュさせない
 * - アプリ起動中のみ registerService、停止時 unregisterService
 *
 * Phase 5.6: identity (AirPlayIdentity) を起動毎 1 ヶ所で生成し、
 * TXT と GET /info の plist 応答で同じ値を返す。
 *
 * 認証 / 暗号化 / 復号は一切行わない (docs/limitations.md §8 参照)。
 *
 * 外部ライブラリ依存: なし (Android 標準 API のみ)。
 */
class AirPlayDiscoveryController(
    private val context: Context,
    private val identity: AirPlayIdentity,
    private val logger: RingLogger,
    private val onStatusChanged: (Status) -> Unit,
) {

    enum class Status {
        IDLE,
        REGISTERING,
        ADVERTISING,
        UNREGISTERING,
        ERROR,
    }

    private data class Registration(
        val tag: String,
        val info: NsdServiceInfo,
        var listener: NsdManager.RegistrationListener? = null,
        var registered: Boolean = false,
    )

    private var nsdManager: NsdManager? = null
    private val registrations = mutableListOf<Registration>()

    @Volatile
    var status: Status = Status.IDLE
        private set

    fun start(port: Int) {
        if (status == Status.ADVERTISING || status == Status.REGISTERING) {
            logger.w("discovery: start() called while $status; ignored")
            return
        }
        try {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            if (mgr == null) {
                fail("NsdManager unavailable")
                return
            }
            nsdManager = mgr

            updateStatus(Status.REGISTERING)

            // _airplay._tcp
            val airplay = Registration(
                tag = "airplay",
                info = buildAirplayServiceInfo(port),
            )
            // _raop._tcp (オーディオ、AirPlay 1 系の必須サービス)
            val raop = Registration(
                tag = "raop",
                info = buildRaopServiceInfo(port),
            )
            registrations.clear()
            registrations += airplay
            registrations += raop

            for (reg in registrations) {
                logServiceInfo(reg.tag, reg.info, port)
                val l = createListener(reg)
                reg.listener = l
                try {
                    mgr.registerService(reg.info, NsdManager.PROTOCOL_DNS_SD, l)
                } catch (t: Throwable) {
                    logger.e("discovery[${reg.tag}]: register threw: ${t.message}")
                }
            }
        } catch (t: Throwable) {
            fail("start() threw: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    fun stop() {
        val mgr = nsdManager
        if (mgr != null) {
            for (reg in registrations) {
                val l = reg.listener ?: continue
                if (!reg.registered) continue
                try {
                    mgr.unregisterService(l)
                } catch (t: Throwable) {
                    logger.w("discovery[${reg.tag}]: unregister threw: ${t.message}")
                }
            }
        }
        updateStatus(Status.IDLE)
        registrations.clear()
        nsdManager = null
    }

    private fun buildAirplayServiceInfo(port: Int): NsdServiceInfo {
        return NsdServiceInfo().apply {
            serviceName = identity.friendlyName
            serviceType = SERVICE_TYPE_AIRPLAY
            this.port = port
            // TXT records (Phase 5 + 5.6):
            // 値の意味と参照元は docs/limitations.md §8 参照。認証/暗号化/復号は一切実装しない。
            setAttribute("deviceid", identity.deviceId)
            setAttribute("model", identity.model)
            setAttribute("srcvers", identity.srcvers)
            // Apple TV 4 系の慣例 features bitmask (公開 OSS 文献参照、限定的使用)
            setAttribute("features", identity.featuresTxt)
            setAttribute("pi", identity.piUuid)
            setAttribute("flags", String.format("0x%X", identity.statusFlags))
            // pk: Curve25519 public key 領域 (32 bytes hex = 64 chars)、起動毎ランダム
            setAttribute("pk", identity.publicKeyHex)
            setAttribute("vv", identity.vv.toString())
            setAttribute("acl", "0")
            // group / person sharing identifier (グループ機能用、ダミー)
            setAttribute("gid", identity.piUuid)
            setAttribute("psi", identity.piUuid)
            setAttribute("gcgl", "0")
        }
    }

    private fun buildRaopServiceInfo(port: Int): NsdServiceInfo {
        return NsdServiceInfo().apply {
            serviceName = identity.raopServiceName
            serviceType = SERVICE_TYPE_RAOP
            this.port = port
            // RAOP の慣例的な TXT records (公開 OSS 文献参照、最小限)
            setAttribute("txtvers", "1")
            setAttribute("ch", "2")
            setAttribute("cn", "0,1")
            setAttribute("et", "0,3,5")
            setAttribute("md", "0,1,2")
            setAttribute("pw", "false")
            setAttribute("sr", "44100")
            setAttribute("ss", "16")
            setAttribute("tp", "UDP")
            setAttribute("vn", "65537")
            setAttribute("vs", identity.srcvers)
            setAttribute("am", identity.model)
            setAttribute("sf", String.format("0x%X", identity.statusFlags))
            setAttribute("ft", identity.featuresTxt)
            setAttribute("vv", identity.vv.toString())
            setAttribute("pk", identity.publicKeyHex)
        }
    }

    private fun createListener(reg: Registration): NsdManager.RegistrationListener =
        object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                reg.registered = true
                logger.i("discovery[${reg.tag}]: REGISTERED name='${info.serviceName}' type='${info.serviceType}' port=${info.port}")
                // いずれかが ADVERTISING になったら全体 status を更新
                if (status != Status.ADVERTISING) updateStatus(Status.ADVERTISING)
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                logger.e("discovery[${reg.tag}]: registration failed (errorCode=$errorCode) for '${info.serviceName}'")
                if (status != Status.ADVERTISING) updateStatus(Status.ERROR)
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                reg.registered = false
                logger.i("discovery[${reg.tag}]: UNREGISTERED name='${info.serviceName}'")
                if (registrations.none { it.registered }) updateStatus(Status.IDLE)
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                logger.w("discovery[${reg.tag}]: unregistration failed (errorCode=$errorCode)")
            }
        }

    private fun logServiceInfo(tag: String, info: NsdServiceInfo, port: Int) {
        logger.i("discovery[$tag]: building: name=${info.serviceName}, type=${info.serviceType}, port=$port")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            for ((k, v) in info.attributes) {
                val s = v?.let { String(it, Charsets.US_ASCII) } ?: ""
                logger.i("discovery[$tag]: TXT $k=$s")
            }
        }
    }

    private fun fail(message: String) {
        logger.e("discovery: $message")
        updateStatus(Status.ERROR)
    }

    private fun updateStatus(s: Status) {
        status = s
        onStatusChanged(s)
    }

    companion object {
        const val SERVICE_TYPE_AIRPLAY = "_airplay._tcp"
        const val SERVICE_TYPE_RAOP = "_raop._tcp"
        const val DEFAULT_AIRPLAY_PORT = 7000
    }
}
