package top.xing2387.mihotier.core.model

/**
 * Platform-independent data structure for real-time and accumulated network traffic stats.
 */
data class TrafficStats(
    val upSpeed: Long = 0L,
    val downSpeed: Long = 0L,
    val upTotal: Long = 0L,
    val downTotal: Long = 0L,
    val easyTierUpSpeed: Long = 0L,
    val easyTierDownSpeed: Long = 0L,
    val easyTierUpTotal: Long = 0L,
    val easyTierDownTotal: Long = 0L,
    val tick: Long = 0L
)
