package top.xing2387.mihotier.core

import android.content.Context
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.core.vpn.UnifiedVpnService

/**
 * Lightweight, read-only diagnostics collector. This module ONLY observes and
 * reports; it never changes bridge/VPN behaviour. Used so that when the user
 * hits a problem on a real device they can export one text report for analysis.
 */
object Diagnostics {
    private const val MAX_LOG = 400
    private val logs = ConcurrentLinkedQueue<String>()
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.getDefault())
    @Volatile private var lastCrash: String? = null

    /** Called from MainApplication's global uncaught-exception handler. */
    fun recordCrash(t: Throwable, source: String) {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        lastCrash = "[${now()}] CRASH($source): ${sw.toString()}"
        log("CRASH", "$source: ${t.javaClass.simpleName}: ${t.message}")
    }

    /** Add one timeline entry. Safe from any thread. */
    fun log(tag: String, message: String) {
        val line = "[${now()}] $tag: $message"
        logs.add(line)
        while (logs.size > MAX_LOG) logs.poll()
        // Also mirror to logcat so `adb logcat` can follow a live session
        // without exporting a report every time.
        android.util.Log.i("MihoTier/$tag", message)
    }

    @Synchronized private fun now() = fmt.format(Date())

    private fun redact(value: String?): String {
        if (value.isNullOrBlank()) return value ?: ""
        // Mask secrets / keys regardless of key name; keep enough structure to debug.
        return value.replace(Regex("(network[-_ ]?secret|password|secret|private[-_ ]?key)\\s*[:=]\\s*[\"']?[^\"',\\s\\n]+", RegexOption.IGNORE_CASE)) {
            val sep = if (it.value.contains(':')) ":" else "="
            "${it.value.substringBefore(sep)}$sep \"***\""
        }
    }

    /** Build the full plain-text diagnostic report. */
    fun buildReport(context: Context): String {
        val sb = StringBuilder()
        sb.appendLine("===== MihoTier Diagnostic Report =====")
        sb.appendLine("generated: ${now()}")
        try {
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            else @Suppress("DEPRECATION") context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
            sb.appendLine("app: ${pi.versionName} (code $code)")
        } catch (e: Exception) { sb.appendLine("app: unknown (${e.message})") }
        sb.appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), ${Build.SUPPORTED_ABIS.joinToString(",")}")
        sb.appendLine("versions: mihomo=v1.19.35, easytier(go)=v2.7.0, EasyTier-JNI=removed")
        sb.appendLine()
        sb.appendLine("--- runtime state ---")
        sb.appendLine("vpnRunning=${UnifiedVpnService.isRunning()}")
        val st = try { EasyTierRepository.runtimeState.value } catch (e: Exception) { null }
        val bridgeOn = try { EasyTierRepository.bridgeEnabled.value.toString() } catch (e: Exception) { "?" }
        val runtimeDesc = st?.let {
            "isRunning=${it.isRunning}, bridgeConnected=${it.bridgeConnected}, ipv4=${it.allocatedIpv4}, network=${it.networkName}, nat=${it.natType}, peers=${it.peers.size}, routes=${it.routes.size}, lastError=${it.lastError}"
        } ?: "unavailable"
        val discovered = try { EasyTierRepository.getDiscoveredNetworks(context).joinToString(",") } catch (e: Exception) { "err:" + e.message }
        sb.appendLine("bridgeEnabled=$bridgeOn")
        sb.appendLine("runtime=$runtimeDesc")
        sb.appendLine("discoveredNetworks=$discovered")
        sb.appendLine()
        sb.appendLine("--- last crash ---")
        sb.appendLine(lastCrash ?: "(none recorded)")
        sb.appendLine()
        sb.appendLine("--- timeline (last ${logs.size}) ---")
        logs.forEach { sb.appendLine(redact(it)) }
        sb.appendLine("===== end =====")
        return sb.toString()
    }
}
