package top.xing2387.mihotier.core.config

import android.content.Context
import top.xing2387.mihotier.core.storage.AndroidStorageProvider
import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

data class MetaFeaturesSettings(
    val enableMetaFeatures: Boolean = true,
    // Sniffer
    val snifferEnable: Boolean = true,
    val snifferOverrideDest: Boolean = false,
    val snifferForceDnsMapping: Boolean = true,
    val snifferParsePureIp: Boolean = true,
    // Process & Connection
    val findProcessMode: String = "always",          // "Keep", "always", "strict", "off"
    val unifiedDelay: String = "Keep",               // "Keep", "true", "false"
    val tcpConcurrent: String = "Keep",              // "Keep", "true", "false"
    val globalClientFingerprint: String = "Keep",    // "Keep", "chrome", "firefox", "safari", "ios", "android", "edge", "random"
    // GeoData & Cache
    val geodataLoader: String = "memconservative",   // "Keep", "memconservative", "standard"
    val geodataMode: String = "Keep",                // "Keep", "true", "false"
    val geoAutoUpdate: Boolean = false,
    val storeSelected: Boolean = true,
    val storeFakeIp: Boolean = false
)

object MetaFeaturesSettingsRepository {
    private const val PREFS_NAME = "clash_meta_features_settings"

    private fun getStore(context: Context? = null): KeyValueStore {
        if (context != null && !PlatformStorage.isInitialized()) {
            PlatformStorage.init(AndroidStorageProvider(context))
        }
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun load(context: Context? = null): MetaFeaturesSettings {
        val store = getStore(context)
        val defaults = MetaFeaturesSettings()
        return MetaFeaturesSettings(
            enableMetaFeatures = store.getBoolean("enable_meta_features", defaults.enableMetaFeatures),
            snifferEnable = store.getBoolean("sniffer_enable", defaults.snifferEnable),
            snifferOverrideDest = store.getBoolean("sniffer_override_dest", defaults.snifferOverrideDest),
            snifferForceDnsMapping = store.getBoolean("sniffer_force_dns_mapping", defaults.snifferForceDnsMapping),
            snifferParsePureIp = store.getBoolean("sniffer_parse_pure_ip", defaults.snifferParsePureIp),
            findProcessMode = store.getString("find_process_mode", defaults.findProcessMode) ?: defaults.findProcessMode,
            unifiedDelay = store.getString("unified_delay", defaults.unifiedDelay) ?: defaults.unifiedDelay,
            tcpConcurrent = store.getString("tcp_concurrent", defaults.tcpConcurrent) ?: defaults.tcpConcurrent,
            globalClientFingerprint = store.getString("global_client_fingerprint", defaults.globalClientFingerprint) ?: defaults.globalClientFingerprint,
            geodataLoader = store.getString("geodata_loader", defaults.geodataLoader) ?: defaults.geodataLoader,
            geodataMode = store.getString("geodata_mode", defaults.geodataMode) ?: defaults.geodataMode,
            geoAutoUpdate = store.getBoolean("geo_auto_update", defaults.geoAutoUpdate),
            storeSelected = store.getBoolean("store_selected", defaults.storeSelected),
            storeFakeIp = store.getBoolean("store_fake_ip", defaults.storeFakeIp)
        )
    }

    fun save(context: Context? = null, settings: MetaFeaturesSettings) {
        val store = getStore(context)
        store.putBoolean("enable_meta_features", settings.enableMetaFeatures)
        store.putBoolean("sniffer_enable", settings.snifferEnable)
        store.putBoolean("sniffer_override_dest", settings.snifferOverrideDest)
        store.putBoolean("sniffer_force_dns_mapping", settings.snifferForceDnsMapping)
        store.putBoolean("sniffer_parse_pure_ip", settings.snifferParsePureIp)
        store.putString("find_process_mode", settings.findProcessMode)
        store.putString("unified_delay", settings.unifiedDelay)
        store.putString("tcp_concurrent", settings.tcpConcurrent)
        store.putString("global_client_fingerprint", settings.globalClientFingerprint)
        store.putString("geodata_loader", settings.geodataLoader)
        store.putString("geodata_mode", settings.geodataMode)
        store.putBoolean("geo_auto_update", settings.geoAutoUpdate)
        store.putBoolean("store_selected", settings.storeSelected)
        store.putBoolean("store_fake_ip", settings.storeFakeIp)
    }
}
