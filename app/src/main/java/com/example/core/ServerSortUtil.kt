package com.example.core

import com.example.data.model.ServerConfig

enum class ServerSortMode(
    val id: String,
    val labelFa: String,
    val labelEn: String
) {
    LATENCY_ASC("latency_asc", "پینگ پایین اول ⚡", "Lowest Ping First ⚡"),
    MANUAL_DRAG("manual_drag", "جابه جایی دستی ↕", "Manual Drag ↕"),
    NEWEST("newest", "جدیدترین", "Newest"),
    NAME_ASC("name_asc", "نام (الفبا)", "Name (A-Z)"),
    PROTOCOL("protocol", "پروتکل", "Protocol");

    companion object {
        fun fromId(id: String?): ServerSortMode =
            entries.firstOrNull { it.id == id } ?: LATENCY_ASC
    }
}

object ServerSortUtil {

    /**
     * Sorts [servers] according to [mode]:
     * - [ServerSortMode.LATENCY_ASC]: Measured healthy pings (> 0ms) sorted strictly ascending (lowest ping first),
     *   followed by untested (-1ms), followed by failed/timed-out (0ms) at the very end.
     * - [ServerSortMode.MANUAL_DRAG]: Orders by user's persisted drag sequence [customOrderIds],
     *   appending newly imported servers (sorted by lowest ping first) at the end.
     */
    fun sortServers(
        servers: List<ServerConfig>,
        mode: ServerSortMode,
        customOrderIds: List<Long> = emptyList()
    ): List<ServerConfig> {
        return when (mode) {
            ServerSortMode.LATENCY_ASC -> servers.sortedWith(lowestPingFirstComparator())
            ServerSortMode.MANUAL_DRAG -> {
                if (customOrderIds.isEmpty()) {
                    servers.sortedWith(lowestPingFirstComparator())
                } else {
                    val indexMap = HashMap<Long, Int>(customOrderIds.size)
                    customOrderIds.forEachIndexed { idx, id -> indexMap[id] = idx }
                    servers.sortedWith(
                        compareBy<ServerConfig> { indexMap[it.id] ?: Int.MAX_VALUE }
                            .thenBy { latencyBucket(it.lastLatency) }
                            .thenBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
                            .thenByDescending { it.id }
                    )
                }
            }
            ServerSortMode.NEWEST -> servers.sortedByDescending { it.id }
            ServerSortMode.NAME_ASC -> servers.sortedWith(
                compareBy<ServerConfig> { it.name.lowercase() }
                    .thenBy { latencyBucket(it.lastLatency) }
                    .thenBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
            )
            ServerSortMode.PROTOCOL -> servers.sortedWith(
                compareBy<ServerConfig> { it.protocol.uppercase() }
                    .thenBy { latencyBucket(it.lastLatency) }
                    .thenBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
            )
        }
    }

    /**
     * Tier 0: Valid measured latency (> 0 ms), ordered smallest ms to largest ms.
     * Tier 1: Untested (< 0 ms).
     * Tier 2: Failed / Timed out (0 ms) -> always pushed to the very bottom.
     */
    fun lowestPingFirstComparator(): Comparator<ServerConfig> =
        compareBy<ServerConfig> { latencyBucket(it.lastLatency) }
            .thenBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
            .thenByDescending { it.id }

    fun latencyBucket(latencyMs: Long): Int = when {
        latencyMs > 0L -> 0
        latencyMs < 0L -> 1
        else -> 2
    }

    fun moveItemInOrder(currentIds: List<Long>, fromIndex: Int, toIndex: Int): List<Long> {
        if (fromIndex !in currentIds.indices || toIndex !in currentIds.indices || fromIndex == toIndex) {
            return currentIds
        }
        val mutable = currentIds.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}
