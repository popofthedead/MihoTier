package top.xing2387.mihotier.core.config

import org.json.JSONArray
import org.json.JSONObject
import top.xing2387.mihotier.core.storage.KeyValueStore
import top.xing2387.mihotier.core.storage.PlatformStorage

/**
 * Key convention for the shared Access Control app list:
 * - Main user (userId = 0): plain package name (e.g. "com.tencent.mm")
 * - Clone user (userId > 0): "u<userId>:<packageName>" (e.g. "u10:com.tencent.mm")
 */
object UserSelectionKey {
    fun makeKey(userId: Int, packageName: String): String {
        return if (userId <= 0) packageName else "u${userId}:$packageName"
    }

    fun parseKey(key: String): Pair<Int, String> {
        if (key.startsWith("u")) {
            val colonIdx = key.indexOf(':')
            if (colonIdx > 1) {
                val uidUser = key.substring(1, colonIdx).toIntOrNull()
                val pkg = key.substring(colonIdx + 1)
                if (uidUser != null && uidUser > 0 && pkg.isNotEmpty()) {
                    return uidUser to pkg
                }
            }
        }
        return 0 to key
    }
}

data class UserNetworkPolicy(
    val userId: Int,
    val mode: String = POLICY_FOLLOW,
    val targetProxy: String = ""
) {
    companion object {
        const val POLICY_FOLLOW = "FOLLOW"
        const val POLICY_DEDICATED_GROUP = "DEDICATED_GROUP"
        const val POLICY_DIRECT = "DIRECT"
        const val POLICY_REJECT = "REJECT"
        const val POLICY_PROXY = "PROXY"

        fun dedicatedGroupName(userId: Int): String = "分身${userId}-网络"
    }
}

data class NetworkSettings(
    val routeSystemTraffic: Boolean = true,
    val bypassPrivateNetwork: Boolean = true,
    val dnsHijacking: Boolean = true,
    val allowBypass: Boolean = true,
    val allowIpv6: Boolean = false,
    val systemProxy: Boolean = true,
    val stackMode: String = "System Stack",
    val accessControlMode: String = "Allow all apps",
    val accessControlPackages: Set<String> = emptySet(),
    val enableMultiUserRouting: Boolean = true,
    val cloneAccessControlMode: String = "Allow all apps",
    val userNetworkPolicies: List<UserNetworkPolicy> = emptyList()
)

object NetworkSettingsRepository {
    private const val PREFS_NAME = "clash_network_settings"

    private fun getStore(): KeyValueStore {
        return PlatformStorage.getStore(PREFS_NAME)
    }

    fun load(): NetworkSettings {
        val store = getStore()
        return NetworkSettings(
            routeSystemTraffic = store.getBoolean("route_system_traffic", true),
            bypassPrivateNetwork = store.getBoolean("bypass_private_network", true),
            dnsHijacking = store.getBoolean("dns_hijacking", true),
            allowBypass = store.getBoolean("allow_bypass", true),
            allowIpv6 = store.getBoolean("allow_ipv6", false),
            systemProxy = store.getBoolean("system_proxy", true),
            stackMode = store.getString("stack_mode", "System Stack") ?: "System Stack",
            accessControlMode = store.getString("access_control_mode", "Allow all apps") ?: "Allow all apps",
            accessControlPackages = store.getStringSet("access_control_packages", emptySet()),
            enableMultiUserRouting = store.getBoolean("enable_multi_user_routing", true),
            cloneAccessControlMode = store.getString("clone_access_control_mode", "Allow all apps") ?: "Allow all apps",
            userNetworkPolicies = decodePolicies(store.getString("user_network_policies", null))
        )
    }

    fun save(settings: NetworkSettings) {
        val store = getStore()
        store.putBoolean("route_system_traffic", settings.routeSystemTraffic)
        store.putBoolean("bypass_private_network", settings.bypassPrivateNetwork)
        store.putBoolean("dns_hijacking", settings.dnsHijacking)
        store.putBoolean("allow_bypass", settings.allowBypass)
        store.putBoolean("allow_ipv6", settings.allowIpv6)
        store.putBoolean("system_proxy", settings.systemProxy)
        store.putString("stack_mode", settings.stackMode)
        store.putString("access_control_mode", settings.accessControlMode)
        store.putStringSet("access_control_packages", settings.accessControlPackages)
        store.putBoolean("enable_multi_user_routing", settings.enableMultiUserRouting)
        store.putString("clone_access_control_mode", settings.cloneAccessControlMode)
        store.putString("user_network_policies", encodePolicies(settings.userNetworkPolicies))
    }

    private fun decodePolicies(raw: String?): List<UserNetworkPolicy> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val userId = obj.optInt("userId", -1)
                    if (userId > 0) {
                        add(
                            UserNetworkPolicy(
                                userId = userId,
                                mode = obj.optString("mode", UserNetworkPolicy.POLICY_FOLLOW),
                                targetProxy = obj.optString("targetProxy", "")
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodePolicies(policies: List<UserNetworkPolicy>): String {
        val array = JSONArray()
        for (p in policies.sortedBy { it.userId }) {
            if (p.userId <= 0) continue
            val obj = JSONObject()
            obj.put("userId", p.userId)
            obj.put("mode", p.mode)
            obj.put("targetProxy", p.targetProxy)
            array.put(obj)
        }
        return array.toString()
    }
}
