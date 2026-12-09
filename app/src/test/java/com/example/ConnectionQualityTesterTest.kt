package com.example

import com.example.vpn.ConnectionQualityTester
import com.example.vpn.ConnectionQualityTier
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionQualityTesterTest {

    @Test
    fun `empty samples produce unknown quality`() {
        val result = ConnectionQualityTester.computeQualityMetrics(emptyList())
        assertEquals(ConnectionQualityTier.UNKNOWN, result.tier)
        assertEquals(-1L, result.avgPingMs)
        assertEquals(0, result.packetLossPercent)
        assertEquals(0, result.samples.size)
    }

    @Test
    fun `all failed samples report 100 percent loss and unreachable`() {
        val result = ConnectionQualityTester.computeQualityMetrics(listOf(-1L, -1L, 0L, -1L, -1L))
        assertEquals(ConnectionQualityTier.UNREACHABLE, result.tier)
        assertEquals(100, result.packetLossPercent)
        assertEquals(-1L, result.avgPingMs)
        assertEquals(-1L, result.minPingMs)
        assertEquals(-1L, result.maxPingMs)
    }

    @Test
    fun `stable low ping samples produce excellent tier and accurate jitter`() {
        // Diffs: |95-85|=10, |90-95|=5, |100-90|=10, |90-100|=10 -> sum 35 / 4 = 8.75 -> 9ms
        val result = ConnectionQualityTester.computeQualityMetrics(listOf(85L, 95L, 90L, 100L, 90L))
        assertEquals(ConnectionQualityTier.EXCELLENT, result.tier)
        assertEquals(92L, result.avgPingMs)
        assertEquals(85L, result.minPingMs)
        assertEquals(100L, result.maxPingMs)
        assertEquals(9L, result.jitterMs)
        assertEquals(0, result.packetLossPercent)
    }

    @Test
    fun `partial packet loss and medium latency classify as good or fair`() {
        // Valid: 200, 240, 220, 260 (4 valid, 1 failed => 20% packet loss, avg=230ms)
        val goodResult = ConnectionQualityTester.computeQualityMetrics(listOf(200L, -1L, 240L, 220L, 260L))
        assertEquals(20, goodResult.packetLossPercent)
        assertEquals(230L, goodResult.avgPingMs)
        assertEquals(ConnectionQualityTier.GOOD, goodResult.tier)

        // Valid: 400, 460, 430 (3 valid, 2 failed => 40% packet loss, avg=430ms)
        val fairResult = ConnectionQualityTester.computeQualityMetrics(listOf(400L, -1L, 460L, -1L, 430L))
        assertEquals(40, fairResult.packetLossPercent)
        assertEquals(430L, fairResult.avgPingMs)
        assertEquals(ConnectionQualityTier.FAIR, fairResult.tier)
    }

    @Test
    fun `high latency or heavy packet loss classifies appropriately`() {
        val poorResult = ConnectionQualityTester.computeQualityMetrics(listOf(700L, 750L, 800L, 720L, 730L))
        assertEquals(ConnectionQualityTier.POOR, poorResult.tier)

        val unreachableResult = ConnectionQualityTester.computeQualityMetrics(listOf(120L, -1L, -1L, -1L, -1L))
        assertEquals(80, unreachableResult.packetLossPercent)
        assertEquals(ConnectionQualityTier.UNREACHABLE, unreachableResult.tier)
    }
}
