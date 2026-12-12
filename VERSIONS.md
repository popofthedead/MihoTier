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
