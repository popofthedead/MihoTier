package top.xing2387.mihotier.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.xing2387.mihotier.core.config.MetaFeaturesSettingsRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme

@Composable
fun DesktopMetaFeaturesScreen() {
    val colors = DesktopTheme.colors
    val initialSettings = remember { MetaFeaturesSettingsRepository.load() }

    var tcpConcurrent by remember { mutableStateOf(initialSettings.tcpConcurrent == "true") }
    var unifiedDelay by remember { mutableStateOf(initialSettings.unifiedDelay == "true") }
    var globalFingerprint by remember { mutableStateOf(initialSettings.globalClientFingerprint) }
    var geodataMode by remember { mutableStateOf(initialSettings.geodataMode == "true") }

    fun save() {
        val updated = initialSettings.copy(
            tcpConcurrent = if (tcpConcurrent) "true" else "false",
            unifiedDelay = if (unifiedDelay) "true" else "false",
            globalClientFingerprint = globalFingerprint,
            geodataMode = if (geodataMode) "true" else "false"
        )
        MetaFeaturesSettingsRepository.save(updated)
        CoreEngineBridge.reloadIfRunning()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Meta 专属扩展特性", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("Mihomo (Clash Meta) 内核特有的高级协议特性与连接优化", fontSize = 13.sp, color = colors.textSecondary)
            }

            Button(
                onClick = { save() },
                colors = ButtonDefaults.buttonColors(containerColor = colors.brandPrimary)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("保存设置", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("连接与握手优化", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("TCP 并发握手 (TCP Concurrent)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("向目标所有解析 IP 发起并发握手并使用最快响应的连接", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = tcpConcurrent,
                        onCheckedChange = { tcpConcurrent = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("去除握手延迟 (Unified Delay)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("节点测速时去除 TLS / 代理握手时间，展示更真实的 RTT 延迟", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = unifiedDelay,
                        onCheckedChange = { unifiedDelay = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("GeoIP / GeoSite 文件模式 (Geodata Mode)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("启用后使用 geosite.dat / geoip.dat 代替 mmdb 格式", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = geodataMode,
                        onCheckedChange = { geodataMode = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = globalFingerprint,
                    onValueChange = { globalFingerprint = it },
                    label = { Text("全局 TLS 客户端指纹 (Global Client Fingerprint)") },
                    placeholder = { Text("chrome / safari / firefox / ios / edge / randomized") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
