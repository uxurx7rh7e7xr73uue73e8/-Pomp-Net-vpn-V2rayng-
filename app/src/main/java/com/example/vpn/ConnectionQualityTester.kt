package com.example.vpn

import android.content.Context
import com.example.core.CoreLogManager
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.core.XrayNativeBridge
import com.example.data.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToLong

enum class ConnectionQualityTier(val labelFa: String) {
    UNKNOWN("تست نشده"),
    EXCELLENT("عالی"),
    GOOD("خوب"),
    FAIR("متوسط"),
    POOR("ضعیف"),
    UNREACHABLE("قطع / تایم‌اوت")
}

data class ConnectionProbeSample(
    val index: Int,
    val latencyMs: Long // > 0 = success, <= 0 = lost/timeout
)

data class ConnectionQualityResult(
    val samples: List<ConnectionProbeSample> = emptyList(),
    val avgPingMs: Long = -1L,
    val minPingMs: Long = -1L,
    val maxPingMs: Long = -1L,
    val jitterMs: Long = 0L,
    val packetLossPercent: Int = 0,
    val tier: ConnectionQualityTier = ConnectionQualityTier.UNKNOWN,
    val sourceLabel: String = "",
    val testedServerName: String = "",
    val isRunning: Boolean = false,
    val totalTargetSamples: Int = 5
)

/**
 * Real-time Xray-core connection quality tester measuring Ping (ms), Jitter (ms),
 * and Packet Loss (%) across consecutive real round-trip probes.
 */
object ConnectionQualityTester {

    private const val TAG = "ConnectionQualityTester"
    private const val PROBE_URL = "https://www.gstatic.com/generate_204"

    suspend fun runQualityTest(
        context: Context,
        server: ServerConfig?,
        settings: VpnRoutingSettings,
        sampleCount: Int = 5,
        onProgress: (ConnectionQualityResult) -> Unit
    ): ConnectionQualityResult = withContext(Dispatchers.IO) {
        val useActiveTunnel = XrayNativeBridge.isRunning()
        val sourceLabel = if (useActiveTunnel) {
            "تونل فعال Xray-core"
        } else {
            "هسته Xray (Outbound)"
        }
        val targetName = server?.name?.ifBlank { server.server } ?: "اتصال فعال"

        if (!useActiveTunnel && server == null) {
            val empty = ConnectionQualityResult(
                tier = ConnectionQualityTier.UNREACHABLE,
                sourceLabel = sourceLabel,
                testedServerName = "سروری انتخاب نشده است",
                isRunning = false,
                totalTargetSamples = sampleCount
            )
            onProgress(empty)
            return@withContext empty
        }

        val xrayReady = XrayNativeBridge.ensureInitialized(context)
        val delayJson = if (!useActiveTunnel && server != null && xrayReady) {
            V2rayConfigGenerator.generateJson(server, settings, forDelayTest = true)
        } else {
            null
        }

        val probeUrl = settings.delayTestUrl.trim().takeIf {
            it.startsWith("https://") || it.startsWith("http://")
        } ?: PROBE_URL

        val rawSamples = mutableListOf<Long>()
        for (i in 1..sampleCount) {
            val rtt = when {
                useActiveTunnel -> {
                    val activeRtt = XrayNativeBridge.measureActiveDelay(probeUrl)
                    if (activeRtt > 0) activeRtt
                    else if (server != null && xrayReady) {
                        val fallbackJson = V2rayConfigGenerator.generateJson(server, settings, forDelayTest = true)
                        XrayNativeBridge.measureOutboundDelay(context, fallbackJson, probeUrl)
                    } else -1L
                }
                delayJson != null -> {
                    XrayNativeBridge.measureOutboundDelay(context, delayJson, probeUrl)
                }
                server != null -> {
                    LatencyTester.testLatency(server.server, server.port, timeoutMs = 2500)
                }
                else -> -1L
            }

            rawSamples.add(rtt)
            val partial = computeQualityMetrics(
                rawSamples = rawSamples.toList(),
                sourceLabel = sourceLabel,
                testedServerName = targetName,
                isRunning = i < sampleCount,
                totalTargetSamples = sampleCount
            )
            onProgress(partial)

            if (i < sampleCount) {
                delay(180L)
            }
        }

        val finalResult = computeQualityMetrics(
            rawSamples = rawSamples,
            sourceLabel = sourceLabel,
            testedServerName = targetName,
            isRunning = false,
            totalTargetSamples = sampleCount
        )
        CoreLogManager.i(
            TAG,
            "Quality test [$targetName]: avg=${finalResult.avgPingMs}ms, jitter=${finalResult.jitterMs}ms, loss=${finalResult.packetLossPercent}%"
        )
        finalResult
    }

    /**
     * Pure deterministic calculation of Average/Min/Max Ping, Jitter, Packet Loss %, and Quality Tier.
     */
    fun computeQualityMetrics(
        rawSamples: List<Long>,
        sourceLabel: String = "Xray-core",
        testedServerName: String = "",
        isRunning: Boolean = false,
        totalTargetSamples: Int = rawSamples.size.coerceAtLeast(1)
    ): ConnectionQualityResult {
        val probeSamples = rawSamples.mapIndexed { idx, value ->
            ConnectionProbeSample(index = idx + 1, latencyMs = value)
        }

        if (rawSamples.isEmpty()) {
            return ConnectionQualityResult(
                samples = emptyList(),
                tier = ConnectionQualityTier.UNKNOWN,
                sourceLabel = sourceLabel,
                testedServerName = testedServerName,
                isRunning = isRunning,
                totalTargetSamples = totalTargetSamples
            )
        }

        val valid = rawSamples.filter { it > 0L }
        val lostCount = rawSamples.size - valid.size
        val lossPercent = ((lostCount * 100.0) / rawSamples.size).roundToLong().toInt().coerceIn(0, 100)

        if (valid.isEmpty()) {
            return ConnectionQualityResult(
                samples = probeSamples,
                avgPingMs = -1L,
                minPingMs = -1L,
                maxPingMs = -1L,
                jitterMs = 0L,
                packetLossPercent = 100,
                tier = ConnectionQualityTier.UNREACHABLE,
                sourceLabel = sourceLabel,
                testedServerName = testedServerName,
                isRunning = isRunning,
                totalTargetSamples = totalTargetSamples
            )
        }

        val avg = valid.average().roundToLong()
        val min = valid.minOrNull() ?: avg
        val max = valid.maxOrNull() ?: avg

        val jitter = if (valid.size >= 2) {
            var deltaSum = 0L
            for (i in 1 until valid.size) {
                deltaSum += abs(valid[i] - valid[i - 1])
            }
            (deltaSum.toDouble() / (valid.size - 1)).roundToLong()
        } else {
            0L
        }

        val tier = when {
            lossPercent >= 80 -> ConnectionQualityTier.UNREACHABLE
            avg <= 150L && lossPercent == 0 && jitter <= 40L -> ConnectionQualityTier.EXCELLENT
            avg <= 300L && lossPercent <= 20 -> ConnectionQualityTier.GOOD
            avg <= 550L && lossPercent <= 40 -> ConnectionQualityTier.FAIR
            else -> ConnectionQualityTier.POOR
        }

        return ConnectionQualityResult(
            samples = probeSamples,
            avgPingMs = avg,
            minPingMs = min,
            maxPingMs = max,
            jitterMs = jitter,
            packetLossPercent = lossPercent,
            tier = tier,
            sourceLabel = sourceLabel,
            testedServerName = testedServerName,
            isRunning = isRunning,
            totalTargetSamples = totalTargetSamples
        )
    }
}
