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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import top.xing2387.mihotier.core.config.ConfigManager
import top.xing2387.mihotier.core.config.Profile
import top.xing2387.mihotier.core.config.ProfileRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun DesktopProfilesScreen() {
    val colors = DesktopTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val profiles by ProfileRepository.profiles.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var addProfileName by remember { mutableStateOf("") }
    var addProfileUrl by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var updatingProfileId by remember { mutableStateOf<String?>(null) }

    fun formatDate(timestamp: Long): String {
        if (timestamp <= 0) return "从未更新"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("订阅与配置文件", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("管理 Clash / Mihomo 配置文件与远程订阅链接", fontSize = 13.sp, color = colors.textSecondary)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.brandPrimary)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("添加订阅", color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (profiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("暂无配置文件", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("点击右上角「添加订阅」添加 Clash 订阅配置", fontSize = 13.sp, color = colors.textSecondary)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(profiles) { profile ->
                    val isActive = profile.isActive
                    val isUpdating = updatingProfileId == profile.id

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) colors.brandPrimary.copy(alpha = 0.08f) else colors.cardBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) colors.brandPrimary else colors.divider,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                if (!isActive) {
                                    ProfileRepository.setActiveProfile(profile.id)
                                    CoreEngineBridge.reloadIfRunning()
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                RadioButton(
                                    selected = isActive,
                                    onClick = {
                                        if (!isActive) {
                                            ProfileRepository.setActiveProfile(profile.id)
                                            CoreEngineBridge.reloadIfRunning()
                                        }
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = colors.brandPrimary)
                                )

                                Spacer(modifier = Modifier.width(10.dp))

                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.name.ifBlank { "未命名配置" },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = colors.textPrimary
                                        )
                                        if (isActive) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(colors.brandPrimary)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text("使用中", color = androidx.compose.ui.graphics.Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = if (profile.url.isNotBlank()) profile.url else "本地导入文件",
                                        fontSize = 12.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "上次更新: ${formatDate(profile.lastUpdated)}",
                                        fontSize = 11.sp,
                                        color = colors.textTertiary
                                    )
                                }
                            }

                            // Actions
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (profile.url.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            updatingProfileId = profile.id
                                            coroutineScope.launch(Dispatchers.IO) {
                                                ConfigManager.downloadAndSaveConfig(profile.url, profile.id)
                                                ProfileRepository.saveProfile(profile.copy(lastUpdated = System.currentTimeMillis()))
                                                if (profile.isActive) {
                                                    CoreEngineBridge.reloadIfRunning()
                                                }
                                                updatingProfileId = null
                                            }
                                        },
                                        enabled = !isUpdating,
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                                    ) {
                                        if (isUpdating) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = colors.brandPrimary, strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("更新", color = colors.textPrimary, fontSize = 12.sp)
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        ProfileRepository.deleteProfile(profile.id)
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = colors.statusDanger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Profile Dialog
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { if (!isAdding) showAddDialog = false },
            title = { Text("添加订阅配置", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = addProfileName,
                        onValueChange = { addProfileName = it },
                        label = { Text("配置名称 (可选)") },
                        placeholder = { Text("例如: 我的订阅") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = addProfileUrl,
                        onValueChange = { addProfileUrl = it },
                        label = { Text("订阅链接 (URL)") },
                        placeholder = { Text("https://example.com/clash/config...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMessage!!, color = colors.statusDanger, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val url = addProfileUrl.trim()
                        if (url.isBlank()) {
                            errorMessage = "请输入订阅链接"
                            return@Button
                        }
                        isAdding = true
                        errorMessage = null
                        coroutineScope.launch(Dispatchers.IO) {
                            val id = UUID.randomUUID().toString()
                            val res = ConfigManager.downloadAndSaveConfig(url, id)
                            if (res.isSuccess) {
                                val name = addProfileName.trim().ifBlank { "订阅配置" }
                                val prof = Profile(
                                    id = id,
                                    name = name,
                                    url = url,
                                    autoUpdate = "Disabled",
                                    lastUpdated = System.currentTimeMillis(),
                                    isActive = profiles.isEmpty()
                                )
                                ProfileRepository.saveProfile(prof)
                                if (prof.isActive) {
                                    CoreEngineBridge.reloadIfRunning()
                                }
                                showAddDialog = false
                                addProfileName = ""
                                addProfileUrl = ""
                            } else {
                                errorMessage = "下载配置失败: ${res.exceptionOrNull()?.message}"
                            }
                            isAdding = false
                        }
                    },
                    enabled = !isAdding,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.brandPrimary)
                ) {
                    if (isAdding) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = androidx.compose.ui.graphics.Color.White)
                    } else {
                        Text("下载并导入")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }, enabled = !isAdding) {
                    Text("取消")
                }
            }
        )
    }
}
