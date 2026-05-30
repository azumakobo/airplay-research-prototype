package com.example.airplayreceiver.codec

import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecList
import android.os.Build

/**
 * 端末上の video decoder の能力を `MediaCodecList` から列挙し、
 * 4K/30, 4K/60, LowLatency などの対応可否を判定する。
 *
 * Phase 4 のスコープ:
 * - 列挙と判定のみを行い、Player には介入しない
 * - 例外は内部で吸収し、結果は `Tri.UNKNOWN` として返す (クラッシュさせない)
 * - 実機評価が本番。エミュレータの判定は software decoder ベースの参考値に留まる。
 */
object CodecProbe {

    enum class Tri { SUPPORTED, NOT_SUPPORTED, UNKNOWN }

    data class ProbeResult(
        val codecName: String,
        val mimeType: String,
        val supports4k30: Boolean,
        val supports4k60: Boolean,
        val supportsLowLatency: Boolean,
        val isHardwareAccelerated: Boolean,
        val isSoftwareOnly: Boolean,
        val maxSupportedWidth: Int,
        val maxSupportedHeight: Int,
        val notes: String? = null,
    )

    data class Summary(
        val avc4k30: Tri,
        val hevc4k30: Tri,
        val avc4k60: Tri,
        val hevc4k60: Tri,
        val lowLatency: Tri,
        val selectedAvc: String?,
        val selectedHevc: String?,
        val all: List<ProbeResult>,
        val errorMessage: String? = null,
    )

    private const val MIME_AVC = "video/avc"
    private const val MIME_HEVC = "video/hevc"

    fun probe(): Summary {
        return try {
            val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val results = mutableListOf<ProbeResult>()
            for (info in infos) {
                if (info.isEncoder) continue
                for (mime in info.supportedTypes) {
                    if (mime != MIME_AVC && mime != MIME_HEVC) continue
                    val r = probeOne(info, mime) ?: continue
                    results += r
                }
            }
            buildSummary(results)
        } catch (t: Throwable) {
            Summary(
                avc4k30 = Tri.UNKNOWN,
                hevc4k30 = Tri.UNKNOWN,
                avc4k60 = Tri.UNKNOWN,
                hevc4k60 = Tri.UNKNOWN,
                lowLatency = Tri.UNKNOWN,
                selectedAvc = null,
                selectedHevc = null,
                all = emptyList(),
                errorMessage = "${t.javaClass.simpleName}: ${t.message}",
            )
        }
    }

    private fun probeOne(info: MediaCodecInfo, mime: String): ProbeResult? {
        val caps: CodecCapabilities = try {
            info.getCapabilitiesForType(mime)
        } catch (t: Throwable) {
            return ProbeResult(
                codecName = info.name,
                mimeType = mime,
                supports4k30 = false,
                supports4k60 = false,
                supportsLowLatency = false,
                isHardwareAccelerated = false,
                isSoftwareOnly = false,
                maxSupportedWidth = 0,
                maxSupportedHeight = 0,
                notes = "getCapabilitiesForType failed: ${t.message}",
            )
        }
        val videoCaps = caps.videoCapabilities
            ?: return ProbeResult(
                codecName = info.name,
                mimeType = mime,
                supports4k30 = false,
                supports4k60 = false,
                supportsLowLatency = false,
                isHardwareAccelerated = false,
                isSoftwareOnly = false,
                maxSupportedWidth = 0,
                maxSupportedHeight = 0,
                notes = "videoCapabilities is null",
            )

        val supports4k30 = safeAreSizeAndRateSupported(videoCaps, 3840, 2160, 30.0)
        val supports4k60 = safeAreSizeAndRateSupported(videoCaps, 3840, 2160, 60.0)
        val lowLatency = supportsLowLatency(caps)
        val (hwAccel, swOnly) = hardwareInfo(info)
        val (maxW, maxH) = maxSize(videoCaps)

        return ProbeResult(
            codecName = info.name,
            mimeType = mime,
            supports4k30 = supports4k30,
            supports4k60 = supports4k60,
            supportsLowLatency = lowLatency,
            isHardwareAccelerated = hwAccel,
            isSoftwareOnly = swOnly,
            maxSupportedWidth = maxW,
            maxSupportedHeight = maxH,
        )
    }

    private fun safeAreSizeAndRateSupported(
        videoCaps: MediaCodecInfo.VideoCapabilities,
        width: Int,
        height: Int,
        rate: Double,
    ): Boolean = try {
        videoCaps.areSizeAndRateSupported(width, height, rate)
    } catch (t: Throwable) {
        false
    }

    private fun supportsLowLatency(caps: CodecCapabilities): Boolean {
        // FEATURE_LowLatency は API 30 (R) 追加。それ以前は false。
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return try {
            caps.isFeatureSupported(CodecCapabilities.FEATURE_LowLatency)
        } catch (t: Throwable) {
            false
        }
    }

    private fun hardwareInfo(info: MediaCodecInfo): Pair<Boolean, Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false to false
        return try {
            info.isHardwareAccelerated to info.isSoftwareOnly
        } catch (t: Throwable) {
            false to false
        }
    }

    private fun maxSize(videoCaps: MediaCodecInfo.VideoCapabilities): Pair<Int, Int> = try {
        videoCaps.supportedWidths.upper to videoCaps.supportedHeights.upper
    } catch (t: Throwable) {
        0 to 0
    }

    private fun buildSummary(results: List<ProbeResult>): Summary {
        val avc = results.filter { it.mimeType == MIME_AVC }
        val hevc = results.filter { it.mimeType == MIME_HEVC }
        return Summary(
            avc4k30 = pickBoolean(avc, ProbeResult::supports4k30),
            hevc4k30 = pickBoolean(hevc, ProbeResult::supports4k30),
            avc4k60 = pickBoolean(avc, ProbeResult::supports4k60),
            hevc4k60 = pickBoolean(hevc, ProbeResult::supports4k60),
            lowLatency = pickBoolean(results, ProbeResult::supportsLowLatency),
            selectedAvc = pickBestDecoder(avc)?.codecName,
            selectedHevc = pickBestDecoder(hevc)?.codecName,
            all = results,
        )
    }

    /**
     * いずれかの codec が対応していれば SUPPORTED。
     * リスト自体が空なら UNKNOWN (該当 codec 自体が見つからなかった)。
     */
    private fun pickBoolean(list: List<ProbeResult>, sel: (ProbeResult) -> Boolean): Tri {
        if (list.isEmpty()) return Tri.UNKNOWN
        return if (list.any(sel)) Tri.SUPPORTED else Tri.NOT_SUPPORTED
    }

    /**
     * ハードウェアアクセラレートを優先、なければ最初の候補。
     */
    private fun pickBestDecoder(list: List<ProbeResult>): ProbeResult? {
        return list.firstOrNull { it.isHardwareAccelerated && !it.isSoftwareOnly }
            ?: list.firstOrNull()
    }

    /**
     * ログ向けの 1 行表示。
     */
    fun ProbeResult.toLogLine(): String = buildString {
        append(codecName).append(" / ").append(mimeType)
        append(" [hw=").append(isHardwareAccelerated)
        append(", sw=").append(isSoftwareOnly).append("]")
        append(" max=").append(maxSupportedWidth).append("x").append(maxSupportedHeight)
        append(" 4K30=").append(supports4k30)
        append(" 4K60=").append(supports4k60)
        append(" lowLatency=").append(supportsLowLatency)
        if (notes != null) append(" notes=").append(notes)
    }

    fun Summary.toLogLines(): List<String> = buildList {
        add("CodecProbe summary:")
        add("  AVC 4K/30 = $avc4k30")
        add("  HEVC 4K/30 = $hevc4k30")
        add("  AVC 4K/60 = $avc4k60")
        add("  HEVC 4K/60 = $hevc4k60")
        add("  LowLatency = $lowLatency")
        add("  selectedAvc = ${selectedAvc ?: "none"}")
        add("  selectedHevc = ${selectedHevc ?: "none"}")
        if (errorMessage != null) add("  error = $errorMessage")
        add("CodecProbe found ${all.size} decoder(s):")
        all.forEach { add("  - ${it.toLogLine()}") }
    }
}
