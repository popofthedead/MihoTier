package top.xing2387.mihotier.core.config

import top.xing2387.mihotier.core.Diagnostics

import mobile.Mobile

import android.content.Context
import android.content.Intent
import android.util.Log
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
import org.json.JSONArray
import org.json.JSONObject
import top.xing2387.mihotier.core.vpn.UnifiedVpnService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class NetworkingMethod(val label: String) {
    PUBLIC_SERVER("公共服务器"),
    MANUAL("手动指定"),
    STANDALONE("独立节点")
}

data class EasyTierPortForward(
    val proto: String = "tcp",
    val bindAddr: String = "0.0.0.0:8080",
    val dstAddr: String = "10.144.144.2:80"
)

data class EasyTierNetworkProfile(
    val id: String = UUID.randomUUID().toString(),
    val instanceName: String = "easytier",
    val hostname: String = "",
    val dhcp: Boolean = true,
    val virtualIpv4: String = "",
    val networkLength: Int = 24,
    val networkName: String = "easytier",
    val networkSecret: String = "",
    val networkingMethod: NetworkingMethod = NetworkingMethod.PUBLIC_SERVER,
    val publicServerUrl: String = "tcp://public.easytier.top:11010",
    val peerUrls: List<String> = emptyList(),
    val listenerUrls: List<String> = listOf(
        "tcp://0.0.0.0:0",
        "udp://0.0.0.0:0",
        "wg://0.0.0.0:0"
    ),
    val proxyCidrs: List<String> = emptyList(),
    val socks5Enabled: Boolean = true,
    val socks5Port: Int = 10888,
    val defaultProtocol: String = "tcp",
    val devName: String = "easytier0",
    val mtu: Int = 1380,
    val enableEncryption: Boolean = true,
    val enableIpv6: Boolean = true,
    val latencyFirst: Boolean = false,
    val enableExitNode: Boolean = false,
    val noTun: Boolean = true,
    val useSmoltcp: Boolean = true,
    val disableP2p: Boolean = false,
    val disableUdpHolePunching: Boolean = false,
    val relayAllPeerRpc: Boolean = false,
    val enableKcpProxy: Boolean = false,
    val enableQuicProxy: Boolean = false,
    val privateMode: Boolean = false,
    val portForwards: List<EasyTierPortForward> = emptyList(),
    val useCustomToml: Boolean = false,
    val customToml: String = ""
) {
    fun toTomlString(): String {
        if (useCustomToml && customToml.isNotBlank()) {
            return customToml
        }

        val sb = StringBuilder()
        val safeInstanceId = try {
            UUID.fromString(id).toString()
        } catch (_: Exception) {
            UUID.nameUUIDFromBytes(id.toByteArray()).toString()
        }

        sb.appendLine("instance_name = ${escapeTomlString(instanceName.ifBlank { "easytier" })}")
        sb.appendLine("instance_id = ${escapeTomlString(safeInstanceId)}")
        if (hostname.isNotBlank()) {
            sb.appendLine("hostname = ${escapeTomlString(hostname.trim())}")
        }
        sb.appendLine("dhcp = $dhcp")
        if (!dhcp && virtualIpv4.isNotBlank() && virtualIpv4.trim() != "0.0.0.0") {
            val cleanIp = virtualIpv4.trim().substringBefore("/")
            val prefix = networkLength.coerceIn(1, 32)
            sb.appendLine("ipv4 = ${escapeTomlString("$cleanIp/$prefix")}")
        }

        if (listenerUrls.isNotEmpty()) {
            val joined = listenerUrls.joinToString(", ") { escapeTomlString(it.trim()) }
            sb.appendLine("listeners = [$joined]")
        } else {
            sb.appendLine("listeners = []")
        }

        if (socks5Enabled && socks5Port in 1..65535) {
            sb.appendLine("socks5_proxy = ${escapeTomlString("socks5://0.0.0.0:$socks5Port")}")
        }

        sb.appendLine()
        sb.appendLine("[network_identity]")
        sb.appendLine("network_name = ${escapeTomlString(networkName.ifBlank { "easytier" })}")
        sb.appendLine("network_secret = ${escapeTomlString(networkSecret)}")

        val activePeers = when (networkingMethod) {
            NetworkingMethod.PUBLIC_SERVER -> {
                if (publicServerUrl.isNotBlank()) listOf(publicServerUrl.trim()) else emptyList()
            }
            NetworkingMethod.MANUAL -> peerUrls.map { it.trim() }.filter { it.isNotEmpty() }
            NetworkingMethod.STANDALONE -> emptyList()
        }

        activePeers.forEach { uri ->
            sb.appendLine()
            sb.appendLine("[[peer]]")
            sb.appendLine("uri = ${escapeTomlString(uri)}")
        }

        proxyCidrs.map { it.trim() }.filter { it.isNotEmpty() }.forEach { cidrStr ->
            sb.appendLine()
            sb.appendLine("[[proxy_network]]")
            sb.appendLine("cidr = ${escapeTomlString(cidrStr)}")
        }

        portForwards.forEach { pf ->
            if (pf.bindAddr.isNotBlank() && pf.dstAddr.isNotBlank()) {
                sb.appendLine()
                sb.appendLine("[[port_forward]]")
                sb.appendLine("proto = ${escapeTomlString(pf.proto.lowercase())}")
                sb.appendLine("bind_addr = ${escapeTomlString(pf.bindAddr.trim())}")
                sb.appendLine("dst_addr = ${escapeTomlString(pf.dstAddr.trim())}")
            }
        }

        sb.appendLine()
        sb.appendLine("[flags]")
        sb.appendLine("default_protocol = ${escapeTomlString(defaultProtocol)}")
        if (devName.isNotBlank()) {
            sb.appendLine("dev_name = ${escapeTomlString(devName.trim())}")
        }
        sb.appendLine("enable_encryption = $enableEncryption")
        sb.appendLine("enable_ipv6 = $enableIpv6")
        sb.appendLine("mtu = ${mtu.coerceIn(576, 9000)}")
        sb.appendLine("latency_first = $latencyFirst")
        sb.appendLine("enable_exit_node = $enableExitNode")
        sb.appendLine("no_tun = $noTun")
        sb.appendLine("use_smoltcp = $useSmoltcp")
        sb.appendLine("bind_device = false")
        sb.appendLine("disable_p2p = $disableP2p")
        sb.appendLine("relay_all_peer_rpc = $relayAllPeerRpc")
        sb.appendLine("disable_udp_hole_punching = $disableUdpHolePunching")
        sb.appendLine("enable_kcp_proxy = $enableKcpProxy")
        sb.appendLine("enable_quic_proxy = $enableQuicProxy")
        sb.appendLine("private_mode = $privateMode")

        return sb.toString()
    }

    private fun escapeTomlString(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        return "\"$escaped\""
    }
}

data class EasyTierPeerNodeInfo(
    val peerId: String,
    val hostname: String,
    val virtualIpv4: String,
    val tunnelProto: String,
    val natType: String,
    val latencyMs: Int,
    val lossRate: String,
    val rxBytes: String,
    val txBytes: String,
    val isRelay: Boolean = false,
    val isPublicServer: Boolean = false
)

data class EasyTierRouteItem(
    val peerId: String,
    val hostname: String,
    val ipv4: String,
    val nextHop: String,
    val cost: Int,
    val proxyCidrs: List<String>
)

data class EasyTierRuntimeState(
    val isRunning: Boolean = false,
    val bridgeConnected: Boolean = false,
    val runningProfileId: String? = null,
    val runningProfileName: String = "",
    val allocatedIpv4: String = "",
    val networkName: String = "",
    val hostname: String = "",
    val socks5Portal: String = "",
    val natType: String = "Unknown",
    val uptimeSec: Long = 0L,
    val rxSpeed: Long = 0L,
    val txSpeed: Long = 0L,
    val rxTotalBytes: Long = 0L,
    val txTotalBytes: Long = 0L,
    val peers: List<EasyTierPeerNodeInfo> = emptyList(),
    val routes: List<EasyTierRouteItem> = emptyList(),
    val eventLogs: List<String> = emptyList(),
    val lastError: String = ""
)

data class EasyTierBridgeRoutingInfo(
    val enabled: Boolean,
    val socks5Port: Int,
    val cidrs: List<Pair<String, Int>>
) {
    val cidrStrings: List<String>
        get() = cidrs.map { "${it.first}/${it.second}" }
}

data class EasyTierStandaloneTunConfig(
    val enabled: Boolean = false,
    val localIp: String = "",
    val prefixLength: Int = 24,
    val mtu: Int = 1380,
    val routes: List<Pair<String, Int>> = emptyList()
)

object EasyTierRepository {
    private const val PREFS_NAME = "easytier_profiles_prefs"
    private const val KEY_PROFILES_JSON = "profiles_json"
    private const val KEY_SELECTED_ID = "selected_profile_id"
    private const val KEY_LAST_ALLOCATED_IPV4 = "last_allocated_ipv4"
    private const val KEY_LAST_PROXY_CIDRS = "last_proxy_cidrs"
    private const val KEY_DISCOVERED_NETWORKS = "discovered_easytier_networks"
    private const val KEY_BRIDGE_ENABLED = "bridge_enabled"
    private const val KEY_MIGRATED_EPHEMERAL_LISTENERS = "migrated_ephemeral_listeners_v1"
    private const val KEY_MIGRATED_DEFAULTS_V2 = "migrated_defaults_v2"

    private val LEGACY_DEFAULT_LISTENERS = setOf(
        "tcp://0.0.0.0:11010",
        "udp://0.0.0.0:11010",
        "wg://0.0.0.0:11011"
    )
    private val DEFAULT_EPHEMERAL_LISTENERS = listOf(
        "tcp://0.0.0.0:0",
        "udp://0.0.0.0:0",
        "wg://0.0.0.0:0"
    )

    private val _profiles = MutableStateFlow<List<EasyTierNetworkProfile>>(emptyList())
    val profiles: StateFlow<List<EasyTierNetworkProfile>> = _profiles.asStateFlow()

    private val _selectedProfileId = MutableStateFlow("")
    val selectedProfileId: StateFlow<String> = _selectedProfileId.asStateFlow()

    private val _runtimeState = MutableStateFlow(EasyTierRuntimeState())
    val runtimeState: StateFlow<EasyTierRuntimeState> = _runtimeState.asStateFlow()

    private val _runningProfile = MutableStateFlow<EasyTierNetworkProfile?>(null)
    val runningProfile: StateFlow<EasyTierNetworkProfile?> = _runningProfile.asStateFlow()

    // Bridge on/off is independent of the global VPN switch. Defaults to ON
    // so existing users keep the previous behaviour until they toggle it off.
    private val _bridgeEnabled = MutableStateFlow(true)
    val bridgeEnabled: StateFlow<Boolean> = _bridgeEnabled.asStateFlow()

    fun setBridgeEnabled(context: Context, enabled: Boolean) {
        val changed = _bridgeEnabled.value != enabled
        _bridgeEnabled.value = enabled
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BRIDGE_ENABLED, enabled).apply()
        if (!enabled) {
            _runtimeState.value = _runtimeState.value.copy(
                peers = emptyList(), routes = emptyList(), lastError = "",
                bridgeConnected = false,
                isRunning = UnifiedVpnService.isRunning()
            )
        }
        // Rebuild the mihomo config right away so the easytier outbound is
        // added/removed immediately instead of waiting for the next VPN start.
        // (The old reload-loop crash was the YAML indent bug, fixed in 1.4.4;
        // restartVpn is safe now — see 1.4.10 verification.)
        if (changed && UnifiedVpnService.isRunning()) {
            UnifiedVpnService.reloadIfRunning(context)
        }
    }

    /** Networks discovered from the running EasyTier core (overlay + home LAN). */
    fun getDiscoveredNetworks(context: Context): List<String> {
        init(context)
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DISCOVERED_NETWORKS, "").orEmpty()
            .split(",").filter { it.isNotBlank() }.distinct()
    }

    @Volatile private var _bridgeConnecting: Boolean = false

    /**
     * Actively start the mihomo-managed EasyTier outbound and discover the
     * DHCP-assigned virtual network plus advertised home LAN subnets.
     * Must be called AFTER the VPN (and thus mihomo config with the outbound) is up.
     */
    fun ensureBridgeStarted(context: Context): Result<String> {
        if (!_bridgeEnabled.value) return Result.failure(IllegalStateException("EasyTier 桥接开关未打开"))
        if (!UnifiedVpnService.isRunning()) return Result.failure(IllegalStateException("请先启动 VPN"))
        if (_bridgeConnecting) {
            Diagnostics.log("Bridge", "already connecting, skip")
            return Result.success("连接中")
        }
        _bridgeConnecting = true
        return try {
            val statusRaw = Mobile.ensureEasyTierStarted(15000L)
            val status = JSONObject(statusRaw)
            val running = status.optBoolean("running", false)
            if (!running) {
                val err = status.optString("error_msg", "EasyTier 启动失败")
                _runtimeState.value = _runtimeState.value.copy(lastError = err)
                // Dump what mihomo actually registered so the failure is diagnosable
                // instead of just "not found".
                val dumped = runCatching { Mobile.dumpProxies() }.getOrElse { "dump-error: ${it.message}" }
                Diagnostics.log("Bridge", "start failed: $err")
                Diagnostics.log("Bridge", "registered proxies: $dumped")
                return Result.failure(IllegalStateException(err))
            }
            val netRaw = Mobile.getEasyTierNetworks()
            val networks = JSONObject(netRaw).optJSONArray("networks")?.let { arr ->
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.distinct().sorted()
            } ?: emptyList()
            val sig = networks.joinToString(",")
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val oldSig = prefs.getString(KEY_DISCOVERED_NETWORKS, "").orEmpty()
            prefs.edit().putString(KEY_DISCOVERED_NETWORKS, sig).apply()
            Diagnostics.log("Bridge", "started OK, networks=[$sig], changed=${sig != oldSig}")
            refreshManagedState(true)
            // Reload mihomo only when the discovered rule set actually changed.
            // The signature guard prevents the restart loop that broke v1.4.0.
            if (sig != oldSig && sig.isNotBlank()) {
                UnifiedVpnService.reloadIfRunning(context)
            }
            Result.success(sig)
        } catch (e: Throwable) {
            _runtimeState.value = _runtimeState.value.copy(lastError = "启动 EasyTier 失败: ${e.message}")
            Diagnostics.log("Bridge", "exception: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        } finally {
            _bridgeConnecting = false
        }
    }

    fun setLastError(message: String) {
        _runtimeState.value = _runtimeState.value.copy(lastError = message)
    }

    fun clearLastError() {
        _runtimeState.value = _runtimeState.value.copy(lastError = "")
    }

    fun clearEventLogs() {
        synchronized(historicalLogs) {
            historicalLogs.clear()
            seenRawEvents.clear()
        }
        _runtimeState.value = _runtimeState.value.copy(eventLogs = emptyList())
    }

    private val historicalLogs = mutableListOf<String>()
    private val seenRawEvents = LinkedHashSet<String>()

    private var appContext: Context? = null
    private val repoScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var pollingJob: Job? = null
    private var initialized = false

    @Volatile
    private var lastTrafficSampleTimeMs: Long = 0L
    @Volatile
    private var lastRxTotalBytes: Long = 0L
    @Volatile
    private var lastTxTotalBytes: Long = 0L

    fun init(context: Context) {
        appContext = context.applicationContext
        if (initialized && _profiles.value.isNotEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PROFILES_JSON, null)
        val loaded = if (!raw.isNullOrBlank()) {
            parseProfilesJson(raw)
        } else {
            emptyList()
        }

        val migratedListenersFlag = prefs.getBoolean(KEY_MIGRATED_EPHEMERAL_LISTENERS, false)
        val migratedDefaultsV2Flag = prefs.getBoolean(KEY_MIGRATED_DEFAULTS_V2, false)
        var migratedAny = false
        val finalProfiles = loaded.ifEmpty {
            listOf(
                EasyTierNetworkProfile(
                    id = UUID.randomUUID().toString(),
                    instanceName = "easytier",
                    hostname = "MihoTier-Node",
                    dhcp = true,
                    virtualIpv4 = "",
                    networkLength = 24,
                    networkName = "easytier",
                    networkSecret = "",
                    networkingMethod = NetworkingMethod.MANUAL,
                    publicServerUrl = "tcp://public.easytier.top:11010",
                    peerUrls = emptyList()
                )
            )
        }.map { profile ->
            var updated = profile
            if (!migratedListenersFlag && updated.listenerUrls.isNotEmpty() && updated.listenerUrls.all { it in LEGACY_DEFAULT_LISTENERS }) {
                migratedAny = true
                updated = updated.copy(listenerUrls = DEFAULT_EPHEMERAL_LISTENERS)
            }
            if (!migratedDefaultsV2Flag) {
                val cleanedIpv4 = if (updated.virtualIpv4 == "10.144.144.1") "" else updated.virtualIpv4
                val cleanedPeers = updated.peerUrls.filterNot { it == "tcp://public.easytier.top:11010" }
                if (cleanedIpv4 != updated.virtualIpv4 || cleanedPeers != updated.peerUrls) {
                    migratedAny = true
                    updated = updated.copy(
                        virtualIpv4 = cleanedIpv4,
                        peerUrls = cleanedPeers
                    )
                }
            }
            updated
        }

        _profiles.value = finalProfiles
        val savedSelected = prefs.getString(KEY_SELECTED_ID, null)
        _selectedProfileId.value = if (finalProfiles.any { it.id == savedSelected }) {
            savedSelected!!
        } else {
            finalProfiles.first().id
        }

        if (loaded.isEmpty() || migratedAny) {
            saveToPrefs(context)
        }
        if (!migratedListenersFlag || !migratedDefaultsV2Flag) {
            prefs.edit()
                .putBoolean(KEY_MIGRATED_EPHEMERAL_LISTENERS, true)
                .putBoolean(KEY_MIGRATED_DEFAULTS_V2, true)
                .apply()
        }
        initialized = true
        _bridgeEnabled.value = prefs.getBoolean(KEY_BRIDGE_ENABLED, true)
        refreshManagedState(UnifiedVpnService.isRunning())
    }

    fun selectProfile(context: Context, id: String) {
        if (_profiles.value.any { it.id == id }) {
            _selectedProfileId.value = id
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED_ID, id)
                .apply()
        }
    }

    fun createProfile(context: Context, name: String): EasyTierNetworkProfile {
        val cleanName = name.trim().ifEmpty { "easytier-${_profiles.value.size + 1}" }
        val newProfile = EasyTierNetworkProfile(
            id = UUID.randomUUID().toString(),
            instanceName = cleanName,
            hostname = "MihoTier-Android",
            dhcp = true,
            virtualIpv4 = "",
            networkLength = 24,
            networkName = cleanName,
            networkSecret = "",
            networkingMethod = NetworkingMethod.PUBLIC_SERVER,
            peerUrls = emptyList()
        )
        _profiles.value = _profiles.value + newProfile
        _selectedProfileId.value = newProfile.id
        saveToPrefs(context)
        return newProfile
    }

    fun updateProfile(context: Context, updated: EasyTierNetworkProfile) {
        _profiles.value = _profiles.value.map { if (it.id == updated.id) updated else it }
        saveToPrefs(context)
    }

    fun deleteProfile(context: Context, id: String): Boolean {
        if (_profiles.value.size <= 1) return false
        if (_runtimeState.value.isRunning && _runtimeState.value.runningProfileId == id) {
            stopNetwork()
        }
        val remaining = _profiles.value.filterNot { it.id == id }
        _profiles.value = remaining
        if (_selectedProfileId.value == id) {
            _selectedProfileId.value = remaining.first().id
        }
        saveToPrefs(context)
        return true
    }

    fun isValidIpv4(ip: String): Boolean {
        val trimmed = ip.trim().substringBefore("/")
        val parts = trimmed.split(".")
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        if (octets[0] == 0 || octets[0] == 127) return false
        return true
    }

    fun validateProfile(profile: EasyTierNetworkProfile): String {
        if (profile.networkName.trim().isEmpty()) {
            return "网络名称不能为空"
        }

        if (!profile.dhcp) {
            val ip = profile.virtualIpv4.trim()
            if (ip.isEmpty() || ip == "0.0.0.0") {
                return "关闭 DHCP 时必须指定虚拟 IPv4 地址 (例如 10.144.144.1)"
            }
            if (!isValidIpv4(ip)) {
                return "虚拟 IPv4 地址格式不正确: $ip"
            }
            if (profile.networkLength !in 8..30) {
                return "子网掩码前缀长度必须在 8 到 30 之间"
            }
        }

        when (profile.networkingMethod) {
            NetworkingMethod.PUBLIC_SERVER -> {
                val s = profile.publicServerUrl.trim()
                if (s.isEmpty()) {
                    return "公共服务器地址不能为空"
                }
                if (!s.contains("://")) {
                    return "公共服务器地址缺少协议前缀 (例如 tcp:// 或 udp://)"
                }
            }
            NetworkingMethod.MANUAL -> {
                val validPeers = profile.peerUrls.map { it.trim() }.filter { it.isNotEmpty() }
                if (validPeers.isEmpty()) {
                    return "手动指定组网方式需要至少添加一个对端节点地址 (例如 tcp://x.x.x.x:11010)"
                }
                for (peer in validPeers) {
                    if (!peer.contains("://")) {
                        return "对端地址缺少协议前缀: $peer (例如 tcp://$peer)"
                    }
                }
            }
            NetworkingMethod.STANDALONE -> {
                // Standalone doesn't require peers
            }
        }

        // Networking is now hosted by mihomo's native easytier outbound; no local
        // SOCKS5 port and no JNI TOML validation to check here.
        return ""
    }

    fun validateToml(tomlStr: String): String {
        // Native TOML validation was only needed by the removed JNI EasyTier core.
        // mihomo's easytier outbound validates the structured config itself.
        return ""
    }

    /**
     * EasyTier is now hosted by mihomo's native `type: easytier` outbound and shares
     * the single UnifiedVpnService lifecycle. There is no separate JNI instance to
     * start/stop; calling these keeps the old UI call sites working while the real
     * on/off switch is the global VPN toggle.
     */
    fun startNetwork(context: Context, profile: EasyTierNetworkProfile): Result<Unit> {
        appContext = context.applicationContext
        updateProfile(context, profile)
        selectProfile(context, profile.id)
        _runningProfile.value = profile.copy()
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val log = "[$timeStr] [INFO] EasyTier 已交由 mihomo 托管，等待 VPN 启动后按需连接: ${profile.instanceName}"
        synchronized(historicalLogs) {
            historicalLogs.clear()
            historicalLogs.add(log)
        }
        _runtimeState.value = _runtimeState.value.copy(
            runningProfileId = profile.id,
            runningProfileName = profile.instanceName,
            eventLogs = synchronized(historicalLogs) { historicalLogs.toList() },
            lastError = ""
        )
        // Ensure mihomo config reflects the newly selected profile if VPN is already up.
        UnifiedVpnService.reloadIfRunning(context)
        return Result.success(Unit)
    }

    fun stopNetwork(): Result<Unit> {
        _runningProfile.value = null
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val log = "[$timeStr] [INFO] EasyTier 已停止托管（mihomo 出站随 VPN 关闭）"
        synchronized(historicalLogs) { historicalLogs.add(log) }
        _runtimeState.value = EasyTierRuntimeState(
            eventLogs = synchronized(historicalLogs) { historicalLogs.toList() }
        )
        return Result.success(Unit)
    }

    fun restartNetwork(context: Context, profile: EasyTierNetworkProfile): Result<Unit> {
        updateProfile(context, profile)
        UnifiedVpnService.reloadIfRunning(context)
        return startNetwork(context, profile)
    }

    /**
     * Reflect mihomo-managed state. `vpnRunning` comes from UnifiedVpnService; the
     * easytier outbound itself is lazy-started by mihomo on first matching traffic.
     */
    fun refreshManagedState(vpnRunning: Boolean) {
        val profile = _runningProfile.value
            ?: _profiles.value.find { it.id == _selectedProfileId.value }
            ?: _profiles.value.firstOrNull()
        val wasRunning = _runtimeState.value.isRunning

        // Pull the live snapshot from the mihomo-managed EasyTier outbound (Go layer),
        // which internally calls easytier-go ListPeer/ListRoute/ShowNodeInfo.
        var running = false
        var allocatedIpv4 = ""
        var networkName = profile?.networkName ?: "easytier"
        var hostname = ""
        var natType = "Unknown"
        var errorMsg = ""
        var totalRx = 0L
        var totalTx = 0L
        var peerNodes = emptyList<EasyTierPeerNodeInfo>()
        var routeItems = emptyList<EasyTierRouteItem>()
        if (vpnRunning) {
            try {
                val raw = Mobile.queryEasyTierStatus()
                if (!raw.isNullOrBlank() && raw != "{}") {
                    val json = JSONObject(raw)
                    running = json.optBoolean("running", false)
                    errorMsg = json.optString("error_msg", "")
                    val rawIp = json.optString("ipv4", "")
                    allocatedIpv4 = if (rawIp.isNotBlank()) rawIp
                        else if (profile?.dhcp == false && profile.virtualIpv4.isNotBlank())
                            "${profile.virtualIpv4}/${profile.networkLength}"
                        else "由 mihomo 动态分配"
                    if (json.optString("hostname", "").isNotBlank()) hostname = json.optString("hostname")
                    natType = json.optString("nat_type", "Unknown")
                    totalRx = json.optLong("total_rx_bytes", 0L).coerceAtLeast(0L)
                    totalTx = json.optLong("total_tx_bytes", 0L).coerceAtLeast(0L)

                    val peersArray = json.optJSONArray("peers") ?: JSONArray()
                    val peers = mutableListOf<EasyTierPeerNodeInfo>()
                    for (i in 0 until peersArray.length()) {
                        val po = peersArray.optJSONObject(i) ?: continue
                        peers.add(EasyTierPeerNodeInfo(
                            peerId = po.optString("peer_id", ""),
                            hostname = po.optString("hostname", "unknown"),
                            virtualIpv4 = po.optString("ipv4", ""),
                            tunnelProto = po.optString("tunnel_proto", "UDP"),
                            natType = po.optString("nat_type", "Unknown"),
                            latencyMs = po.optInt("latency_ms", 0),
                            lossRate = po.optString("loss_rate", "0.0%"),
                            rxBytes = po.optString("rx_bytes", "0 B"),
                            txBytes = po.optString("tx_bytes", "0 B"),
                            isRelay = po.optBoolean("is_relay", false),
                            isPublicServer = po.optBoolean("is_public_server", false)
                        ))
                    }
                    peerNodes = peers

                    val routesArray = json.optJSONArray("routes") ?: JSONArray()
                    val routes = mutableListOf<EasyTierRouteItem>()
                    for (i in 0 until routesArray.length()) {
                        val ro = routesArray.optJSONObject(i) ?: continue
                        val cidrs = mutableListOf<String>()
                        ro.optJSONArray("proxy_cidrs")?.let { ca ->
                            for (j in 0 until ca.length()) cidrs.add(ca.optString(j))
                        }
                        routes.add(EasyTierRouteItem(
                            peerId = ro.optString("peer_id", ""),
                            hostname = ro.optString("hostname", ""),
                            ipv4 = ro.optString("ipv4", ""),
                            nextHop = ro.optString("next_hop", ""),
                            cost = ro.optInt("cost", 1),
                            proxyCidrs = cidrs
                        ))
                    }
                    routeItems = routes
                } else {
                    errorMsg = "EasyTier 出站待命（首个内网请求触发连接）"
                }
            } catch (e: Throwable) {
                errorMsg = "读取 EasyTier 状态失败: ${e.message ?: "未知错误"}"
            }
        }

        // Derive speeds from cumulative byte counters.
        val nowMs = System.currentTimeMillis()
        val elapsedMs = nowMs - lastTrafficSampleTimeMs
        val (rxSpeed, txSpeed) = if (lastTrafficSampleTimeMs <= 0L || elapsedMs >= 400L) {
            val spd = if (lastTrafficSampleTimeMs > 0L && elapsedMs > 0L) {
                ((totalRx - lastRxTotalBytes).coerceAtLeast(0L) * 1000 / elapsedMs) to
                    ((totalTx - lastTxTotalBytes).coerceAtLeast(0L) * 1000 / elapsedMs)
            } else 0L to 0L
            lastTrafficSampleTimeMs = nowMs
            lastRxTotalBytes = totalRx
            lastTxTotalBytes = totalTx
            spd
        } else _runtimeState.value.rxSpeed to _runtimeState.value.txSpeed

        _runtimeState.value = _runtimeState.value.copy(
            isRunning = vpnRunning,
            bridgeConnected = vpnRunning && running,
            runningProfileId = if (vpnRunning) (profile?.id ?: _runtimeState.value.runningProfileId) else null,
            runningProfileName = if (vpnRunning) (profile?.instanceName ?: "easytier") else "",
            networkName = networkName,
            hostname = hostname.ifBlank { profile?.hostname ?: "MihoTier-Android" },
            allocatedIpv4 = allocatedIpv4,
            socks5Portal = "mihomo 托管（无 SOCKS5）",
            natType = natType,
            uptimeSec = if (vpnRunning) _runtimeState.value.uptimeSec else 0L,
            rxSpeed = rxSpeed,
            txSpeed = txSpeed,
            rxTotalBytes = totalRx,
            txTotalBytes = totalTx,
            peers = peerNodes,
            routes = routeItems,
            lastError = if (!vpnRunning) _runtimeState.value.lastError
                else if (!running && errorMsg.isNotBlank()) errorMsg
                else ""
        )
        if (vpnRunning && !wasRunning) {
            val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            synchronized(historicalLogs) {
                historicalLogs.add("[$timeStr] [INFO] mihomo VPN 已启动，EasyTier 出站待命（有内网流量即连接）")
            }
            _runtimeState.value = _runtimeState.value.copy(
                eventLogs = synchronized(historicalLogs) { historicalLogs.toList() }
            )
        } else if (!vpnRunning && wasRunning) {
            val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            synchronized(historicalLogs) {
                historicalLogs.add("[$timeStr] [INFO] mihomo VPN 已停止，EasyTier 出站关闭")
            }
            _runtimeState.value = _runtimeState.value.copy(
                eventLogs = synchronized(historicalLogs) { historicalLogs.toList() }
            )
        }
    }

    /** Kept for old call sites; state is driven by refreshManagedState now. */
    fun refreshRuntimeStatus(activeProfile: EasyTierNetworkProfile? = null) {
        refreshManagedState(UnifiedVpnService.isRunning())
    }


    /**
     * Static bridge routing for mihomo's native easytier outbound.
     * CIDRs come from user configuration (proxyCidrs + static IPv4), no JNI runtime state.
     */
    fun getBridgeRoutingInfo(context: Context): EasyTierBridgeRoutingInfo {
        init(context)
        val profile = _runningProfile.value
            ?: _profiles.value.find { it.id == _selectedProfileId.value }
            ?: _profiles.value.firstOrNull()

        val cidrs = LinkedHashSet<Pair<String, Int>>()
        if (profile != null && !profile.dhcp && profile.virtualIpv4.isNotBlank()) {
            normalizeToNetworkCidr("${profile.virtualIpv4}/${profile.networkLength}")?.let { cidrs.add(it) }
        }
        profile?.proxyCidrs?.forEach { c ->
            normalizeToNetworkCidr(c)?.let { cidrs.add(it) }
        }
        // Also honor dynamically discovered networks (overlay + home LAN) from the core.
        getDiscoveredNetworks(context).forEach { c -> normalizeToNetworkCidr(c)?.let { cidrs.add(it) } }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_LAST_PROXY_CIDRS, null)
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.forEach { c -> normalizeToNetworkCidr(c)?.let { cidrs.add(it) } }

        return EasyTierBridgeRoutingInfo(
            enabled = profile != null && _bridgeEnabled.value,
            socks5Port = profile?.socks5Port ?: 10888,
            cidrs = cidrs.toList()
        )
    }

    /**
     * No standalone JNI TUN exists anymore. EasyTier runs inside mihomo and shares
     * the single VPN TUN, so this always reports disabled.
     */
    fun getStandaloneTunConfig(context: Context): EasyTierStandaloneTunConfig =
        EasyTierStandaloneTunConfig(enabled = false)

    /**
     * Parses a host IPv4 address and prefix (e.g. "10.126.126.2/24" -> "10.126.126.2" to 24)
     * without masking host bits.
     */
    fun parseHostIpAndPrefix(raw: String, defaultPrefix: Int = 24): Pair<String, Int>? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || !cleaned[0].isDigit()) return null
        val parts = cleaned.split("/")
        val ipStr = parts[0].trim()
        val prefix = if (parts.size > 1) {
            parts[1].trim().toIntOrNull() ?: return null
        } else {
            defaultPrefix
        }.coerceIn(1, 32)

        val octets = ipStr.split(".")
        if (octets.size != 4) return null
        val b0 = octets[0].toIntOrNull() ?: return null
        val b1 = octets[1].toIntOrNull() ?: return null
        val b2 = octets[2].toIntOrNull() ?: return null
        val b3 = octets[3].toIntOrNull() ?: return null
        if (b0 !in 0..255 || b1 !in 0..255 || b2 !in 0..255 || b3 !in 0..255) return null
        if (b0 == 0 || b0 == 127) return null

        return "$b0.$b1.$b2.$b3" to prefix
    }

    /**
     * Parses an IPv4 address or CIDR string (e.g. "192.168.100.3/24" or "192.168.100.16")
     * and masks the host bits to return the canonical network address and prefix length
     * (e.g. "192.168.100.0" to 24).
     */
    fun normalizeToNetworkCidr(raw: String, defaultPrefix: Int = 24): Pair<String, Int>? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || !cleaned[0].isDigit()) return null
        val parts = cleaned.split("/")
        val ipStr = parts[0].trim()
        val prefix = if (parts.size > 1) {
            parts[1].trim().toIntOrNull() ?: return null
        } else {
            defaultPrefix
        }.coerceIn(1, 32)

        val octets = ipStr.split(".")
        if (octets.size != 4) return null
        val b0 = octets[0].toIntOrNull() ?: return null
        val b1 = octets[1].toIntOrNull() ?: return null
        val b2 = octets[2].toIntOrNull() ?: return null
        val b3 = octets[3].toIntOrNull() ?: return null
        if (b0 !in 0..255 || b1 !in 0..255 || b2 !in 0..255 || b3 !in 0..255) return null
        if (b0 == 0 || b0 == 127) return null

        val ipInt = (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        val mask = if (prefix == 32) -1 else (-1 shl (32 - prefix))
        val netInt = ipInt and mask

        val n0 = (netInt ushr 24) and 0xFF
        val n1 = (netInt ushr 16) and 0xFF
        val n2 = (netInt ushr 8) and 0xFF
        val n3 = netInt and 0xFF
        return "$n0.$n1.$n2.$n3" to prefix
    }

    private fun formatEasyTierEvent(rawJson: String): String {
        return try {
            val obj = JSONObject(rawJson)
            val timeRaw = obj.optString("time", "")
            val timeShort = if (timeRaw.contains("T")) {
                timeRaw.substringAfter("T").take(8)
            } else {
                timeRaw.take(19)
            }
            val eventObj = obj.optJSONObject("event")
            if (eventObj != null) {
                val eventType = eventObj.keys().asSequence().firstOrNull() ?: "Event"
                val eventVal = eventObj.opt(eventType)
                val detailStr = when (eventVal) {
                    is JSONObject -> "\n" + eventVal.toString(2)
                    is JSONArray -> "\n" + eventVal.toString(2)
                    else -> {
                        val str = eventVal?.toString().orEmpty()
                        val trimmed = str.trim()
                        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                            try { "\n" + JSONObject(trimmed).toString(2) } catch (_: Exception) { " $str" }
                        } else if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                            try { "\n" + JSONArray(trimmed).toString(2) } catch (_: Exception) { " $str" }
                        } else {
                            " $str"
                        }
                    }
                }
                "[$timeShort] $eventType:$detailStr"
            } else {
                try {
                    obj.toString(2)
                } catch (_: Exception) {
                    rawJson
                }
            }
        } catch (_: Exception) {
            rawJson
        }
    }

    private fun saveToPrefs(context: Context) {
        val arr = JSONArray()
        _profiles.value.forEach { p ->
            val obj = JSONObject().apply {
                put("id", p.id)
                put("instanceName", p.instanceName)
                put("hostname", p.hostname)
                put("dhcp", p.dhcp)
                put("virtualIpv4", p.virtualIpv4)
                put("networkLength", p.networkLength)
                put("networkName", p.networkName)
                put("networkSecret", p.networkSecret)
                put("networkingMethod", p.networkingMethod.name)
                put("publicServerUrl", p.publicServerUrl)
                put("peerUrls", JSONArray(p.peerUrls))
                put("listenerUrls", JSONArray(p.listenerUrls))
                put("proxyCidrs", JSONArray(p.proxyCidrs))
                put("socks5Enabled", p.socks5Enabled)
                put("socks5Port", p.socks5Port)
                put("defaultProtocol", p.defaultProtocol)
                put("devName", p.devName)
                put("mtu", p.mtu)
                put("enableEncryption", p.enableEncryption)
                put("enableIpv6", p.enableIpv6)
                put("latencyFirst", p.latencyFirst)
                put("enableExitNode", p.enableExitNode)
                put("noTun", p.noTun)
                put("useSmoltcp", p.useSmoltcp)
                put("disableP2p", p.disableP2p)
                put("disableUdpHolePunching", p.disableUdpHolePunching)
                put("relayAllPeerRpc", p.relayAllPeerRpc)
                put("enableKcpProxy", p.enableKcpProxy)
                put("enableQuicProxy", p.enableQuicProxy)
                put("privateMode", p.privateMode)
                val pfArr = JSONArray()
                p.portForwards.forEach { pf ->
                    pfArr.put(
                        JSONObject().apply {
                            put("proto", pf.proto)
                            put("bindAddr", pf.bindAddr)
                            put("dstAddr", pf.dstAddr)
                        }
                    )
                }
                put("portForwards", pfArr)
                put("useCustomToml", p.useCustomToml)
                put("customToml", p.customToml)
            }
            arr.put(obj)
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PROFILES_JSON, arr.toString())
            .putString(KEY_SELECTED_ID, _selectedProfileId.value)
            .apply()
    }

    private fun parseProfilesJson(raw: String): List<EasyTierNetworkProfile> {
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<EasyTierNetworkProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val peerUrls = mutableListOf<String>()
                obj.optJSONArray("peerUrls")?.let { ja ->
                    for (j in 0 until ja.length()) {
                        val s = ja.optString(j)
                        if (s.isNotBlank()) peerUrls.add(s)
                    }
                }
                val listenerUrls = mutableListOf<String>()
                obj.optJSONArray("listenerUrls")?.let { ja ->
                    for (j in 0 until ja.length()) {
                        val s = ja.optString(j)
                        if (s.isNotBlank()) listenerUrls.add(s)
                    }
                }
                val proxyCidrs = mutableListOf<String>()
                obj.optJSONArray("proxyCidrs")?.let { ja ->
                    for (j in 0 until ja.length()) {
                        val s = ja.optString(j)
                        if (s.isNotBlank()) proxyCidrs.add(s)
                    }
                }
                val portForwards = mutableListOf<EasyTierPortForward>()
                obj.optJSONArray("portForwards")?.let { ja ->
                    for (j in 0 until ja.length()) {
                        val pfObj = ja.optJSONObject(j) ?: continue
                        portForwards.add(
                            EasyTierPortForward(
                                proto = pfObj.optString("proto", "tcp"),
                                bindAddr = pfObj.optString("bindAddr", ""),
                                dstAddr = pfObj.optString("dstAddr", "")
                            )
                        )
                    }
                }
                val methodStr = obj.optString("networkingMethod", NetworkingMethod.MANUAL.name)
                val method = try {
                    NetworkingMethod.valueOf(methodStr)
                } catch (_: Exception) {
                    NetworkingMethod.MANUAL
                }

                result.add(
                    EasyTierNetworkProfile(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        instanceName = obj.optString("instanceName", "easytier"),
                        hostname = obj.optString("hostname", ""),
                        dhcp = obj.optBoolean("dhcp", true),
                        virtualIpv4 = obj.optString("virtualIpv4", ""),
                        networkLength = obj.optInt("networkLength", 24),
                        networkName = obj.optString("networkName", "easytier"),
                        networkSecret = obj.optString("networkSecret", ""),
                        networkingMethod = method,
                        publicServerUrl = obj.optString("publicServerUrl", "tcp://public.easytier.top:11010"),
                        peerUrls = peerUrls,
                        listenerUrls = listenerUrls.ifEmpty {
                            DEFAULT_EPHEMERAL_LISTENERS
                        },
                        proxyCidrs = proxyCidrs,
                        socks5Enabled = obj.optBoolean("socks5Enabled", true),
                        socks5Port = obj.optInt("socks5Port", 10888),
                        defaultProtocol = obj.optString("defaultProtocol", "tcp"),
                        devName = obj.optString("devName", "easytier0"),
                        mtu = obj.optInt("mtu", 1380),
                        enableEncryption = obj.optBoolean("enableEncryption", true),
                        enableIpv6 = obj.optBoolean("enableIpv6", true),
                        latencyFirst = obj.optBoolean("latencyFirst", false),
                        enableExitNode = obj.optBoolean("enableExitNode", false),
                        noTun = obj.optBoolean("noTun", true),
                        useSmoltcp = obj.optBoolean("useSmoltcp", true),
                        disableP2p = obj.optBoolean("disableP2p", false),
                        disableUdpHolePunching = obj.optBoolean("disableUdpHolePunching", false),
                        relayAllPeerRpc = obj.optBoolean("relayAllPeerRpc", false),
                        enableKcpProxy = obj.optBoolean("enableKcpProxy", false),
                        enableQuicProxy = obj.optBoolean("enableQuicProxy", false),
                        privateMode = obj.optBoolean("privateMode", false),
                        portForwards = portForwards,
                        useCustomToml = obj.optBoolean("useCustomToml", false),
                        customToml = obj.optString("customToml", "")
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
