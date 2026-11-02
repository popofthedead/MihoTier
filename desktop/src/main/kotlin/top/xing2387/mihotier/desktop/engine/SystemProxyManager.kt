package top.xing2387.mihotier.desktop.engine

import top.xing2387.mihotier.core.util.Logger
import top.xing2387.mihotier.desktop.config.DesktopEnvironment
import java.io.File

object SystemProxyManager {
    private const val TAG = "SystemProxyManager"

    var isSystemProxyEnabled: Boolean = false
        private set

    fun setSystemProxy(enable: Boolean, httpPort: Int = 7890, socksPort: Int = 7891) {
        try {
            if (DesktopEnvironment.isWindows) {
                setWindowsProxy(enable, httpPort)
            } else if (DesktopEnvironment.isMac) {
                setMacProxy(enable, httpPort, socksPort)
            } else {
                setLinuxGnomeProxy(enable, httpPort, socksPort)
            }
            isSystemProxyEnabled = enable
            Logger.i(TAG, "System proxy set to: $enable (port: $httpPort)")
        } catch (e: Exception) {
            Logger.e(TAG, "Failed to set system proxy: ${e.message}", e)
        }
    }

    private fun setWindowsProxy(enable: Boolean, port: Int) {
        val enableVal = if (enable) 1 else 0
        Runtime.getRuntime().exec(
            arrayOf(
                "reg", "add",
                "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings",
                "/v", "ProxyEnable", "/t", "REG_DWORD", "/d", "$enableVal", "/f"
            )
        ).waitFor()

        if (enable) {
            Runtime.getRuntime().exec(
                arrayOf(
                    "reg", "add",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings",
                    "/v", "ProxyServer", "/t", "REG_SZ", "/d", "127.0.0.1:$port", "/f"
                )
            ).waitFor()
        }
    }

    private fun setMacProxy(enable: Boolean, httpPort: Int, socksPort: Int) {
        val services = listOf("Wi-Fi", "Ethernet")
        for (service in services) {
            try {
                if (enable) {
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setwebproxy", service, "127.0.0.1", "$httpPort")).waitFor()
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setsecurewebproxy", service, "127.0.0.1", "$httpPort")).waitFor()
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setsocksfirewallproxy", service, "127.0.0.1", "$socksPort")).waitFor()
                } else {
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setwebproxystate", service, "off")).waitFor()
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setsecurewebproxystate", service, "off")).waitFor()
                    Runtime.getRuntime().exec(arrayOf("networksetup", "-setsocksfirewallproxystate", service, "off")).waitFor()
                }
            } catch (_: Exception) {}
        }
    }

    private fun setLinuxGnomeProxy(enable: Boolean, httpPort: Int, socksPort: Int) {
        try {
            if (enable) {
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy", "mode", "'manual'")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.http", "host", "'127.0.0.1'")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.http", "port", "$httpPort")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.https", "host", "'127.0.0.1'")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.https", "port", "$httpPort")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.socks", "host", "'127.0.0.1'")).waitFor()
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy.socks", "port", "$socksPort")).waitFor()
            } else {
                Runtime.getRuntime().exec(arrayOf("gsettings", "set", "org.gnome.system.proxy", "mode", "'none'")).waitFor()
            }
        } catch (_: Exception) {}
    }
}
