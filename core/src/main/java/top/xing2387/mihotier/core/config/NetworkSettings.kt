package top.xing2387.mihotier.core.config

import android.content.Context
import top.xing2387.mihotier.core.storage.AndroidStorageProvider
import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

data class NetworkSettings(
    val routeSystemTraffic: Boolean = true,
    val bypassPrivateNetwork: Boolean = true,
    val dnsHijacking: Boolean = true,
    val allowBypass: Boolean = true,
    val allowIpv6: Boolean = false,
    val systemProxy: Boolean = true,
    val stackMode: String = "System Stack",
    val accessControlMode: String = "Allow all apps",
    val accessControlPackages: Set<String> = emptySet()
)

object NetworkSettingsRepository {
    private const val PREFS_NAME = "clash_network_settings"

    private fun getStore(context: Context? = null): KeyValueStore {
        if (context != null && !PlatformStorage.isInitialized()) {
            PlatformStorage.init(AndroidStorageProvider(context))
        }
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun load(context: Context? = null): NetworkSettings {
        val store = getStore(context)
        return NetworkSettings(
            routeSystemTraffic = store.getBoolean("route_system_traffic", true),
            bypassPrivateNetwork = store.getBoolean("bypass_private_network", true),
            dnsHijacking = store.getBoolean("dns_hijacking", true),
            allowBypass = store.getBoolean("allow_bypass", true),
            allowIpv6 = store.getBoolean("allow_ipv6", false),
            systemProxy = store.getBoolean("system_proxy", true),
            stackMode = store.getString("stack_mode", "System Stack") ?: "System Stack",
            accessControlMode = store.getString("access_control_mode", "Allow all apps") ?: "Allow all apps",
            accessControlPackages = store.getStringSet("access_control_packages", emptySet())
        )
    }

    fun save(context: Context? = null, settings: NetworkSettings) {
        val store = getStore(context)
        store.putBoolean("route_system_traffic", settings.routeSystemTraffic)
        store.putBoolean("bypass_private_network", settings.bypassPrivateNetwork)
        store.putBoolean("dns_hijacking", settings.dnsHijacking)
        store.putBoolean("allow_bypass", settings.allowBypass)
        store.putBoolean("allow_ipv6", settings.allowIpv6)
        store.putBoolean("system_proxy", settings.systemProxy)
        store.putString("stack_mode", settings.stackMode)
        store.putString("access_control_mode", settings.accessControlMode)
        store.putStringSet("access_control_packages", settings.accessControlPackages)
    }
}
