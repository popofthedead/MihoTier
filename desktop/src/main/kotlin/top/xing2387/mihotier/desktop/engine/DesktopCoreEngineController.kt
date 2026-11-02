package top.xing2387.mihotier.desktop.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import top.xing2387.mihotier.core.config.ConfigManager
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.core.engine.CoreEngineController
import top.xing2387.mihotier.core.model.TrafficStats
import top.xing2387.mihotier.core.util.Logger
import top.xing2387.mihotier.desktop.config.DesktopEnvironment
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class DesktopCoreEngineController : CoreEngineController {
    companion object {
        private const val TAG = "DesktopCoreEngine"
    }

    private val _isRunning = MutableStateFlow(false)
    override val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _trafficStats = MutableStateFlow(TrafficStats())
    override val trafficStats: StateFlow<TrafficStats> = _trafficStats.asStateFlow()

    private val _isEasyTierTunActive = MutableStateFlow(false)
    override val isEasyTierTunActive: StateFlow<Boolean> = _isEasyTierTunActive.asStateFlow()

    private var mihomoProcess: Process? = null
    private var trafficJob: Job? = null
    private var logReaderJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    init {
        CoreEngineBridge.controller = this
    }

    override fun start() {
        if (_isRunning.value) {
            Logger.w(TAG, "Mihomo is already running")
            return
        }

        val binary = DesktopEnvironment.findMihomoBinary()
        if (binary == null) {
            val msg = "未找到 Mihomo 原生二进制文件。请将 mihomo 放置在 ${DesktopEnvironment.binDir.absolutePath} 或项目 bin/ 目录中。"
            Logger.e(TAG, msg)
            throw IllegalStateException(msg)
        }

        try {
            // 1. Generate active config
            val configContent = ConfigManager.generateOverriddenConfig()
            val configFile = File(DesktopEnvironment.configDir, "active_config.yaml")
            configFile.writeText(configContent)

            Logger.i(TAG, "Starting Mihomo process: ${binary.absolutePath} -d ${DesktopEnvironment.configDir.absolutePath} -f ${configFile.absolutePath}")

            val pb = ProcessBuilder(
                binary.absolutePath,
                "-d", DesktopEnvironment.configDir.absolutePath,
                "-f", configFile.absolutePath
            )
            pb.redirectErrorStream(true)
            val proc = pb.start()
            mihomoProcess = proc

            // Read output logs
            logReaderJob = scope.launch {
                try {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        while (proc.isAlive) {
                            val line = reader.readLine() ?: break
                            if (line.isNotBlank()) {
                                Logger.i("Mihomo", line)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Logger.d(TAG, "Process output reader stopped: ${e.message}")
                }
            }

            // Start traffic monitoring
            startTrafficPolling()

            _isRunning.value = true
            Logger.i(TAG, "Mihomo started successfully")
        } catch (e: Exception) {
            Logger.e(TAG, "Failed to start Mihomo: ${e.message}", e)
            stop()
            throw e
        }
    }

    override fun stop() {
        Logger.i(TAG, "Stopping Mihomo...")
        trafficJob?.cancel()
        trafficJob = null

        logReaderJob?.cancel()
        logReaderJob = null

        mihomoProcess?.let { proc ->
            if (proc.isAlive) {
                proc.destroy()
                proc.waitFor(2, TimeUnit.SECONDS)
                if (proc.isAlive) {
                    proc.destroyForcibly()
                }
            }
        }
        mihomoProcess = null

        SystemProxyManager.setSystemProxy(false)
        _trafficStats.value = TrafficStats()
        _isRunning.value = false
        Logger.i(TAG, "Mihomo stopped")
    }

    override fun syncEasyTierTun() {
        // Desktop handles EasyTier TUN or routing independently
    }

    override fun reloadIfRunning() {
        if (!_isRunning.value || mihomoProcess == null) return

        scope.launch {
            try {
                val configContent = ConfigManager.generateOverriddenConfig()
                val configFile = File(DesktopEnvironment.configDir, "active_config.yaml")
                configFile.writeText(configContent)

                val body = "{\"path\":\"${configFile.absolutePath.replace("\\", "\\\\")}\"}"
                    .toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url("http://127.0.0.1:9090/configs?force=true")
                    .put(body)
                    .build()

                httpClient.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        Logger.i(TAG, "Mihomo configuration reloaded via REST API")
                    } else {
                        Logger.w(TAG, "REST reload failed (${res.code}), restarting process...")
                        stop()
                        start()
                    }
                }
            } catch (e: Exception) {
                Logger.e(TAG, "Failed to reload config: ${e.message}, restarting process...", e)
                try {
                    stop()
                    start()
                } catch (_: Exception) {}
            }
        }
    }

    private fun startTrafficPolling() {
        trafficJob?.cancel()
        trafficJob = scope.launch {
            delay(1000)
            while (isActive && mihomoProcess?.isAlive == true) {
                try {
                    val req = Request.Builder().url("http://127.0.0.1:9090/traffic").get().build()
                    httpClient.newCall(req).execute().use { res ->
                        if (res.isSuccessful) {
                            val bodyStr = res.body?.string()
                            if (!bodyStr.isNullOrBlank()) {
                                val json = JSONObject(bodyStr)
                                val up = json.optLong("up", 0L)
                                val down = json.optLong("down", 0L)
                                val current = _trafficStats.value
                                _trafficStats.value = TrafficStats(
                                    upSpeed = up,
                                    downSpeed = down,
                                    upTotal = current.upTotal + up,
                                    downTotal = current.downTotal + down
                                )
                            }
                        }
                    }
                } catch (_: Exception) {
                    // API might not be immediately ready
                }
                delay(1000)
            }
        }
    }
}
