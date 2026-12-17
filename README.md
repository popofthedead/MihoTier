# MihoTier（个人自用分支）

> **本项目是 [xing2387/MihoTier](https://github.com/xing2387/MihoTier) 的个人 fork，用于自用与实验。**
> 原始设计、整体架构与绝大多数代码来自上游作者 **xing2387**，在此致谢。
> 本分支的改动集中在「让 EasyTier 真正可用」这一条主线上，详见下方[与上游的差异](#-与上游的差异)。

**MihoTier** 是一款面向 Android 平台的融合网络工具，将 **[Mihomo (Clash Meta)](https://github.com/MetaCubeX/mihomo)** 代理核心与 **[EasyTier](https://github.com/EasyTier/EasyTier)** P2P 虚拟组网能力整合于同一 Android 应用中，通过单一 `UnifiedVpnService` 实现「科学分流」与「异地内网互联」共存。

> 上游原话保留：**代码和这篇东西通统是AI写的**。本分支同样如此——改动由 AI 辅助完成，经真机验证后发布。

---

## 🔀 与上游的差异

本分支相对上游 `xing2387/MihoTier` 的主要改动（按重要性排序）：

### 1. EasyTier 接入方式：从「独立核心 + 本地 SOCKS5」改为「mihomo 原生出站」

| | 上游做法 | 本分支做法 |
|---|---|---|
| EasyTier 运行形态 | 独立 Rust JNI 核心（`libeasytier.so`） | mihomo 内核内嵌 `easytier-go`（WASM） |
| Mihomo 如何访问内网 | 通过本地 SOCKS5 网关（`127.0.0.1:10888`） | 通过原生 `type: easytier` 出站直连 |
| UDP 支持 | ❌ EasyTier 的 SOCKS5 仅支持 TCP | ✅ TCP + UDP 均支持 |
| 内核数量 | 双内核（两套 EasyTier 实例） | 单内核（仅 mihomo） |

**为什么改**：EasyTier 的 SOCKS5 网关只支持 TCP（上游 [issue #320](https://github.com/EasyTier/EasyTier/issues/320) 维护者明示，UDP 是长期未实现的 [issue #544](https://github.com/EasyTier/EasyTier/issues/544)）。要满足 UDP 需求，只能绕开 SOCKS5，改用 mihomo 原生的 easytier 出站。

### 2. 自动化：自动连接 + 自动发现网段 + 自动注入规则

上游需要手动配置内网网段；本分支改为：
- VPN 启动后**自动**拉起 EasyTier 实例（不再等待首个流量触发）
- 通过 DHCP 获取虚拟 IP 后，从内核读取**虚拟网段 + 对端通告的局域网段**
- 自动注入最高优先级的 `IP-CIDR` 规则（排在你订阅自带规则之前，避免被 `10.0.0.0/8 → DIRECT` 之类规则抢走）
- 用网段签名去重，避免重复 reload 导致的隧道中断

### 3. 新增：EasyTier TOML 配置导入

服务端分享的 EasyTier 配置文件可直接粘贴导入，自动填入网络名称、密钥、对端地址等字段（支持 `tcp://`、`udp://`、`txt://`、`https://` 等混合 scheme）。未知字段会被忽略而非报错，兼容 EasyTier 后续新增选项。

### 4. 新增：诊断报告导出

设置页 → 「导出诊断报告」，一键生成含版本、设备、VPN 状态、EasyTier 运行状态、启动链路时间线、崩溃堆栈（密钥自动打码）的文本报告，便于问题定位。

### 5. 工程化

- **GitHub Actions 云端构建**：push tag 自动编译 + 运行单测 + 签名 + 发布 Release
- **固定自签名证书**：所有版本同一签名，可覆盖升级不丢配置
- **修复 YAML 注入缩进 bug**：proxy 块按订阅已有缩进对齐插入（上游此问题会导致 mihomo 启动失败）
- **移除失效功能**：删除了从未生效的端口转发 UI、清理了全部 SOCKS5/双核时代的过时文案

### 6. 依赖版本

| 组件 | 本分支版本 |
|---|---|
| mihomo 内核 | **v1.19.35**（含 Android wazero 编译器引擎修复） |
| 内嵌 easytier-go | v2.7.0（由 mihomo 决定） |
| 应用版本 | 1.5.0（versionCode 10500） |
| minSdk / targetSdk | 24 / 36 |
| ABI | arm64-v8a |

---

## 💡 工作原理

Android 系统同时只允许存在一个活动的 `VpnService` TUN 虚拟网卡。本分支采用**单内核托管**方案：

1. **Mihomo 独占系统 TUN**，负责全部流量接管与规则分流；
2. **EasyTier 以 mihomo 原生出站（`type: easytier`）形式运行**，不额外占用 VPN 网卡，也不开放本地端口；
3. 启动 VPN 后自动连接 EasyTier，通过 DHCP 获得虚拟 IP；
4. 从 EasyTier 内核读取可达网段（虚拟网段 + 对端通告的 LAN 段），注入为最高优先级规则；
5. **效果**：访问内网设备的流量自动交给 EasyTier 出站做 P2P 穿透，其余流量照常走 Mihomo 规则分流，互不干扰。

```
┌─────────────────────────────────────────────┐
│           Android TUN (单一 VpnService)      │
└──────────────────┬──────────────────────────┘
                   │
        ┌──────────▼──────────┐
        │   mihomo 内核        │
        │  ┌────────────────┐ │
        │  │ 规则分流引擎     │ │
        │  └───┬────────┬───┘ │
        │      │        │     │
        │  ┌───▼──┐  ┌──▼─────────────┐
        │  │ 代理  │  │ easytier 出站   │
        │  │ 节点  │  │ (内嵌 WASM)     │
        │  └──────┘  └──┬─────────────┘
        └───────────────┼─────────────┘
                        │ P2P
                 ┌──────▼──────┐
                 │ 家里/异地设备 │
                 └─────────────┘
```

---

## ✨ 功能

### 1. 仪表盘与实时监控
- 引擎卡片展示 Mihomo / EasyTier 运行状态、当前节点、激活配置
- 实时上下行速率与累计流量
- 通知栏实时网速显示

### 2. Mihomo 代理模块
- 出站模式：规则分流 / 全局 / 直连
- 节点与策略组选择、延迟测速
- 订阅管理：远程 URL 定时/手动更新、本地 YAML 导入、内置 YAML 编辑器
- 连接追踪、结构化日志（DEBUG/INFO/WARN/ERROR 级别筛选）
- 配置覆写：自定义 Rules、Hosts、DNS、端口与模式
- Meta 特性：域名嗅探、进程追踪、并发 TCP、TLS 指纹伪装
- 分应用代理（黑名单/白名单）、网络栈切换（System/gVisor/Mixed）、绕过局域网、DNS 劫持、IPv6 路由

### 3. EasyTier 组网模块
- 多配置管理，自由切换
- **TOML 配置一键导入**（粘贴服务端分享的配置文件即可）
- 手动配置：虚拟 IPv4（DHCP / 静态）、网络名称、网络密钥
- 组网方式：公共服务器 / 手动指定对端 / 独立节点
- 传输协议：TCP、UDP、WireGuard、WebSocket、WSS
- 对端节点列表、延迟、链路吞吐、直连/中继识别
- 子网代理（Proxy CIDRs）、MTU、加密、IPv6

> **注意**：端口转发（Port Forwarding）功能已移除。它在本架构下不生效（mihomo 的 easytier 出站不支持该选项），且与规则分流功能重复。

---

## 📁 目录结构

```text
MihoTier/
├── app/                      # Android 主应用 (Jetpack Compose UI)
├── core/                     # 核心模块 (UnifiedVpnService、配置管理、TOML 解析、诊断)
├── mihomo-mobile/            # Mihomo Go-Mobile 封装 (gomobile 生成 mihomo.aar)
│   └── lib.go                # 导出给 Android 的 Go 接口
├── scripts/mihomo/
│   ├── build.sh              # 编译 mihomo.aar（自动应用补丁）
│   └── patches/              # mihomo 补丁（PackageManager 适配 + EasyTier 状态 API）
├── signing/                  # 固定签名 keystore（自签名，用于可覆盖升级）
├── .github/workflows/        # GitHub Actions 云端构建与发布
└── vendor/
    ├── mihomo-src/           # Mihomo 源码子模块 (GPL-3.0)
    └── easytier-src/         # EasyTier 源码子模块（本分支已不使用，保留供参考）
```

> `easytier/` 目录（原 Rust JNI 模块）已从 Gradle 构建中移除，不再参与编译，仅作为历史保留。

---

## 🚀 构建

### 推荐：使用 GitHub Actions

推一个 tag 即可自动完成「编译 → 单测 → 签名 → 发布」：

```bash
git tag v1.5.1 && git push origin v1.5.1
```

### 本地构建

**前置要求**：JDK 17+、Android SDK（compileSdk 36）、Go 1.22+ 与 `gomobile`。

> 本分支已**不再需要 Rust / cargo-ndk**（JNI 核心已移除）。

```bash
# 1. 克隆（含子模块）
git clone --recurse-submodules https://github.com/popofthedead/MihoTier.git
cd MihoTier

# 2. 安装 gomobile
go install golang.org/x/mobile/cmd/gomobile@latest
go install golang.org/x/mobile/cmd/gobind@latest
gomobile init

# 3. 编译 mihomo.aar（脚本会自动应用补丁）
./scripts/mihomo/build.sh

# 4. 打包
./gradlew :app:assembleRelease
```

---

## 📄 开源协议与致谢

本项目基于 **[GNU General Public License v3.0 (GPLv3)](LICENSE)** 发布。

**上游项目**
- **[xing2387/MihoTier](https://github.com/xing2387/MihoTier)** — 本分支的基础，原始架构与主体代码均来自该作者

**核心依赖**
- **[MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo)** — GPL-3.0
- **[EasyTier/EasyTier](https://github.com/EasyTier/EasyTier)** — LGPL-3.0
- 以及 mihomo 与 EasyTier 各自的上游依赖

感谢以上所有开源项目的作者与贡献者。本分支仅为个人自用目的，无意与上游竞争；若上游恢复维护，建议优先使用上游版本。
