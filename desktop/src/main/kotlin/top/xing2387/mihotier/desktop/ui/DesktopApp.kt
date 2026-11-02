package top.xing2387.mihotier.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Divider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.xing2387.mihotier.core.config.EasyTierRepository
import top.xing2387.mihotier.core.config.ProfileRepository
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.core.model.BandwidthFormatter
import top.xing2387.mihotier.desktop.ui.screens.DesktopDashboardScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopEasyTierScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopLogsScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopMetaFeaturesScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopOverrideScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopProfilesScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopProxiesScreen
import top.xing2387.mihotier.desktop.ui.screens.DesktopSettingsScreen
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme

enum class DesktopNavSection(val title: String, val icon: ImageVector) {
    DASHBOARD("系统概览", Icons.Default.Dashboard),
    PROXIES("节点选择", Icons.Default.Public),
    PROFILES("订阅配置", Icons.Default.Description),
    OVERRIDE("覆写设置", Icons.Default.Tune),
    META_FEATURES("Meta 特性", Icons.Default.Hub),
    EASYTIER("EasyTier 组网", Icons.Default.Share),
    LOGS("运行日志", Icons.Default.Article),
    SETTINGS("设置", Icons.Default.Settings)
}

@Composable
fun DesktopApp() {
    val colors = DesktopTheme.colors
    var currentSection by remember { mutableStateOf(DesktopNavSection.DASHBOARD) }

    val isRunning by CoreEngineBridge.isRunning.collectAsState()
    val trafficStats by CoreEngineBridge.trafficStats.collectAsState()
    val easyTierRuntime by EasyTierRepository.runtimeState.collectAsState()
    val profiles by ProfileRepository.profiles.collectAsState()
    val activeProfile = remember(profiles) {
        ProfileRepository.getActiveProfile() ?: profiles.firstOrNull()
    }

    Row(modifier = Modifier.fillMaxSize().background(colors.background)) {
        // Left Navigation Sidebar
        Column(
            modifier = Modifier
                .width(220.dp)
                .fillMaxHeight()
                .background(colors.cardBackground)
                .padding(16.dp)
        ) {
            // App Logo & Title
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.brandPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("MihoTier", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.textPrimary)
                    Text("桌面协同版", fontSize = 11.sp, color = colors.textSecondary)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Navigation Items
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                DesktopNavSection.entries.forEach { section ->
                    val isSelected = section == currentSection
                    val itemBg = if (isSelected) colors.brandPrimary.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent
                    val itemColor = if (isSelected) colors.brandPrimary else colors.textSecondary

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(itemBg)
                            .clickable { currentSection = section }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(section.icon, contentDescription = null, tint = itemColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = section.title,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Bottom Core Status Indicators
            HorizontalDivider(color = colors.divider, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isRunning) colors.statusSuccess else colors.textTertiary)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mihomo", fontSize = 11.sp, color = colors.textSecondary)

                Spacer(modifier = Modifier.width(16.dp))

                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (easyTierRuntime.isRunning) colors.statusSuccess else colors.textTertiary)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("EasyTier", fontSize = 11.sp, color = colors.textSecondary)
            }
        }

        // Vertical Separator
        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(colors.divider))

        // Right Main Content Area
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            // Top Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(colors.cardBackground)
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Current Active Profile
                Text(
                    text = "活跃配置: ${activeProfile?.name?.ifBlank { "默认配置" } ?: "无活跃配置"}",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )

                // Live speeds
                val downFmt = BandwidthFormatter.formatAdaptive(trafficStats.downSpeed)
                val upFmt = BandwidthFormatter.formatAdaptive(trafficStats.upSpeed)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, tint = colors.statusSuccess, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(downFmt, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = colors.textPrimary)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = colors.brandPrimary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(upFmt, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = colors.textPrimary)
                    }
                }
            }

            HorizontalDivider(color = colors.divider, thickness = 1.dp)

            // Screen Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentSection) {
                    DesktopNavSection.DASHBOARD -> DesktopDashboardScreen(
                        onNavigateToProxies = { currentSection = DesktopNavSection.PROXIES },
                        onNavigateToEasyTier = { currentSection = DesktopNavSection.EASYTIER },
                        onNavigateToProfiles = { currentSection = DesktopNavSection.PROFILES }
                    )
                    DesktopNavSection.PROXIES -> DesktopProxiesScreen()
                    DesktopNavSection.PROFILES -> DesktopProfilesScreen()
                    DesktopNavSection.OVERRIDE -> DesktopOverrideScreen()
                    DesktopNavSection.META_FEATURES -> DesktopMetaFeaturesScreen()
                    DesktopNavSection.EASYTIER -> DesktopEasyTierScreen()
                    DesktopNavSection.LOGS -> DesktopLogsScreen()
                    DesktopNavSection.SETTINGS -> DesktopSettingsScreen()
                }
            }
        }
    }
}
