package top.xing2387.mihotier.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.xing2387.mihotier.core.config.ConfigManager
import top.xing2387.mihotier.core.config.NetworkSettingsRepository
import top.xing2387.mihotier.core.config.UserNetworkPolicy
import top.xing2387.mihotier.core.config.UserSelectionKey
import top.xing2387.mihotier.core.util.RomFeatureDetector
import top.xing2387.mihotier.core.util.UserAppCatalog
import top.xing2387.mihotier.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClashExperimentalFeaturesScreen(
    isRunning: Boolean = false,
    onRestartVpn: () -> Unit = {},
    onNavigateToAppSelection: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var savedSettings by remember { mutableStateOf(NetworkSettingsRepository.load()) }
    var currentSettings by remember { mutableStateOf(savedSettings) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val latest = NetworkSettingsRepository.load()
                if (latest.accessControlPackages != savedSettings.accessControlPackages) {
                    savedSettings = savedSettings.copy(accessControlPackages = latest.accessControlPackages)
                    currentSettings = currentSettings.copy(accessControlPackages = latest.accessControlPackages)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val hasChanges = currentSettings != savedSettings
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showCloneAccessControlDialog by remember { mutableStateOf(false) }
    var editingUserId by remember { mutableStateOf<Int?>(null) }
    var showAddUserIdDialog by remember { mutableStateOf(false) }

    val isRomSupported = remember { RomFeatureDetector.isCloneProfileVpnSupported() }
    val detectedCloneUserIds = remember(context) { UserAppCatalog.detectCloneUserIds(context) }
    val (availableGroups, availableNodes) = remember { ConfigManager.getAvailableProxyTargets() }
    val allManagedUserIds = remember(detectedCloneUserIds, currentSettings.userNetworkPolicies) {
        (detectedCloneUserIds + currentSettings.userNetworkPolicies.map { it.userId })
            .filter { it > 0 }
            .distinct()
            .sorted()
    }

    fun getPolicyForUser(userId: Int): UserNetworkPolicy {
        return currentSettings.userNetworkPolicies.firstOrNull { it.userId == userId }
            ?: UserNetworkPolicy(userId = userId)
    }

    fun updatePolicyForUser(policy: UserNetworkPolicy) {
        val others = currentSettings.userNetworkPolicies.filterNot { it.userId == policy.userId }
        val updated = if (policy.mode == UserNetworkPolicy.POLICY_FOLLOW && detectedCloneUserIds.contains(policy.userId)) {
            others
        } else {
            (others + policy).sortedBy { it.userId }
        }
        currentSettings = currentSettings.copy(userNetworkPolicies = updated)
    }

    fun doSave() {
        NetworkSettingsRepository.save(currentSettings)
        savedSettings = currentSettings
        if (isRunning) {
            onRestartVpn()
            Toast.makeText(context, "实验性功能设置已保存，正在重启代理", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "实验性功能设置已保存", Toast.LENGTH_SHORT).show()
        }
    }

    fun handleBack() {
        if (hasChanges) {
            showUnsavedDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = hasChanges) {
        handleBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "实验性功能 (Experimental)",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { handleBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AppTheme.colors.textPrimary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { doSave() }) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Save",
                            tint = if (hasChanges) AppTheme.colors.brandPrimary else AppTheme.colors.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppTheme.colors.background
                )
            )
        },
        containerColor = AppTheme.colors.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "分身与多用户分流 (Multi-User Clone Routing)",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AppTheme.colors.textSecondary,
                modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = AppTheme.colors.cardBackground),
                border = BorderStroke(1.dp, AppTheme.colors.cardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // ROM capability detection banner
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isRomSupported) AppTheme.colors.statusSuccessBg else AppTheme.colors.statusWarningBg
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = if (isRomSupported) {
                                    "当前 ROM 已支持跨用户接管分身 VPN"
                                } else {
                                    "当前 ROM 暂不支持主用户接管分身 VPN"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRomSupported) AppTheme.colors.statusSuccessText else AppTheme.colors.statusWarningText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (isRomSupported) {
                                    "已检测到系统属性 ${RomFeatureDetector.PROP_CLONE_PROFILE_VPN}=true"
                                } else {
                                    "未检测到 ${RomFeatureDetector.PROP_CLONE_PROFILE_VPN}=true，需在定制 ROM 上开启，多用户分流已自动停用"
                                },
                                fontSize = 11.5.sp,
                                color = if (isRomSupported) AppTheme.colors.statusSuccessText else AppTheme.colors.statusWarningText
                            )
                        }
                    }

                    HorizontalDivider(color = AppTheme.colors.divider, thickness = 1.dp)

                    NetworkCardSwitchItem(
                        icon = Icons.Default.Group,
                        iconBg = AppTheme.colors.statusPurpleBg,
                        iconTint = AppTheme.colors.statusPurpleText,
                        title = "启用多用户分流",
                        subtitle = if (!isRomSupported) {
                            "当前 ROM 不支持此功能，分身将保持系统默认网络行为"
                        } else if (currentSettings.enableMultiUserRouting) {
                            "已开启：分身应用走下方分身策略与分身按应用控制模式"
                        } else {
                            "已关闭：分身应用直接跟随主用户的分流规则与分应用模式"
                        },
                        checked = isRomSupported && currentSettings.enableMultiUserRouting,
                        enabled = isRomSupported,
                        onCheckedChange = {
                            currentSettings = currentSettings.copy(enableMultiUserRouting = it)
                        }
                    )

                    if (isRomSupported && currentSettings.enableMultiUserRouting) {
                        HorizontalDivider(color = AppTheme.colors.divider, thickness = 1.dp)

                        NetworkCardNavigationItem(
                            icon = Icons.Default.Shield,
                            iconBg = AppTheme.colors.statusWarningBg,
                            iconTint = AppTheme.colors.statusWarningText,
                            title = "分应用控制模式 (Clone Access Control)",
                            subtitle = formatCloneAccessControlLabel(currentSettings.cloneAccessControlMode),
                            onClick = { showCloneAccessControlDialog = true }
                        )

                        HorizontalDivider(color = AppTheme.colors.divider, thickness = 1.dp)

                        val cloneSelectedCount = currentSettings.accessControlPackages.count {
                            UserSelectionKey.parseKey(it).first > 0
                        }
                        NetworkCardNavigationItem(
                            icon = Icons.Default.Apps,
                            iconBg = AppTheme.colors.statusInfoBg,
                            iconTint = AppTheme.colors.statusInfoText,
                            title = "分应用代理列表 (与主用户共享)",
                            subtitle = if (cloneSelectedCount == 0) {
                                "在统一应用列表中勾选需要单独控制的分身应用"
                            } else {
                                "当前已勾选 $cloneSelectedCount 个分身应用"
                            },
                            onClick = {
                                if (currentSettings != savedSettings) {
                                    NetworkSettingsRepository.save(currentSettings)
                                    savedSettings = currentSettings
                                }
                                onNavigateToAppSelection()
                            }
                        )

                        allManagedUserIds.forEach { uidUser ->
                            val policy = getPolicyForUser(uidUser)
                            val uidStart = uidUser * 100000
                            val uidEnd = uidStart + 99999
                            HorizontalDivider(color = AppTheme.colors.divider, thickness = 1.dp)
                            NetworkCardNavigationItem(
                                icon = Icons.Default.Person,
                                iconBg = AppTheme.colors.statusInfoBg,
                                iconTint = AppTheme.colors.statusInfoText,
                                title = "分身用户 User $uidUser",
                                subtitle = "UID $uidStart-$uidEnd · ${formatUserPolicyLabel(policy)}",
                                onClick = { editingUserId = uidUser }
                            )
                        }

                        HorizontalDivider(color = AppTheme.colors.divider, thickness = 1.dp)

                        NetworkCardNavigationItem(
                            icon = Icons.Default.Add,
                            iconBg = AppTheme.colors.statusSuccessBg,
                            iconTint = AppTheme.colors.statusSuccessText,
                            title = if (allManagedUserIds.isEmpty()) "未检测到分身，点击手动添加 User ID" else "手动添加其他分身 User ID",
                            subtitle = "可预先为 User 10 / 11 等分身用户设置路由策略",
                            onClick = { showAddUserIdDialog = true }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = { doSave() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppTheme.colors.brandPrimary,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 2.dp
                )
            ) {
                Text(
                    text = if (hasChanges) "保存并应用设置" else "保存设置",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }

        if (showUnsavedDialog) {
            AlertDialog(
                onDismissRequest = { showUnsavedDialog = false },
                containerColor = AppTheme.colors.cardBackground,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "未保存的修改",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.textPrimary
                    )
                },
                text = {
                    Text(
                        text = "当前实验性功能设置有未保存的更改，是否在离开前保存？",
                        fontSize = 14.sp,
                        color = AppTheme.colors.textSecondary
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showUnsavedDialog = false
                        doSave()
                        onNavigateBack()
                    }) {
                        Text("保存并退出", color = AppTheme.colors.brandPrimary, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = { showUnsavedDialog = false }) {
                            Text("取消", color = AppTheme.colors.textSecondary)
                        }
                        TextButton(onClick = {
                            showUnsavedDialog = false
                            onNavigateBack()
                        }) {
                            Text("不保存", color = Color(0xFFDC2626))
                        }
                    }
                }
            )
        }

        if (showCloneAccessControlDialog) {
            AccessControlModePickerDialog(
                title = "分身按应用控制模式",
                selectedMode = currentSettings.cloneAccessControlMode,
                labelFormatter = ::formatCloneAccessControlLabel,
                onSelect = { mode ->
                    currentSettings = currentSettings.copy(cloneAccessControlMode = mode)
                    showCloneAccessControlDialog = false
                },
                onDismiss = { showCloneAccessControlDialog = false }
            )
        }

        editingUserId?.let { targetUserId ->
            val currentPolicy = getPolicyForUser(targetUserId)
            val presetOptions = buildList {
                add(Triple(UserNetworkPolicy.POLICY_FOLLOW, "", "跟随主规则 (默认)"))
                add(
                    Triple(
                        UserNetworkPolicy.POLICY_DEDICATED_GROUP,
                        "",
                        "独立策略组「${UserNetworkPolicy.dedicatedGroupName(targetUserId)}」(可在代理页热切换)"
                    )
                )
                add(Triple(UserNetworkPolicy.POLICY_DIRECT, "", "全局直连 (DIRECT)"))
                add(Triple(UserNetworkPolicy.POLICY_REJECT, "", "禁止联网 (REJECT)"))
                availableGroups.forEach { group ->
                    add(Triple(UserNetworkPolicy.POLICY_PROXY, group, "策略组：$group"))
                }
                availableNodes.forEach { node ->
                    add(Triple(UserNetworkPolicy.POLICY_PROXY, node, "节点：$node"))
                }
            }

            AlertDialog(
                onDismissRequest = { editingUserId = null },
                containerColor = AppTheme.colors.cardBackground,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "User $targetUserId 出站策略",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.textPrimary
                    )
                },
                text = {
                    LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                        items(presetOptions) { (mode, proxyName, label) ->
                            val selected = currentPolicy.mode == mode &&
                                (mode != UserNetworkPolicy.POLICY_PROXY || currentPolicy.targetProxy == proxyName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        updatePolicyForUser(
                                            UserNetworkPolicy(
                                                userId = targetUserId,
                                                mode = mode,
                                                targetProxy = proxyName
                                            )
                                        )
                                        editingUserId = null
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        updatePolicyForUser(
                                            UserNetworkPolicy(
                                                userId = targetUserId,
                                                mode = mode,
                                                targetProxy = proxyName
                                            )
                                        )
                                        editingUserId = null
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = AppTheme.colors.brandPrimary,
                                        unselectedColor = AppTheme.colors.textSecondary
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    fontSize = 14.sp,
                                    color = AppTheme.colors.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    Row {
                        if (!detectedCloneUserIds.contains(targetUserId)) {
                            TextButton(onClick = {
                                currentSettings = currentSettings.copy(
                                    userNetworkPolicies = currentSettings.userNetworkPolicies.filterNot {
                                        it.userId == targetUserId
                                    }
                                )
                                editingUserId = null
                            }) {
                                Text("移除", color = Color(0xFFDC2626))
                            }
                        }
                        TextButton(onClick = { editingUserId = null }) {
                            Text("取消", color = AppTheme.colors.textSecondary)
                        }
                    }
                }
            )
        }

        if (showAddUserIdDialog) {
            var userIdInput by remember { mutableStateOf("10") }
            AlertDialog(
                onDismissRequest = { showAddUserIdDialog = false },
                containerColor = AppTheme.colors.cardBackground,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = "添加分身 User ID",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppTheme.colors.textPrimary
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "通常第一个分身用户为 10，第二个为 11，以此类推。",
                            fontSize = 13.sp,
                            color = AppTheme.colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = userIdInput,
                            onValueChange = { value ->
                                userIdInput = value.filter { it.isDigit() }
                            },
                            singleLine = true,
                            label = { Text("User ID (如 10)") }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val id = userIdInput.toIntOrNull()
                        if (id != null && id > 0) {
                            if (currentSettings.userNetworkPolicies.none { it.userId == id }) {
                                updatePolicyForUser(
                                    UserNetworkPolicy(
                                        userId = id,
                                        mode = UserNetworkPolicy.POLICY_FOLLOW
                                    )
                                )
                            }
                            showAddUserIdDialog = false
                            editingUserId = id
                        } else {
                            Toast.makeText(context, "请输入大于 0 的有效 User ID", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Text("确定", color = AppTheme.colors.brandPrimary, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddUserIdDialog = false }) {
                        Text("取消", color = AppTheme.colors.textSecondary)
                    }
                }
            )
        }
    }
}

private fun formatCloneAccessControlLabel(mode: String): String {
    return when (mode) {
        "Allow all apps" -> "关闭按应用过滤（对所有分身应用生效）"
        "Disallow selected apps" -> "绕过选中的分身应用（读取应用列表）"
        "Allow selected apps" -> "仅代理选中的分身应用（读取应用列表）"
        else -> mode
    }
}

private fun formatUserPolicyLabel(policy: UserNetworkPolicy): String {
    return when (policy.mode) {
        UserNetworkPolicy.POLICY_DEDICATED_GROUP ->
            "独立策略组 (${UserNetworkPolicy.dedicatedGroupName(policy.userId)})"
        UserNetworkPolicy.POLICY_DIRECT -> "全局直连 (DIRECT)"
        UserNetworkPolicy.POLICY_REJECT -> "禁止联网 (REJECT)"
        UserNetworkPolicy.POLICY_PROXY -> "指定代理: ${policy.targetProxy}"
        else -> "跟随主规则"
    }
}
