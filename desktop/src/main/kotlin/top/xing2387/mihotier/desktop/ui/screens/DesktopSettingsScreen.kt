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
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.xing2387.mihotier.desktop.config.DesktopEnvironment
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme
import java.awt.Desktop
import java.io.File

@Composable
fun DesktopSettingsScreen() {
    val colors = DesktopTheme.colors

    val mihomoBinary = remember { DesktopEnvironment.findMihomoBinary() }
    val easyTierBinary = remember { DesktopEnvironment.findEasyTierBinary() }

    val osName = remember { System.getProperty("os.name") ?: "Unknown" }
    val osArch = remember { System.getProperty("os.arch") ?: "Unknown" }
    val javaVersion = remember { System.getProperty("java.version") ?: "Unknown" }

    fun openAppDir() {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(DesktopEnvironment.appDir)
            }
        } catch (_: Exception) {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Header
        Column {
            Text("应用设置与环境", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Text("检查原生内核二进制、本地工作目录与运行时环境", fontSize = 13.sp, color = colors.textSecondary)
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Core Binaries Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("内核二进制文件状态", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(14.dp))

                // Mihomo status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mihomo 原生可执行文件", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text(
                            text = mihomoBinary?.absolutePath ?: "未检测到 (需放置在 ~/.config/mihotier/bin/ 或 bin/ 目录)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (mihomoBinary != null) colors.textSecondary else colors.statusDanger
                        )
                    }
                    Text(
                        text = if (mihomoBinary != null) "已就绪" else "未安装",
                        color = if (mihomoBinary != null) colors.statusSuccess else colors.statusDanger,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // EasyTier status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("EasyTier 原生可执行文件 (easytier-core)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text(
                            text = easyTierBinary?.absolutePath ?: "未检测到 (需放置在 ~/.config/mihotier/bin/ 或 bin/ 目录)",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (easyTierBinary != null) colors.textSecondary else colors.statusWarning
                        )
                    }
                    Text(
                        text = if (easyTierBinary != null) "已就绪" else "未安装",
                        color = if (easyTierBinary != null) colors.statusSuccess else colors.statusWarning,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // App Directory Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("配置与数据目录", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("工作存储目录", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = colors.textPrimary)
                        Text(DesktopEnvironment.appDir.absolutePath, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = colors.textSecondary)
                    }
                    Button(
                        onClick = { openAppDir() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("打开目录", color = colors.textPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // System & About Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = colors.cardBackground),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("系统环境与版本", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(14.dp))

                Text("操作系统: $osName ($osArch)", fontSize = 13.sp, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Java 运行时: $javaVersion", fontSize = 13.sp, color = colors.textSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Text("MihoTier 桌面端: v1.0.0 (Compose Multiplatform Desktop)", fontSize = 13.sp, color = colors.textSecondary)
            }
        }
    }
}
