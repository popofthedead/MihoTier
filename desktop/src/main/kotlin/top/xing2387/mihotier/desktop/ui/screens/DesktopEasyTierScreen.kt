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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.xing2387.mihotier.core.config.EasyTierNetworkProfile
import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme

@Composable
fun DesktopEasyTierScreen() {
    val colors = DesktopTheme.colors
    val profiles by EasyTierRepository.profiles.collectAsState()
    val selectedId by EasyTierRepository.selectedProfileId.collectAsState()
    val runtime by EasyTierRepository.runtimeState.collectAsState()

    val currentProfile = remember(profiles, selectedId) {
        profiles.find { it.id == selectedId } ?: profiles.firstOrNull() ?: EasyTierNetworkProfile()
    }

    var instanceName by remember(currentProfile) { mutableStateOf(currentProfile.instanceName) }
    var virtualIpv4 by remember(currentProfile) { mutableStateOf(currentProfile.virtualIpv4) }
    var networkName by remember(currentProfile) { mutableStateOf(currentProfile.networkName) }
    var networkSecret by remember(currentProfile) { mutableStateOf(currentProfile.networkSecret) }
    var peerUrls by remember(currentProfile) { mutableStateOf(currentProfile.peerUrls.filter { it.isNotBlank() }) }
    var newPeerUrl by remember { mutableStateOf("") }
    var newListenerUrl by remember { mutableStateOf("") }
    var listeners by remember(currentProfile) { mutableStateOf(currentProfile.listenerUrls.filter { it.isNotBlank() }) }

    val isRunning = runtime.isRunning

    fun saveConfig() {
        val updated = currentProfile.copy(
            instanceName = instanceName.trim(),
            virtualIpv4 = virtualIpv4.trim(),
            networkName = networkName.trim(),
            networkSecret = networkSecret.trim(),
            peerUrls = peerUrls,
            listenerUrls = listeners
        )
        EasyTierRepository.updateProfile(updated)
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
                Text("EasyTier 去中心化异地组网", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("安全点对点 (P2P) 全网状 Mesh 虚拟局域网与打洞组网", fontSize = 13.sp, color = colors.textSecondary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        saveConfig()
                        if (isRunning) {
                            EasyTierRepository.stopNetwork()
                            EasyTierRepository.startNetwork(currentProfile)
                        } else {
                            EasyTierRepository.startNetwork(currentProfile)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) colors.statusDanger else colors.brandPrimary
                    )
                ) {
                    Icon(
                        if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isRunning) "停止组网" else "启动组网", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp)
                }

                Button(
                    onClick = { saveConfig() },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("保存配置", color = colors.textPrimary, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Running Status Banner
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isRunning) colors.statusSuccessBg else colors.cardBackground
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) colors.statusSuccess else colors.textTertiary)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            if (isRunning) "组网运行中 · 虚拟 IP: ${runtime.allocatedIpv4.ifBlank { virtualIpv4.ifBlank { "已分配" } }}" else "组网已停止",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            "网络名称: ${networkName.ifBlank { "未设置" }} · 对等节点数: ${runtime.peers.size}",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Network Config Form
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("基本组网配置", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(16.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = instanceName,
                        onValueChange = { instanceName = it },
                        label = { Text("节点主机名称 (Instance Name)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = virtualIpv4,
                        onValueChange = { virtualIpv4 = it },
                        label = { Text("虚拟网卡 IPv4 (留空自动分配)") },
                        placeholder = { Text("10.144.144.1") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = networkName,
                        onValueChange = { networkName = it },
                        label = { Text("组网集群名称 (Network Name)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = networkSecret,
                        onValueChange = { networkSecret = it },
                        label = { Text("网络加密密钥 (Secret)") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Peers & Listeners
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Peers Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("公共节点 / 对等节点 (Peers)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newPeerUrl,
                            onValueChange = { newPeerUrl = it },
                            placeholder = { Text("tcp://public.easytier.top:11010") },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (newPeerUrl.isNotBlank()) {
                                    peerUrls = peerUrls + newPeerUrl.trim()
                                    newPeerUrl = ""
                                }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = colors.brandPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    peerUrls.forEach { peer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.cardBackgroundSecondary)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(peer, fontSize = 13.sp, color = colors.textPrimary)
                            IconButton(onClick = { peerUrls = peerUrls.filter { it != peer } }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = colors.statusDanger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Listeners Card
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("本地监听协议 (Listeners)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newListenerUrl,
                            onValueChange = { newListenerUrl = it },
                            placeholder = { Text("tcp://0.0.0.0:11010") },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (newListenerUrl.isNotBlank()) {
                                    listeners = listeners + newListenerUrl.trim()
                                    newListenerUrl = ""
                                }
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = colors.brandPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    listeners.forEach { listener ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.cardBackgroundSecondary)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(listener, fontSize = 13.sp, color = colors.textPrimary)
                            IconButton(onClick = { listeners = listeners.filter { it != listener } }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = colors.statusDanger, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
