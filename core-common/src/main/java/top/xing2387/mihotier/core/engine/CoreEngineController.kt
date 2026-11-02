package top.xing2387.mihotier.core.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import top.xing2387.mihotier.core.model.TrafficStats

/**
 * Common interface to control core network engines (Mihomo & EasyTier).
 * Android implements this via UnifiedVpnService, Desktop implements this via local process manager.
 */
interface CoreEngineController {
    val isRunning: StateFlow<Boolean>
    val trafficStats: StateFlow<TrafficStats>
    val isEasyTierTunActive: StateFlow<Boolean>

    fun start()
    fun stop()
    fun reloadIfRunning()
    fun syncEasyTierTun()
}

/**
 * Bridge holding the active controller instance to avoid hardcoding platform-specific Services.
 */
object CoreEngineBridge {
    private val _fallbackRunning = MutableStateFlow(false)
    private val _fallbackStats = MutableStateFlow(TrafficStats())
    private val _fallbackTunActive = MutableStateFlow(false)

    @Volatile
    var controller: CoreEngineController? = null

    val isRunning: StateFlow<Boolean>
        get() = controller?.isRunning ?: _fallbackRunning.asStateFlow()

    val trafficStats: StateFlow<TrafficStats>
        get() = controller?.trafficStats ?: _fallbackStats.asStateFlow()

    val isEasyTierTunActive: StateFlow<Boolean>
        get() = controller?.isEasyTierTunActive ?: _fallbackTunActive.asStateFlow()

    fun start() {
        controller?.start()
    }

    fun stop() {
        controller?.stop()
    }

    fun toggle() {
        if (isRunning.value) stop() else start()
    }

    fun reloadIfRunning() {
        controller?.reloadIfRunning()
    }

    fun syncEasyTierTun() {
        controller?.syncEasyTierTun()
    }

    @Volatile
    var resetTunSignatureHandler: (() -> Unit)? = null

    fun resetEasyTierTunSignature() {
        resetTunSignatureHandler?.invoke()
    }
}
