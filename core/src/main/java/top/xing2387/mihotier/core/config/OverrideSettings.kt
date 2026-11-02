package top.xing2387.mihotier.core.config

import android.content.Context
import top.xing2387.mihotier.core.storage.AndroidStorageProvider
import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

data class OverrideSettings(
    val enableOverride: Boolean = true,
    val enableCustomRules: Boolean = false,
    val customRules: String = "# 每行一条规则，将优先插入到配置 rules 最前面\n# 示例：\n# DOMAIN-SUFFIX,google.com,PROXY\n# IP-CIDR,192.168.1.0/24,DIRECT,no-resolve\n",
    val enableCustomHosts: Boolean = false,
    val customHosts: String = "# 每行一条域名映射 (格式: 域名: IP)\n# 示例：\n# localhost: 127.0.0.1\n",
    val mixedPort: String = "",
    val mode: String = "Keep",       // "Keep", "rule", "global", "direct"
    val allowLan: String = "Keep",   // "Keep", "true", "false"
    val ipv6: String = "Keep",       // "Keep", "true", "false"
    val logLevel: String = "Keep",   // "Keep", "info", "warning", "error", "debug", "silent"
    val overrideDns: Boolean = true,
    val nameservers: String = "114.114.114.114, 223.5.5.5, 8.8.8.8"
)

object OverrideSettingsRepository {
    private const val PREFS_NAME = "clash_override_settings"

    private fun getStore(context: Context? = null): KeyValueStore {
        if (context != null && !PlatformStorage.isInitialized()) {
            PlatformStorage.init(AndroidStorageProvider(context))
        }
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun load(context: Context? = null): OverrideSettings {
        val store = getStore(context)
        val defaults = OverrideSettings()
        return OverrideSettings(
            enableOverride = store.getBoolean("enable_override", defaults.enableOverride),
            enableCustomRules = store.getBoolean("enable_custom_rules", defaults.enableCustomRules),
            customRules = store.getString("custom_rules", defaults.customRules) ?: defaults.customRules,
            enableCustomHosts = store.getBoolean("enable_custom_hosts", defaults.enableCustomHosts),
            customHosts = store.getString("custom_hosts", defaults.customHosts) ?: defaults.customHosts,
            mixedPort = store.getString("mixed_port", defaults.mixedPort) ?: defaults.mixedPort,
            mode = store.getString("mode", defaults.mode) ?: defaults.mode,
            allowLan = store.getString("allow_lan", defaults.allowLan) ?: defaults.allowLan,
            ipv6 = store.getString("ipv6", defaults.ipv6) ?: defaults.ipv6,
            logLevel = store.getString("log_level", defaults.logLevel) ?: defaults.logLevel,
            overrideDns = store.getBoolean("override_dns", defaults.overrideDns),
            nameservers = store.getString("nameservers", defaults.nameservers) ?: defaults.nameservers
        )
    }

    fun save(context: Context? = null, settings: OverrideSettings) {
        val store = getStore(context)
        store.putBoolean("enable_override", settings.enableOverride)
        store.putBoolean("enable_custom_rules", settings.enableCustomRules)
        store.putString("custom_rules", settings.customRules)
        store.putBoolean("enable_custom_hosts", settings.enableCustomHosts)
        store.putString("custom_hosts", settings.customHosts)
        store.putString("mixed_port", settings.mixedPort)
        store.putString("mode", settings.mode)
        store.putString("allow_lan", settings.allowLan)
        store.putString("ipv6", settings.ipv6)
        store.putString("log_level", settings.logLevel)
        store.putBoolean("override_dns", settings.overrideDns)
        store.putString("nameservers", settings.nameservers)
    }
}
