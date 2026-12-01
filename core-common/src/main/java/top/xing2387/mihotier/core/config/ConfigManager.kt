package top.xing2387.mihotier.core.config

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.xing2387.mihotier.core.storage.PlatformStorage
import java.io.File
import java.util.concurrent.TimeUnit

data class OriginalConfigSnapshot(
    val profileName: String,
    val hasProfileFile: Boolean,
    val rawYaml: String,
    val mixedPort: String?,
    val mode: String?,
    val allowLan: String?,
    val ipv6: String?,
    val logLevel: String?,
    val dnsEnabled: String?,
    val dnsEnhancedMode: String?,
    val dnsNameservers: List<String>,
    val dnsSectionYaml: String,
    val hostsSectionYaml: String,
    val hostsList: List<String>,
    val rulesList: List<String>,
    val findProcessMode: String? = null,
    val unifiedDelay: String? = null,
    val tcpConcurrent: String? = null,
    val globalClientFingerprint: String? = null,
    val geodataLoader: String? = null,
    val geodataMode: String? = null,
    val snifferEnabled: String? = null
)

object ConfigManager {
    private const val CONFIG_DIR_NAME = "config"

    private val DEFAULT_FALLBACK_YAML = """
        mixed-port: 7890
        allow-lan: true
        mode: rule
        log-level: info
        dns:
          enable: true
          listen: 0.0.0.0:1053
          enhanced-mode: fake-ip
          fake-ip-range: 198.18.0.1/16
          nameserver:
            - 114.114.114.114
            - 8.8.8.8
        rules:
          - MATCH,DIRECT
    """.trimIndent()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun getConfigDir(): File {
        val dir = File(PlatformStorage.getFilesDir(), CONFIG_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Get the un-overridden raw YAML config and parsed snapshot of the active profile.
     */
    fun getOriginalConfigSnapshot(): OriginalConfigSnapshot {
        ProfileRepository.init()
        val activeProfile = ProfileRepository.getActiveProfile()
        var rawYaml = DEFAULT_FALLBACK_YAML
        var hasFile = false

        if (activeProfile != null) {
            val file = File(getConfigDir(), "${activeProfile.id}.yaml")
            if (file.exists()) {
                rawYaml = file.readText()
                hasFile = true
            }
        }

        val profileName = activeProfile?.name ?: "内置默认配置 (Default)"
        return parseOriginalSnapshot(profileName, hasFile, rawYaml)
    }

    private fun parseOriginalSnapshot(
        profileName: String,
        hasProfileFile: Boolean,
        rawYaml: String
    ): OriginalConfigSnapshot {
        fun extractTopScalar(key: String): String? {
            val regex = Regex("""(?m)^${Regex.escape(key)}\s*:\s*([^\n#]+)""")
            return regex.find(rawYaml)?.groupValues?.get(1)?.trim()?.trim('\'', '"')
        }

        val mixedPort = extractTopScalar("mixed-port") ?: extractTopScalar("port")
        val mode = extractTopScalar("mode")
        val allowLan = extractTopScalar("allow-lan")
        val ipv6 = extractTopScalar("ipv6")
        val logLevel = extractTopScalar("log-level")
        val findProcessMode = extractTopScalar("find-process-mode")
        val unifiedDelay = extractTopScalar("unified-delay")
        val tcpConcurrent = extractTopScalar("tcp-concurrent")
        val globalClientFingerprint = extractTopScalar("global-client-fingerprint")
        val geodataLoader = extractTopScalar("geodata-loader")
        val geodataMode = extractTopScalar("geodata-mode")

        val dnsBlock = extractTopLevelBlock(rawYaml, "dns")
        val hostsBlock = extractTopLevelBlock(rawYaml, "hosts")
        val rulesBlock = extractTopLevelBlock(rawYaml, "rules")
        val snifferBlock = extractTopLevelBlock(rawYaml, "sniffer")

        val dnsEnabled = Regex("""(?m)^\s+enable\s*:\s*([^\n#]+)""")
            .find(dnsBlock)?.groupValues?.get(1)?.trim()
        val dnsEnhancedMode = Regex("""(?m)^\s+enhanced-mode\s*:\s*([^\n#]+)""")
            .find(dnsBlock)?.groupValues?.get(1)?.trim()
        val snifferEnabled = Regex("""(?m)^\s+enable\s*:\s*([^\n#]+)""")
            .find(snifferBlock)?.groupValues?.get(1)?.trim()

        val dnsNameservers = parseYamlListUnderSubkey(dnsBlock, "nameserver")

        val hostsList = hostsBlock.lines()
            .drop(1)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains(":") }

        val rulesList = rulesBlock.lines()
            .drop(1)
            .map { it.trim() }
            .filter { it.startsWith("-") }
            .map { it.removePrefix("-").trim() }

        return OriginalConfigSnapshot(
            profileName = profileName,
            hasProfileFile = hasProfileFile,
            rawYaml = rawYaml,
            mixedPort = mixedPort,
            mode = mode,
            allowLan = allowLan,
            ipv6 = ipv6,
            logLevel = logLevel,
            dnsEnabled = dnsEnabled,
            dnsEnhancedMode = dnsEnhancedMode,
            dnsNameservers = dnsNameservers,
            dnsSectionYaml = dnsBlock,
            hostsSectionYaml = hostsBlock,
            hostsList = hostsList,
            rulesList = rulesList,
            findProcessMode = findProcessMode,
            unifiedDelay = unifiedDelay,
            tcpConcurrent = tcpConcurrent,
            globalClientFingerprint = globalClientFingerprint,
            geodataLoader = geodataLoader,
            geodataMode = geodataMode,
            snifferEnabled = snifferEnabled
        )
    }

    private fun extractTopLevelBlock(rawYaml: String, blockName: String): String {
        val lines = rawYaml.lines()
        val startIndex = lines.indexOfFirst {
            it.matches(Regex("""^${Regex.escape(blockName)}\s*:.*"""))
        }
        if (startIndex == -1) return ""

        val result = mutableListOf(lines[startIndex])
        for (i in (startIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                result.add(line)
                continue
            }
            val isIndented = line.startsWith(" ") || line.startsWith("\t")
            val isRootListItem = line.startsWith("-") && blockName == "rules"
            if (isIndented || isRootListItem) {
                result.add(line)
            } else {
                break
            }
        }
        return result.joinToString("\n").trimEnd()
    }

    private fun parseYamlListUnderSubkey(blockYaml: String, subkey: String): List<String> {
        if (blockYaml.isBlank()) return emptyList()
        val lines = blockYaml.lines()
        val idx = lines.indexOfFirst { it.trim().startsWith("$subkey:") }
        if (idx == -1) return emptyList()

        val inlinePart = lines[idx].substringAfter("$subkey:").trim()
        if (inlinePart.startsWith("[") && inlinePart.endsWith("]")) {
            return inlinePart.removeSurrounding("[", "]")
                .split(",")
                .map { it.trim().trim('\'', '"') }
                .filter { it.isNotEmpty() }
        }

        val items = mutableListOf<String>()
        for (i in (idx + 1) until lines.size) {
            val t = lines[i].trim()
            if (t.isEmpty() || t.startsWith("#")) continue
            if (t.startsWith("-")) {
                items.add(t.removePrefix("-").trim().substringBefore("#").trim().trim('\'', '"'))
            } else {
                break
            }
        }
        return items
    }

    /**
     * Get the raw config yaml string for the active profile, with saved OverrideSettings applied.
     */
    fun getConfig(): String {
        val overrides = OverrideSettingsRepository.load()
        return generateOverriddenConfig(overrides)
    }

    /**
     * Get the user's configured Clash mode ("global", "rule", or "direct") before EasyTier rule-mode conversion.
     */
    fun getConfiguredClashMode(): String {
        ProfileRepository.init()
        val overrides = OverrideSettingsRepository.load()
        if (overrides.enableOverride && overrides.mode != "Keep" && overrides.mode.isNotBlank()) {
            return overrides.mode.trim().lowercase()
        }
        val activeProfile = ProfileRepository.getActiveProfile()
        var yaml = DEFAULT_FALLBACK_YAML
        if (activeProfile != null) {
            val file = File(getConfigDir(), "${activeProfile.id}.yaml")
            if (file.exists()) {
                yaml = file.readText()
            }
        }
        return Regex("""(?m)^mode\s*:\s*(\w+)""").find(yaml)?.groupValues?.get(1)?.lowercase() ?: "rule"
    }

    /**
     * Generate the overridden YAML string for the active profile using the provided [overrides].
     */
    fun generateOverriddenConfig(
        overrides: OverrideSettings = OverrideSettingsRepository.load(),
        allowMultiUserRouting: Boolean = true,
        appUidMap: Map<String, Int> = emptyMap(),
        detectedCloneUserIds: List<Int> = emptyList(),
        deferMainAccessControlToMihomo: Boolean = false
    ): String {
        ProfileRepository.init()
        val activeProfile = ProfileRepository.getActiveProfile()
        var yaml = DEFAULT_FALLBACK_YAML

        if (activeProfile != null) {
            val file = File(getConfigDir(), "${activeProfile.id}.yaml")
            if (file.exists()) {
                yaml = file.readText()
            }
        }

        if (overrides.enableOverride) {
            yaml = applyOverrides(yaml, overrides)
        }

        val meta = MetaFeaturesSettingsRepository.load()
        if (meta.enableMetaFeatures) {
            yaml = applyMetaFeatures(yaml, meta)
        }

        if (allowMultiUserRouting) {
            yaml = applyMultiUserPolicies(
                rawYaml = yaml,
                settings = NetworkSettingsRepository.load(),
                appUidMap = appUidMap,
                detectedCloneUserIds = detectedCloneUserIds,
                deferMainAccessControlToMihomo = deferMainAccessControlToMihomo
            )
        }
        yaml = applyEasyTierBridge(yaml)

        return yaml
    }

    /**
     * Extract available proxy-group and proxy node names from the active profile YAML
     * so UI selectors can offer valid routing targets for clone users.
     */
    fun getAvailableProxyTargets(): Pair<List<String>, List<String>> {
        ProfileRepository.init()
        val activeProfile = ProfileRepository.getActiveProfile() ?: return emptyList<String>() to emptyList()
        val file = File(getConfigDir(), "${activeProfile.id}.yaml")
        if (!file.exists()) return emptyList<String>() to emptyList()
        val rawYaml = file.readText()
        val groups = extractSequenceItemNames(extractTopLevelBlock(rawYaml, "proxy-groups"))
        val nodes = extractSequenceItemNames(extractTopLevelBlock(rawYaml, "proxies"))
        return groups to nodes
    }

    private fun extractSequenceItemNames(blockYaml: String): List<String> {
        if (blockYaml.isBlank()) return emptyList()
        val names = LinkedHashSet<String>()
        val inlineNameRegex = Regex("""(?:^|[{\s,])name\s*:\s*("([^"]+)"|'([^']+)'|([^,}\n#]+))""")
        for (line in blockYaml.lines().drop(1)) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val match = inlineNameRegex.find(trimmed) ?: continue
            val rawName = (match.groupValues[2].ifEmpty { match.groupValues[3] }.ifEmpty { match.groupValues[4] }).trim()
            if (rawName.isNotEmpty()) {
                names.add(rawName)
            }
        }
        return names.toList()
    }

    private fun quoteYamlString(value: String): String {
        val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }

    private fun buildComplementUidRangeSpec(startUid: Long, endUid: Long, excludedUids: List<Long>): String? {
        val sorted = excludedUids.filter { it in startUid..endUid }.distinct().sorted()
        if (sorted.isEmpty()) return "$startUid-$endUid"
        val parts = mutableListOf<String>()
        var cursor = startUid
        for (uid in sorted) {
            if (cursor < uid) {
                parts.add(if (cursor == uid - 1L) "$cursor" else "$cursor-${uid - 1L}")
            }
            cursor = uid + 1L
        }
        if (cursor <= endUid) {
            parts.add(if (cursor == endUid) "$cursor" else "$cursor-$endUid")
        }
        return if (parts.isEmpty()) null else parts.joinToString("/")
    }

    private fun applyMultiUserPolicies(
        rawYaml: String,
        settings: NetworkSettings,
        appUidMap: Map<String, Int>,
        detectedCloneUserIds: List<Int>,
        deferMainAccessControlToMihomo: Boolean
    ): String {
        if (!settings.enableMultiUserRouting) return rawYaml

        val policyByUser = settings.userNetworkPolicies
            .filter { it.userId > 0 }
            .associateBy { it.userId }

        val mainSelectedPkgs = LinkedHashSet<String>()
        val cloneSelectedPkgsByUser = LinkedHashMap<Int, LinkedHashSet<String>>()
        for (entry in settings.accessControlPackages) {
            val (userId, pkg) = UserSelectionKey.parseKey(entry)
            if (userId <= 0) {
                mainSelectedPkgs.add(pkg)
            } else {
                cloneSelectedPkgsByUser.getOrPut(userId) { LinkedHashSet() }.add(pkg)
            }
        }

        val managedCloneUserIds = (detectedCloneUserIds + policyByUser.keys + cloneSelectedPkgsByUser.keys)
            .filter { it > 0 }
            .distinct()
            .sorted()

        val cloneMode = settings.cloneAccessControlMode
        val needsCloneAppFilter = cloneMode != "Allow all apps"
        val needsMainAppFilter = deferMainAccessControlToMihomo && settings.accessControlMode != "Allow all apps"
        val hasAnyActiveUserPolicy = managedCloneUserIds.any { uidUser ->
            val mode = policyByUser[uidUser]?.mode ?: UserNetworkPolicy.POLICY_FOLLOW
            mode != UserNetworkPolicy.POLICY_FOLLOW
        }

        if (!hasAnyActiveUserPolicy && !(needsCloneAppFilter && managedCloneUserIds.isNotEmpty()) && !needsMainAppFilter) {
            return rawYaml
        }

        var yaml = rawYaml

        // UID rules require process/UID resolution to be enabled (not 'off').
        val offProcessRegex = Regex("""(?m)^find-process-mode\s*:\s*off\s*(?:#.*)?$""", RegexOption.IGNORE_CASE)
        if (offProcessRegex.containsMatchIn(yaml)) {
            yaml = offProcessRegex.replaceFirst(yaml, "find-process-mode: strict")
        }

        val existingGroups = extractSequenceItemNames(extractTopLevelBlock(yaml, "proxy-groups"))
        val existingNodes = extractSequenceItemNames(extractTopLevelBlock(yaml, "proxies"))
        val newGroupItems = mutableListOf<String>()
        val generatedRules = mutableListOf<String>()

        // 1. Main user per-app filter rules (only when deferred from VpnService.Builder to avoid affecting clone users)
        if (needsMainAppFilter) {
            val selectedMainUids = mainSelectedPkgs
                .mapNotNull { pkg -> appUidMap[pkg]?.toLong() }
                .filter { it in 1L..99999L }
                .distinct()
                .sorted()
            when (settings.accessControlMode) {
                "Disallow selected apps" -> {
                    if (selectedMainUids.isNotEmpty()) {
                        generatedRules.add("UID,${selectedMainUids.joinToString("/")},DIRECT")
                    }
                }
                "Allow selected apps" -> {
                    val complement = buildComplementUidRangeSpec(1L, 99999L, selectedMainUids)
                    if (complement != null) {
                        generatedRules.add("UID,$complement,DIRECT")
                    }
                }
            }
        }

        // 2. Clone users: User policy + Clone access control mode
        for (userId in managedCloneUserIds) {
            val policy = policyByUser[userId] ?: UserNetworkPolicy(userId = userId)
            val uidStart = userId.toLong() * 100000L
            val uidEnd = uidStart + 99999L

            val userTarget: String? = when (policy.mode) {
                UserNetworkPolicy.POLICY_DIRECT -> "DIRECT"
                UserNetworkPolicy.POLICY_REJECT -> "REJECT"
                UserNetworkPolicy.POLICY_DEDICATED_GROUP -> {
                    val groupName = UserNetworkPolicy.dedicatedGroupName(userId)
                    if (!existingGroups.contains(groupName)) {
                        val candidates = linkedSetOf("DIRECT", "REJECT").apply {
                            addAll(existingGroups)
                            addAll(existingNodes)
                        }
                        val proxiesList = candidates.joinToString(", ") { quoteYamlString(it) }
                        newGroupItems.add("""{ name: ${quoteYamlString(groupName)}, type: select, proxies: [$proxiesList] }""")
                    }
                    groupName
                }
                UserNetworkPolicy.POLICY_PROXY -> policy.targetProxy.ifBlank { "DIRECT" }
                else -> null // FOLLOW: let traffic fall through to subscription rules
            }

            val selectedCloneUids = cloneSelectedPkgsByUser[userId].orEmpty()
                .mapNotNull { pkg -> appUidMap[UserSelectionKey.makeKey(userId, pkg)]?.toLong() }
                .filter { it in uidStart..uidEnd }
                .distinct()
                .sorted()

            when (cloneMode) {
                "Disallow selected apps" -> {
                    if (selectedCloneUids.isNotEmpty()) {
                        generatedRules.add("UID,${selectedCloneUids.joinToString("/")},DIRECT")
                    }
                    if (userTarget != null) {
                        generatedRules.add("UID,$uidStart-$uidEnd,$userTarget")
                    }
                }
                "Allow selected apps" -> {
                    if (selectedCloneUids.isNotEmpty() && userTarget != null) {
                        generatedRules.add("UID,${selectedCloneUids.joinToString("/")},$userTarget")
                    }
                    val complement = buildComplementUidRangeSpec(uidStart, uidEnd, selectedCloneUids)
                    if (complement != null) {
                        generatedRules.add("UID,$complement,DIRECT")
                    }
                }
                else -> {
                    // "Allow all apps"
                    if (userTarget != null) {
                        generatedRules.add("UID,$uidStart-$uidEnd,$userTarget")
                    }
                }
            }
        }

        if (newGroupItems.isNotEmpty()) {
            yaml = prependYamlSequenceItems(
                rawYaml = yaml,
                blockName = "proxy-groups",
                newItems = newGroupItems,
                insertBeforeRulesIfMissing = true
            )
        }

        if (generatedRules.isEmpty()) return yaml

        val globalModeRegex = Regex("""(?m)^mode\s*:\s*global\s*$""", RegexOption.IGNORE_CASE)
        if (globalModeRegex.containsMatchIn(yaml)) {
            yaml = globalModeRegex.replaceFirst(yaml, "mode: rule")
            yaml = replaceRulesBlock(yaml, generatedRules + "MATCH,GLOBAL")
        } else {
            val missingRules = generatedRules.filter { rule -> !yaml.contains(rule) }
            if (missingRules.isNotEmpty()) {
                yaml = prependYamlSequenceItems(
                    rawYaml = yaml,
                    blockName = "rules",
                    newItems = missingRules,
                    insertBeforeRulesIfMissing = false
                )
            }
        }

        return yaml
    }

    private fun applyEasyTierBridge(rawYaml: String): String {
        val bridgeInfo = EasyTierRepository.getBridgeRoutingInfo()
        if (!bridgeInfo.enabled || bridgeInfo.cidrs.isEmpty()) {
            return rawYaml
        }

        var yaml = rawYaml
        val proxyName = "EasyTier-内网桥接"
        val proxyItem = """{ name: "$proxyName", type: socks5, server: 127.0.0.1, port: ${bridgeInfo.socks5Port}, udp: true }"""

        if (!yaml.contains(proxyName)) {
            yaml = prependYamlSequenceItems(
                rawYaml = yaml,
                blockName = "proxies",
                newItems = listOf(proxyItem),
                insertBeforeRulesIfMissing = true
            )
        }

        val easyTierRules = bridgeInfo.cidrStrings.map { cidr ->
            "IP-CIDR,$cidr,$proxyName,no-resolve"
        }

        val globalModeRegex = Regex("""(?m)^mode\s*:\s*global\s*$""", RegexOption.IGNORE_CASE)
        val isGlobalMode = globalModeRegex.containsMatchIn(yaml)

        if (isGlobalMode) {
            yaml = globalModeRegex.replaceFirst(yaml, "mode: rule")
            val globalBridgeRules = easyTierRules + "MATCH,GLOBAL"
            yaml = replaceRulesBlock(yaml, globalBridgeRules)
        } else {
            val missingRules = easyTierRules.filter { rule -> !yaml.contains(rule) }
            if (missingRules.isNotEmpty()) {
                yaml = prependYamlSequenceItems(
                    rawYaml = yaml,
                    blockName = "rules",
                    newItems = missingRules,
                    insertBeforeRulesIfMissing = false
                )
            }
        }

        return yaml
    }

    private fun replaceRulesBlock(rawYaml: String, newRules: List<String>): String {
        val lines = rawYaml.lines()
        val startIndex = lines.indexOfFirst { it.matches(Regex("""^rules\s*:.*""")) }
        val newBlockLines = listOf("rules:") + newRules.map { "  - $it" }

        if (startIndex == -1) {
            return (lines + newBlockLines).joinToString("\n")
        }

        var endIndex = startIndex
        for (i in (startIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                endIndex = i
                continue
            }
            val isIndented = line.startsWith(" ") || line.startsWith("\t")
            val isListItem = trimmed.startsWith("-")
            if (isIndented || isListItem) {
                endIndex = i
            } else {
                break
            }
        }

        val before = lines.subList(0, startIndex)
        val after = lines.subList(endIndex + 1, lines.size)
        return (before + newBlockLines + after).joinToString("\n")
    }

    private fun prependYamlSequenceItems(
        rawYaml: String,
        blockName: String,
        newItems: List<String>,
        insertBeforeRulesIfMissing: Boolean
    ): String {
        if (newItems.isEmpty()) return rawYaml
        val lines = rawYaml.lines().toMutableList()
        val headerRegex = Regex("""^${Regex.escape(blockName)}\s*:(?:\s*#.*|\s*\[\s*\])?\s*$""")
        val startIndex = lines.indexOfFirst { headerRegex.matches(it) }

        if (startIndex == -1) {
            val blockLines = listOf("$blockName:") + newItems.map { "  - $it" }
            if (insertBeforeRulesIfMissing) {
                val rulesIdx = lines.indexOfFirst { it.matches(Regex("""^rules\s*:.*""")) }
                if (rulesIdx != -1) {
                    lines.addAll(rulesIdx, blockLines)
                    return lines.joinToString("\n")
                }
            }
            lines.addAll(blockLines)
            return lines.joinToString("\n")
        }

        val headerLine = lines[startIndex]
        if (headerLine.contains("[") && headerLine.contains("]")) {
            lines[startIndex] = "$blockName:"
            lines.addAll(startIndex + 1, newItems.map { "  - $it" })
            return lines.joinToString("\n")
        }

        var indent = "  "
        var insertAt = startIndex + 1
        for (i in (startIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            if (trimmed.startsWith("-")) {
                indent = line.takeWhile { it == ' ' || it == '\t' }
                insertAt = i
            }
            break
        }

        lines.addAll(insertAt, newItems.map { "$indent- $it" })
        return lines.joinToString("\n")
    }

    private fun applyMetaFeatures(rawYaml: String, meta: MetaFeaturesSettings): String {
        var yaml = rawYaml

        fun upsertScalarKey(key: String, value: String) {
            val regex = Regex("""(?m)^${Regex.escape(key)}\s*:.*$""")
            if (regex.containsMatchIn(yaml)) {
                yaml = regex.replaceFirst(yaml, "$key: $value")
            } else {
                yaml = "$key: $value\n$yaml"
            }
        }

        if (meta.findProcessMode != "Keep" && meta.findProcessMode.isNotBlank()) {
            upsertScalarKey("find-process-mode", meta.findProcessMode)
        }
        if (meta.unifiedDelay != "Keep" && meta.unifiedDelay.isNotBlank()) {
            upsertScalarKey("unified-delay", meta.unifiedDelay)
        }
        if (meta.tcpConcurrent != "Keep" && meta.tcpConcurrent.isNotBlank()) {
            upsertScalarKey("tcp-concurrent", meta.tcpConcurrent)
        }
        if (meta.globalClientFingerprint != "Keep" && meta.globalClientFingerprint.isNotBlank()) {
            upsertScalarKey("global-client-fingerprint", meta.globalClientFingerprint)
        }
        if (meta.geodataLoader != "Keep" && meta.geodataLoader.isNotBlank()) {
            upsertScalarKey("geodata-loader", meta.geodataLoader)
        }
        if (meta.geodataMode != "Keep" && meta.geodataMode.isNotBlank()) {
            upsertScalarKey("geodata-mode", meta.geodataMode)
        }
        if (meta.geoAutoUpdate) {
            upsertScalarKey("geo-auto-update", "true")
        }

        val profileBlockYaml = buildString {
            appendLine("profile:")
            appendLine("  store-selected: ${meta.storeSelected}")
            append("  store-fake-ip: ${meta.storeFakeIp}")
        }
        yaml = replaceOrInsertTopLevelBlock(yaml, "profile", profileBlockYaml)

        if (meta.snifferEnable) {
            val snifferBlockYaml = buildString {
                appendLine("sniffer:")
                appendLine("  enable: true")
                appendLine("  override-destination: ${meta.snifferOverrideDest}")
                appendLine("  force-dns-mapping: ${meta.snifferForceDnsMapping}")
                appendLine("  parse-pure-ip: ${meta.snifferParsePureIp}")
                appendLine("  sniff:")
                appendLine("    HTTP:")
                appendLine("      ports: [80, 8080-8880]")
                appendLine("      override-destination: true")
                appendLine("    TLS:")
                appendLine("      ports: [443, 8443]")
                appendLine("    QUIC:")
                append("      ports: [443, 8443]")
            }
            yaml = replaceOrInsertTopLevelBlock(yaml, "sniffer", snifferBlockYaml)
        }

        return yaml
    }

    private fun replaceOrInsertTopLevelBlock(rawYaml: String, blockName: String, newBlockYaml: String): String {
        val lines = rawYaml.lines()
        val startIndex = lines.indexOfFirst {
            it.matches(Regex("""^${Regex.escape(blockName)}\s*:.*"""))
        }
        if (startIndex == -1) {
            return "$newBlockYaml\n$rawYaml"
        }

        var lastIndentedIndex = startIndex
        for (i in (startIndex + 1) until lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val isIndented = line.startsWith(" ") || line.startsWith("\t")
            if (isIndented) {
                lastIndentedIndex = i
            } else if (trimmed.startsWith("#")) {
                continue
            } else {
                break
            }
        }

        val before = lines.subList(0, startIndex)
        val after = lines.subList(lastIndentedIndex + 1, lines.size)
        return (before + newBlockYaml.lines() + after).joinToString("\n")
    }

    private fun applyOverrides(rawYaml: String, overrides: OverrideSettings): String {
        var yaml = rawYaml

        fun upsertScalarKey(key: String, value: String) {
            val regex = Regex("""(?m)^${Regex.escape(key)}\s*:.*$""")
            if (regex.containsMatchIn(yaml)) {
                yaml = regex.replaceFirst(yaml, "$key: $value")
            } else {
                yaml = "$key: $value\n$yaml"
            }
        }

        val portNum = overrides.mixedPort.trim().toIntOrNull()
        if (portNum != null && portNum in 1..65535) {
            upsertScalarKey("mixed-port", portNum.toString())
        }

        if (overrides.mode != "Keep" && overrides.mode.isNotBlank()) {
            upsertScalarKey("mode", overrides.mode)
        }

        if (overrides.allowLan != "Keep" && overrides.allowLan.isNotBlank()) {
            upsertScalarKey("allow-lan", overrides.allowLan)
        }

        if (overrides.ipv6 != "Keep" && overrides.ipv6.isNotBlank()) {
            upsertScalarKey("ipv6", overrides.ipv6)
        }

        if (overrides.logLevel != "Keep" && overrides.logLevel.isNotBlank()) {
            upsertScalarKey("log-level", overrides.logLevel)
        }

        // Override DNS block if enabled
        if (overrides.overrideDns) {
            val nsList = overrides.nameservers.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("114.114.114.114", "223.5.5.5", "8.8.8.8") }
            val nsLines = nsList.joinToString("\n") { "    - $it" }
            val dnsBlockYaml = buildString {
                appendLine("dns:")
                appendLine("  enable: true")
                appendLine("  listen: 0.0.0.0:1053")
                appendLine("  enhanced-mode: fake-ip")
                appendLine("  fake-ip-range: 198.18.0.1/16")
                appendLine("  nameserver:")
                append(nsLines)
            }
            yaml = replaceOrInsertTopLevelBlock(yaml, "dns", dnsBlockYaml)
        }

        // Inject custom hosts
        if (overrides.enableCustomHosts) {
            val hostEntries = overrides.customHosts.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains(":") }
            if (hostEntries.isNotEmpty()) {
                val formattedHosts = hostEntries.joinToString("\n") { line ->
                    val domain = line.substringBefore(":").trim()
                    val ip = line.substringAfter(":").trim()
                    "  '$domain': $ip"
                }
                val hostsRegex = Regex("""(?m)^hosts\s*:\s*$""")
                if (hostsRegex.containsMatchIn(yaml)) {
                    yaml = hostsRegex.replaceFirst(yaml, "hosts:\n$formattedHosts")
                } else {
                    yaml = "hosts:\n$formattedHosts\n$yaml"
                }
            }
        }

        // Prepend custom rules right after `rules:`
        if (overrides.enableCustomRules) {
            val ruleEntries = overrides.customRules.lines()
                .map { it.trim().removePrefix("-").trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
            if (ruleEntries.isNotEmpty()) {
                val formattedRules = ruleEntries.joinToString("\n") { "  - $it" }
                val rulesRegex = Regex("""(?m)^rules\s*:\s*$""")
                if (rulesRegex.containsMatchIn(yaml)) {
                    yaml = rulesRegex.replaceFirst(yaml, "rules:\n$formattedRules")
                } else {
                    yaml = "$yaml\nrules:\n$formattedRules\n"
                }
            }
        }

        return yaml
    }

    /**
     * Download config from a subscription URL and save it for a specific profile ID.
     */
    suspend fun downloadAndSaveConfig(urlString: String, profileId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(urlString)
                    .header("User-Agent", "clash.meta; Mihotier/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val configText = response.body?.string() ?: ""
                        val processedYaml = SubscriptionParser.parseOrConvert(configText)
                        saveConfigText(processedYaml, profileId)
                        Result.success(Unit)
                    } else {
                        Result.failure(Exception("HTTP Error: ${response.code}"))
                    }
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /**
     * Copy a local file to the config directory for a specific profile ID (useful for desktop).
     */
    suspend fun copyConfigFromFile(sourceFile: File, profileId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val configText = sourceFile.readText()
                val processedYaml = SubscriptionParser.parseOrConvert(configText)
                saveConfigText(processedYaml, profileId)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    fun saveConfigText(configText: String, profileId: String) {
        val file = File(getConfigDir(), "${profileId}.yaml")
        file.writeText(configText)
    }
}
