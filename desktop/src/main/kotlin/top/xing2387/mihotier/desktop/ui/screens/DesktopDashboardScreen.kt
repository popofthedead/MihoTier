package top.xing2387.mihotier.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import top.xing2387.mihotier.core.config.ConfigManager
import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.core.config.OverrideSettingsRepository
import top.xing2387.mihotier.core.config.ProfileRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.core.model.BandwidthFormatter
import top.xing2387.mihotier.desktop.engine.SystemProxyManager
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme
import java.util.concurrent.TimeUnit

@Composable
fun DesktopDashboardScreen(
    onNavigateToProxies: () -> Unit,
    onNavigateToEasyTier: () -> Unit,
    onNavigateToProfiles: () -> Unit
) {
    val colors = DesktopTheme.colors
    val coroutineScope = rememberCoroutineScope()

    val isRunning by CoreEngineBridge.isRunning.collectAsState()
    val trafficStats by CoreEngineBridge.trafficStats.collectAsState()

    val easyTierRuntime by EasyTierRepository.runtimeState.collectAsState()
    val profiles by ProfileRepository.profiles.collectAsState()
    val activeProfile = remember(profiles) {
        ProfileRepository.getActiveProfile() ?: profiles.firstOrNull()
    }

    var systemProxyEnabled by remember { mutableStateOf(SystemProxyManager.isSystemProxyEnabled) }
    var proxyModeText by remember { mutableStateOf("规则分流 (Rule)") }
    var currentNodeName by remember { mutableStateOf(if (isRunning) "获取中..." else "未连接") }
    var currentNodeLatency by remember { mutableStateOf<Int?>(null) }
    var showModeDropdown by remember { mutableStateOf(false) }

    // Poll live node & mode when Mihomo is running
    LaunchedEffect(isRunning) {
        if (isRunning) {
            val client = OkHttpClient.Builder().connectTimeout(2, TimeUnit.SECONDS).build()
            while (isActive) {
                withContext(Dispatchers.IO) {
                    try {
                        // 1. Query mode
                        val configReq = Request.Builder().url("http://127.0.0.1:9090/configs").get().build()
                        client.newCall(configReq).execute().use { res ->
                            if (res.isSuccessful) {
                                val json = JSONObject(res.body?.string() ?: "")
                                val m = json.optString("mode", "rule")
                                proxyModeText = when (m.lowercase()) {
                                    "global" -> "全局代理 (Global)"
                                    "direct" -> "直连模式 (Direct)"
                                    else -> "规则分流 (Rule)"
                                }
                            }
                        }

                        // 2. Query proxies
                        val proxiesReq = Request.Builder().url("http://127.0.0.1:9090/proxies").get().build()
                        client.newCall(proxiesReq).execute().use { res ->
                            if (res.isSuccessful) {
                                val json = JSONObject(res.body?.string() ?: "")
                                val proxiesObj = json.optJSONObject("proxies")
                                val group = proxiesObj?.optJSONObject("GLOBAL") ?: proxiesObj?.optJSONObject("Proxy")
                                val active = group?.optString("now")
                                if (!active.isNullOrBlank()) {
                                    currentNodeName = active
                                    val node = proxiesObj?.optJSONObject(active)
                                    val hist = node?.optJSONArray("history")
                                    if (hist != null && hist.length() > 0) {
                                        currentNodeLatency = hist.getJSONObject(hist.length() - 1).optInt("delay", 0)
                                    }
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }
                delay(2000)
            }
        } else {
            currentNodeName = "未连接"
            currentNodeLatency = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "系统概览",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Mihomo 代理内核与 EasyTier 虚拟组网实时运行状态",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        coroutineScope.launch {
                            CoreEngineBridge.reloadIfRunning()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("重载配置", color = colors.textPrimary, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Traffic Stats Cards Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val formattedDown = BandwidthFormatter.formatAdaptive(trafficStats.downSpeed)
            val formattedUp = BandwidthFormatter.formatAdaptive(trafficStats.upSpeed)

            DashboardMetricCard(
                title = "实时下行速度",
                value = formattedDown,
                icon = Icons.Default.ArrowDownward,
                iconColor = colors.statusSuccess,
                modifier = Modifier.weight(1f)
            )

            DashboardMetricCard(
                title = "实时上行速度",
                value = formattedUp,
                icon = Icons.Default.ArrowUpward,
                iconColor = colors.brandPrimary,
                modifier = Modifier.weight(1f)
            )

            val downTotal = BandwidthFormatter.formatTotalBytes(trafficStats.downTotal)
            val upTotal = BandwidthFormatter.formatTotalBytes(trafficStats.upTotal)

            DashboardMetricCard(
                title = "累计传输流量",
                value = "$downTotal ↓ / $upTotal ↑",
                icon = Icons.Default.Speed,
                iconColor = colors.statusWarning,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Core Control Switches Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mihomo Switch Card
            ControlToggleCard(
                title = "Mihomo 代理内核",
                subtitle = if (isRunning) "内核运行中 (REST :9090)" else "内核已停止",
                isRunning = isRunning,
                onToggle = {
                    if (isRunning) CoreEngineBridge.stop() else CoreEngineBridge.start()
                },
                modifier = Modifier.weight(1f)
            )

            // EasyTier Switch Card
            ControlToggleCard(
                title = "EasyTier 虚拟组网",
                subtitle = if (easyTierRuntime.isRunning) "已组网 · IP: ${easyTierRuntime.allocatedIpv4.ifBlank { "已分配" }}" else "组网已停止",
                isRunning = easyTierRuntime.isRunning,
                onToggle = {
                    if (easyTierRuntime.isRunning) {
                        EasyTierRepository.stopNetwork()
                    } else {
                        val prof = profiles.firstOrNull()
                        val etProf = EasyTierRepository.profiles.value.find { it.id == EasyTierRepository.selectedProfileId.value }
                            ?: EasyTierRepository.profiles.value.firstOrNull()
                        if (etProf != null) {
                            EasyTierRepository.startNetwork(etProf)
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )

            // System Proxy Switch Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("系统网络代理", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                        Text(
                            text = if (systemProxyEnabled) "已接管系统代理 (127.0.0.1:7890)" else "未接管系统代理",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                    Switch(
                        checked = systemProxyEnabled,
                        onCheckedChange = { checked ->
                            systemProxyEnabled = checked
                            SystemProxyManager.setSystemProxy(checked)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Status Details & Node Info
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Active Node & Proxy Mode Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                modifier = Modifier.weight(1.5f)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("当前代理连接", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                        Button(
                            onClick = onNavigateToProxies,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                        ) {
                            Text("切换节点", color = colors.brandPrimary, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.cardBackgroundSecondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null, tint = colors.brandPrimary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(currentNodeName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = colors.textPrimary)
                                Text("出站代理节点", fontSize = 12.sp, color = colors.textSecondary)
                            }
                        }

                        if (currentNodeLatency != null && currentNodeLatency!! > 0) {
                            val latColor = when {
                                currentNodeLatency!! < 150 -> colors.statusSuccess
                                currentNodeLatency!! < 400 -> colors.statusWarning
                                else -> colors.statusDanger
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(latColor.copy(alpha = 0.15f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("${currentNodeLatency}ms", color = latColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Proxy Mode Select Box
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.cardBackgroundSecondary)
                                .clickable { showModeDropdown = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("分流模式: $proxyModeText", fontSize = 13.sp, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            Text("更改 ▾", fontSize = 12.sp, color = colors.brandPrimary)
                        }

                        DropdownMenu(
                            expanded = showModeDropdown,
                            onDismissRequest = { showModeDropdown = false }
                        ) {
                            listOf("rule" to "规则分流 (Rule)", "global" to "全局代理 (Global)", "direct" to "直连模式 (Direct)").forEach { (modeKey, modeLabel) ->
                                DropdownMenuItem(
                                    text = { Text(modeLabel) },
                                    onClick = {
                                        showModeDropdown = false
                                        coroutineScope.launch(Dispatchers.IO) {
                                            try {
                                                val overrides = OverrideSettingsRepository.load()
                                                OverrideSettingsRepository.save(overrides.copy(enableOverride = true, mode = modeKey))
                                                val client = OkHttpClient()
                                                val body = "{\"mode\":\"$modeKey\"}".toRequestBody("application/json".toMediaType())
                                                val req = Request.Builder().url("http://127.0.0.1:9090/configs").patch(body).build()
                                                client.newCall(req).execute().close()
                                                proxyModeText = modeLabel
                                            } catch (_: Exception) {}
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // EasyTier Quick Status Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("EasyTier 状态", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                        Button(
                            onClick = onNavigateToEasyTier,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                        ) {
                            Text("详情", color = colors.brandPrimary, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.cardBackgroundSecondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = colors.brandPrimary, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                if (easyTierRuntime.isRunning) easyTierRuntime.allocatedIpv4.ifBlank { "已分配" } else "未运行",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = colors.textPrimary
                            )
                            Text("虚拟网卡 IPv4", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.cardBackgroundSecondary)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("活跃对等节点", fontSize = 12.sp, color = colors.textSecondary)
                        Text("${easyTierRuntime.peers.size} 个", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = DesktopTheme.colors
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontSize = 13.sp, color = colors.textSecondary)
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = colors.textPrimary
                )
            }
        }
    }
}

@Composable
private fun ControlToggleCard(
    title: String,
    subtitle: String,
    isRunning: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = DesktopTheme.colors
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(18.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isRunning) colors.statusSuccess else colors.textTertiary)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                    Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
                }
            }

            Switch(
                checked = isRunning,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.statusSuccess,
                    checkedTrackColor = colors.statusSuccess.copy(alpha = 0.3f)
                )
            )
        }
    }
}
