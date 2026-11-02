package top.xing2387.mihotier.desktop.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import top.xing2387.mihotier.core.engine.EasyTierBridge
import top.xing2387.mihotier.core.engine.EasyTierEngine
import top.xing2387.mihotier.core.util.Logger
import top.xing2387.mihotier.desktop.config.DesktopEnvironment
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

class DesktopEasyTierEngine : EasyTierEngine {
    companion object {
        private const val TAG = "DesktopEasyTierEngine"
    }

    private var process: Process? = null
    private var logJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var lastError: String = ""

    init {
        EasyTierBridge.engine = this
    }

    override fun validateConfig(configToml: String): String {
        return ""
    }

    override fun startEasyTier(configToml: String): Int {
        if (process?.isAlive == true) {
            Logger.w(TAG, "EasyTier process is already running")
            return 0
        }

        val binary = DesktopEnvironment.findEasyTierBinary()
        if (binary == null) {
            lastError = "未找到 EasyTier 原生可执行文件 (easytier-core)。请放置在 ${DesktopEnvironment.binDir.absolutePath} 或项目 bin/ 目录中。"
            Logger.e(TAG, lastError)
            return -1
        }

        return try {
            val tomlFile = File(DesktopEnvironment.configDir, "easytier_active.toml")
            tomlFile.writeText(configToml)

            Logger.i(TAG, "Starting EasyTier: ${binary.absolutePath} -c ${tomlFile.absolutePath}")

            val pb = ProcessBuilder(binary.absolutePath, "-c", tomlFile.absolutePath)
            pb.redirectErrorStream(true)
            val proc = pb.start()
            process = proc

            logJob = scope.launch {
                try {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        while (proc.isAlive) {
                            val line = reader.readLine() ?: break
                            if (line.isNotBlank()) {
                                Logger.i("EasyTier", line)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Logger.d(TAG, "EasyTier log reader ended: ${e.message}")
                }
            }
            0
        } catch (e: Exception) {
            lastError = e.message ?: "Failed to start EasyTier process"
            Logger.e(TAG, lastError, e)
            -1
        }
    }

    override fun stopEasyTier(): Int {
        Logger.i(TAG, "Stopping EasyTier process...")
        logJob?.cancel()
        logJob = null

        process?.let { proc ->
            if (proc.isAlive) {
                proc.destroy()
                proc.waitFor(2, TimeUnit.SECONDS)
                if (proc.isAlive) {
                    proc.destroyForcibly()
                }
            }
        }
        process = null
        return 0
    }

    override fun getLastError(): String = lastError

    override fun getNodeStatus(): String = ""
}
