package top.xing2387.mihotier.core.engine

/**
 * Interface abstraction for running and interacting with the native EasyTier engine.
 */
interface EasyTierEngine {
    fun validateConfig(configToml: String): String
    fun startEasyTier(configToml: String): Int
    fun stopEasyTier(): Int
    fun getLastError(): String
    fun getNodeStatus(): String
}

/**
 * Global bridge holding the registered EasyTierEngine implementation (Android JNI or Desktop Process/JNI).
 */
object EasyTierBridge {
    @Volatile
    var engine: EasyTierEngine? = null

    fun validateConfig(configToml: String): String =
        engine?.validateConfig(configToml) ?: ""

    fun startEasyTier(configToml: String): Int =
        engine?.startEasyTier(configToml) ?: -1

    fun stopEasyTier(): Int =
        engine?.stopEasyTier() ?: 0

    fun getLastError(): String =
        engine?.getLastError() ?: "EasyTierEngine not registered"

    fun getNodeStatus(): String =
        engine?.getNodeStatus() ?: ""
}
