package top.xing2387.mihotier.desktop.config

import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.core.config.ProfileRepository
import top.xing2387.mihotier.core.storage.DesktopStorageProvider
import top.xing2387.mihotier.core.storage.PlatformStorage
import top.xing2387.mihotier.core.util.Logger
import java.io.File

object DesktopEnvironment {
    private const val TAG = "DesktopEnvironment"

    val isWindows: Boolean = System.getProperty("os.name", "").lowercase().contains("win")
    val isMac: Boolean = System.getProperty("os.name", "").lowercase().contains("mac")
    val isLinux: Boolean = !isWindows && !isMac

    val userHome: String = System.getProperty("user.home") ?: "."

    val appDir: File = when {
        isWindows -> File(System.getenv("APPDATA") ?: userHome, "mihotier")
        isMac -> File(userHome, "Library/Application Support/mihotier")
        else -> {
            val xdg = System.getenv("XDG_CONFIG_HOME")
            if (!xdg.isNullOrBlank()) File(xdg, "mihotier") else File(userHome, ".config/mihotier")
        }
    }.apply { mkdirs() }

    val configDir: File = File(appDir, "config").apply { mkdirs() }
    val binDir: File = File(appDir, "bin").apply { mkdirs() }
    val logsDir: File = File(appDir, "logs").apply { mkdirs() }

    fun init() {
        Logger.i(TAG, "Initializing DesktopEnvironment at ${appDir.absolutePath}")
        PlatformStorage.init(DesktopStorageProvider(configDir))
        ProfileRepository.init()
        EasyTierRepository.init()
    }

    fun findMihomoBinary(): File? {
        val exeName = if (isWindows) "mihomo.exe" else "mihomo"
        // 1. Check app bin dir
        val appBin = File(binDir, exeName)
        if (appBin.exists() && appBin.canExecute()) return appBin

        // 2. Check local project bin dir
        val projectBin = File("bin", exeName)
        if (projectBin.exists() && projectBin.canExecute()) return projectBin

        // 3. Check system PATH
        val pathEnv = System.getenv("PATH") ?: ""
        val sep = if (isWindows) ";" else ":"
        for (dir in pathEnv.split(sep)) {
            val candidate = File(dir, exeName)
            if (candidate.exists() && candidate.canExecute()) return candidate
        }
        return null
    }

    fun findEasyTierBinary(): File? {
        val exeName = if (isWindows) "easytier-core.exe" else "easytier-core"
        // 1. Check app bin dir
        val appBin = File(binDir, exeName)
        if (appBin.exists() && appBin.canExecute()) return appBin

        // 2. Check local project bin dir
        val projectBin = File("bin", exeName)
        if (projectBin.exists() && projectBin.canExecute()) return projectBin

        // 3. Check system PATH
        val pathEnv = System.getenv("PATH") ?: ""
        val sep = if (isWindows) ";" else ":"
        for (dir in pathEnv.split(sep)) {
            val candidate = File(dir, exeName)
            if (candidate.exists() && candidate.canExecute()) return candidate
        }
        return null
    }
}
