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
import top.xing2387.mihotier.core.config.OverrideSettingsRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme

@Composable
fun DesktopOverrideScreen() {
    val colors = DesktopTheme.colors
    val initialSettings = remember { OverrideSettingsRepository.load() }

    var mixedPort by remember { mutableStateOf(initialSettings.mixedPort) }
    var allowLan by remember { mutableStateOf(initialSettings.allowLan == "true") }
    var ipv6 by remember { mutableStateOf(initialSettings.ipv6 == "true") }
    var logLevel by remember { mutableStateOf(initialSettings.logLevel) }
    var mode by remember { mutableStateOf(initialSettings.mode) }
    var overrideDns by remember { mutableStateOf(initialSettings.overrideDns) }
    var nameservers by remember { mutableStateOf(initialSettings.nameservers) }

    fun save() {
        val updated = initialSettings.copy(
            enableOverride = true,
            mixedPort = mixedPort.trim(),
            allowLan = if (allowLan) "true" else "false",
            ipv6 = if (ipv6) "true" else "false",
            logLevel = logLevel,
            mode = mode,
            overrideDns = overrideDns,
            nameservers = nameservers.trim()
        )
        OverrideSettingsRepository.save(updated)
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
                Text("配置覆写设置", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("动态注入端口、分流模式、局域网共享与自定义 DNS", fontSize = 13.sp, color = colors.textSecondary)
            }

            Button(
                onClick = { save() },
                colors = ButtonDefaults.buttonColors(containerColor = colors.brandPrimary)
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("保存并生效", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Basic Overrides Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("基础网络端口与服务", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = mixedPort,
                        onValueChange = { mixedPort = it },
                        label = { Text("Mixed 混合代理端口 (HTTP/SOCKS5)") },
                        placeholder = { Text("7890") },
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = logLevel,
                        onValueChange = { logLevel = it },
                        label = { Text("日志输出等级 (info / debug / warning / error)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("允许局域网设备连接 (Allow LAN)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("开启后局域网其他设备可绑定此电脑 IP 作为代理", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = allowLan,
                        onCheckedChange = { allowLan = it },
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
                        Text("启用 IPv6 支持", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("若本地网络支持 IPv6，开启可获得完整双栈解析支持", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = ipv6,
                        onCheckedChange = { ipv6 = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // DNS Overrides Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("自定义 DNS 覆写", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("启用内置 DNS 服务", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text("接管域名解析，提供 Fake-IP 高速分流与防污染", fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Switch(
                        checked = overrideDns,
                        onCheckedChange = { overrideDns = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = colors.brandPrimary)
                    )
                }

                if (overrideDns) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = nameservers,
                        onValueChange = { nameservers = it },
                        label = { Text("上游 DNS 服务器 (以逗号分隔)") },
                        placeholder = { Text("223.5.5.5, 119.29.29.29, 8.8.8.8") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
