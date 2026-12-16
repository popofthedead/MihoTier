# Fork target versions
- Upstream: xing2387/MihoTier @ master 49af780d8e35772d37bed9163afe925f27a86ddd
- Fork: popofthedead/MihoTier
- EasyTier: 0897615fc55ae654cd5d368cdcf032f7dea8709a (main HEAD 2026-12-10, contains SOCKS5 fixes #2879 #2880 #2945)
- mihomo: v1.19.34 (latest stable, native `type: easytier` outbound with udp:true)
- Strategy: bypass EasyTier SOCKS5; use mihomo native easytier outbound for TCP+UDP

## v1.2.0-single-core (current) - 单内核重构
- 彻底移除 JNI EasyTier core / .so / SOCKS5 / 独立 TUN；app 与 core 不再依赖 :easytier module
- EasyTier 完全由 mihomo 原生 `type: easytier` outbound 托管（lazy start，随 VPN 生命周期）
- UI 启动/停止改为控制共享 VPN；桥接 CIDR 从静态配置(proxyCidrs + 静态IPv4)生成，注入 outbound 的 proxy-networks
- 单测 4/4 通过；云端 assemble 成功；arm64 APK 49.1MB
- 回滚点：tag pre-single-core (= v1.1.1-native-et 双内核版)

## v1.3.0-status-api (current) - 恢复状态页完整数据
- 在 mihomo easytier outbound 加 StatusJSON()：用 easytier-go 的 ListPeer/ListRoute/ShowNodeInfo 拼出与原 JNI nativeGetNodeStatus() 兼容的 JSON（本机虚拟IP/节点名/NAT类型/peer列表含延迟丢包流量/路由子网）
- lib.go 加 QueryEasyTierStatus()，App Repository 轮询解析填状态页，原作者状态页字段全部恢复
- easytier.go 改动以 patch 形式（scripts/mihomo/patches/easytier_status.patch）在 build.sh 构建 AAR 前应用，避免子模块改动丢失
- 单测通过，云端构建全绿；arm64 APK 49.1MB。回滚点：tag v1.2.0-single-core

## v1.3.1-signed (current) - 修复"无开发者key不能安装"
- 根因：此前所有 release 都是 assembleRelease 输出的 app-release-unsigned.apk，完全未签名 → Android 拒绝安装（之前"unsigned 可侧载"的说法是错的）
- 修法：固定自签名 keystore `signing/miho.jks`（提交进仓库，password mihotier2026，alias miho），CI 加 zipalign + apksigner 签名步骤；所有版本同一签名，升级可覆盖安装不丢配置
- 证书 SHA-256: 44:D5:FB:BC:5E:55:C4:A4:E5:FC:D1:7B:6B:41:72:F2:41:C5:8B:29:87:D7:E0:F3:B4:B5:44:E9:61:D7:2D:8A
- APK sha256: a6334adde54f8c73d3591246c1dd2de5f7179a7bbec5af43b4632a5ab72c9eb1
- 全绿构建 run 49236449474，apksigner verify 输出 Signer #1 验证通过

## v1.4.0-dhcp (current) - DHCP 支持 + 独立桥接开关（修复 easytier 不生效）
- 根因：v1.3.x 的 ConfigManager 有 CIDR 门槛（`cidrs.isEmpty() return`），DHCP 模式无静态 CIDR → easytier 出站/规则完全没注入 mihomo → 不生效、runtime 无出口、状态空
- 内核 DHCP 本就支持（toml.go:184 写 dhcp=true）；确认 mihomo easytier-go 原生支持 DHCP
- 修复：①去掉 CIDR 门槛，开关打开即注入 easytier 出站（dhcp:true）②Go 层加 EnsureStartedAndStatus/ExtractedNetworks（patch），主动启动实例（不等流量），从 ShowNodeInfo/ListRoute 拿到 DHCP 虚拟网段 + 家里 LAN 段 ③app 存 discovered networks，reload 后生成 IP-CIDR 规则 + VPN 路由 ④独立桥接开关 bridgeEnabled（独立 VPN），VPN 启动后自动触发连接；状态页三态：启动VPN/连接/停止，bridgeConnected 由内核真实状态驱动
- 覆盖需求 c（虚拟 IP 网段 + 家里 LAN 子网段都走 easytier）
- 全绿 CI run 49753105656（含签名）；回滚点 v1.3.1-signed
