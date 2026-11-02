package top.xing2387.mihotier.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import top.xing2387.mihotier.core.engine.CoreEngineBridge
import top.xing2387.mihotier.desktop.ui.theme.DesktopTheme
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DesktopProxyGroup(
    val name: String,
    val type: String,
    val current: String,
    val allNodes: List<String>
)

data class DesktopProxyNode(
    val name: String,
    val type: String,
    val delay: Int?
)

@Composable
fun DesktopProxiesScreen() {
    val colors = DesktopTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val isRunning by CoreEngineBridge.isRunning.collectAsState()

    var groups by remember { mutableStateOf<List<DesktopProxyGroup>>(emptyList()) }
    var allNodesMap by remember { mutableStateOf<Map<String, DesktopProxyNode>>(emptyMap()) }
    var selectedGroupName by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isTestingDelay by remember { mutableStateOf(false) }

    fun fetchProxies() {
        if (!isRunning) return
        isLoading = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder().connectTimeout(3, TimeUnit.SECONDS).build()
                val req = Request.Builder().url("http://127.0.0.1:9090/proxies").get().build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val root = JSONObject(res.body?.string() ?: "")
                        val proxies = root.optJSONObject("proxies") ?: JSONObject()

                        val gList = mutableListOf<DesktopProxyGroup>()
                        val nMap = mutableMapOf<String, DesktopProxyNode>()

                        val keys = proxies.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val obj = proxies.getJSONObject(k)
                            val type = obj.optString("type", "")
                            val all = obj.optJSONArray("all")
                            if (all != null) {
                                val nodeList = mutableListOf<String>()
                                for (i in 0 until all.length()) {
                                    nodeList.add(all.getString(i))
                                }
                                gList.add(
                                    DesktopProxyGroup(
                                        name = k,
                                        type = type,
                                        current = obj.optString("now", ""),
                                        allNodes = nodeList
                                    )
                                )
                            } else {
                                val hist = obj.optJSONArray("history")
                                var d: Int? = null
                                if (hist != null && hist.length() > 0) {
                                    val last = hist.getJSONObject(hist.length() - 1)
                                    val delayVal = last.optInt("delay", 0)
                                    if (delayVal > 0) d = delayVal
                                }
                                nMap[k] = DesktopProxyNode(name = k, type = type, delay = d)
                            }
                        }

                        withContext(Dispatchers.Main) {
                            groups = gList
                            allNodesMap = nMap
                            if (selectedGroupName.isBlank() || gList.none { it.name == selectedGroupName }) {
                                selectedGroupName = gList.firstOrNull { it.name == "GLOBAL" || it.name == "Proxy" }?.name
                                    ?: gList.firstOrNull()?.name ?: ""
                            }
                            isLoading = false
                        }
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    LaunchedEffect(isRunning) {
        if (isRunning) {
            fetchProxies()
        } else {
            groups = emptyList()
            allNodesMap = emptyMap()
        }
    }

    fun testGroupDelay() {
        if (!isRunning || selectedGroupName.isBlank()) return
        isTestingDelay = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()
                val encodedGroup = URLEncoder.encode(selectedGroupName, "UTF-8")
                val url = "http://127.0.0.1:9090/group/$encodedGroup/delay?url=http://www.gstatic.com/generate_204&timeout=3000"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().close()
                fetchProxies()
            } catch (_: Exception) {
            } finally {
                withContext(Dispatchers.Main) { isTestingDelay = false }
            }
        }
    }

    fun selectNode(nodeName: String) {
        if (!isRunning || selectedGroupName.isBlank()) return
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val client = OkHttpClient()
                val encodedGroup = URLEncoder.encode(selectedGroupName, "UTF-8")
                val body = "{\"name\":\"$nodeName\"}".toRequestBody("application/json".toMediaType())
                val req = Request.Builder().url("http://127.0.0.1:9090/proxies/$encodedGroup").put(body).build()
                client.newCall(req).execute().close()
                fetchProxies()
            } catch (_: Exception) {}
        }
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
                Text("节点选择与测速", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("管理策略组与节点，测试网络延迟并切换出站路由", fontSize = 13.sp, color = colors.textSecondary)
            }

            if (isRunning) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { testGroupDelay() },
                        enabled = !isTestingDelay,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                    ) {
                        if (isTestingDelay) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.brandPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = colors.brandPrimary, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("测速当前组", color = colors.textPrimary, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { fetchProxies() },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.cardBackgroundSecondary)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("刷新", color = colors.textPrimary, fontSize = 13.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (!isRunning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Mihomo 内核未运行", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("请先在「概览」页面启动代理内核以加载节点列表", fontSize = 13.sp, color = colors.textSecondary)
                }
            }
            return
        }

        // Proxy Groups Selector (Tabs / Pills)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(groups) { group ->
                val isSelected = group.name == selectedGroupName
                val bg = if (isSelected) colors.brandPrimary else colors.cardBackground
                val fg = if (isSelected) androidx.compose.ui.graphics.Color.White else colors.textPrimary

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { selectedGroupName = group.name }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(group.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal, color = fg, fontSize = 13.sp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.2f) else colors.cardBackgroundSecondary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(group.type, fontSize = 10.sp, color = fg)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Selected Group Details
        val currentGroup = groups.find { it.name == selectedGroupName }
        if (currentGroup != null) {
            Text(
                text = "当前使用节点: ${currentGroup.current.ifBlank { "未指定" }} (${currentGroup.allNodes.size} 个可选)",
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            // Grid of Nodes
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 240.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(currentGroup.allNodes) { nodeName ->
                    val nodeInfo = allNodesMap[nodeName]
                    val isSelectedNode = nodeName == currentGroup.current

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelectedNode) colors.brandPrimary.copy(alpha = 0.12f) else colors.cardBackground
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelectedNode) 1.5.dp else 1.dp,
                                color = if (isSelectedNode) colors.brandPrimary else colors.divider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectNode(nodeName) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nodeName,
                                    fontWeight = if (isSelectedNode) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isSelectedNode) colors.brandPrimary else colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = nodeInfo?.type ?: "Proxy",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Latency Badge
                            val latency = nodeInfo?.delay
                            if (latency != null && latency > 0) {
                                val badgeColor = when {
                                    latency < 150 -> colors.statusSuccess
                                    latency < 400 -> colors.statusWarning
                                    else -> colors.statusDanger
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.15f))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                ) {
                                    Text("${latency}ms", color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("未测速", fontSize = 11.sp, color = colors.textTertiary)
                            }
                        }
                    }
                }
            }
        }
    }
}
