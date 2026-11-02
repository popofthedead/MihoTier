package top.xing2387.mihotier.easytier

import top.xing2387.mihotier.core.engine.EasyTierBridge
import top.xing2387.mihotier.core.engine.EasyTierEngine

/**
 * Interface to pass socket file descriptors back to the VpnService for protection.
 */
interface SocketProtectCallback {
    fun protect(fd: Int): Boolean
}

/**
 * JNI Wrapper for EasyTier Rust Core (`easytier-core`).
 */
object EasyTierNative : EasyTierEngine {
    init {
        try {
            System.loadLibrary("easytier")
        } catch (_: Throwable) {
        }
        EasyTierBridge.engine = this
    }

    override fun validateConfig(configToml: String): String = nativeValidateConfig(configToml)
    override fun startEasyTier(configToml: String): Int = nativeStartEasyTier(configToml)
    override fun stopEasyTier(): Int = nativeStopEasyTier()
    override fun getLastError(): String = nativeGetLastError()
    override fun getNodeStatus(): String = nativeGetNodeStatus()

    /**
     * Validates an EasyTier TOML configuration string via `easytier_core::config::toml::TomlConfig`.
     * @return empty string if valid, or error description if invalid.
     */
    external fun nativeValidateConfig(configToml: String): String

    /**
     * Starts EasyTier node with the given TOML configuration.
     * @param configToml The EasyTier TOML configuration string.
     * @return 0 for success, non-zero for error.
     */
    external fun nativeStartEasyTier(configToml: String): Int

    /**
     * Stops the EasyTier node.
     * @return 0 for success, non-zero for error.
     */
    external fun nativeStopEasyTier(): Int

    /**
     * Gets the last error message from native EasyTier operations.
     */
    external fun nativeGetLastError(): String

    /**
     * Gets the current status of the EasyTier node (JSON format).
     */
    external fun nativeGetNodeStatus(): String

    /**
     * Attaches (fd > 0) or detaches (fd <= 0) an Android VpnService TUN file descriptor
     * to the running EasyTier instance.
     */
    external fun nativeSetTunFd(tunFd: Int): Int

    /**
     * Sets the callback to protect sockets created by EasyTier.
     */
    external fun nativeSetProtectSocketCallback(callback: SocketProtectCallback)
}
