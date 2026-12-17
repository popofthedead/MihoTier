package top.xing2387.mihotier.core.config

/**
 * Minimal, dependency-free parser for EasyTier's TOML config file, covering the
 * subset the Android app needs to import a server-shared profile:
 *
 *   dhcp = true
 *   ipv4 = "10.1.2.3/24"
 *   hostname = "..."
 *   listeners = ["tcp://0.0.0.0:11010"]
 *   [network_identity]
 *   network_name = "X"
 *   network_secret = "Y"
 *   [[peer]]
 *   uri = "tcp://host:11010"
 *   [flags]
 *   enable_encryption = true
 *
 * Unknown keys and tables are ignored on purpose: EasyTier keeps adding options,
 * and an import must never fail because of an option we do not model yet.
 */
object EasyTierTomlParser {

    data class Parsed(
        val dhcp: Boolean?,
        val ipv4: String?,
        val hostname: String?,
        val listeners: List<String>,
        val networkName: String?,
        val networkSecret: String?,
        val peers: List<String>,
        val enableEncryption: Boolean?,
        val warnings: List<String>
    ) {
        val hasNetworkIdentity: Boolean get() = !networkName.isNullOrBlank()
    }

    fun parse(text: String): Result<Parsed> {
        if (text.isBlank()) return Result.failure(IllegalArgumentException("配置内容为空"))
        var dhcp: Boolean? = null
        var ipv4: String? = null
        var hostname: String? = null
        var listeners = mutableListOf<String>()
        var networkName: String? = null
        var networkSecret: String? = null
        val peers = mutableListOf<String>()
        var enableEncryption: Boolean? = null
        val warnings = mutableListOf<String>()

        var table = ""            // "", "network_identity", "flags", "peer"
        var pendingArray = false  // inside a multi-line [ ... ] array

        text.lineSequence().forEachIndexed { idx, rawLine ->
            val lineNo = idx + 1
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEachIndexed

            // Table headers.
            if (line.startsWith("[[") && line.endsWith("]]")) {
                table = line.removePrefix("[[").removeSuffix("]]").trim()
                pendingArray = false
                return@forEachIndexed
            }
            if (line.startsWith("[") && line.endsWith("]")) {
                table = line.removePrefix("[").removeSuffix("]").trim()
                pendingArray = false
                return@forEachIndexed
            }

            val eq = line.indexOf('=')
            if (eq <= 0) {
                if (!pendingArray) warnings.add("第 $lineNo 行无法识别，已忽略")
                return@forEachIndexed
            }
            val key = line.substring(0, eq).trim()
            var value = line.substring(eq + 1).trim()

            // Multi-line arrays: accumulate until the closing bracket.
            if (value.startsWith("[") && !value.contains("]")) {
                pendingArray = true
                warnings.add("第 $lineNo 行数组跨行，暂不支持，已忽略")
                return@forEachIndexed
            }
            if (pendingArray) {
                if (value.contains("]")) pendingArray = false
                return@forEachIndexed
            }

            fun str(): String? = unquote(value)
            fun bool(): Boolean? = when (value.lowercase()) {
                "true" -> true
                "false" -> false
                else -> null
            }

            when (table) {
                "", "peer" -> when {
                    table == "peer" && key == "uri" -> str()?.takeIf { it.isNotBlank() }?.let { peers.add(it) }
                    table == "" && key == "dhcp" -> dhcp = bool()
                    table == "" && key == "ipv4" -> ipv4 = str()
                    table == "" && key == "hostname" -> hostname = str()
                    table == "" && key == "listeners" -> listeners = parseStringArray(value)
                }
                "network_identity" -> when (key) {
                    "network_name" -> networkName = str()
                    "network_secret" -> networkSecret = str()
                }
                "flags" -> when (key) {
                    "enable_encryption" -> enableEncryption = bool()
                }
            }
        }

        if (networkName.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("未找到 [network_identity] network_name，可能不是 EasyTier 配置"))
        }
        return Result.success(
            Parsed(
                dhcp = dhcp,
                ipv4 = ipv4,
                hostname = hostname,
                listeners = listeners,
                networkName = networkName,
                networkSecret = networkSecret,
                peers = peers.distinct(),
                enableEncryption = enableEncryption,
                warnings = warnings
            )
        )
    }

    private fun unquote(v: String): String? {
        val t = v.trim()
        if (t.length >= 2 && ((t.startsWith("\"") && t.endsWith("\"")) || (t.startsWith("'") && t.endsWith("'")))) {
            return t.substring(1, t.length - 1)
        }
        return t.ifBlank { null }
    }

    private fun parseStringArray(v: String): MutableList<String> {
        val out = mutableListOf<String>()
        val body = v.trim().removePrefix("[").removeSuffix("]")
        if (body.isBlank()) return out
        // Split on commas outside quotes.
        val sb = StringBuilder()
        var inQuote: Char? = null
        body.forEach { c ->
            when {
                inQuote != null -> {
                    if (c == inQuote) inQuote = null else sb.append(c)
                }
                c == '"' || c == '\'' -> inQuote = c
                c == ',' -> { sb.toString().trim().takeIf { it.isNotEmpty() }?.let { out.add(it) }; sb.clear() }
                else -> sb.append(c)
            }
        }
        sb.toString().trim().takeIf { it.isNotEmpty() }?.let { out.add(it) }
        return out
    }

    /**
     * Applies a parsed EasyTier config onto an existing profile, keeping the
     * profile's identity but replacing every networking field the file defines.
     */
    fun applyTo(profile: EasyTierNetworkProfile, parsed: Parsed): EasyTierNetworkProfile {
        val (ip, prefix) = splitCidr(parsed.ipv4)
        return profile.copy(
            dhcp = parsed.dhcp ?: profile.dhcp,
            virtualIpv4 = ip ?: profile.virtualIpv4,
            networkLength = prefix ?: profile.networkLength,
            hostname = parsed.hostname ?: profile.hostname,
            networkName = parsed.networkName ?: profile.networkName,
            networkSecret = parsed.networkSecret ?: profile.networkSecret,
            networkingMethod = if (parsed.peers.isEmpty()) NetworkingMethod.PUBLIC_SERVER else NetworkingMethod.MANUAL,
            peerUrls = parsed.peers,
            listenerUrls = parsed.listeners.ifEmpty { profile.listenerUrls },
            enableEncryption = parsed.enableEncryption ?: profile.enableEncryption,
            // Imported TOML is the source of truth; drop the old free-form override
            // so it cannot silently shadow the fields just imported.
            useCustomToml = false,
            customToml = ""
        )
    }

    private fun splitCidr(raw: String?): Pair<String?, Int?> {
        if (raw.isNullOrBlank()) return null to null
        val parts = raw.trim().split("/")
        val ip = parts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() }
        val prefix = parts.getOrNull(1)?.trim()?.toIntOrNull()?.takeIf { it in 1..32 }
        return ip to prefix
    }
}
